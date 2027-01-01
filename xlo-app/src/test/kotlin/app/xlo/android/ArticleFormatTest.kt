package app.xlo.android

import app.xlo.android.data.articles.ArticleSignatures
import app.xlo.android.data.articles.StoredFile
import app.xlo.android.data.articles.read
import app.xlo.android.data.articles.storedFiles
import app.xlo.android.domain.articles.Article
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.NotAnArticleException
import app.xlo.android.domain.articles.articleIdIn
import app.xlo.android.domain.articles.articleIdOfLink
import app.xlo.android.domain.articles.firstArticleLink
import app.xlo.android.domain.articles.withoutFinal
import io.novasama.substrate_sdk_android.extensions.fromHex
import io.novasama.substrate_sdk_android.extensions.toHexString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CID = "bafk2bzacea6qjakb5uvm24wyh2d7mfehcgg2fzx3xchtq2ms6b5njdwp5obou"

// Another implementation of sr25519 accepts the signature of article-example.json over exactly these bytes.
private const val SIGNED_BYTES = "3c42797465733e7075626c6973682e646f742f61727469636c652f76322f737232353531390084147bc0308f9a9d8adb0bd73bbc51d9eb659c2d3b26cf23f1ffb00c" +
    "02ebeb776f72c12a677e5782fa3a23c286716623e142401cb7e238da22700826d831f1663c2f42797465733e"

class ArticleFormatTest {
    private val id = ArticleId(CID)
    private val example = requireNotNull(javaClass.getResourceAsStream("/article-example.json")).readBytes().decodeToString()
    private val signatures = ArticleSignatures { _, message, _ -> message.toHexString(withPrefix = false) == SIGNED_BYTES }

    private fun read(file: String): Result<Article> = signatures.read(id, file.encodeToByteArray())

    @Test
    fun `a signed article has its author`() {
        val article = read(example).getOrThrow()

        assertEquals("0x84147bc0308f9a9d8adb0bd73bbc51d9eb659c2d3b26cf23f1ffb00c02ebeb77", article.author.toString())
        assertTrue(article.markdown.startsWith("# Caffè sul lago ☕"))
    }

    @Test
    fun `a file written on many lines is the same article`() {
        val indented = example.replace("{\"", "{\n  \"").replace("\",\"", "\",\n  \"").replace("\":", "\": ").replace("\"}", "\"\n}\n")

        assertTrue(indented.lines().size > 4)
        assertEquals(read(example).getOrThrow(), read(indented).getOrThrow())
    }

    @Test
    fun `an article that was changed has no author`() {
        listOf(
            example.replace("Un articolo", "Un  articolo"),
            example.replace("0x84147b", "0x84147c"),
            example.replace("\"version\":2", "\"version\":1"),
            example.replace("\"sr25519\"", "\"ed25519\""),
            example.replace(Regex("\"signature\":\"0x[0-9a-f]{2}"), "\"signature\":\"0x"),
        ).forEach { changed ->
            assertTrue(changed != example)
            assertNull(read(changed).getOrThrow().author)
        }
    }

    @Test
    fun `other files are not articles`() {
        listOf("", "not json", "[]", "{}", "{\"version\":2}", example.dropLast(1)).forEach { file ->
            assertTrue(read(file).exceptionOrNull() is NotAnArticleException)
        }
        assertTrue(signatures.read(id, byteArrayOf(-1, -2)).exceptionOrNull() is NotAnArticleException)
    }

    @Test
    fun `the address is found in a link`() {
        listOf(CID, " $CID\n", "https://publishing.dot.li/#$CID", "ipfs://$CID", "Leggi https://publishing.dot.li/#$CID.").forEach { assertEquals(id, articleIdIn(it)) }
        listOf("", "ciao", CID.dropLast(1), "x$CID", CID.replace("bafk2", "bafk3"), "https://example.com").forEach { assertNull(articleIdIn(it)) }
    }

    @Test
    fun `only the links of the reader open an article`() {
        assertEquals(id, articleIdOfLink("https://publishing.dot.li/#$CID"))
        assertNull(articleIdOfLink("https://example.com/#$CID"))
        assertNull(articleIdOfLink("https://publishing.dot.li.example.com/#$CID"))
        assertNull(articleIdOfLink("https://publishing.dot.li/"))
    }

    @Test
    fun `a post gives up only a link that ends it`() {
        val link = "https://publishing.dot.li/#$CID"
        fun shown(text: String) = text.firstArticleLink()?.let { text.withoutFinal(it) }

        assertEquals(link, id.link)
        assertEquals("Da leggere", shown("Da leggere\n\n$link"))
        assertEquals("", shown(link))
        assertEquals("$link è bello", shown("$link è bello"))
        assertNull(shown("https://example.com/#$CID"))
    }

    /** Taken from the chain as it was. */
    private val block = "0425a41f0bdcbaa18569731599a844b0de5c12ae98ce880b0a834517fce9291c183d048141ed2acd72d83e87f61487118da2e6fbb88f386992f07ad48ecfeb82ea" +
        "01550000000000000058020000020000000300000000"

    @Test
    fun `the files of a block are read, except those that cannot hold an article`() {
        // The one of the chain is hashed in another way, which the articles of today do not use.
        assertEquals(emptyList<StoredFile>(), storedFiles(7, block.fromHex()))

        val withBlake = block.replace("ea0155", "ea0055")
        assertEquals(listOf(StoredFile(id, size = 600, block = 7)), storedFiles(7, withBlake.fromHex()))
        assertEquals(2, storedFiles(7, ("08" + withBlake.drop(2) + withBlake.drop(2)).fromHex()).size)
    }

    @Test
    fun `a block written in an unknown way is skipped`() {
        listOf("", "04", block.dropLast(2), block + "00", "08" + block.drop(2), "03", "ff").forEach { assertEquals(emptyList<StoredFile>(), storedFiles(7, it.fromHex())) }
    }
}
