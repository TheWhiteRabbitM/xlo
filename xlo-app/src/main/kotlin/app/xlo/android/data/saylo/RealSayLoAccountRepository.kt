package app.xlo.android.data.saylo

import app.xlo.android.domain.saylo.SayLoAccount
import app.xlo.android.domain.saylo.SayLoAccountRepository
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.data.storage.preferences.edit
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

private const val USERNAME_KEY = "saylo_username"
private const val ACCOUNT_KEY = "saylo_account_id"
private const val KNOWN_ACCOUNTS_KEY = "XloKnownAccounts"

@Singleton
class RealSayLoAccountRepository @Inject constructor(
    private val preferences: Preferences,
) : SayLoAccountRepository {
    private val current = MutableStateFlow(load())

    private val currentId = MutableStateFlow(current.value?.accountId)

    override val account: StateFlow<SayLoAccount?> = current

    override val accountId: StateFlow<AccountId?> = currentId

    init {
        current.value?.let { remember(it.accountId) }
    }

    override fun knownAccounts(): Set<AccountId> = preferences.getStringSet(KNOWN_ACCOUNTS_KEY).map { it.hexToDataByteArray() }.toSet()

    override fun save(account: SayLoAccount) {
        remember(account.accountId)
        preferences.edit {
            putString(USERNAME_KEY, account.username)
            putString(ACCOUNT_KEY, account.accountId.toString())
        }
        currentId.value = account.accountId
        current.value = account
    }

    override fun clear() {
        preferences.edit {
            remove(USERNAME_KEY)
            remove(ACCOUNT_KEY)
        }
        current.value = null
        currentId.value = null
    }

    private fun remember(account: AccountId) = preferences.putStringSet(KNOWN_ACCOUNTS_KEY, preferences.getStringSet(KNOWN_ACCOUNTS_KEY) + account.toString())

    private fun load(): SayLoAccount? {
        val username = preferences.getString(USERNAME_KEY) ?: return null
        val accountId = preferences.getString(ACCOUNT_KEY) ?: return null

        return SayLoAccount(username, accountId.hexToDataByteArray())
    }
}
