package app.xlo.android.presentation.articles.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.presentation.articles.ArticleListUiState
import app.xlo.android.presentation.articles.ArticleRowUiModel
import app.xlo.android.presentation.articles.ArticlesContract
import app.xlo.android.presentation.articles.ArticlesUiState
import app.xlo.android.presentation.common.compose.XloButton
import app.xlo.android.presentation.common.compose.XloOutlinedButton
import app.xlo.android.presentation.common.compose.XloTopBar
import app.xlo.android.presentation.common.compose.silent
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.surface.PolkadotSurface
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.components.text.PolkadotInputField
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.design.utils.collectAsEffect
import io.paritytech.polkadotapp.common.R as RCommon

const val ARTICLE_LIST_TAG = "articleList"

@Composable
fun ArticlesScreen(contract: ArticlesContract, onOpen: (ArticleId) -> Unit, onBack: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()

    LaunchedEffect(contract) { contract.onShown() }
    contract.opened.collectAsEffect { _, id -> onOpen(id) }

    Column(modifier = Modifier.fillMaxSize()) {
        XloTopBar(stringResource(RCommon.string.xlo_articles), onBack)
        AddressRow(state, contract::onAddressChanged, contract::onOpenClicked)
        LazyColumn(modifier = Modifier.fillMaxSize().testTag(ARTICLE_LIST_TAG)) {
            item { Notice(stringResource(RCommon.string.xlo_articles_notice)) }
            when (val list = state.list) {
                ArticleListUiState.Failed -> item { ListProblem(stringResource(RCommon.string.xlo_articles_error), contract::onRetry) }

                is ArticleListUiState.Found -> {
                    items(list.articles, key = { it.id.cid }) { article -> ArticleRow(article, onClick = { onOpen(article.id) }) }
                    when {
                        !list.isComplete -> item { Notice(stringResource(RCommon.string.xlo_articles_loading)) }
                        list.hasGaps -> item { ListProblem(stringResource(RCommon.string.xlo_articles_gaps), contract::onRetry) }
                        list.articles.isEmpty() -> item { Notice(stringResource(RCommon.string.xlo_articles_none)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddressRow(state: ArticlesUiState, onAddressChange: (String) -> Unit, onOpen: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.small)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PolkadotSurface(modifier = Modifier.weight(1f), shape = PolkadotTheme.shapes.full, color = PolkadotTheme.colors.bg.surface.container) {
                PolkadotInputField(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.medium),
                    value = state.address,
                    onValueChange = onAddressChange,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onOpen() }),
                    placeholder = { NovaText(stringResource(RCommon.string.xlo_articles_address)) },
                )
            }
            HorizontalSpacer { small }
            XloButton(stringResource(RCommon.string.xlo_articles_open), enabled = state.address.isNotBlank(), loading = false, onClick = onOpen)
        }
        if (state.isAddressWrong) {
            VerticalSpacer { extraSmall }
            NovaText(
                text = stringResource(RCommon.string.xlo_articles_address_wrong),
                style = PolkadotTheme.typography.body.medium,
                color = PolkadotTheme.colors.fg.error,
            )
        }
    }
}

@Composable
private fun ArticleRow(article: ArticleRowUiModel, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Row(modifier = Modifier.fillMaxWidth().padding(PolkadotTheme.spacings.mediumIncreased)) {
            PolkadotAvatar(model = article.author.avatar, modifier = Modifier.size(40.dp).silent())
            HorizontalSpacer { small }
            Column(modifier = Modifier.weight(1f)) {
                NovaText(
                    text = article.title ?: stringResource(RCommon.string.xlo_article_untitled),
                    style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                SecondaryText(signatureOf(article.author))
                SecondaryText(stringResource(RCommon.string.xlo_articles_until, shortDate(article.expiresAtSeconds)))
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
    }
}

@Composable
private fun ListProblem(text: String, onRetry: () -> Unit) {
    Column(modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased)) {
        SecondaryText(text)
        VerticalSpacer { small }
        XloOutlinedButton(stringResource(RCommon.string.common_retry), onRetry)
    }
}

@Composable
private fun Notice(text: String) {
    Column(modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased)) { SecondaryText(text) }
}
