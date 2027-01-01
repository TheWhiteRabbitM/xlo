package app.xlo.android.presentation.saylo

import androidx.annotation.StringRes
import app.xlo.android.data.saylo.SayLoConnectResult
import app.xlo.android.domain.saylo.SayLoAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import io.paritytech.polkadotapp.common.R as RCommon

interface SayLoContract {
    val state: StateFlow<SayLoUiState>

    /** Emits the package of the SayLo that has to be asked. */
    val connectRequests: Flow<String>

    /** Emits the string that says why SayLo did not open. */
    val openFailures: Flow<Int>

    fun onConnectClicked()

    fun onConnectResult(result: SayLoConnectResult)

    fun onConnectUnavailable()

    fun onSignOutClicked()

    /** The user left the sign-in screen without signing in. */
    fun onSignInLeft()

    fun onAppStarted()

    fun onOpenSayLoClicked()
}

data class SayLoUiState(val account: SayLoAccount?, val notice: SayLoNotice?) {
    val username: String? get() = account?.username
}

enum class SayLoNotice(@param:StringRes val message: Int) {
    NotInstalled(RCommon.string.xlo_saylo_not_installed),
    NotGenuine(RCommon.string.xlo_saylo_not_genuine),
    Outdated(RCommon.string.xlo_saylo_outdated),
    Denied(RCommon.string.xlo_saylo_denied),
    NotReady(RCommon.string.xlo_saylo_not_ready),
    Unfinished(RCommon.string.xlo_saylo_unfinished),
    Disconnected(RCommon.string.xlo_saylo_disconnected),
}
