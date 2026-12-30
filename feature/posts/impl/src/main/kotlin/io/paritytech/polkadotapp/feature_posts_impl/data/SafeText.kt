package io.paritytech.polkadotapp.feature_posts_impl.data

private val SPACES = Regex("\\s+")

/** Without the invisible characters that can turn a text around, and never cut in the middle of an emoji. */
fun String.toSafeText(maxChars: Int): String {
    val visible = filterNot { (it.isISOControl() && it != '\n') || it.isTextDirection() }
    val end = maxChars.coerceAtMost(visible.length)

    return visible.take(if (end > 0 && end < visible.length && visible[end - 1].isHighSurrogate()) end - 1 else end)
}

fun String.toSafeLine(maxChars: Int): String = replace(SPACES, " ").toSafeText(maxChars).trim()

private fun Char.isTextDirection() = this in '\u202A'..'\u202E' || this in '\u2066'..'\u2069' || this == '\u200E' || this == '\u200F'
