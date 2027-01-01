package app.xlo.android.data.network

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.paritytech.polkadotapp.chains.di.RemoteSourceQualifier
import io.paritytech.polkadotapp.chains.multiNetwork.KnownChains
import io.paritytech.polkadotapp.chains.multiNetwork.chain.model.ChainId
import io.paritytech.polkadotapp.chains.storage.source.StorageDataSource
import io.paritytech.polkadotapp.chains.storage.source.query.StorageQueryContext
import io.paritytech.polkadotapp.chains.storage.source.query.metadata
import io.paritytech.polkadotapp.chains.storage.source.queryCatching
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.api.accountNames
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.api.consumers
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.api.consumersWithUsernames
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.api.dotNsGateway
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.model.OnChainAccountNameRecord
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.model.OnChainConsumerRecord
import io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.model.toDomain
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
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val FILE_NAME = "confirmed_usernames.txt"
private const val PEOPLE_FILE_NAME = "confirmed_people_usernames.txt"

// Kept by the first versions, which trusted a single node.
private const val OLD_FILE_NAME = "usernames.txt"
private const val SEPARATOR = ' '

// More accounts than this are asked for all together.
private const val MAX_SINGLE_QUESTIONS = 500

private val RETRY_DELAY = 10.seconds
private val CONFIRM_RETRY_DELAY = 5.minutes
private val REFRESH_DELAY = 30.minutes

// Few people are listed only there, and finding them takes the whole list.
private val PEOPLE_REFRESH_DELAY = 6.hours
private val PEOPLE_ANSWER_LIMIT = 2.minutes

/**
 * All the usernames registered on the network, a few thousand, so that searching them tells nobody who is searched. They
 * come from Asset Hub, and from the People chain for those who are only there. Each list comes from one node and a second operator confirms what changed, or a single node could give a username to whoever it wants.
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
    private val peopleFile by lazy { File(context.filesDir, PEOPLE_FILE_NAME) }
    private val loaded = MutableStateFlow<Usernames?>(null)

    /** Null until they are read for the first time. */
    val names: StateFlow<Usernames?> = loaded

    @Volatile
    private var accounts = emptyMap<String, AccountId>()

    private var confirmed: Usernames = emptyMap()
    private var confirmedPeople: Usernames = emptyMap()
    private val savedAreRead = CompletableDeferred<Unit>()
    private val retries = Channel<Unit>(Channel.CONFLATED)

    init {
        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            File(context.filesDir, OLD_FILE_NAME).delete()
            readSaved(peopleFile).onSuccess { confirmedPeople = it }
            readSaved(file).onSuccess {
                confirmed = it
                use(it)
            }
            savedAreRead.complete(Unit)

            while (true) {
                val wait = refresh()
                withTimeoutOrNull(PEOPLE_ANSWER_LIMIT) { refreshPeople() }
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

    private fun use(assetHubNames: Usernames) {
        val names = assetHubNames.withPeople(confirmedPeople)
        accounts = names.entries.associate { (account, name) -> name.lowercase() to account }
        loaded.value = names
    }

    /** Returns how long to wait before the next one. */
    private suspend fun refresh(): Duration {
        val operatorBefore = secondNode.currentOperator(knownChains.assetHub)
        val read = remoteStorage.queryCatching(knownChains.assetHub) { usernames(of = null) }
            .logFailure("Failed to load the usernames")
            .getOrNull() ?: return RETRY_DELAY
        if (read.isEmpty()) return RETRY_DELAY
        // Better than an empty app the first time, while the second answer arrives. It is not kept.
        if (confirmed.isEmpty()) use(read)
        // The connection can move to another node meanwhile: neither can confirm itself.
        val asked = setOfNotNull(operatorBefore, secondNode.currentOperator(knownChains.assetHub))

        return confirm(knownChains.assetHub, confirmed, read, asked) { usernames(it) }
            .logFailure("Nobody else confirmed the usernames")
            .fold(
                onSuccess = {
                    confirmed = it
                    use(it)
                    save(file, it).logFailure("Failed to save the usernames")
                    REFRESH_DELAY
                },
                onFailure = { CONFIRM_RETRY_DELAY },
            )
    }

    private suspend fun refreshPeople() {
        val age = (System.currentTimeMillis() - peopleFile.lastModified()).milliseconds
        // Until the other list is known, everybody would seem to be missing from it.
        if (confirmed.isEmpty() || age < PEOPLE_REFRESH_DELAY) return

        val operatorBefore = secondNode.currentOperator(knownChains.people)
        remoteStorage.queryCatching(knownChains.people) { peopleUsernames(accountsOnlyHere()) }
            .flatMap { read ->
                val asked = setOfNotNull(operatorBefore, secondNode.currentOperator(knownChains.people))
                confirm(knownChains.people, confirmedPeople, read, asked) { peopleUsernames(it ?: accountsOnlyHere()) }
            }
            .logFailure("Failed to load the usernames of the People chain")
            .onSuccess {
                confirmedPeople = it
                use(confirmed)
                save(peopleFile, it).logFailure("Failed to save the usernames of the People chain")
            }
    }

    /** @param query reads the usernames of some accounts, or all of them for null */
    private suspend fun confirm(
        chainId: ChainId,
        confirmed: Usernames,
        read: Usernames,
        asked: Set<String>,
        query: suspend StorageQueryContext.(Set<AccountId>?) -> Usernames,
    ): Result<Usernames> {
        val changed = changedAccounts(confirmed, read)

        return when {
            changed.isEmpty() -> Result.success(confirmed)
            asked.isEmpty() -> Result.failure(IllegalStateException("It is not known which node answered"))
            else -> secondNode.query(chainId, excluded = asked) { query(changed.takeIf { it.size <= MAX_SINGLE_QUESTIONS }) }
                .map { confirmedUsernames(confirmed, read, secondAnswer = it) }
        }
    }

    private suspend fun StorageQueryContext.accountsOnlyHere(): Set<AccountId> {
        return metadata.consumersWithUsernames?.consumers?.keys().orEmpty().toSet() - confirmed.keys
    }

    private suspend fun StorageQueryContext.peopleUsernames(of: Set<AccountId>): Usernames {
        // An account that left comes with a null record here too.
        val records: Map<AccountId, OnChainConsumerRecord?> = if (of.isEmpty()) emptyMap() else metadata.consumersWithUsernames?.consumers?.entries(of).orEmpty()

        return records.mapNotNull { (account, record) -> record?.toDomain()?.liteLabel?.let { account to it } }.toMap()
    }

    private suspend fun StorageQueryContext.usernames(of: Set<AccountId>?): Usernames {
        val entry = metadata.dotNsGateway.accountNames
        // An account that is asked for and has no username comes with a null record.
        val records: Map<AccountId, OnChainAccountNameRecord?> = if (of == null) entry.entries() else entry.entries(of)

        return records.mapNotNull { (account, record) -> record?.username()?.let { account to it } }.toMap()
    }

    private fun OnChainAccountNameRecord.username(): String? = full?.label ?: lite?.label

    private fun readSaved(file: File): Result<Usernames> = runCatching {
        file.readLines().associate { line -> line.substringBefore(SEPARATOR).hexToDataByteArray() to line.substringAfter(SEPARATOR) }
    }

    private fun save(file: File, names: Usernames): Result<Unit> = runCatching {
        val fresh = File(file.path + ".new")
        fresh.writeText(names.entries.joinToString("\n") { (account, name) -> "$account$SEPARATOR$name" })
        check(fresh.renameTo(file)) { "Rename failed" }
    }
}
