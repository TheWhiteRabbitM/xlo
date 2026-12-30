package app.xlo.android.presentation.alerts

import app.xlo.android.domain.AlertPublisher
import app.xlo.android.domain.AlertSettings
import app.xlo.android.domain.AlertSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

interface AlertsContract {
    /** Null for the moment it takes to read them. */
    val settings: StateFlow<AlertSettings?>

    /** Whether Android lets the app show alerts: the user can change it outside of the app. */
    fun isAllowed(): Boolean

    fun onSwitched(isOn: Boolean)
}

@HiltViewModel
class AlertsViewModel @Inject constructor(
    private val settingsRepository: AlertSettingsRepository,
    private val alertPublisher: AlertPublisher,
) : BaseViewModel(), AlertsContract {
    override val settings: StateFlow<AlertSettings?> = settingsRepository.settings().stateIn(this, SharingStarted.Eagerly, null)

    override fun isAllowed(): Boolean = alertPublisher.isAllowed()

    override fun onSwitched(isOn: Boolean) = settingsRepository.setOn(isOn)
}
