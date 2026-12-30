package app.xlo.android.presentation.saylo.compose

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.data.saylo.ConnectSayLo
import app.xlo.android.presentation.common.compose.XloButton
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.XloOutlinedButton
import app.xlo.android.presentation.common.compose.XloTopBar
import app.xlo.android.presentation.saylo.SayLoContract
import app.xlo.android.presentation.saylo.SayLoUiState
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.design.utils.collectAsEffect
import io.paritytech.polkadotapp.common.R as RCommon

/** Without [onBack] it is the front door shown to whoever is not signed in. */
@Composable
fun SayLoScreen(contract: SayLoContract, onBack: (() -> Unit)?) {
    val state by contract.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ConnectSayLo(), contract::onConnectResult)

    contract.connectRequests.collectAsEffect { _, sayLoPackage ->
        try {
            launcher.launch(sayLoPackage)
        } catch (_: ActivityNotFoundException) {
            contract.onConnectUnavailable()
        }
    }

    SayLoScreenInternal(state, onBack, contract::onConnectClicked, contract::onSignOutClicked)
}

@Composable
private fun SayLoScreenInternal(state: SayLoUiState, onBack: (() -> Unit)?, onConnect: () -> Unit, onSignOut: () -> Unit) {
    val username = state.username

    Column(modifier = Modifier.fillMaxSize()) {
        if (onBack == null) {
            NovaIcon(
                modifier = Modifier.statusBarsPadding().padding(PolkadotTheme.spacings.large).size(48.dp),
                imageVector = XloIcons.Logo,
                contentDescription = stringResource(RCommon.string.xlo_app_logo),
                tint = PolkadotTheme.colors.bg.accent,
            )
        } else {
            XloTopBar(stringResource(RCommon.string.xlo_saylo_title), onBack)
        }
        Column(modifier = Modifier.padding(PolkadotTheme.spacings.large)) {
            NovaText(
                text = if (username == null) {
                    stringResource(RCommon.string.xlo_saylo_headline)
                } else {
                    stringResource(RCommon.string.xlo_saylo_connected, username)
                },
                style = PolkadotTheme.typography.headline.small.copy(fontWeight = FontWeight.Bold),
            )
            VerticalSpacer { medium }
            NovaText(
                text = stringResource(if (username == null) RCommon.string.xlo_saylo_explanation else RCommon.string.xlo_saylo_connected_explanation),
                style = PolkadotTheme.typography.body.large,
                color = PolkadotTheme.colors.fg.secondary,
            )
            VerticalSpacer { large }
            if (username == null) {
                XloButton(stringResource(RCommon.string.xlo_saylo_sign_in), enabled = true, loading = false, onConnect)
            } else {
                XloOutlinedButton(stringResource(RCommon.string.xlo_saylo_sign_out), onSignOut)
            }
            if (state.notice != null) {
                VerticalSpacer { large }
                NovaText(text = stringResource(state.notice.message), style = PolkadotTheme.typography.body.large)
            }
        }
    }
}
