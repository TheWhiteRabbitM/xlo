package app.xlo.android.presentation.common.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.button.common.PolkadotButtonStyle
import io.paritytech.polkadotapp.design.components.button.default.PolkadotButtonSize
import io.paritytech.polkadotapp.design.components.button.default.PolkadotTextButton
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

@Composable
fun XloButton(text: String, enabled: Boolean, loading: Boolean, onClick: () -> Unit) {
    PolkadotTextButton(
        text = text,
        style = whiteOnBlueStyle(),
        size = PolkadotButtonSize.medium(),
        enabled = enabled,
        loading = loading,
        onClick = onClick,
    )
}

@Composable
fun XloOutlinedButton(text: String, onClick: () -> Unit) {
    PolkadotTextButton(
        modifier = Modifier.border(1.dp, PolkadotTheme.colors.fg.secondary, PolkadotTheme.shapes.full),
        text = text,
        style = PolkadotButtonStyle.ghost(),
        size = PolkadotButtonSize.medium(),
        onClick = onClick,
    )
}

@Composable
fun XloOverlayButton(modifier: Modifier, size: Dp, icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(PolkadotTheme.shapes.full)
                .background(PolkadotTheme.colors.bg.surface.overlay)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            NovaIcon(modifier = Modifier.size(size / 2), imageVector = icon, contentDescription = label)
        }
    }
}

@Composable
private fun whiteOnBlueStyle(): PolkadotButtonStyle {
    val primary = PolkadotButtonStyle.primary()
    val white = PolkadotTheme.colors.fg.staticWhite

    return remember(primary, white) {
        object : PolkadotButtonStyle {
            override val colors = primary.colors.copy(contentColor = white)
            override val rippleColor = white
        }
    }
}
