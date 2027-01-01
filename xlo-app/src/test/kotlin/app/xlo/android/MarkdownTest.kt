package app.xlo.android

import app.xlo.android.domain.articles.MarkdownBlock
import app.xlo.android.domain.articles.TextLook
import app.xlo.android.domain.articles.pictureOfArticle
import app.xlo.android.domain.articles.titleOfArticle
import app.xlo.android.domain.articles.toMarkdownBlocks
import app.xlo.android.domain.articles.toRichText
import app.xlo.android.domain.articles.webAddressOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PICTURE = "ipfs://bafk2bzacea6qjakb5uvm24wyh2d7mfehcgg2fzx3xchtq2ms6b5njdwp5obou"

class MarkdownTest {
    private fun looks(text: String): List<Pair<String, TextLook>> = text.toRichText().text.let { rich -> rich.spans.map { rich.text.substring(it.start, it.end) to it.look } }

    private fun links(text: String) = looks(text).mapNotNull { (_, look) -> (look as? TextLook.Link)?.url }

    private fun plain(text: String) = text.toRichText().text.text

    private fun shape(markdown: String) = markdown.toMarkdownBlocks().map { block ->
        when (block) {
            is MarkdownBlock.Heading -> "h${block.level} ${block.text.text}"
            is MarkdownBlock.Paragraph -> "p ${block.text.text}"
            is MarkdownBlock.ListItem -> "li${block.depth} ${block.marker} ${block.text.text}"
            is MarkdownBlock.Quote -> "quote ${block.blocks.size}"
            is MarkdownBlock.Code -> "code ${block.text}"
            is MarkdownBlock.Table -> "table " + block.rows.joinToString("/") { row -> row.joinToString(",") { it.text } }
            is MarkdownBlock.Picture -> "picture ${block.picture.description}"
            MarkdownBlock.Rule -> "rule"
        }
    }

    @Test
    fun `the blocks of an article are told apart`() {
        assertEquals(
            listOf("h1 Title", "p One two", "h2 Under", "rule", "quote 2", "code a  b\n\n# no", "p End"),
            shape("# Title #\n\nOne\ntwo\n\nUnder\n---\n\n* * *\n\n> q\n>\n> r\n\n```kt\na  b\n\n# no\n```\nEnd"),
        )
        assertEquals(listOf("code x"), shape("```\nx"))
        assertEquals(listOf("p 1999 was good. 7. so was this"), shape("1999 was good.\n7. so was this"))
    }

    @Test
    fun `lists keep their depth`() {
        assertEquals(
            listOf("li0 1. First level", "li1 • Second", "li1 • Another goes on", "li0 2. Back", "li0 ☑ done", "li0 ☐ to do"),
            shape("1. First level\n   - Second\n   - Another\n     goes on\n2. Back\n\n- [x] done\n- [ ] to do"),
        )
    }

    @Test
    fun `tables are read by columns`() {
        assertEquals(listOf("table A,B/1,2/3,", "p after"), shape("| A | B |\n| :--- | ---: |\n| 1 | 2 | 9 |\n| 3 |\n\nafter"))
        assertEquals(listOf("p a | b"), shape("a | b"))
    }

    @Test
    fun `emphasis and code`() {
        assertEquals(listOf("bold" to TextLook.Bold, "it" to TextLook.Italic, "no" to TextLook.Struck, "a*b*" to TextLook.Code), looks("**bold** *it* ~~no~~ `a*b*`"))
        assertEquals("a b c d", plain("*a **b** c* d"))
        assertEquals(setOf(TextLook.Bold, TextLook.Italic), looks("***x***").map { it.second }.toSet())
        assertEquals("snake_case_name 2 * 3 * 4 **", plain("snake_case_name 2 * 3 * 4 **"))
        assertEquals("*a*", plain("\\*a\\*"))
    }

    @Test
    fun `html stays text`() {
        val text = "Look: <script>alert(1)</script> and <b>this</b> <img src=x onerror=y>"

        assertEquals(listOf("p $text"), shape(text))
        assertEquals(emptyList<Any>(), looks(text))
    }

    @Test
    fun `only plain web addresses become links`() {
        assertEquals(listOf("https://example.com/a_(b)"), links("[here](https://example.com/a_(b) \"Title\")"))
        assertEquals(listOf("https://example.com/x", "https://www.example.org"), links("<http://example.com/x> then www.example.org"))
        listOf("javascript:alert(1)", "data:text/html,hi", "intent://x", "mailto:a@example.com", "#part", "images/a.png", "https://good.com@bad.com", "https://good.com\\@bad.com")
            .forEach { address ->
                assertNull(webAddressOrNull(address))
                assertEquals(emptyList<String>(), links("[text]($address)"))
            }
        // The first letter is Cyrillic.
        assertEquals("https://xn--xample-2of.com/Path", webAddressOrNull("HTTPS://\u0435xample.com/Path"))
    }

    @Test
    fun `the picture of an article is the first that the network keeps`() {
        val markdown = "# T\n\n![Dish](https://example.com/dish.jpg)\n\n> ![A lake]($PICTURE)\n\n![Other]($PICTURE)"

        assertEquals("A lake", pictureOfArticle(markdown)?.description)
        assertNull(pictureOfArticle("# T\n\n![Dish](https://example.com/dish.jpg)"))
    }

    @Test
    fun `a picture is known only by the address of the network`() {
        val onNetwork = "![A lake]($PICTURE)".toRichText().pictures.single()
        assertNotNull(onNetwork.hash)
        assertEquals("A lake", onNetwork.description)

        val outside = "![Dish](https://example.com/dish.jpg)".toRichText().pictures.single()
        assertNull(outside.hash)
        assertEquals("https://example.com/dish.jpg", outside.link)

        val linked = "[![Play]($PICTURE)](https://example.com/v.mp4)".toRichText().pictures.single()
        assertEquals("https://example.com/v.mp4", linked.link)
        assertEquals(listOf("p before after", "picture x"), shape("before ![x](images/x.png)after"))
    }

    @Test
    fun `the characters that turn a text around are removed`() {
        assertEquals(listOf("p abc"), shape("a\u202Eb\u2066c"))
    }

    @Test
    fun `the title is the first thing written`() {
        assertEquals("My trip", titleOfArticle("![x](images/a.png)\n\n# My **trip**\n\ntext"))
        assertEquals("Just text", titleOfArticle("Just text"))
        assertNull(titleOfArticle("---\n"))
        assertEquals(120, titleOfArticle("# " + "a".repeat(500))?.length)
    }

    @Test(timeout = 20_000)
    fun `a text made to keep the phone busy is read anyway`() {
        val size = 128 * 1024
        listOf("[", "*a ", "`a ``", "![", "> ", "- ", "_a", "**a*", "[a](", "<a", "|-", "~~a ", "((", "a@www.", "#", "\\", "```\n", "1. a\n ", "| a |\n|-|\n").forEach { piece ->
            val text = piece.repeat(size / piece.length)
            assertTrue(text.toMarkdownBlocks().isNotEmpty())
        }
    }
}
