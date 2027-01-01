package app.xlo.android.presentation.articles.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.articleIdOfLink
import app.xlo.android.presentation.articles.ArticleContract
import app.xlo.android.presentation.articles.ArticleExpiryUiState
import app.xlo.android.presentation.articles.ArticleUiState
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.compose.EmptyTab
import app.xlo.android.presentation.common.compose.RetryableError
import app.xlo.android.presentation.common.compose.SheetAction
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.XloTopBar
import app.xlo.android.presentation.common.compose.silent
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.bottomsheet.NovaModalBottomSheet
import io.paritytech.polkadotapp.design.components.dialog.NovaAlertDialog
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.progress.LoadingScreenState
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

const val ARTICLE_TEXT_TAG = "articleText"

// The dialog has no room for more, and the site is at the beginning.
private const val MAX_SHOWN_URL_CHARS = 300
private val WarningShape = RoundedCornerShape(12.dp)

class ArticleCallbacks(
    val onAuthorClick: (AccountId) -> Unit,
    val onArticleClick: (ArticleId) -> Unit,
    val onWebLinkConfirm: (String) -> Unit,
    val onHide: (ArticleId, AccountId) -> Unit,
    val onBlock: (AccountId) -> Unit,
    val onShareInPost: (ArticleId) -> Unit,
    val onShareInApp: (ArticleId, String?) -> Unit,
    val onCopyLink: (ArticleId) -> Unit,
)

@Composable
fun ArticleScreen(contract: ArticleContract, callbacks: ArticleCallbacks, onBack: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        XloTopBar(stringResource(RCommon.string.xlo_article), onBack) {
            (state as? ArticleUiState.Shown)?.let { ArticleShareButton(it, callbacks) }
        }
        when (val current = state) {
            ArticleUiState.Loading -> LoadingScreenState()
            ArticleUiState.Unreachable -> RetryableError(stringResource(RCommon.string.xlo_article_unreachable), contract::onRetry)
            ArticleUiState.Unreadable -> EmptyTab(XloIcons.Article, stringResource(RCommon.string.xlo_article_unreadable))
            ArticleUiState.Hidden -> EmptyTab(XloIcons.Hide, stringResource(RCommon.string.xlo_article_hidden))
            is ArticleUiState.Shown -> ShownArticle(current, callbacks)
        }
    }
}

@Composable
private fun ShownArticle(article: ArticleUiState.Shown, callbacks: ArticleCallbacks) {
    var linkToConfirm by remember { mutableStateOf<String?>(null) }
    var isMenuOpen by remember { mutableStateOf(false) }
    val onLinkClick = remember(callbacks) {
        { url: String ->
            val other = articleIdOfLink(url)
            if (other != null) callbacks.onArticleClick(other) else linkToConfirm = url
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize().testTag(ARTICLE_TEXT_TAG), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            ArticleHeader(article, callbacks.onAuthorClick, onMenuClick = { isMenuOpen = true })
            HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
        }
        itemsIndexed(article.blocks) { index, block ->
            MarkdownBlockView(
                modifier = Modifier.padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.small),
                block = block,
                place = "$index",
                onLinkClick = onLinkClick,
            )
        }
    }

    linkToConfirm?.let { url ->
        LinkDialog(
            url = url,
            onConfirm = {
                linkToConfirm = null
                callbacks.onWebLinkConfirm(url)
            },
            onDismiss = { linkToConfirm = null },
        )
    }
    article.author?.takeIf { isMenuOpen }?.let { author ->
        ArticleMenuSheet(
            author = author,
            onHide = { callbacks.onHide(article.id, author.account) },
            onBlock = { callbacks.onBlock(author.account) },
            onDismiss = { isMenuOpen = false },
        )
    }
}

@Composable
private fun ArticleHeader(article: ArticleUiState.Shown, onAuthorClick: (AccountId) -> Unit, onMenuClick: () -> Unit) {
    Column(modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased)) {
        if (article.author == null) NotVerified() else Author(article.author, article.isMine, onAuthorClick, onMenuClick)
        SecondaryText(
            when (val expiry = article.expiry) {
                ArticleExpiryUiState.Reading -> stringResource(RCommon.string.xlo_article_expiry_reading)
                ArticleExpiryUiState.Unknown -> stringResource(RCommon.string.xlo_article_expiry_unknown)
                ArticleExpiryUiState.Gone -> stringResource(RCommon.string.xlo_article_expired)
                is ArticleExpiryUiState.Until -> stringResource(RCommon.string.xlo_article_expires, shortDate(expiry.seconds))
            }
        )
    }
}

@Composable
private fun Author(author: AuthorUiModel, isMine: Boolean, onAuthorClick: (AccountId) -> Unit, onMenuClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = PolkadotTheme.spacings.small), verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = Modifier.weight(1f).clickable { onAuthorClick(author.account) }, verticalAlignment = Alignment.CenterVertically) {
            PolkadotAvatar(model = author.avatar, modifier = Modifier.size(40.dp).silent())
            HorizontalSpacer { small }
            Column {
                NovaText(text = signatureOf(author), style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                SecondaryText(stringResource(RCommon.string.xlo_article_signed))
            }
        }
        if (!isMine) {
            IconButton(onClick = onMenuClick) {
                NovaIcon(
                    modifier = Modifier.size(20.dp),
                    imageVector = XloIcons.More,
                    contentDescription = stringResource(RCommon.string.xlo_article_menu),
                    tint = PolkadotTheme.colors.fg.secondary,
                )
            }
        }
    }
}

@Composable
private fun NotVerified() {
    Column(modifier = Modifier.padding(bottom = PolkadotTheme.spacings.small)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PolkadotTheme.colors.bg.surface.container, WarningShape)
                .padding(PolkadotTheme.spacings.medium)
        ) {
            NovaText(
                text = stringResource(RCommon.string.xlo_article_not_verified),
                style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold),
                color = PolkadotTheme.colors.fg.error,
            )
            NovaText(text = stringResource(RCommon.string.xlo_article_not_verified_text), style = PolkadotTheme.typography.body.medium)
        }
    }
}

@Composable
private fun LinkDialog(url: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    NovaAlertDialog(
        title = stringResource(RCommon.string.xlo_link_title),
        text = if (url.length > MAX_SHOWN_URL_CHARS) url.take(MAX_SHOWN_URL_CHARS) + "…" else url,
        positiveButtonTitle = stringResource(RCommon.string.xlo_articles_open),
        onPositiveButtonClick = onConfirm,
        negativeButtonTitle = stringResource(RCommon.string.common_cancel),
        onNegativeButtonClick = onDismiss,
        onDismissRequest = onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArticleMenuSheet(author: AuthorUiModel, onHide: () -> Unit, onBlock: () -> Unit, onDismiss: () -> Unit) {
    NovaModalBottomSheet(isVisible = true, onDismissRequest = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding().padding(vertical = PolkadotTheme.spacings.medium)) {
            SheetAction(XloIcons.Hide, stringResource(RCommon.string.xlo_hide_article)) {
                onDismiss()
                onHide()
            }
            SheetAction(XloIcons.Block, stringResource(RCommon.string.xlo_block, author.handle)) {
                onDismiss()
                onBlock()
            }
        }
    }
}
