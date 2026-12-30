package io.paritytech.polkadotapp.feature_posts_impl.data

private const val JOINER = 0x200D
private const val EMOJI_STYLE = 0xFE0F
private const val KEYCAP = 0x20E3
private const val BLACK_FLAG = 0x1F3F4

private val FLAG_LETTERS = 0xE0020..0xE007F
private val VARIATIONS = listOf(0xFE00..0xFE0F, 0xE0100..0xE01EF)
private val EMOJI = listOf(0x203C..0x203C, 0x2049..0x2049, 0x2122..0x2122, 0x2139..0x2139, 0x2190..0x2BFF, 0x3030..0x3030, 0x303D..0x303D, 0x3297..0x3299, 0x1F000..0x1FAFF)

// Letters by their type, but drawn as nothing.
private val BLANK_LETTERS = setOf(0x034F, 0x115F, 0x1160, 0x17B4, 0x17B5, 0x2800, 0x3164, 0xFFA0)

/** Without the characters that nobody sees, which make two different names look the same. Those that hold an emoji together stay. */
fun String.toSafeName(maxChars: Int): String {
    val all = codePoints().toArray()
    val kept = mutableListOf<Int>()
    all.forEachIndexed { index, char ->
        if (!char.isInvisible() || char.holdsEmoji(kept.lastOrNull(), all.getOrNull(index + 1))) kept += char
    }

    return buildString { kept.forEach(::appendCodePoint) }.toSafeLine(maxChars)
}

private fun Int.isInvisible(): Boolean =
    Character.getType(this) == Character.FORMAT.toInt() || this in BLANK_LETTERS || VARIATIONS.any { this in it }

private fun Int.holdsEmoji(previous: Int?, next: Int?): Boolean = when (this) {
    JOINER -> previous.isEmoji() && next.isEmoji()
    EMOJI_STYLE -> previous.isEmoji() || next == KEYCAP
    in FLAG_LETTERS -> previous == BLACK_FLAG || (previous != null && previous in FLAG_LETTERS)
    else -> false
}

private fun Int?.isEmoji(): Boolean = this != null && (this == EMOJI_STYLE || EMOJI.any { this in it })
