package app.xlo.android.presentation.common.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

@Composable
fun SheetAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = PolkadotTheme.spacings.large, vertical = PolkadotTheme.spacings.mediumIncreased),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NovaIcon(modifier = Modifier.size(24.dp), imageVector = icon, tint = PolkadotTheme.colors.fg.primary)
        HorizontalSpacer { medium }
        NovaText(text = label, style = PolkadotTheme.typography.title.medium)
    }
}
