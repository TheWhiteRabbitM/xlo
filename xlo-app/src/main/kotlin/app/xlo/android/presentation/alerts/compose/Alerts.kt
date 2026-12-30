package app.xlo.android.presentation.alerts.compose

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.alerts.AlertsContract
import app.xlo.android.presentation.common.compose.SwitchRow
import app.xlo.android.presentation.common.compose.XloOutlinedButton
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

/** Asked once, where the notifications are. */
@Composable
fun AlertsQuestion(contract: AlertsContract) {
    val settings by contract.settings.collectAsStateWithLifecycle()
    val switch = rememberAlertsSwitch(contract)

    if (settings?.wasAsked == false) {
        Column(modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased)) {
            NovaText(
                text = stringResource(RCommon.string.xlo_alerts_question),
                style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold),
            )
            NovaText(
                text = stringResource(RCommon.string.xlo_alerts_explained),
                style = PolkadotTheme.typography.body.medium,
                color = PolkadotTheme.colors.fg.secondary,
            )
            VerticalSpacer { small }
            Row {
                XloOutlinedButton(stringResource(RCommon.string.xlo_alerts_yes)) { switch(true) }
                HorizontalSpacer { small }
                XloOutlinedButton(stringResource(RCommon.string.xlo_alerts_no)) { switch(false) }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
    }
}

@Composable
fun AlertsRow(contract: AlertsContract) {
    val settings by contract.settings.collectAsStateWithLifecycle()

    SwitchRow(
        title = stringResource(RCommon.string.xlo_alerts_switch),
        explanation = stringResource(RCommon.string.xlo_alerts_explained),
        isOn = settings?.isOn == true && contract.isAllowed(),
        onToggle = rememberAlertsSwitch(contract),
    )
}

/** Turning the alerts on may need the permission of Android. */
@Composable
private fun rememberAlertsSwitch(contract: AlertsContract): (Boolean) -> Unit {
    val context = LocalContext.current
    val refused = { Toast.makeText(context, RCommon.string.xlo_alerts_refused, Toast.LENGTH_LONG).show() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        contract.onSwitched(isGranted)
        if (!isGranted) refused()
    }

    return { isOn ->
        when {
            !isOn || contract.isAllowed() -> contract.onSwitched(isOn)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> refused()
        }
    }
}
