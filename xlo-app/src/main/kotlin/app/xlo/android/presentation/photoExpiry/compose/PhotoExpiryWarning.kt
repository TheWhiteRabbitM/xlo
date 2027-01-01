package app.xlo.android.presentation.photoExpiry.compose

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.xlo.android.presentation.photoExpiry.PhotoExpiryUiModel
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun PhotoExpiryWarning(expiry: PhotoExpiryUiModel) {
    NovaText(
        modifier = Modifier.padding(top = PolkadotTheme.spacings.small),
        text = when (expiry) {
            is PhotoExpiryUiModel.Within -> pluralStringResource(RCommon.plurals.xlo_photos_leaving, expiry.days, expiry.days)
            PhotoExpiryUiModel.Gone -> stringResource(RCommon.string.xlo_photos_gone)
        },
        style = PolkadotTheme.typography.body.small,
        color = if (expiry == PhotoExpiryUiModel.Gone) PolkadotTheme.colors.fg.secondary else PolkadotTheme.colors.fg.error,
    )
}
