package app.xlo.android.presentation.home.compose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.compose.FollowingCount
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.described
import app.xlo.android.presentation.home.HomeContract
import io.paritytech.polkadotapp.common.presentation.loading.dataOrNull
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import kotlinx.coroutines.launch
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun HomeDrawer(
    contract: HomeContract,
    drawer: DrawerState,
    gesturesEnabled: Boolean,
    onOpenProfile: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenArticles: () -> Unit,
    onOpenContent: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenPcs: () -> Unit,
    onOpenSayLo: () -> Unit,
    content: @Composable () -> Unit,
) {
    val state by contract.state.collectAsStateWithLifecycle()
    val me by contract.me.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { drawer.close() } }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = gesturesEnabled || drawer.isOpen,
        drawerContent = {
            HomeDrawerSheet(
                me = me,
                followingCount = state.dataOrNull?.followingCount ?: 0,
                onOpenProfile = {
                    close()
                    onOpenProfile()
                },
                onOpenBookmarks = {
                    close()
                    onOpenBookmarks()
                },
                onOpenArticles = {
                    close()
                    onOpenArticles()
                },
                onOpenContent = {
                    close()
                    onOpenContent()
                },
                onOpenLanguage = {
                    close()
                    onOpenLanguage()
                },
                onOpenPcs = {
                    close()
                    onOpenPcs()
                },
                onOpenSayLo = {
                    close()
                    onOpenSayLo()
                },
            )
        },
        content = content,
    )

    BackHandler(enabled = drawer.isOpen, onBack = close)
}

@Composable
private fun HomeDrawerSheet(
    me: AuthorUiModel?,
    followingCount: Int,
    onOpenProfile: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenArticles: () -> Unit,
    onOpenContent: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenPcs: () -> Unit,
    onOpenSayLo: () -> Unit,
) {
    ModalDrawerSheet(drawerContainerColor = PolkadotTheme.colors.bg.surface.main) {
        Column(modifier = Modifier.padding(PolkadotTheme.spacings.large)) {
            if (me == null) {
                NovaText(text = stringResource(RCommon.string.xlo_guest_title), style = PolkadotTheme.typography.title.large.copy(fontWeight = FontWeight.Bold))
            } else {
                PolkadotAvatar(model = me.avatar, modifier = Modifier.size(40.dp).described(stringResource(RCommon.string.xlo_avatar, me.name)), onClick = onOpenProfile)
                VerticalSpacer { small }
                NovaText(text = me.name, style = PolkadotTheme.typography.title.large.copy(fontWeight = FontWeight.Bold))
                NovaText(text = me.handle, style = PolkadotTheme.typography.body.large, color = PolkadotTheme.colors.fg.secondary)
            }
            VerticalSpacer { medium }
            FollowingCount(followingCount)
            VerticalSpacer { large }
            if (me != null) DrawerItem(XloIcons.Person, stringResource(RCommon.string.xlo_profile), onOpenProfile)
            DrawerItem(XloIcons.Bookmark, stringResource(RCommon.string.xlo_bookmarks), onOpenBookmarks)
            DrawerItem(XloIcons.Article, stringResource(RCommon.string.xlo_articles), onOpenArticles)
            DrawerItem(XloIcons.Show, stringResource(RCommon.string.xlo_content), onOpenContent)
            DrawerItem(XloIcons.Language, stringResource(RCommon.string.xlo_language), onOpenLanguage)
            if (me != null) DrawerItem(XloIcons.Computer, stringResource(RCommon.string.xlo_pcs), onOpenPcs)
            DrawerItem(
                icon = XloIcons.SignIn,
                title = stringResource(RCommon.string.xlo_saylo_title),
                onClick = onOpenSayLo,
            )
        }
    }
}

@Composable
private fun DrawerItem(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = PolkadotTheme.spacings.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NovaIcon(imageVector = icon)
        HorizontalSpacer { large }
        NovaText(text = title, style = PolkadotTheme.typography.title.large.copy(fontWeight = FontWeight.Bold))
    }
}
