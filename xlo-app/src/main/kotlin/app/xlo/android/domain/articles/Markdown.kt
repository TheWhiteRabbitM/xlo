package app.xlo.android.domain.articles

import io.paritytech.polkadotapp.feature_posts_impl.data.toSafeLine
import io.paritytech.polkadotapp.feature_posts_impl.data.toSafeText

private const val MAX_CHARS = 200_000
private const val MAX_TITLE_CHARS = 120
private const val MAX_QUOTE_DEPTH = 3
private const val MAX_LIST_DEPTH = 5
private const val MAX_COLUMNS = 12
private const val CODE_INDENT = 4
private const val TAB = "    "

// Enough to find the title without reading the rest.
private const val BEGINNING_CHARS = 4_000

private val HEADING = Regex("^ {0,3}(#{1,6})(?:[ \\t]+(.*))?$")
private val FENCE = Regex("^\\s*(`{3,}|~{3,})(.*)$")
private val LIST_ITEM = Regex("^(\\s*)([-*+]|\\d{1,9}[.)])\\s+(\\S.*)$")
private val TASK = Regex("^\\[([ xX])]\\s+(.*)$")
private val TABLE_RULE_CELL = Regex("^:?-+:?$")

/** A piece of an article. What an author writes is never more than text: there is no way to ask for anything else. */
sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: RichText) : MarkdownBlock

    data class Paragraph(val text: RichText) : MarkdownBlock

    data class ListItem(val depth: Int, val marker: String, val text: RichText) : MarkdownBlock

    data class Quote(val blocks: List<MarkdownBlock>) : MarkdownBlock

    data class Code(val text: String) : MarkdownBlock

    data class Table(val rows: List<List<RichText>>) : MarkdownBlock

    data class Picture(val picture: RichPicture) : MarkdownBlock

    data object Rule : MarkdownBlock
}

fun String.toMarkdownBlocks(): List<MarkdownBlock> = MarkdownReader(quoteDepth = 0).read(replace("\t", TAB).toSafeText(MAX_CHARS).split('\n'))

fun titleOfArticle(markdown: String): String? = markdown.take(BEGINNING_CHARS).toMarkdownBlocks().firstNotNullOfOrNull { block ->
    when (block) {
        is MarkdownBlock.Heading -> block.text.text
        is MarkdownBlock.Paragraph -> block.text.text
        else -> null
    }
}?.toSafeLine(MAX_TITLE_CHARS)?.takeIf { it.isNotEmpty() }

/** The first picture that the network has, null if there is none. */
fun pictureOfArticle(markdown: String): RichPicture? = markdown.toMarkdownBlocks().firstPicture()

private fun List<MarkdownBlock>.firstPicture(): RichPicture? = firstNotNullOfOrNull { block ->
    when (block) {
        is MarkdownBlock.Picture -> block.picture.takeIf { it.hash != null }
        is MarkdownBlock.Quote -> block.blocks.firstPicture()
        else -> null
    }
}

private class MarkdownReader(private val quoteDepth: Int) {
    private val blocks = mutableListOf<MarkdownBlock>()
    private val paragraph = mutableListOf<String>()
    private var listIndents = emptyList<Int>()
    private var openItem: OpenItem? = null

    private class OpenItem(val depth: Int, val marker: String, val lines: MutableList<String>)

    fun read(lines: List<String>): List<MarkdownBlock> {
        var next = 0
        while (next < lines.size) next += readAt(lines, next)
        closeText()

        return blocks
    }

    /** Returns how many lines it used. */
    private fun readAt(lines: List<String>, at: Int): Int {
        val line = lines[at]
        val fence = FENCE.find(line)
        val heading = HEADING.find(line)
        val item = LIST_ITEM.find(line)

        return when {
            line.isBlank() -> 1.also { closeText() }
            fence != null && !fence.groupValues[2].contains('`') -> readFence(lines, at, fence.groupValues[1])
            heading != null -> 1.also { addHeading(heading.groupValues[1].length, heading.groupValues[2].trim().withoutClosingHashes()) }
            paragraph.isNotEmpty() && line.isUnderline() -> 1.also { closeTitle(level = if (line.trim().first() == '=') 1 else 2) }
            line.isRule() -> 1.also { addBlock(MarkdownBlock.Rule) }
            line.isQuote() && quoteDepth < MAX_QUOTE_DEPTH -> readQuote(lines, at)
            item != null && !isParagraphLine(item) -> 1.also { openItem(item) }
            isTable(lines, at) -> readTable(lines, at)
            isIndentedCode(line) -> readIndentedCode(lines, at)
            else -> 1.also { addText(line) }
        }
    }

    private fun addText(line: String) {
        val item = openItem
        if (item != null) item.lines += line else paragraph += line
    }

    // A number at the start of a line is often just the end of a sentence.
    private fun isParagraphLine(item: MatchResult) = paragraph.isNotEmpty() && item.groupValues[2].first().isDigit() && item.groupValues[2].dropLast(1) != "1"

    private fun openItem(match: MatchResult) {
        closeText()
        val (indentation, sign, content) = match.destructured
        val outer = listIndents.filter { it < indentation.length }
        val task = TASK.find(content)
        listIndents = outer + indentation.length

        openItem = OpenItem(
            depth = outer.size.coerceAtMost(MAX_LIST_DEPTH),
            marker = when {
                task != null -> if (task.groupValues[1].isBlank()) "☐" else "☑"
                sign.first().isDigit() -> sign
                else -> "•"
            },
            lines = mutableListOf(task?.groupValues?.get(2) ?: content),
        )
    }

    private fun readFence(lines: List<String>, at: Int, opening: String): Int {
        val rest = lines.subList(at + 1, lines.size)
        val length = rest.indexOfFirst { line -> line.trim().let { it.length >= opening.length && it.all { char -> char == opening.first() } } }
        val content = if (length < 0) rest else rest.subList(0, length)
        addBlock(MarkdownBlock.Code(content.joinToString("\n")))

        return content.size + if (length < 0) 1 else 2
    }

    private fun readQuote(lines: List<String>, at: Int): Int {
        val quoted = lines.subList(at, lines.size).takeWhile { it.isQuote() }
        addBlock(MarkdownBlock.Quote(MarkdownReader(quoteDepth + 1).read(quoted.map { it.trimStart().drop(1).removePrefix(" ") })))

        return quoted.size
    }

    private fun isTable(lines: List<String>, at: Int): Boolean {
        val rule = lines.getOrNull(at + 1)?.takeIf { '|' in lines[at] && '-' in it }?.cells().orEmpty()

        return openItem == null && paragraph.isEmpty() && rule.size in 1..MAX_COLUMNS && rule.all(TABLE_RULE_CELL::matches) && lines[at].cells().size == rule.size
    }

    private fun readTable(lines: List<String>, at: Int): Int {
        val columns = lines[at].cells().size
        val rows = lines.subList(at + 2, lines.size).takeWhile { it.isNotBlank() && '|' in it }
        addBlock(
            MarkdownBlock.Table(
                (listOf(lines[at]) + rows).map { row ->
                    val cells = row.cells()
                    List(columns) { cells.getOrElse(it) { "" }.toRichText().text }
                }
            )
        )

        return rows.size + 2
    }

    private fun isIndentedCode(line: String) = openItem == null && paragraph.isEmpty() && listIndents.isEmpty() && line.isIndented()

    private fun readIndentedCode(lines: List<String>, at: Int): Int {
        val code = lines.subList(at, lines.size).takeWhile { it.isIndented() }
        addBlock(MarkdownBlock.Code(code.joinToString("\n") { it.drop(CODE_INDENT) }))

        return code.size
    }

    private fun addHeading(level: Int, content: String) {
        closeText()
        listIndents = emptyList()
        addRich(content) { MarkdownBlock.Heading(level, it) }
    }

    private fun closeTitle(level: Int) {
        val content = paragraph.joinToString("\n")
        paragraph.clear()
        addHeading(level, content)
    }

    private fun addBlock(block: MarkdownBlock) {
        closeText()
        listIndents = emptyList()
        blocks += block
    }

    private fun closeText() {
        openItem?.let { item -> addRich(item.lines.joinToString("\n") { it.trimStart() }) { MarkdownBlock.ListItem(item.depth, item.marker, it) } }
        openItem = null

        if (paragraph.isNotEmpty()) {
            if (!paragraph.first().first().isWhitespace()) listIndents = emptyList()
            addRich(paragraph.joinToString("\n") { it.trimStart() }, MarkdownBlock::Paragraph)
            paragraph.clear()
        }
    }

    private fun addRich(content: String, toBlock: (RichText) -> MarkdownBlock) {
        val rich = content.toRichText()
        if (rich.text.text.isNotBlank()) blocks += toBlock(rich.text)
        blocks += rich.pictures.map(MarkdownBlock::Picture)
    }
}

private fun String.isIndented() = length > CODE_INDENT && take(CODE_INDENT).isBlank() && isNotBlank()

private fun String.isQuote() = trimStart().startsWith('>') && !isIndented()

private fun String.isUnderline() = trim().let { it.isNotEmpty() && (it.all { char -> char == '=' } || it.all { char -> char == '-' }) }

private fun String.isRule(): Boolean {
    val signs = filterNot { it.isWhitespace() }

    return signs.length >= 3 && signs.first() in "-*_" && signs.all { it == signs.first() }
}

private fun String.withoutClosingHashes(): String {
    val content = trimEnd('#')

    return if (content.isEmpty() || content.last().isWhitespace()) content.trim() else this
}

private fun String.cells(): List<String> {
    val cells = mutableListOf(StringBuilder())
    val row = trim().removePrefix("|")
    row.forEachIndexed { index, char ->
        val isEscaped = index > 0 && row[index - 1] == '\\'
        when {
            char != '|' -> cells.last().append(char)
            isEscaped -> cells.last().also { it.setCharAt(it.length - 1, char) }
            else -> cells += StringBuilder()
        }
    }
    if (cells.size > 1 && cells.last().isBlank()) cells.removeAt(cells.lastIndex)

    return cells.map { it.trim().toString() }
}
