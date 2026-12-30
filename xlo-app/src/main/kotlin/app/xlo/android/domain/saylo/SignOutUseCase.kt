package app.xlo.android.domain.saylo

import app.xlo.android.domain.AlertPublisher
import app.xlo.android.domain.AlertSettingsRepository
import javax.inject.Inject

class SignOutUseCase @Inject constructor(
    private val accountRepository: SayLoAccountRepository,
    private val alertSettingsRepository: AlertSettingsRepository,
    private val alertPublisher: AlertPublisher,
) {
    operator fun invoke() {
        accountRepository.clear()
        forgetAlerts()
    }

    /** To be called also when another account takes the place of the one signed in. */
    fun forgetAlerts() {
        alertSettingsRepository.toldKeys = emptySet()
        alertPublisher.clear()
    }
}
