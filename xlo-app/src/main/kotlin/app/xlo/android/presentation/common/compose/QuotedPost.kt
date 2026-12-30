package app.xlo.android.presentation.common.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.xlo.android.presentation.common.QuotedContent
import app.xlo.android.presentation.common.QuotedPostUiModel
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import kotlinx.collections.immutable.ImmutableList
import io.paritytech.polkadotapp.common.R as RCommon

private const val MAX_LINES = 5
private val QuoteShape = RoundedCornerShape(16.dp)

/** The quoted post in a box. What that post quotes in turn is not shown. */
@Composable
fun QuotedPost(modifier: Modifier, quote: QuotedPostUiModel, onMediaClick: (ImmutableList<PostMedia>, Int) -> Unit) {
    Column(
        modifier = Modifier
            .padding(top = PolkadotTheme.spacings.small)
            .fillMaxWidth()
            .clip(QuoteShape)
            .border(0.5.dp, PolkadotTheme.colors.stroke.primary, QuoteShape)
            .then(modifier)
            .padding(PolkadotTheme.spacings.medium)
    ) {
        if (quote.content == null) {
            NovaText(
                text = stringResource(if (quote.isHidden) RCommon.string.xlo_quote_hidden else RCommon.string.xlo_quote_gone),
                style = PolkadotTheme.typography.body.medium,
                color = PolkadotTheme.colors.fg.secondary,
            )
        } else {
            QuotedContent(quote, quote.content, onMediaClick)
        }
    }
}

@Composable
private fun QuotedContent(quote: QuotedPostUiModel, content: QuotedContent, onMediaClick: (ImmutableList<PostMedia>, Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PolkadotAvatar(model = content.author.avatar, modifier = Modifier.size(20.dp).silent())
        HorizontalSpacer { extraSmall }
        NovaText(
            modifier = Modifier.weight(1f, fill = false),
            text = content.author.name,
            style = PolkadotTheme.typography.body.medium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        HorizontalSpacer { extraSmall }
        NovaText(
            text = "${content.author.handle} · ${relativeTime(content.createdAtSeconds)}",
            style = PolkadotTheme.typography.body.medium,
            color = PolkadotTheme.colors.fg.secondary,
            maxLines = 1,
        )
    }
    if (content.text.isNotEmpty()) {
        NovaText(text = content.text, style = PolkadotTheme.typography.body.medium, maxLines = MAX_LINES, overflow = TextOverflow.Ellipsis)
    }
    PostMediaOrCover(quote.ref, content.media, content.isMediaCovered, onMediaClick)
}
