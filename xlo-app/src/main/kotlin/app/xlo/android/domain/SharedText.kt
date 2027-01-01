package app.xlo.android.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Far more than a post can hold: a longer text would only make the phone slow. */
const val MAX_SHARED_CHARS = 20_000

private const val LINE_END_OR_TAB = "\n\t"

// Emoji made of several ones need the first, some languages need both.
private const val JOINERS = "\u200D\u200C"

// The flags of England, Scotland and Wales are a black flag followed by invisible letters. Anywhere else those letters hide a text.
private const val LETTERED_FLAG = "\\x{1F3F4}[\\x{E0030}-\\x{E0039}\\x{E0061}-\\x{E007A}]{1,6}\\x{E007F}"
private val HIDDEN_OR_FLAG = Regex("$LETTERED_FLAG|[\\p{Cf}\\p{Cc}\\p{Cs}\\x{034F}\\x{3164}\\x{FFA0}]")
private val OTHER_LINE_ENDS = Regex("\\r\\n?")

/** What another app may put in a post: only what the user can see before publishing it. Null if nothing is left. */
fun CharSequence.toSharedText(): String? {
    return toString()
        .replace(OTHER_LINE_ENDS, "\n")
        .replace(HIDDEN_OR_FLAG) { match -> match.value.takeIf { it.length > 1 && it.codePointCount(0, it.length) > 1 || it in LINE_END_OR_TAB || it in JOINERS }.orEmpty() }
        .trim()
        .takeIf { text -> text.any { !it.isWhitespace() && it !in JOINERS } }
}

/** A text that came from another app and waits for its post to be written. */
@Singleton
class SharedTextInbox @Inject constructor() {
    private val texts = MutableStateFlow<String?>(null)
    val waiting: StateFlow<String?> = texts

    fun put(text: String) {
        texts.value = text
    }

    fun clear() {
        texts.value = null
    }
}
