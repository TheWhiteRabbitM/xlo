package app.xlo.android.presentation.saylo

import androidx.annotation.StringRes
import app.xlo.android.data.saylo.SayLoConnectResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import io.paritytech.polkadotapp.common.R as RCommon

interface SayLoContract {
    val state: StateFlow<SayLoUiState>

    /** Emits the package of the SayLo that has to be asked. */
    val connectRequests: Flow<String>

    fun onConnectClicked()

    fun onConnectResult(result: SayLoConnectResult)

    fun onConnectUnavailable()

    fun onSignOutClicked()

    fun onAppStarted()

    fun onOpenSayLoClicked()
}

data class SayLoUiState(val username: String?, val notice: SayLoNotice?)

enum class SayLoNotice(@param:StringRes val message: Int) {
    NotInstalled(RCommon.string.xlo_saylo_not_installed),
    NotGenuine(RCommon.string.xlo_saylo_not_genuine),
    Outdated(RCommon.string.xlo_saylo_outdated),
    Denied(RCommon.string.xlo_saylo_denied),
    NotReady(RCommon.string.xlo_saylo_not_ready),
    Unfinished(RCommon.string.xlo_saylo_unfinished),
    Disconnected(RCommon.string.xlo_saylo_disconnected),
}
