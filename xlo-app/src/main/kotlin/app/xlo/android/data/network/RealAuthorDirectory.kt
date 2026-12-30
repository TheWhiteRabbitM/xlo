package app.xlo.android.data.network

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.AuthorProfile
import app.xlo.android.domain.authorProfile
import app.xlo.android.domain.saylo.SayLoAccountRepository
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.feature_posts_api.domain.ProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject
import javax.inject.Singleton

private const val MAX_RESULTS = 30

@Singleton
class RealAuthorDirectory @Inject constructor(
    private val accountRepository: SayLoAccountRepository,
    private val usernameDirectory: UsernameDirectory,
    private val profileRepository: ProfileRepository,
    private val dispatchers: CoroutineDispatchers,
) : AuthorDirectory {
    override val me: StateFlow<AccountId?> = accountRepository.accountId

    override fun areNamesLoaded(): Boolean = usernameDirectory.names.value != null

    override fun retryNames() = usernameDirectory.retry()

    override fun profileOf(account: AccountId): AuthorProfile? {
        val signedIn = accountRepository.account.value?.takeIf { it.accountId == account }
        val username = signedIn?.username ?: usernameDirectory.names.value?.get(account) ?: return null

        return authorProfile(username, handle = "@$username", written = profileRepository.profiles.value[account])
    }

    override fun accountOf(username: String): AccountId? {
        val signedIn = accountRepository.account.value?.takeIf { it.username.equals(username, ignoreCase = true) }

        return signedIn?.accountId ?: usernameDirectory.accountOf(username)
    }

    override fun profileChanges(): Flow<Unit> = combine(
        accountRepository.account,
        usernameDirectory.names,
        profileRepository.profiles,
    ) { _, _, _ -> }

    // Without the wait, every time the app opens it would first ask the node only for the people the user follows.
    override fun everybody(): Flow<Set<AccountId>> = usernameDirectory.names.map { it?.keys.orEmpty() }.onStart { usernameDirectory.awaitSaved() }

    override fun search(term: String): Flow<Result<List<AccountId>>> {
        val wanted = term.trim().removePrefix("@").lowercase()

        return usernameDirectory.names
            .map { names -> if (names == null) Result.failure(IllegalStateException("Usernames not loaded")) else Result.success(names.matching(wanted)) }
            .flowOn(dispatchers.computation)
    }

    private fun Map<AccountId, String>.matching(term: String): List<AccountId> {
        if (term.isEmpty()) return emptyList()

        return entries
            .filter { term in it.value.lowercase() }
            .sortedWith(compareBy({ !it.value.lowercase().startsWith(term) }, { it.value.length }, { it.value }))
            .take(MAX_RESULTS)
            .map { it.key }
    }
}
