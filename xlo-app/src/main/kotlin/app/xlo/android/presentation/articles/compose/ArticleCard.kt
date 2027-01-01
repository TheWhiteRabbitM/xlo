package app.xlo.android.presentation.articles.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.xlo.android.domain.articles.ArticlePicture
import app.xlo.android.presentation.articles.ArticleCardUiModel
import app.xlo.android.presentation.common.compose.XloIcons
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.image.NovaAsyncImage
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

private val CardShape = RoundedCornerShape(16.dp)

/**
 * The article that a post links to.
 *
 * @param isPictureCovered whether only a tap may download its picture
 */
@Composable
fun ArticleCard(card: ArticleCardUiModel, isPictureCovered: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .padding(top = PolkadotTheme.spacings.small)
            .fillMaxWidth()
            .clip(CardShape)
            .border(0.5.dp, PolkadotTheme.colors.stroke.primary, CardShape)
            .clickable(onClick = onClick)
    ) {
        card.picture?.let { picture ->
            picture.hash?.let { CardPicture(ArticlePicture.uriOf(it), picture.description, isPictureCovered) }
        }
        CardText(card)
    }
}

@Composable
private fun CardPicture(address: String, description: String, isCovered: Boolean) {
    var isUncovered by rememberSaveable(address) { mutableStateOf(false) }
    var isGone by remember(address) { mutableStateOf(false) }
    val frame = Modifier.fillMaxWidth().aspectRatio(16 / 9f).background(PolkadotTheme.colors.bg.surface.container)

    when {
        isGone -> Unit
        isCovered && !isUncovered -> Box(
            modifier = frame.clickable { isUncovered = true }.padding(PolkadotTheme.spacings.large),
            contentAlignment = Alignment.Center,
        ) {
            NovaText(
                text = stringResource(RCommon.string.xlo_media_covered),
                style = PolkadotTheme.typography.body.medium,
                color = PolkadotTheme.colors.fg.secondary,
                textAlign = TextAlign.Center,
            )
        }
        else -> NovaAsyncImage(
            modifier = frame,
            model = address,
            contentDescription = description,
            contentScale = ContentScale.Fit,
            onError = { isGone = true },
        )
    }
}

@Composable
private fun CardText(card: ArticleCardUiModel) {
    Row(modifier = Modifier.padding(PolkadotTheme.spacings.medium), verticalAlignment = Alignment.CenterVertically) {
        NovaIcon(
            modifier = Modifier.size(24.dp),
            imageVector = XloIcons.Article,
            contentDescription = stringResource(RCommon.string.xlo_article),
            tint = PolkadotTheme.colors.fg.secondary,
        )
        HorizontalSpacer { medium }
        Column(modifier = Modifier.weight(1f)) {
            NovaText(
                text = card.title ?: stringResource(RCommon.string.xlo_article_untitled),
                style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            NovaText(
                text = card.author?.let(::signatureOf) ?: stringResource(RCommon.string.xlo_article_not_verified),
                style = PolkadotTheme.typography.body.medium,
                color = if (card.author == null) PolkadotTheme.colors.fg.error else PolkadotTheme.colors.fg.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
