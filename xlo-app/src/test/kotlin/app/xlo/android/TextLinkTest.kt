package app.xlo.android

import app.xlo.android.domain.TextLink
import app.xlo.android.domain.possibleNames
import app.xlo.android.domain.textLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextLinkTest {
    private fun linked(text: String) = text.textLinks().map { text.substring(it.range) }

    private fun urls(text: String) = text.textLinks().filterIsInstance<TextLink.Web>().map { it.url }

    @Test
    fun `links, names and tags are found in the order they are written`() {
        assertEquals(
            listOf("@ada.42", "#città", "https://example.com/a?b=1#c"),
            linked("Ciao @ada.42, guarda #città su https://example.com/a?b=1#c!"),
        )
    }

    @Test
    fun `the marks around a link are not part of it`() {
        assertEquals(listOf("https://example.com"), urls("(https://example.com)."))
        assertEquals(listOf("https://example.com/a_(b)"), urls("https://example.com/a_(b)"))
        assertEquals(listOf("https://www.example.com"), urls("Vai su www.example.com, dai"))
        assertEquals(listOf("https://Example.com/A"), urls("HTTP://Example.com/A"))
    }

    @Test
    fun `a link never opens a site other than the one that is read`() {
        assertEquals(listOf("https://bank.com"), urls("https://bank.com@evil.com/login"))
        assertEquals(listOf("https://bank.com"), urls("https://bank.com\\@evil.com"))
        assertTrue(urls("https://user:secret@evil.com javascript:alert(1) file:///sdcard/a intent://a.b#Intent;end").isEmpty())
    }

    @Test
    fun `mail addresses, numbers and lone signs are plain text`() {
        assertTrue(linked("scrivi a me@example.com, siamo #1, C# e @ e # e 3.14").isEmpty())
    }

    @Test
    fun `a name and a tag inside a link belong to the link`() {
        assertEquals(listOf("https://example.com/@ada#top"), linked("https://example.com/@ada#top"))
    }

    @Test
    fun `a name tied to the next word still leads to the person`() {
        assertEquals(listOf("ada.42.ciao", "ada.42", "ada"), possibleNames("ada.42.ciao"))
        assertEquals(listOf("@ada"), linked("Grazie @ada."))
    }
}
