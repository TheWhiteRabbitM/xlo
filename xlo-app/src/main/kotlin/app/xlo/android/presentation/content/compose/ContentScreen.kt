package app.xlo.android.presentation.content.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.alerts.AlertsContract
import app.xlo.android.presentation.alerts.compose.AlertsRow
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.compose.SwitchRow
import app.xlo.android.presentation.common.compose.XloOutlinedButton
import app.xlo.android.presentation.common.compose.XloTopBar
import app.xlo.android.presentation.common.compose.silent
import app.xlo.android.presentation.content.ContentContract
import app.xlo.android.presentation.content.ContentUiState
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun ContentScreen(contract: ContentContract, alerts: AlertsContract, onBack: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        XloTopBar(stringResource(RCommon.string.xlo_content), onBack)
        state?.let { Content(it, alerts, contract::onForYouToggled, contract::onPhotosOnlyOnTapToggled, contract::onShowHiddenPosts, contract::onBlockToggled) }
    }
}

@Composable
private fun Content(
    state: ContentUiState,
    alerts: AlertsContract,
    onForYouToggle: (Boolean) -> Unit,
    onPhotosOnlyOnTapToggle: (Boolean) -> Unit,
    onShowHiddenPosts: () -> Unit,
    onUnblock: (AccountId) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            SwitchRow(
                title = stringResource(RCommon.string.xlo_for_you_switch),
                explanation = stringResource(RCommon.string.xlo_for_you_explained),
                isOn = state.isForYouOn,
                onToggle = onForYouToggle,
            )
        }
        item {
            SwitchRow(
                title = stringResource(RCommon.string.xlo_photos_on_tap),
                explanation = stringResource(RCommon.string.xlo_photos_on_tap_explained),
                isOn = state.arePhotosOnlyOnTap,
                onToggle = onPhotosOnlyOnTapToggle,
            )
        }
        item { AlertsRow(alerts) }
        item {
            ContentRow {
                NovaText(
                    modifier = Modifier.weight(1f),
                    text = if (state.hiddenPostCount == 0) {
                        stringResource(RCommon.string.xlo_hidden_none)
                    } else {
                        pluralStringResource(RCommon.plurals.xlo_hidden_posts, state.hiddenPostCount, state.hiddenPostCount)
                    },
                    style = PolkadotTheme.typography.body.large,
                )
                if (state.hiddenPostCount > 0) XloOutlinedButton(stringResource(RCommon.string.xlo_hidden_show), onShowHiddenPosts)
            }
        }
        item {
            NovaText(
                modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased),
                text = stringResource(if (state.blocked.isEmpty()) RCommon.string.xlo_blocked_none else RCommon.string.xlo_blocked_title),
                style = PolkadotTheme.typography.body.large.copy(fontWeight = if (state.blocked.isEmpty()) FontWeight.Normal else FontWeight.Bold),
            )
        }
        items(state.blocked, key = { it.account.toString() }) { BlockedRow(it, onUnblock) }
        item {
            NovaText(
                modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased),
                text = stringResource(RCommon.string.xlo_content_notice),
                style = PolkadotTheme.typography.body.medium,
                color = PolkadotTheme.colors.fg.secondary,
            )
        }
    }
}

@Composable
private fun BlockedRow(author: AuthorUiModel, onUnblock: (AccountId) -> Unit) {
    ContentRow {
        PolkadotAvatar(model = author.avatar, modifier = Modifier.size(40.dp).silent())
        HorizontalSpacer { small }
        Column(modifier = Modifier.weight(1f)) {
            NovaText(text = author.name, style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            NovaText(text = author.handle, style = PolkadotTheme.typography.body.medium, color = PolkadotTheme.colors.fg.secondary, maxLines = 1)
        }
        XloOutlinedButton(stringResource(RCommon.string.xlo_unblock)) { onUnblock(author.account) }
    }
}

@Composable
private fun ContentRow(content: @Composable RowScope.() -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(PolkadotTheme.spacings.mediumIncreased),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
    }
}
