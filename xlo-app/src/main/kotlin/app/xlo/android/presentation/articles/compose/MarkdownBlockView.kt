package app.xlo.android.presentation.articles.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.xlo.android.domain.articles.ArticlePicture
import app.xlo.android.domain.articles.MarkdownBlock
import app.xlo.android.domain.articles.RichPicture
import app.xlo.android.domain.articles.RichText
import app.xlo.android.domain.articles.TextLook
import io.paritytech.polkadotapp.design.components.image.NovaAsyncImage
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

private val BoxShape = RoundedCornerShape(12.dp)
private val LIST_INDENT = 20.dp
private val CELL_WIDTH = 160.dp
private val MAX_PICTURE_HEIGHT = 640.dp

/** @param place tells the blocks of one article apart */
@Composable
internal fun MarkdownBlockView(modifier: Modifier, block: MarkdownBlock, place: String, onLinkClick: (String) -> Unit) {
    when (block) {
        is MarkdownBlock.Heading -> RichTextView(modifier.semantics { heading() }, block.text, headingStyle(block.level), onLinkClick)
        is MarkdownBlock.Paragraph -> RichTextView(modifier, block.text, PolkadotTheme.typography.body.large, onLinkClick)
        is MarkdownBlock.ListItem -> ListItemView(modifier, block, onLinkClick)
        is MarkdownBlock.Quote -> QuoteView(modifier, block, place, onLinkClick)
        is MarkdownBlock.Code -> CodeView(modifier, block.text)
        is MarkdownBlock.Table -> TableView(modifier, block, onLinkClick)
        is MarkdownBlock.Picture -> PictureView(modifier, block.picture, place, onLinkClick)
        MarkdownBlock.Rule -> HorizontalDivider(modifier = modifier, color = PolkadotTheme.colors.stroke.primary)
    }
}

@Composable
private fun headingStyle(level: Int): TextStyle = when (level) {
    1 -> PolkadotTheme.typography.headline.small
    2 -> PolkadotTheme.typography.title.large
    else -> PolkadotTheme.typography.title.medium
}.copy(fontWeight = FontWeight.Bold)

@Composable
private fun RichTextView(modifier: Modifier, text: RichText, style: TextStyle, onLinkClick: (String) -> Unit) {
    val linkColor = PolkadotTheme.colors.bg.accent
    val codeColor = PolkadotTheme.colors.bg.surface.container
    val shown = remember(text, linkColor, codeColor, onLinkClick) { text.toAnnotatedString(linkColor, codeColor, onLinkClick) }

    NovaText(modifier = modifier, text = shown, style = style)
}

private fun RichText.toAnnotatedString(linkColor: Color, codeColor: Color, onLinkClick: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    append(text)
    spans.forEach { span ->
        when (val look = span.look) {
            TextLook.Bold -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), span.start, span.end)
            TextLook.Italic -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), span.start, span.end)
            TextLook.Struck -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), span.start, span.end)
            TextLook.Code -> addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeColor), span.start, span.end)
            is TextLook.Link -> addLink(
                LinkAnnotation.Clickable(tag = look.url, styles = TextLinkStyles(SpanStyle(color = linkColor))) { onLinkClick(look.url) },
                span.start,
                span.end,
            )
        }
    }
}

@Composable
private fun ListItemView(modifier: Modifier, item: MarkdownBlock.ListItem, onLinkClick: (String) -> Unit) {
    Row(modifier = modifier.padding(start = LIST_INDENT * item.depth)) {
        NovaText(text = item.marker, style = PolkadotTheme.typography.body.large)
        HorizontalSpacer { small }
        RichTextView(Modifier.weight(1f), item.text, PolkadotTheme.typography.body.large, onLinkClick)
    }
}

@Composable
private fun QuoteView(modifier: Modifier, quote: MarkdownBlock.Quote, place: String, onLinkClick: (String) -> Unit) {
    Row(modifier = modifier.height(IntrinsicSize.Min)) {
        Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(PolkadotTheme.colors.stroke.primary))
        HorizontalSpacer { medium }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.small)) {
            quote.blocks.forEachIndexed { index, block -> MarkdownBlockView(Modifier, block, "$place.$index", onLinkClick) }
        }
    }
}

@Composable
private fun CodeView(modifier: Modifier, code: String) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(PolkadotTheme.colors.bg.surface.container, BoxShape)
            .horizontalScroll(rememberScrollState())
            .padding(PolkadotTheme.spacings.medium)
    ) {
        NovaText(text = code, style = PolkadotTheme.typography.body.medium.copy(fontFamily = FontFamily.Monospace), softWrap = false)
    }
}

@Composable
private fun TableView(modifier: Modifier, table: MarkdownBlock.Table, onLinkClick: (String) -> Unit) {
    Column(modifier = modifier.horizontalScroll(rememberScrollState()).border(0.5.dp, PolkadotTheme.colors.stroke.primary)) {
        table.rows.forEachIndexed { index, row ->
            val weight = if (index == 0) FontWeight.Bold else FontWeight.Normal
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                row.forEach { cell ->
                    Box(modifier = Modifier.width(CELL_WIDTH).fillMaxHeight().border(0.5.dp, PolkadotTheme.colors.stroke.primary)) {
                        RichTextView(
                            modifier = Modifier.padding(PolkadotTheme.spacings.small),
                            text = cell,
                            style = PolkadotTheme.typography.body.medium.copy(fontWeight = weight),
                            onLinkClick = onLinkClick,
                        )
                    }
                }
            }
        }
    }
}

/** Nothing is downloaded until a tap, and never from outside the network. */
@Composable
private fun PictureView(modifier: Modifier, picture: RichPicture, place: String, onLinkClick: (String) -> Unit) {
    var isAsked by rememberSaveable(place) { mutableStateOf(false) }
    var isGone by remember(place) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.extraSmall)) {
        when {
            picture.hash == null -> PictureBox(Modifier, stringResource(RCommon.string.xlo_picture_outside), picture.description)
            isGone -> PictureBox(Modifier, stringResource(RCommon.string.xlo_media_gone), picture.description)
            !isAsked -> PictureBox(Modifier.clickable { isAsked = true }, stringResource(RCommon.string.xlo_media_covered), picture.description)
            else -> NovaAsyncImage(
                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp, max = MAX_PICTURE_HEIGHT).clip(BoxShape),
                model = ArticlePicture.uriOf(picture.hash),
                contentDescription = picture.description,
                contentScale = ContentScale.Fit,
                onError = { isGone = true },
            )
        }
        picture.link?.let { url ->
            NovaText(
                modifier = Modifier.clickable { onLinkClick(url) },
                text = url,
                style = PolkadotTheme.typography.body.medium,
                color = PolkadotTheme.colors.bg.accent,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun PictureBox(modifier: Modifier, message: String, description: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BoxShape)
            .background(PolkadotTheme.colors.bg.surface.container)
            .then(modifier)
            .padding(PolkadotTheme.spacings.large)
    ) {
        SecondaryText(message)
        if (description.isNotEmpty()) NovaText(text = description, style = PolkadotTheme.typography.body.medium)
    }
}
