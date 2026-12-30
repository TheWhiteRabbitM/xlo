package app.xlo.android.presentation.common.compose

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import app.xlo.android.data.saylo.ConnectSayLo
import app.xlo.android.presentation.common.SayLoPublishing
import io.paritytech.polkadotapp.design.utils.collectAsEffect

@Composable
fun AskSayLoEffect(publishing: SayLoPublishing) {
    val permission = rememberLauncherForActivityResult(ConnectSayLo(), publishing::onPermissionResult)

    publishing.permissionRequests.collectAsEffect { _, sayLoPackage ->
        try {
            permission.launch(sayLoPackage)
        } catch (_: ActivityNotFoundException) {
            publishing.onPermissionUnavailable()
        }
    }
}
