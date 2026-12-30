package app.xlo.android.presentation.common.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import app.xlo.android.domain.TextLink
import app.xlo.android.domain.textLinks
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

/** The text of a post, with its links, names and tags that can be tapped. */
@Composable
fun PostText(text: String, style: TextStyle, onLinkClick: (TextLink) -> Unit) {
    val color = PolkadotTheme.colors.bg.accent
    val linked = remember(text, color, onLinkClick) { text.withLinks(color, onLinkClick) }

    NovaText(text = linked, style = style)
}

private fun String.withLinks(color: Color, onLinkClick: (TextLink) -> Unit): AnnotatedString = buildAnnotatedString {
    append(this@withLinks)
    textLinks().forEach { link ->
        val annotation = LinkAnnotation.Clickable(tag = substring(link.range), styles = TextLinkStyles(SpanStyle(color = color))) { onLinkClick(link) }
        addLink(annotation, link.range.first, link.range.last + 1)
    }
}
