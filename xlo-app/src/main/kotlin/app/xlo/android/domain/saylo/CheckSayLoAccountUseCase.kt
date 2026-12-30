package app.xlo.android.domain.saylo

import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class CheckSayLoAccountUseCase @Inject constructor(
    private val accountRepository: SayLoAccountRepository,
    private val gateway: SayLoGateway,
    private val signOut: SignOutUseCase,
    private val dispatchers: CoroutineDispatchers,
) {
    /** Signs the user out when SayLo no longer lists XLo. Returns true if it did. */
    suspend operator fun invoke(): Boolean = withContext(dispatchers.io) {
        val mustSignOut = accountRepository.account.value != null && isGone()
        if (mustSignOut) signOut()

        mustSignOut
    }

    private fun isGone(): Boolean = when (val sayLo = gateway.availability()) {
        SayLoAvailability.NotInstalled, SayLoAvailability.NotGenuine -> true
        SayLoAvailability.Outdated -> false
        is SayLoAvailability.Ready -> gateway.isStillConnected(sayLo.sayLoPackage) == false
    }
}
