package app.xlo.android

import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import app.xlo.android.data.articles.RealArticleRepository
import app.xlo.android.data.media.xloImageLoader
import app.xlo.android.di.SayLoGatewayModule
import app.xlo.android.domain.DraftRepository
import app.xlo.android.domain.HomeTabsRepository
import app.xlo.android.domain.WritePostTarget
import app.xlo.android.domain.saylo.SayLoAccount
import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoGateway
import app.xlo.android.presentation.articles.compose.ARTICLE_TEXT_TAG
import app.xlo.android.presentation.home.compose.HOME_LIST_TAG
import app.xlo.android.presentation.home.compose.MENU_AVATAR_TAG
import app.xlo.android.presentation.writePost.compose.WRITE_POST_FIELD_TAG
import coil.Coil
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_CHARS
import javax.inject.Inject
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SIGNED = "Firmato da questo account, non modificato"
private const val COVERED = "Immagine non ancora scaricata. Tocca per vederla."

private val LAKE_ARTICLE = """
    # Tre giorni sul lago

    Siamo partiti **di mattina presto**, con il [treno](https://example.com/treno) e due zaini.

    ![Il lago al tramonto](ipfs://bafk2bzacea6qjakb5uvm24wyh2d7mfehcgg2fzx3xchtq2ms6b5njdwp5obou)

    ## Che cosa portare

    - Una giacca
    - L'acqua
      - almeno *un litro*

    > Il lago non ha fretta.

    | Giorno | Chilometri |
    | --- | --- |
    | Primo | 12 |
    | Secondo | 18 |

    ```
    treno 7:40 -> lago 9:15
    ```

    Il codice <b>HTML</b> resta scritto.
""".trimIndent()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w411dp-h891dp-xhdpi", application = HiltTestApplication::class)
@HiltAndroidTest
@UninstallModules(SayLoGatewayModule::class)
class ArticlesTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<XloActivity>()

    @BindValue
    @JvmField
    val gateway: SayLoGateway = DemoSayLoGateway()

    @Inject
    lateinit var accounts: SayLoAccountRepository

    @Inject
    lateinit var homeTabs: HomeTabsRepository

    @Inject
    lateinit var mediaStorage: DemoMediaStorage

    @Inject
    lateinit var articles: DemoArticles

    @Inject
    lateinit var network: DemoSocialNetwork

    @Inject
    lateinit var drafts: DraftRepository

    @Inject
    lateinit var preferences: Preferences

    @Inject
    lateinit var repository: RealArticleRepository

    @Before
    fun signIn() {
        hilt.inject()
        Coil.setImageLoader(xloImageLoader(ApplicationProvider.getApplicationContext(), mediaStorage))
        homeTabs.selectForYou(false)
        accounts.save(SayLoAccount(DEMO_USERNAME, demoAccount("Tu")))
        compose.waitForIdle()
    }

    @Test
    fun `the list is read only when it is opened, and shows only signed articles`() {
        articles.publish("Ada", LAKE_ARTICLE)
        articles.publishForged("Chiara", "# Una firma falsa\n\n" + "testo ".repeat(40))
        articles.store(ByteArray(2_000) { 7 })
        articles.publish("Bruno", "# Note di montagna\n\n" + "passo ".repeat(60))
        compose.waitForIdle()
        assertTrue(articles.asked.isEmpty())

        openArticles()
        waitFor("Note di montagna")
        waitFor("Tre giorni sul lago")
        compose.onNodeWithText("@ada").assertIsDisplayed()
        compose.onNodeWithText("Una firma falsa").assertDoesNotExist()
        waitForGone("Cerco gli articoli…")
        compose.saveScreenshot("60-articoli")
    }

    @Test
    fun `an article is read with its signature, its expiry and nothing downloaded by itself`() {
        articles.publish("Ada", LAKE_ARTICLE)
        openArticles()
        open("Tre giorni sul lago")

        waitFor(SIGNED)
        compose.onNodeWithText("Online fino al", substring = true).assertIsDisplayed()
        compose.onNodeWithText(COVERED).assertIsDisplayed()
        compose.saveScreenshot("61-articolo")
        assertTrue(mediaStorage.articlePictures.isEmpty())

        compose.onNodeWithText(COVERED).performClick()
        waitForGone(COVERED)
        compose.waitUntil(10_000) { mediaStorage.articlePictures.size == 1 }

        compose.onNodeWithTag(ARTICLE_TEXT_TAG).performScrollToNode(hasText("Il codice <b>HTML</b> resta scritto."))
        compose.saveScreenshot("62-articolo-fondo")
    }

    @Test
    fun `a link opens only after its address is shown`() {
        articles.publish("Ada", LAKE_ARTICLE)
        openArticles()
        open("Tre giorni sul lago")
        waitFor(SIGNED)

        tapTrain()
        compose.onNodeWithText("https://example.com/treno").assertIsDisplayed()
        compose.saveScreenshot("63-articolo-link")
        compose.onNodeWithText("Annulla").performClick()
        compose.waitForIdle()
        assertNull(shadowOf(compose.activity).nextStartedActivity)

        tapTrain()
        compose.onNodeWithText("Apri").performClick()
        compose.waitForIdle()
        val opened = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, opened.action)
        assertEquals("https://example.com/treno", opened.dataString)
    }

    @Test
    fun `an article with a false signature is never said to be of somebody`() {
        val forged = articles.publishForged("Ada", "# Non l'ha scritto Ada\n\nDavvero.")
        openArticles()
        paste("https://publishing.dot.li/#${forged.cid}")

        waitFor("Non verificato")
        compose.onNodeWithText("Davvero.").assertIsDisplayed()
        compose.onNodeWithText("@ada", substring = true).assertDoesNotExist()
        compose.onNodeWithText(SIGNED).assertDoesNotExist()
        compose.onNodeWithContentDescription("Opzioni dell'articolo").assertDoesNotExist()
        compose.saveScreenshot("64-articolo-non-verificato")
    }

    @Test
    fun `what cannot be opened says why`() {
        val photo = articles.store(ByteArray(500) { 3 })
        openArticles()

        paste("ciao")
        waitFor("In questo testo non c'è l'indirizzo di un articolo.")
        compose.onNode(hasSetTextAction()).performTextInput(" ${photo.cid}")
        compose.onNodeWithText("Apri").performClick()
        waitFor("Questo non è un articolo che XLo sa leggere.")
        goBack()

        articles.isOnline = false
        paste("bafk2bzacea6qjakb5uvm24wyh2d7mfehcgg2fzx3xchtq2ms6b5njdwp5obou")
        waitFor("Riprova")
    }

    @Test
    fun `a hidden article and those of a blocked person disappear`() {
        articles.publish("Ada", LAKE_ARTICLE)
        articles.publish("Bruno", "# Note di montagna\n\n" + "passo ".repeat(60))
        openArticles()

        open("Note di montagna")
        waitFor(SIGNED)
        choose("Nascondi questo articolo")
        waitFor("Tre giorni sul lago")
        compose.onNodeWithText("Note di montagna").assertDoesNotExist()

        open("Tre giorni sul lago")
        waitFor(SIGNED)
        choose("Blocca @ada")
        waitFor("Nessun articolo trovato.")
    }

    @Test
    fun `an article is shared in a post, which shows its title and its author`() {
        articles.publish("Ada", LAKE_ARTICLE)
        openArticles()
        open("Tre giorni sul lago")
        waitFor(SIGNED)

        share("In un post")
        // The cursor is above the link.
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("Da leggere")
        waitForPicture()
        compose.saveScreenshot("65-articolo-in-un-post")
        compose.onNodeWithText("Pubblica").performClick()
        waitFor(SIGNED)
        goBack()
        goBack()

        showInTimeline("Da leggere")
        waitFor("Tre giorni sul lago")
        compose.onNodeWithText("publishing.dot.li", substring = true).assertDoesNotExist()
        waitForPicture()
        compose.saveScreenshot("66-riquadro-articolo")
        compose.onNodeWithText("Tre giorni sul lago").performClick()
        waitFor(SIGNED)
        assertNull(shadowOf(compose.activity).nextStartedActivity)
    }

    @Test
    fun `a post with an article goes to another app as text, so that the link always arrives`() {
        val id = articles.publish("Ada", LAKE_ARTICLE)
        network.addPost("Ada", "Da leggere\n${id.link}")
        showInTimeline("Da leggere")
        waitForPicture()

        compose.onNode(hasContentDescription("Invia a un'altra app") and hasAnyAncestor(hasText("Da leggere", substring = true))).performClick()
        val send = sentIntent()
        assertTrue("Da leggere" in send.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
        assertOnlyText(send)
        assertTrue(id.link in send.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
    }

    @Test
    fun `a comment too long for a post is not published with the link`() {
        val id = articles.publish("Ada", LAKE_ARTICLE)
        openArticles()
        open("Tre giorni sul lago")
        waitFor(SIGNED)
        share("In un post")

        val room = MAX_POST_CHARS - id.link.length - 2
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("a".repeat(room))
        compose.onNodeWithText("Pubblica").assertIsEnabled()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("bb")
        compose.onNodeWithText("Pubblica").assertIsNotEnabled()
        compose.onNodeWithText("Ci sono 2 caratteri di troppo. Accorcia il testo per continuare.").assertIsDisplayed()
    }

    @Test
    fun `a shared article has a draft of its own, and an untouched one is not kept`() {
        val id = articles.publish("Ada", LAKE_ARTICLE)
        val target = WritePostTarget(replyTo = null, quote = null, sharedText = "\n\n${id.link}")
        openArticles()
        open("Tre giorni sul lago")
        waitFor(SIGNED)

        share("In un post")
        compose.onNodeWithText(id.link, substring = true).assertExists()
        compose.onNodeWithContentDescription("Chiudi").performClick()
        compose.waitForIdle()
        assertTrue(drafts.draftOf(demoAccount("Tu"), target).isEmpty())

        share("In un post")
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("Da finire")
        compose.onNodeWithContentDescription("Chiudi").performClick()
        compose.waitUntil(10_000) { drafts.draftOf(demoAccount("Tu"), target).singleOrNull()?.text == "Da finire\n\n${id.link}" }
        assertTrue(drafts.draftOf(demoAccount("Tu"), target.copy(sharedText = null)).isEmpty())
    }

    @Test
    fun `a draft saved by an older version is still there`() {
        val me = demoAccount("Tu")
        preferences.putString("XloDrafts:$me", """[{"replyTo":null,"quote":null,"posts":[{"text":"Vecchia bozza","media":[]}]}]""")

        assertEquals("Vecchia bozza", drafts.draftOf(me, WritePostTarget(replyTo = null, quote = null, sharedText = null)).single().text)
    }

    @Test
    fun `an article goes to another app with its title and its link, or to the clipboard`() {
        val id = articles.publish("Ada", LAKE_ARTICLE)
        openArticles()
        open("Tre giorni sul lago")
        waitFor(SIGNED)

        share("In un'altra app")
        val send = sentIntent()
        assertOnlyText(send)
        assertEquals("Tre giorni sul lago\n${id.link}", send.getStringExtra(Intent.EXTRA_TEXT))

        share("Copia link")
        val clipboard = compose.activity.getSystemService(ClipboardManager::class.java)
        assertEquals(id.link, clipboard.primaryClip?.getItemAt(0)?.text.toString())
    }

    @Test
    fun `an article that is not verified asks before it is shared`() {
        val forged = articles.publishForged("Ada", "# Non l'ha scritto Ada\n\nDavvero.")
        openArticles()
        paste(forged.link)
        waitFor("Non verificato")

        compose.onNodeWithContentDescription("Condividi l'articolo").performClick()
        compose.onNodeWithText("Condividere un articolo non verificato?").assertIsDisplayed()
        compose.onNodeWithText("Copia link").assertDoesNotExist()
        compose.saveScreenshot("67-condividi-non-verificato")
        compose.onNodeWithText("Annulla").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Copia link").assertDoesNotExist()

        compose.onNodeWithContentDescription("Condividi l'articolo").performClick()
        compose.onNodeWithText("Continua").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Copia link").assertIsDisplayed()
    }

    @Test
    fun `the menu says when an article is about to leave the network`() {
        articles.publish("Ada", LAKE_ARTICLE)
        openArticles()
        open("Tre giorni sul lago")
        waitFor(SIGNED)
        waitForExpiry()
        compose.onNodeWithContentDescription("Condividi l'articolo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Scade presto", substring = true).assertDoesNotExist()
        goBack()

        articles.daysLeft = 2
        paste(articles.publish("Bruno", "# Note di montagna\n\n" + "passo ".repeat(60)).link)
        waitFor(SIGNED)
        waitForExpiry()
        compose.onNodeWithContentDescription("Condividi l'articolo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Scade presto", substring = true).assertIsDisplayed()
        compose.saveScreenshot("68-condividi-scade-presto")
    }

    @Test
    fun `the article of somebody not followed stays a link, and is not downloaded, until it is opened`() {
        val id = articles.publish("Ada", LAKE_ARTICLE)
        val post = network.addPost("Chiara", "Guardate qui\n${id.link}")
        network.addShare("Bruno", post)
        showInTimeline("Guardate qui\n${id.link}")
        repeat(5) {
            Thread.sleep(100)
            compose.waitForIdle()
        }
        assertTrue(articles.asked.isEmpty())
        compose.onNodeWithText("Tre giorni sul lago").assertDoesNotExist()

        compose.onNodeWithText("Guardate qui\n${id.link}", useUnmergedTree = true).performFirstLinkClick()
        waitFor(SIGNED)
        goBack()
        showInTimeline("Guardate qui")
        waitFor("Tre giorni sul lago")
        assertEquals(listOf(id), articles.asked)
        assertTrue(mediaStorage.articlePictures.isEmpty())
        compose.onNode(hasText("Immagine non ancora scaricata. Tocca per vederla.") and hasAnyAncestor(hasText("Tre giorni sul lago"))).performClick()
        // A picture loads only once it is drawn.
        compose.saveScreenshot("75-immagine-articolo-al-tocco")
        compose.waitUntil(10_000) { mediaStorage.articlePictures.size == 1 }
        compose.onNodeWithText(SIGNED).assertDoesNotExist()
    }

    @Test
    fun `the article of somebody followed shows by itself, and says when it is not verified`() {
        val forged = articles.publishForged("Chiara", "# Una firma falsa\n\nTesto.")
        network.addPost("Ada", "Che ne dite?\n${forged.link}")
        showInTimeline("Che ne dite?")

        waitFor("Una firma falsa")
        compose.onNodeWithText("Non verificato").assertIsDisplayed()
        compose.onNode(hasText("Una firma falsa") and hasText("@chiara", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `a link that is not an article, or cannot be loaded, stays a link`() {
        val photo = articles.store(ByteArray(500) { 3 })
        network.addPost("Ada", "Una foto\n${photo.link}")
        showInTimeline("Una foto\n${photo.link}")
        compose.waitUntil(10_000) { photo in articles.asked }
        compose.waitForIdle()
        compose.onNodeWithText("Una foto\n${photo.link}").assertIsDisplayed()
    }

    @Test
    fun `a list that could not be loaded can be asked again`() {
        articles.publish("Ada", LAKE_ARTICLE)
        articles.isOnline = false
        openArticles()
        waitFor("Riprova")

        articles.isOnline = true
        compose.onNodeWithText("Riprova").performClick()
        waitFor("Tre giorni sul lago")
    }

    @Test
    fun `one look at the list is limited, and remembers what is not an article`() = runBlocking {
        repeat(200) { number -> articles.store(ByteArray(400) { number.toByte() }) }
        val tooLarge = articles.publish("Ada", "a".repeat(70_000))

        assertTrue(repository.recent().last().getOrThrow().isComplete)
        assertEquals(150, articles.asked.size)
        assertTrue(tooLarge !in articles.asked)

        repository.recent().last().getOrThrow()
        assertEquals(200, articles.asked.toSet().size)
        assertEquals(200, articles.asked.size)
    }

    @Test
    fun `an article corrected by its author is listed once, and read again from the phone`() = runBlocking {
        articles.publish("Ada", LAKE_ARTICLE)
        val corrected = articles.publish("Ada", "$LAKE_ARTICLE\n\nCorretto.")
        val sameTitle = articles.publish("Bruno", LAKE_ARTICLE)

        val found = repository.recent().last().getOrThrow()
        assertEquals(listOf(sameTitle, corrected), found.articles.map { it.article.id })

        articles.isOnline = false
        assertEquals(demoAccount("Ada"), repository.article(corrected).getOrThrow().author)
    }

    private fun waitForPicture() {
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription("Il lago al tramonto").fetchSemanticsNodes().isNotEmpty() }
    }

    // Some apps take even the picture of a preview instead of the text.
    private fun assertOnlyText(send: Intent) {
        assertEquals("text/plain", send.type)
        assertNull(send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        // Android itself copies the text there.
        val clip = send.clipData
        assertTrue((0 until (clip?.itemCount ?: 0)).all { clip?.getItemAt(it)?.uri == null })
    }

    private fun sentIntent(): Intent {
        var chooser: Intent? = null
        compose.waitUntil(10_000) { shadowOf(compose.activity).nextStartedActivity?.also { chooser = it } != null }
        assertEquals(Intent.ACTION_CHOOSER, chooser?.action)

        return requireNotNull(chooser?.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
    }

    private fun openArticles() {
        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Articoli").performClick()
        compose.waitForIdle()
    }

    private fun open(title: String) {
        waitFor(title)
        compose.onNodeWithText(title).performClick()
    }

    private fun share(way: String) {
        compose.onNodeWithContentDescription("Condividi l'articolo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(way).performClick()
        compose.waitForIdle()
    }

    private fun showInTimeline(text: String) {
        compose.waitUntil(10_000) { runCatching { compose.onNodeWithTag(HOME_LIST_TAG).performScrollToNode(hasText(text, substring = true)) }.isSuccess }
    }

    private fun waitForExpiry() = compose.waitUntil(10_000) { compose.onAllNodesWithText("Online fino al", substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun paste(address: String) {
        compose.onNode(hasSetTextAction()).performTextInput(address)
        compose.onNodeWithText("Apri").performClick()
    }

    private fun choose(action: String) {
        compose.onNodeWithContentDescription("Opzioni dell'articolo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(action).performClick()
    }

    private fun tapTrain() {
        compose.onNodeWithText("Siamo partiti", substring = true, useUnmergedTree = true).performFirstLinkClick()
        compose.waitForIdle()
    }

    private fun goBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun waitFor(text: String) = compose.waitUntil(10_000) { runCatching { compose.onNodeWithText(text).assertIsDisplayed() }.isSuccess }

    private fun waitForGone(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
}
