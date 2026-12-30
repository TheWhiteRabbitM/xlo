package app.xlo.android.data.pc

import android.os.Build
import app.xlo.android.BuildConfig
import app.xlo.android.domain.pc.LinkedPc
import app.xlo.android.domain.pc.PcAction
import app.xlo.android.domain.pc.PcFailure
import app.xlo.android.domain.pc.PcLink
import app.xlo.android.domain.pc.PcLinkState
import app.xlo.android.domain.pc.PcRequest
import app.xlo.android.domain.saylo.SayLoAccount
import app.xlo.android.domain.saylo.SayLoAccountRepository
import io.paritytech.polkadotapp.common.data.app.AppLifecycleState
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.presentation.AppLifecycleObserver
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.toSafeName
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import timber.log.Timber
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val NONCE_BYTES = 32
private const val PC_ID_BYTES = 16
private const val CODE_ATTEMPTS = 3
private const val MAX_CONNECTIONS = 6
private const val MAX_OPEN_REQUESTS = 40
private const val MAX_PC_NAME_CHARS = 40
private val GREETING_LIMIT = 20.seconds
private val CODE_LIFETIME = 5.minutes
private val BIND_RETRY_DELAY = 5.seconds

private class PairingSecret(val bytes: ByteArray) {
    private val attemptsLeft = AtomicInteger(CODE_ATTEMPTS)

    /** Taken before the check, so that many guesses at once count as many. */
    fun takeAttempt(): Boolean = attemptsLeft.decrementAndGet() >= 0

    fun isSpent(): Boolean = attemptsLeft.get() <= 0
}

private class Listening(val address: InetAddress, val account: SayLoAccount)

private class RefusedException(val reason: String) : Exception("Refused: $reason")

/** Listens on the local network, only while XLo is open and has a computer to wait for. */
@Singleton
class PcServer @Inject constructor(
    lifecycleObserver: AppLifecycleObserver,
    localNetwork: LocalNetwork,
    private val storage: LinkedPcStorage,
    private val accountRepository: SayLoAccountRepository,
    private val followRepository: FollowRepository,
    dispatchers: CoroutineDispatchers,
) : PcLink {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val random = SecureRandom()
    private val port = PC_PORTS[if (BuildConfig.DEBUG) 1 else 0]

    private val secret = MutableStateFlow<PairingSecret?>(null)
    private var codeExpiry: Job? = null
    private val connected = MutableStateFlow(emptyMap<String, Int>())
    private val greetings = MutableStateFlow(0)
    private val openRequests = MutableStateFlow(0)
    private val listeningOn = MutableStateFlow<InetAddress?>(null)
    private val asked = Channel<PcRequest>(Channel.UNLIMITED)

    // What a computer asked for goes on while SayLo is in front.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val address = combine(lifecycleObserver.subscribe(), openRequests, hasReason()) { lifecycle, open, hasReason ->
        hasReason && (lifecycle == AppLifecycleState.FOREGROUND || open > 0)
    }
        .distinctUntilChanged()
        .flatMapLatest { if (it) localNetwork.address() else flowOf(null) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    override val state: StateFlow<PcLinkState> = combine(secret, listeningOn, address, connected) { secret, listeningOn, address, connected ->
        PcLinkState(
            isCodeAsked = secret != null,
            code = if (secret == null || listeningOn == null) null else pcCode(listeningOn.address, port, secret.bytes),
            hasLocalNetwork = address != null,
            connected = connected.keys,
        )
    }
        .stateIn(scope, SharingStarted.Eagerly, PcLinkState(isCodeAsked = false, code = null, hasLocalNetwork = false, connected = emptySet()))

    override val requests: Flow<PcRequest> = asked.receiveAsFlow()

    init {
        scope.launch {
            combine(address, accountRepository.account) { address, account -> if (address == null || account == null) null else Listening(address, account) }
                .collectLatest { listening ->
                    while (listening != null) {
                        runCatching { listen(listening) }.onFailure { Timber.w(it, "Stopped listening for computers") }
                        delay(BIND_RETRY_DELAY)
                    }
                }
        }
    }

    override fun linkedPcs(): Flow<List<LinkedPc>> = combine(storage.pcs, accountRepository.accountId) { all, me -> all.map { it.pc }.filter { it.account == me } }

    override fun showCode() {
        codeExpiry?.cancel()
        val shown = PairingSecret(randomBytes(PC_CODE_SECRET_BYTES))
        secret.value = shown
        codeExpiry = scope.launch {
            delay(CODE_LIFETIME)
            secret.compareAndSet(shown, null)
        }
    }

    override fun hideCode() {
        secret.value = null
    }

    override fun unlink(id: String) = storage.remove(id)

    // Read all together: a computer that has just used the code must never look like nobody.
    private fun hasReason() = combine(secret, greetings, storage.pcs, accountRepository.accountId) { _, _, _, _ ->
        secret.value != null || greetings.value > 0 || storage.pcs.value.any { it.pc.account == accountRepository.accountId.value }
    }

    private suspend fun listen(on: Listening) = supervisorScope {
        ServerSocket().use { server ->
            server.reuseAddress = true
            server.bind(InetSocketAddress(on.address, port), MAX_CONNECTIONS)
            listeningOn.value = on.address
            try {
                // It blocks its thread: here it would also stop who has to tell it to end.
                launch { runCatching { acceptAll(server, on.account) } }.join()
            } finally {
                listeningOn.value = null
            }
        }
    }

    /** Ends only when the socket is closed. */
    private suspend fun acceptAll(server: ServerSocket, account: SayLoAccount) = supervisorScope {
        val count = AtomicInteger()
        while (true) {
            val socket = server.accept()
            if (count.incrementAndGet() > MAX_CONNECTIONS) {
                count.decrementAndGet()
                socket.close()
            } else {
                launch { serve(socket, account) }.invokeOnCompletion { count.decrementAndGet() }
            }
        }
    }

    private suspend fun closeAtTheEnd(socket: AutoCloseable) {
        try {
            awaitCancellation()
        } finally {
            socket.close()
        }
    }

    private suspend fun serve(socket: Socket, account: SayLoAccount) {
        try {
            coroutineScope {
                // Closing the socket is the only way to wake up who waits on it.
                val closer = launch(start = CoroutineStart.UNDISPATCHED) { closeAtTheEnd(socket) }
                try {
                    socket.use { talk(PcConnection(it), account) }
                } finally {
                    closer.cancel()
                }
            }
        } catch (error: Exception) {
            Timber.d(error, "A computer left")
        }
    }

    private suspend fun talk(connection: PcConnection, account: SayLoAccount) = coroutineScope {
        val tooLate = launch {
            delay(GREETING_LIMIT)
            connection.close()
        }
        greetings.update { it + 1 }
        val pc = try {
            greet(connection, account.accountId)
        } catch (refused: RefusedException) {
            connection.writePlain(pcJson.encodeToString(PhoneRefusal.serializer(), PhoneRefusal(refused.reason)).encodeToByteArray())
            throw refused
        } finally {
            tooLate.cancel()
            greetings.update { it - 1 }
        }
        val followed = followRepository.followed()
        connection.write(Welcome.serializer(), Welcome(Build.MODEL.orEmpty(), account.accountId.toString(), account.username, followed.first().map { it.toString() }))
        connection.onWelcomed()

        connected.update { it + (pc.id to (it[pc.id] ?: 0) + 1) }
        val gone = CompletableDeferred<Unit>()
        val open = ConcurrentHashMap.newKeySet<Asked>()
        val watchers = launch {
            launch { followed.drop(1).collectLatest { connection.write(PhoneMessage.serializer(), PhoneMessage("followed", null, null, null, it.map { account -> account.toString() })) } }
            launch {
                storage.pcs.first { all -> all.none { it.pc.id == pc.id } }
                connection.close()
            }
        }
        try {
            readRequests(connection, pc, account.accountId, gone, open)
        } finally {
            watchers.cancel()
            gone.complete(Unit)
            open.toList().forEach { it.close() }
            connected.update { all -> if ((all[pc.id] ?: 0) > 1) all + (pc.id to all.getValue(pc.id) - 1) else all - pc.id }
        }
    }

    /** Returns only who knows the code on the screen or the key kept from the first time. */
    private fun greet(connection: PcConnection, account: AccountId): LinkedPc {
        val pcHello = connection.readPlain()
        val hello = pcJson.decodeFromString(PcHello.serializer(), pcHello.decodeToString())
        if (hello.version != PC_WIRE_VERSION) throw RefusedException("version")
        val isPairing = hello.kind == "pair"
        val kept = storage.pcs.value.firstOrNull { it.pc.id == hello.id }
        val shown = secret.value
        when {
            isPairing && (shown == null || shown.isSpent() || kept != null || hello.id.fromBase64().size != PC_ID_BYTES) -> throw RefusedException("code")
            !isPairing && kept == null -> throw RefusedException("unknown")
            !isPairing && kept?.pc?.account != account -> throw RefusedException("account")
        }

        val own = newPcKeyPair()
        val phoneHello = pcJson.encodeToString(PhoneHello.serializer(), PhoneHello(own.public.encoded.toBase64(), randomBytes(NONCE_BYTES).toBase64())).encodeToByteArray()
        connection.writePlain(phoneHello)
        val proof = connection.readPlain()
        if (isPairing && shown?.takeAttempt() != true) throw RefusedException("code")

        val transcript = pcTranscript(pcHello, phoneHello)
        val shared = if (isPairing) secretOfPcCode(checkNotNull(shown).bytes, transcript) else checkNotNull(kept).key
        val keys = derivePcKeys(own.private, hello.key.fromBase64(), shared, transcript)
        if (!MessageDigest.isEqual(proof, pcProofOf(keys.pcProof, transcript))) {
            if (isPairing && shown?.isSpent() == true) secret.compareAndSet(shown, null)
            throw RefusedException("proof")
        }
        // The code is good for one computer only, and not after the user took it away.
        if (isPairing && !secret.compareAndSet(shown, null)) throw RefusedException("code")

        connection.writePlain(pcProofOf(keys.phoneProof, transcript))
        connection.seal(keys)
        val name = connection.read().name.orEmpty().toSafeName(MAX_PC_NAME_CHARS).ifEmpty { "PC" }
        val pc = LinkedPc(hello.id, name, account)
        if (isPairing) storage.add(KeptPc(pc, keys.pairing))

        return pc
    }

    private fun readRequests(connection: PcConnection, pc: LinkedPc, account: AccountId, gone: CompletableDeferred<Unit>, open: MutableSet<Asked>) {
        while (true) {
            val message = connection.read()
            when (message.kind) {
                "ping" -> connection.write(PhoneMessage.serializer(), PhoneMessage("pong", null, null, null, null))
                "unlink" -> {
                    storage.remove(pc.id)
                    return
                }
                else -> {
                    val id = requireNotNull(message.id)
                    val action = runCatching { message.toAction() }.getOrNull()
                    if (action != null && open.size < MAX_OPEN_REQUESTS) {
                        val request = Asked(pc.name, account, action, id, connection, gone, open)
                        open += request
                        openRequests.update { it + 1 }
                        asked.trySend(request)
                    } else {
                        val failure = if (action == null) FeedPublishFailure.Unknown else FeedPublishFailure.TooOften
                        connection.write(PhoneMessage.serializer(), answerTo(id, PcFailure.Publish(failure)))
                    }
                }
            }
        }
    }

    private inner class Asked(
        override val pcName: String,
        override val account: AccountId,
        override val action: PcAction,
        private val id: Long,
        private val connection: PcConnection,
        private val gone: CompletableDeferred<Unit>,
        private val open: MutableSet<Asked>,
    ) : PcRequest {
        override fun onWaiting() = tell(PhoneMessage("waiting", id, null, null, null))

        override fun answer(failure: PcFailure?) {
            tell(answerTo(id, failure))
            close()
        }

        fun close() {
            if (open.remove(this)) openRequests.update { it - 1 }
        }

        override suspend fun awaitGone() = gone.await()

        private fun tell(message: PhoneMessage) {
            scope.launch { runCatching { connection.write(PhoneMessage.serializer(), message) } }
        }
    }

    private fun answerTo(id: Long, failure: PcFailure?) = PhoneMessage(
        kind = "answer",
        id = id,
        isOk = failure == null,
        failure = when (failure) {
            null -> null
            is PcFailure.Publish -> failure.reason.name
            PcFailure.MediaUnreadable -> "MediaUnreadable"
            PcFailure.GifTooLong -> "GifTooLong"
        },
        followed = null,
    )

    private fun randomBytes(count: Int) = ByteArray(count).also(random::nextBytes)
}
