package app.xlo.android.domain.saylo

import io.paritytech.polkadotapp.common.domain.model.AccountId
import kotlinx.coroutines.flow.StateFlow

data class SayLoAccount(val username: String, val accountId: AccountId)

interface SayLoAccountRepository {
    val account: StateFlow<SayLoAccount?>

    /** Already set when [account] is, so that screens opened by a sign-in can rely on it. */
    val accountId: StateFlow<AccountId?>

    /** Everybody who signed in on this phone. */
    fun knownAccounts(): Set<AccountId>

    fun save(account: SayLoAccount)

    fun clear()
}
