package app.xlo.android.presentation.savedPosts.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.PublishStatus
import app.xlo.android.presentation.common.compose.AskSayLoEffect
import app.xlo.android.presentation.savedPosts.SavedPostsUiState
import app.xlo.android.presentation.savedPosts.SavedPostsViewModel
import io.paritytech.polkadotapp.design.components.dialog.NovaAlertDialog
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

/** Under a post that only this phone has. */
@Composable
fun SavedPostNotice(state: SavedPostsUiState, onPublishAgain: () -> Unit) {
    if (state.areArriving || state.status == PublishStatus.Publishing) {
        NovaText(
            modifier = Modifier.padding(top = PolkadotTheme.spacings.small),
            text = stringResource(RCommon.string.xlo_post_arriving),
            style = PolkadotTheme.typography.body.small,
            color = PolkadotTheme.colors.fg.secondary,
        )
    } else {
        Column(modifier = Modifier.padding(top = PolkadotTheme.spacings.small)) {
            NovaText(
                text = stringResource(RCommon.string.xlo_post_offline),
                style = PolkadotTheme.typography.body.small,
                color = PolkadotTheme.colors.fg.error,
            )
            NovaText(
                modifier = Modifier.clickable(role = Role.Button, onClick = onPublishAgain).padding(vertical = PolkadotTheme.spacings.small),
                text = stringResource(RCommon.string.xlo_publish_again),
                style = PolkadotTheme.typography.body.medium,
                color = PolkadotTheme.colors.bg.accent,
            )
        }
    }
}

@Composable
fun SavedPostsEffect(savedPosts: SavedPostsViewModel) {
    val state by savedPosts.state.collectAsStateWithLifecycle()

    AskSayLoEffect(savedPosts.publishing)
    (state.status as? PublishStatus.Failed)?.let { error ->
        NovaAlertDialog(
            title = stringResource(RCommon.string.xlo_publish_again_failed),
            text = listOfNotNull(stringResource(error.message), error.detail?.let { stringResource(RCommon.string.xlo_error_detail, it) }).joinToString("\n\n"),
            positiveButtonTitle = stringResource(RCommon.string.common_ok),
            onPositiveButtonClick = savedPosts::onErrorClosed,
            onDismissRequest = savedPosts::onErrorClosed,
        )
    }
}
