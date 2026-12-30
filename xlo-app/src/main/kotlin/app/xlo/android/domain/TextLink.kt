package app.xlo.android.domain

private const val LETTER = "\\p{L}\\p{M}\\p{N}_"
private const val HOST = "[\\p{L}\\p{M}\\p{N}-]+(?:\\.[\\p{L}\\p{M}\\p{N}-]+)+"

// The part before the host cannot hold a name and a password: they are used to make a site look like another.
private val WEB = Regex("(?<![$LETTER@])(?:https?://|(?=www\\.))($HOST(?::\\d{1,5})?(?:[/?#]\\S*)?)", RegexOption.IGNORE_CASE)
private val PERSON = Regex("(?<![$LETTER@./])@([$LETTER]+(?:[.-][$LETTER]+)*)")
private val TAG = Regex("(?<![$LETTER&/#])#(?=[\\p{N}_]*\\p{L})[$LETTER]+")

private const val CLOSING_MARKS = ".,;:!?\"'»”’…"
private val BRACKETS = mapOf(')' to '(', ']' to '[')

/** A part of a text that opens something. */
sealed interface TextLink {
    val range: IntRange

    data class Web(override val range: IntRange, val url: String) : TextLink

    /** @property name as it was written: nobody may have it, or it may go on with a word that is not part of it. */
    data class Person(override val range: IntRange, val name: String) : TextLink

    data class Tag(override val range: IntRange, val tag: String) : TextLink
}

fun String.textLinks(): List<TextLink> {
    val web = WEB.findAll(this).map { match ->
        val end = match.value.withoutClosingMarks().length
        val scheme = match.value.length - match.groupValues[1].length

        TextLink.Web(match.range.first until match.range.first + end, "https://" + match.value.substring(scheme, end))
    }.toList()
    val people = PERSON.findAll(this).map { TextLink.Person(it.range, it.groupValues[1]) }
    val tags = TAG.findAll(this).map { TextLink.Tag(it.range, it.value) }

    return (web + (people + tags).filter { link -> web.none { link.range.first in it.range } }).sortedBy { it.range.first }
}

/** The names that [name] can stand for, the longest first: a missing space after a full stop ties the next word to it. */
fun possibleNames(name: String): List<String> {
    return listOf(name) + name.indices.reversed().filter { name[it] == '.' || name[it] == '-' }.map { name.take(it) }
}

private fun String.withoutClosingMarks(): String {
    val last = lastOrNull() ?: return this
    val isUnopened = BRACKETS[last]?.let { opening -> count { it == last } > count { it == opening } } == true

    return if (last in CLOSING_MARKS || isUnopened) dropLast(1).withoutClosingMarks() else this
}
