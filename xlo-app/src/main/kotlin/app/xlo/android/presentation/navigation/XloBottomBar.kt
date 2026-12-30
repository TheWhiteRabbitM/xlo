package app.xlo.android.presentation.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.xlo.android.presentation.common.compose.XloIcons
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

enum class XloTab(@param:StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    Home(RCommon.string.xlo_nav_home, XloIcons.Home, XloIcons.HomeFilled),
    Search(RCommon.string.xlo_nav_search, XloIcons.Search, XloIcons.Search),
    Notifications(RCommon.string.xlo_nav_notifications, XloIcons.Bell, XloIcons.Bell),
    Messages(RCommon.string.xlo_nav_messages, XloIcons.Envelope, XloIcons.Envelope),
}

@Composable
fun XloBottomBar(selected: XloTab?, unseenNotifications: Int, onSelect: (XloTab) -> Unit) {
    Column(modifier = Modifier.navigationBarsPadding()) {
        HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
        Row(modifier = Modifier.fillMaxWidth().height(52.dp)) {
            XloTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) }),
                    contentAlignment = Alignment.Center,
                ) {
                    NovaIcon(
                        modifier = Modifier.size(26.dp),
                        imageVector = if (isSelected) tab.selectedIcon else tab.icon,
                        contentDescription = stringResource(tab.label),
                        tint = if (isSelected) PolkadotTheme.colors.fg.primary else PolkadotTheme.colors.fg.secondary,
                    )
                    if (tab == XloTab.Notifications && unseenNotifications > 0) UnseenBadge(unseenNotifications)
                }
            }
        }
    }
}

@Composable
private fun UnseenBadge(count: Int) {
    Box(
        modifier = Modifier
            .offset(x = 10.dp, y = (-10).dp)
            .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
            .background(PolkadotTheme.colors.bg.accent, PolkadotTheme.shapes.full)
            .padding(horizontal = PolkadotTheme.spacings.extraSmall),
        contentAlignment = Alignment.Center,
    ) {
        NovaText(text = count.toString(), style = PolkadotTheme.typography.caption.medium, color = PolkadotTheme.colors.fg.staticWhite)
    }
}
