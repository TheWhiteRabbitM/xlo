package app.xlo.android.presentation.common.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.xlo.android.presentation.common.AuthorUiModel
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

/** @param me null for whoever reads without an account */
@Composable
fun OwnAvatar(me: AuthorUiModel?, modifier: Modifier) {
    if (me == null) {
        NovaIcon(modifier = modifier, imageVector = XloIcons.Person, tint = PolkadotTheme.colors.fg.secondary)
    } else {
        PolkadotAvatar(model = me.avatar, modifier = modifier)
    }
}
