package app.xlo.android.presentation.articles.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.xlo.android.presentation.articles.ArticleExpiryUiState
import app.xlo.android.presentation.articles.ArticleUiState
import app.xlo.android.presentation.common.compose.SheetAction
import app.xlo.android.presentation.common.compose.XloIcons
import io.paritytech.polkadotapp.design.components.bottomsheet.NovaModalBottomSheet
import io.paritytech.polkadotapp.design.components.dialog.NovaAlertDialog
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

private enum class ShareStep { Closed, Warning, Choice }

/** The button that shares an article, with what opens from it. */
@Composable
internal fun ArticleShareButton(article: ArticleUiState.Shown, callbacks: ArticleCallbacks) {
    var step by remember { mutableStateOf(ShareStep.Closed) }
    val close = { step = ShareStep.Closed }

    IconButton(onClick = { step = if (article.author == null) ShareStep.Warning else ShareStep.Choice }) {
        NovaIcon(modifier = Modifier.size(22.dp), imageVector = XloIcons.Share, contentDescription = stringResource(RCommon.string.xlo_article_share))
    }
    when (step) {
        ShareStep.Closed -> Unit
        ShareStep.Warning -> NotVerifiedDialog(onConfirm = { step = ShareStep.Choice }, onDismiss = close)
        ShareStep.Choice -> ArticleShareSheet(article, callbacks, onDismiss = close)
    }
}

@Composable
private fun NotVerifiedDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    NovaAlertDialog(
        title = stringResource(RCommon.string.xlo_article_share_unverified),
        text = stringResource(RCommon.string.xlo_article_share_unverified_text),
        positiveButtonTitle = stringResource(RCommon.string.xlo_article_share_anyway),
        onPositiveButtonClick = onConfirm,
        negativeButtonTitle = stringResource(RCommon.string.common_cancel),
        onNegativeButtonClick = onDismiss,
        onDismissRequest = onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArticleShareSheet(article: ArticleUiState.Shown, callbacks: ArticleCallbacks, onDismiss: () -> Unit) {
    NovaModalBottomSheet(isVisible = true, onDismissRequest = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding().padding(vertical = PolkadotTheme.spacings.medium)) {
            ExpiryWarning(article.expiry)
            SheetAction(XloIcons.Plus, stringResource(RCommon.string.xlo_article_share_post)) {
                onDismiss()
                callbacks.onShareInPost(article.id)
            }
            SheetAction(XloIcons.Share, stringResource(RCommon.string.xlo_article_share_app)) {
                onDismiss()
                callbacks.onShareInApp(article.id, article.title)
            }
            SheetAction(XloIcons.Article, stringResource(RCommon.string.xlo_article_share_copy)) {
                onDismiss()
                callbacks.onCopyLink(article.id)
            }
        }
    }
}

@Composable
private fun ExpiryWarning(expiry: ArticleExpiryUiState) {
    val warning = when {
        expiry == ArticleExpiryUiState.Gone -> stringResource(RCommon.string.xlo_article_share_gone)
        expiry is ArticleExpiryUiState.Until && expiry.isSoon -> stringResource(RCommon.string.xlo_article_share_soon, shortDate(expiry.seconds))
        else -> null
    }

    if (warning != null) {
        NovaText(
            modifier = Modifier.padding(horizontal = PolkadotTheme.spacings.large, vertical = PolkadotTheme.spacings.small),
            text = warning,
            style = PolkadotTheme.typography.body.medium,
            color = PolkadotTheme.colors.fg.error,
        )
    }
}
