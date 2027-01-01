package app.xlo.android.presentation.guest.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.xlo.android.presentation.common.compose.MessageWithButton
import app.xlo.android.presentation.common.compose.XloButton
import io.paritytech.polkadotapp.design.components.dialog.NovaAlertDialog
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

/** Under the posts, for whoever reads without an account. */
@Composable
fun GuestBar(onSignIn: () -> Unit) {
    Column {
        HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NovaText(modifier = Modifier.weight(1f), text = stringResource(RCommon.string.xlo_guest_bar), style = PolkadotTheme.typography.body.medium)
            HorizontalSpacer { small }
            XloButton(stringResource(RCommon.string.xlo_guest_sign_in), enabled = true, loading = false, onSignIn)
        }
    }
}

@Composable
fun GuestNotificationsScreen(onSignIn: () -> Unit) {
    MessageWithButton(stringResource(RCommon.string.xlo_guest_notifications), stringResource(RCommon.string.xlo_guest_sign_in), onSignIn)
}

/** Shown instead of doing something that everybody would see. */
@Composable
fun NameNeededDialog(onSignIn: () -> Unit, onDismiss: () -> Unit) {
    NovaAlertDialog(
        title = stringResource(RCommon.string.xlo_name_needed_title),
        text = stringResource(RCommon.string.xlo_name_needed_text),
        positiveButtonTitle = stringResource(RCommon.string.xlo_guest_sign_in),
        onPositiveButtonClick = onSignIn,
        negativeButtonTitle = stringResource(RCommon.string.xlo_name_needed_stay),
        onNegativeButtonClick = onDismiss,
        onDismissRequest = onDismiss,
    )
}
