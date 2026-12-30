package app.xlo.android.data.network

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.paritytech.polkadotapp.chains.di.RemoteSourceQualifier
import io.paritytech.polkadotapp.chains.multiNetwork.KnownChains
import io.paritytech.polkadotapp.chains.storage.source.StorageDataSource
import io.paritytech.polkadotapp.chains.storage.source.query.StorageQueryContext
import io.paritytech.polkadotapp.chains.storage.source.query.metadata
import io.paritytech.polkadotapp.chains.storage.source.queryCatching
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.api.accountNames
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.api.dotNsGateway
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.model.OnChainAccountNameRecord
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val FILE_NAME = "confirmed_usernames.txt"

// Kept by the first versions, which trusted a single node.
private const val OLD_FILE_NAME = "usernames.txt"
private const val SEPARATOR = ' '

// More accounts than this are asked for all together.
private const val MAX_SINGLE_QUESTIONS = 500

private val RETRY_DELAY = 10.seconds
private val CONFIRM_RETRY_DELAY = 5.minutes
private val REFRESH_DELAY = 30.minutes

/**
 * All the usernames registered on the network, a few thousand, so that searching them tells nobody who is searched. They
 * come from one node and a second operator confirms what changed, or a single node could give a username to whoever it wants.
 */
@Singleton
class UsernameDirectory @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:RemoteSourceQualifier private val remoteStorage: StorageDataSource,
    private val secondNode: SecondNode,
    private val knownChains: KnownChains,
    dispatchers: CoroutineDispatchers,
) {
    private val file by lazy { File(context.filesDir, FILE_NAME) }
    private val loaded = MutableStateFlow<Usernames?>(null)

    /** Null until they are read for the first time. */
    val names: StateFlow<Usernames?> = loaded

    @Volatile
    private var accounts = emptyMap<String, AccountId>()

    private var confirmed: Usernames = emptyMap()
    private val savedAreRead = CompletableDeferred<Unit>()
    private val retries = Channel<Unit>(Channel.CONFLATED)

    init {
        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            File(context.filesDir, OLD_FILE_NAME).delete()
            readSaved().onSuccess {
                confirmed = it
                use(it)
            }
            savedAreRead.complete(Unit)

            while (true) {
                val wait = refresh()
                withTimeoutOrNull(wait) { retries.receive() }
            }
        }
    }

    /** Returns once [names] holds what the phone already knew, if anything. */
    suspend fun awaitSaved() = savedAreRead.await()

    /** Reads them again at once if there are none. */
    fun retry() {
        if (loaded.value == null) retries.trySend(Unit)
    }

    fun accountOf(username: String): AccountId? = accounts[username.lowercase()]

    private fun use(names: Usernames) {
        accounts = names.entries.associate { (account, name) -> name.lowercase() to account }
        loaded.value = names
    }

    /** Returns how long to wait before the next one. */
    private suspend fun refresh(): Duration {
        val operatorBefore = secondNode.currentOperator(knownChains.assetHub)
        val read = remoteStorage.queryCatching(knownChains.assetHub) { usernames() }
            .logFailure("Failed to load the usernames")
            .getOrNull() ?: return RETRY_DELAY
        if (read.isEmpty()) return RETRY_DELAY
        // Better than an empty app the first time, while the second answer arrives. It is not kept.
        if (confirmed.isEmpty()) use(read)
        // The connection can move to another node meanwhile: neither can confirm itself.
        val asked = setOfNotNull(operatorBefore, secondNode.currentOperator(knownChains.assetHub))

        return confirm(read, asked)
            .logFailure("Nobody else confirmed the usernames")
            .fold(
                onSuccess = {
                    confirmed = it
                    use(it)
                    save(it).logFailure("Failed to save the usernames")
                    REFRESH_DELAY
                },
                onFailure = { CONFIRM_RETRY_DELAY },
            )
    }

    private suspend fun confirm(read: Usernames, asked: Set<String>): Result<Usernames> {
        val changed = changedAccounts(confirmed, read)

        return when {
            changed.isEmpty() -> Result.success(confirmed)
            asked.isEmpty() -> Result.failure(IllegalStateException("It is not known which node answered"))
            else -> secondNode.query(knownChains.assetHub, excluded = asked) { usernames(changed.takeIf { it.size <= MAX_SINGLE_QUESTIONS }) }
                .map { confirmedUsernames(confirmed, read, secondAnswer = it) }
        }
    }

    private suspend fun StorageQueryContext.usernames(of: Set<AccountId>? = null): Usernames {
        val entry = metadata.dotNsGateway.accountNames
        // An account that is asked for and has no username comes with a null record.
        val records: Map<AccountId, OnChainAccountNameRecord?> = if (of == null) entry.entries() else entry.entries(of)

        return records.mapNotNull { (account, record) -> record?.username()?.let { account to it } }.toMap()
    }

    private fun OnChainAccountNameRecord.username(): String? = full?.label ?: lite?.label

    private fun readSaved(): Result<Usernames> = runCatching {
        file.readLines().associate { line -> line.substringBefore(SEPARATOR).hexToDataByteArray() to line.substringAfter(SEPARATOR) }
    }

    private fun save(names: Usernames): Result<Unit> = runCatching {
        val fresh = File(context.filesDir, "$FILE_NAME.new")
        fresh.writeText(names.entries.joinToString("\n") { (account, name) -> "$account$SEPARATOR$name" })
        check(fresh.renameTo(file)) { "Rename failed" }
    }
}
