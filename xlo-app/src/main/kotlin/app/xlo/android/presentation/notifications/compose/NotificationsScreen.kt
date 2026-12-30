package app.xlo.android.presentation.notifications.compose

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.domain.NotificationKind
import app.xlo.android.domain.signatureOf
import app.xlo.android.presentation.alerts.AlertsContract
import app.xlo.android.presentation.alerts.compose.AlertsQuestion
import app.xlo.android.presentation.common.compose.EmptyTab
import app.xlo.android.presentation.common.compose.PostCallbacks
import app.xlo.android.presentation.common.compose.PostItem
import app.xlo.android.presentation.common.compose.WriteButtonClearance
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.XloTabs
import app.xlo.android.presentation.common.compose.described
import app.xlo.android.presentation.notifications.NotificationUiModel
import app.xlo.android.presentation.notifications.NotificationsContract
import app.xlo.android.presentation.notifications.NotificationsUiState
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.error.DefaultErrorState
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.progress.LoadingScreenState
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import io.paritytech.polkadotapp.common.R as RCommon

private const val ALL_TAB = 0

@Composable
fun NotificationsScreen(contract: NotificationsContract, alerts: AlertsContract, callbacks: PostCallbacks) {
    val state by contract.state.collectAsStateWithLifecycle()
    val unseenCount by contract.unseenCount.collectAsStateWithLifecycle()

    LaunchedEffect(unseenCount) {
        if (unseenCount > 0) contract.onSeen()
    }

    NotificationsScreenInternal(state, alerts, callbacks)
}

@Composable
private fun NotificationsScreenInternal(state: LoadingState<NotificationsUiState>, alerts: AlertsContract, callbacks: PostCallbacks) {
    var tab by rememberSaveable { mutableIntStateOf(ALL_TAB) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.statusBarsPadding().fillMaxWidth().height(53.dp), contentAlignment = Alignment.Center) {
            NovaText(
                text = stringResource(RCommon.string.xlo_nav_notifications),
                style = PolkadotTheme.typography.title.large.copy(fontWeight = FontWeight.Bold),
            )
        }
        XloTabs(
            titles = persistentListOf(stringResource(RCommon.string.xlo_tab_all), stringResource(RCommon.string.xlo_tab_mentions)),
            selected = tab,
            onSelect = { tab = it },
        )
        AlertsQuestion(alerts)
        when (state) {
            is LoadingState.Loading -> LoadingScreenState()
            is LoadingState.Error -> DefaultErrorState(stringResource(RCommon.string.xlo_posts_error))
            is LoadingState.Loaded -> NotificationList(if (tab == ALL_TAB) state.data.all else state.data.mentions, callbacks)
        }
    }
}

@Composable
private fun NotificationList(notifications: ImmutableList<NotificationUiModel>, callbacks: PostCallbacks) {
    if (notifications.isEmpty()) {
        EmptyTab(XloIcons.Bell, stringResource(RCommon.string.xlo_notifications_empty))
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = WriteButtonClearance) {
            items(notifications, key = { it.key }) { NotificationItem(it, callbacks) }
        }
    }
}

@Composable
private fun NotificationItem(notification: NotificationUiModel, callbacks: PostCallbacks) {
    when (notification.kind) {
        NotificationKind.Reply, NotificationKind.Mention, NotificationKind.Quote -> PostItem(notification.post, callbacks)
        NotificationKind.Like ->
            ReactionItem(notification, XloIcons.HeartFilled, PolkadotTheme.colors.fg.error, RCommon.string.xlo_notification_like, callbacks)
        NotificationKind.Share ->
            ReactionItem(notification, XloIcons.Repost, PolkadotTheme.colors.bg.accent, RCommon.string.xlo_notification_share, callbacks)
    }
}

@Composable
private fun ReactionItem(notification: NotificationUiModel, icon: ImageVector, tint: Color, @StringRes message: Int, callbacks: PostCallbacks) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { callbacks.onOpen(notification.post.ref) }
            .padding(PolkadotTheme.spacings.mediumIncreased),
    ) {
        NovaIcon(modifier = Modifier.size(28.dp), imageVector = icon, tint = tint)
        HorizontalSpacer { medium }
        Column(modifier = Modifier.weight(1f)) {
            PolkadotAvatar(
                model = notification.actor.avatar,
                modifier = Modifier.size(32.dp).described(stringResource(RCommon.string.xlo_avatar, notification.actor.name)),
                onClick = { callbacks.onAuthorClick(notification.actor.account) },
            )
            VerticalSpacer { small }
            NovaText(text = stringResource(message, signatureOf(notification.actor.name, notification.actor.handle)), style = PolkadotTheme.typography.body.large)
            if (notification.post.text.isNotEmpty()) {
                NovaText(
                    text = notification.post.text,
                    style = PolkadotTheme.typography.body.large,
                    color = PolkadotTheme.colors.fg.secondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
}
