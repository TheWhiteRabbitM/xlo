package app.xlo.android.domain.articles

import app.xlo.android.domain.TextLink
import app.xlo.android.domain.textLinks
import io.ipfs.multihash.Multihash
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.tools_ipfs_api.Cid
import java.net.IDN

private const val MAX_DEPTH = 4
private const val MAX_URL_CHARS = 2_000
private const val PICTURE_SCHEME = "ipfs://"

// How far the end of a link or of a bold text is looked for: without a limit, a text made on purpose could keep the phone busy for minutes.
private const val MAX_SPAN_CHARS = 2_000
private const val MAX_BARE_LINKS_CHARS = 20_000

private const val ESCAPABLE = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"
private val WEB_ADDRESS = Regex("^https?://([^/?#\\s@\\\\]+)((?:[/?#]\\S*)?)$", RegexOption.IGNORE_CASE)
private val HOST = Regex("^([^:]+)(:\\d{1,5})?$")

data class RichText(val text: String, val spans: List<TextSpan>)

data class TextSpan(val start: Int, val end: Int, val look: TextLook)

sealed interface TextLook {
    data object Bold : TextLook

    data object Italic : TextLook

    data object Struck : TextLook

    data object Code : TextLook

    data class Link(val url: String) : TextLook
}

/** @property hash null for a picture that is not on the network, which XLo never downloads */
data class RichPicture(val hash: DataByteArray?, val description: String, val link: String?)

class RichContent(val text: RichText, val pictures: List<RichPicture>)

fun String.toRichText(): RichContent = RichTextReader(trim()).read()

/** The address as a browser opens it, null for anything that is not a plain web address. */
fun webAddressOrNull(address: String): String? {
    val match = WEB_ADDRESS.matchEntire(address)?.takeIf { address.length <= MAX_URL_CHARS }
    val host = match?.let { HOST.matchEntire(it.groupValues[1]) }
    // Letters of other alphabets can imitate a known site: written like this they cannot.
    val plainHost = host?.let { runCatching { IDN.toASCII(it.groupValues[1]) }.getOrNull() }?.lowercase()?.takeIf { it.isNotEmpty() }

    return plainHost?.let { "https://$it${host.groupValues[2]}${match.groupValues[2]}" }
}

private class RichTextReader(private val source: String) {
    private val output = StringBuilder()
    private val spans = mutableListOf<TextSpan>()
    private val pictures = mutableListOf<RichPicture>()

    fun read(): RichContent {
        read(0, source.length, depth = 0, link = null)
        if (output.length <= MAX_BARE_LINKS_CHARS) addBareLinks()

        return RichContent(RichText(output.toString(), spans.sortedBy { it.start }), pictures)
    }

    private fun read(start: Int, end: Int, depth: Int, link: String?) {
        var at = start
        while (at < end) {
            val used = if (depth < MAX_DEPTH) readMark(at, end, depth, link) else 0
            if (used == 0) output.append(source[at])
            at += used.coerceAtLeast(1)
        }
    }

    /** Returns how many characters it used, 0 if there is only a plain character here. */
    private fun readMark(at: Int, end: Int, depth: Int, link: String?): Int = when (source[at]) {
        '\\' -> readEscape(at, end)
        '\n' -> readLineEnd()
        '`' -> readCode(at, end)
        '!' -> readPicture(at, end, link)
        '[' -> readLink(at, end, depth, link)
        '<' -> readAngleLink(at, end, link)
        '*', '_', '~' -> readEmphasis(at, end, depth, link)
        else -> 0
    }

    private fun readEscape(at: Int, end: Int): Int {
        val next = if (at + 1 < end) source[at + 1] else ' '

        return when (next) {
            '\n' -> 2.also { output.append('\n') }
            in ESCAPABLE -> 2.also { output.append(next) }
            else -> 0
        }
    }

    private fun readLineEnd(): Int {
        val isBreak = output.endsWith("  ")
        while (output.isNotEmpty() && output.last() == ' ' && spans.none { it.end == output.length }) output.setLength(output.length - 1)
        output.append(if (isBreak) '\n' else ' ')

        return 1
    }

    private fun readCode(at: Int, end: Int): Int {
        val length = runLength(at, end)
        val closing = closingCode(at + length, limited(at, end), length)
        if (closing != null) {
            add(TextLook.Code) { output.append(source.substring(at + length, closing).replace('\n', ' ').trim()) }
        } else {
            repeat(length) { output.append('`') }
        }

        return if (closing != null) closing + length - at else length
    }

    private fun closingCode(from: Int, end: Int, length: Int): Int? {
        var at = from
        while (at < end) {
            val run = if (source[at] == '`') runLength(at, end) else 0
            if (run == length) return at
            at += run.coerceAtLeast(1)
        }
        return null
    }

    private fun readPicture(at: Int, end: Int, link: String?): Int {
        val target = if (at + 1 < end && source[at + 1] == '[') targetAt(at + 1, end) else null
        if (target != null) {
            val description = source.substring(at + 2, target.labelEnd).replace('\n', ' ').trim()
            pictures += RichPicture(pictureHashOrNull(target.address), description, link ?: webAddressOrNull(target.address))
        }

        return target?.let { it.end - at } ?: 0
    }

    private fun readLink(at: Int, end: Int, depth: Int, outerLink: String?): Int {
        val target = targetAt(at, end)
        if (target != null) {
            // A link that XLo does not open, as one to a place in the page, leaves only its text.
            val url = outerLink ?: webAddressOrNull(target.address)
            val content = { read(at + 1, target.labelEnd, depth + 1, url) }
            if (url != null && outerLink == null) add(TextLook.Link(url), content) else content()
        }

        return target?.let { it.end - at } ?: 0
    }

    private fun readAngleLink(at: Int, end: Int, outerLink: String?): Int {
        val closing = source.indexOfWithin('>', at, limited(at, end))
        val url = closing?.let { webAddressOrNull(source.substring(at + 1, it)) }?.takeIf { outerLink == null }
        if (url != null) add(TextLook.Link(url)) { output.append(source, at + 1, closing) }

        return if (url != null) closing + 1 - at else 0
    }

    private fun readEmphasis(at: Int, end: Int, depth: Int, link: String?): Int {
        val length = runLength(at, end)
        val looks = looksOf(source[at], length)
        val closing = if (looks.isNotEmpty() && canOpen(at, length, end)) closingEmphasis(at, length, limited(at, end)) else null
        if (closing != null) {
            val content = { read(at + length, closing, depth + 1, link) }
            looks.fold(content) { inner, look -> { add(look, inner) } }.invoke()
        } else {
            repeat(length) { output.append(source[at]) }
        }

        return if (closing != null) closing + length - at else length
    }

    private fun looksOf(sign: Char, length: Int): List<TextLook> = when {
        sign == '~' -> if (length == 2) listOf(TextLook.Struck) else emptyList()
        length == 1 -> listOf(TextLook.Italic)
        length == 2 -> listOf(TextLook.Bold)
        length == 3 -> listOf(TextLook.Italic, TextLook.Bold)
        else -> emptyList()
    }

    private fun canOpen(at: Int, length: Int, end: Int): Boolean {
        val isInsideWord = source[at] == '_' && at > 0 && source[at - 1].isLetterOrDigit()

        return at + length < end && !source[at + length].isWhitespace() && !isInsideWord
    }

    private fun closingEmphasis(opening: Int, length: Int, end: Int): Int? {
        val sign = source[opening]
        var at = opening + length
        while (at < end) {
            val run = if (source[at] == sign) runLength(at, end) else 0
            // Three signs can close a bold text and the italic one around it, in this order.
            if (run == length || run == 3) {
                val closing = at + run - length
                if (canClose(at, at + run, sign)) return closing
            }
            at += if (run > 0) run else if (source[at] == '\\') 2 else 1
        }
        return null
    }

    private fun canClose(at: Int, after: Int, sign: Char): Boolean {
        val isInsideWord = sign == '_' && after < source.length && source[after].isLetterOrDigit()

        return !source[at - 1].isWhitespace() && !isInsideWord
    }

    private class Target(val labelEnd: Int, val address: String, val end: Int)

    /** Reads `[label](address "title")` from its first bracket. */
    private fun targetAt(at: Int, end: Int): Target? {
        val limit = limited(at, end)
        val labelEnd = closingBracket(at, limit, '[', ']')
        val addressEnd = labelEnd?.takeIf { it + 1 < limit && source[it + 1] == '(' }?.let { closingBracket(it + 1, limit, '(', ')') }

        return if (labelEnd != null && addressEnd != null) {
            val address = source.substring(labelEnd + 2, addressEnd).trim().substringBefore(' ').substringBefore('\n').removeSurrounding("<", ">")
            Target(labelEnd, address, addressEnd + 1)
        } else {
            null
        }
    }

    private fun closingBracket(from: Int, end: Int, opening: Char, closing: Char): Int? {
        var open = 0
        var at = from
        while (at < end) {
            when (source[at]) {
                '\\' -> at++
                opening -> open++
                closing -> open--
            }
            if (open == 0) return at
            at++
        }
        return null
    }

    private fun addBareLinks() {
        val taken = spans.filter { it.look is TextLook.Link || it.look == TextLook.Code }
        output.toString().textLinks().filterIsInstance<TextLink.Web>().forEach { link ->
            val url = webAddressOrNull(link.url)
            val isFree = taken.none { it.start <= link.range.last && link.range.first < it.end }
            if (url != null && isFree) spans += TextSpan(link.range.first, link.range.last + 1, TextLook.Link(url))
        }
    }

    private fun add(look: TextLook, content: () -> Unit) {
        val start = output.length
        content()
        if (output.length > start) spans += TextSpan(start, output.length, look)
    }

    private fun runLength(at: Int, end: Int): Int {
        var next = at
        while (next < end && source[next] == source[at]) next++

        return next - at
    }

    private fun limited(at: Int, end: Int) = minOf(end, at + MAX_SPAN_CHARS)
}

private fun String.indexOfWithin(char: Char, from: Int, end: Int): Int? = (from until end).firstOrNull { this[it] == char }

private fun pictureHashOrNull(address: String): DataByteArray? {
    val cid = address.takeIf { it.startsWith(PICTURE_SCHEME) }?.let { runCatching { Cid.decode(it.removePrefix(PICTURE_SCHEME)) }.getOrNull() }

    return cid?.takeIf { it.codec == Cid.Codec.Raw && it.type == Multihash.Type.blake2b_256 }?.hash?.toDataByteArray()
}
