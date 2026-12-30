package app.xlo.android.pc

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.xlo.android.DEMO_USERNAME
import app.xlo.android.DemoSocialNetwork
import app.xlo.android.PlainDatabase
import app.xlo.android.XloActivity
import app.xlo.android.data.media.xloImageLoader
import app.xlo.android.data.network.XloLifecycleObserver
import app.xlo.android.demoAccount
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.domain.saylo.SayLoAccount
import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.presentation.home.compose.MENU_AVATAR_TAG
import app.xlo.android.presentation.linkedPcs.compose.PC_CODE_TAG
import app.xlo.android.saveScreenshot
import coil.Coil
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.net.ConnectException
import java.util.concurrent.CompletableFuture
import javax.inject.Inject

private const val WAIT = 20_000L

/** The real server of the phone, reached by a computer through the loopback. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w411dp-h891dp-xhdpi", application = HiltTestApplication::class, shadows = [PlainDatabase::class])
@HiltAndroidTest
class LinkedPcsTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<XloActivity>()

    @Inject
    lateinit var accounts: SayLoAccountRepository

    @Inject
    lateinit var network: DemoSocialNetwork

    @Inject
    lateinit var mediaRepository: PostMediaRepository

    @Inject
    lateinit var lifecycleObserver: XloLifecycleObserver

    @Inject
    lateinit var localNetwork: DemoLocalNetwork

    private val pc = DemoPc(base64(ByteArray(16) { 9 }))

    @Before
    fun signIn() {
        hilt.inject()
        Coil.setImageLoader(xloImageLoader(ApplicationProvider.getApplicationContext(), mediaRepository))
        accounts.save(SayLoAccount(DEMO_USERNAME, demoAccount("Tu")))
        // The app that the tests run in doesn't tell it.
        lifecycleObserver.onStart(compose.activity)
        compose.waitForIdle()
    }

    /** The next test needs the same port. */
    @After
    fun stopListening() {
        pc.close()
        lifecycleObserver.onStop(compose.activity)
        compose.waitForIdle()
    }

    @Test
    fun `a computer is linked with the code and then recognised`() {
        openPcs()
        compose.onNodeWithText("Nessun PC collegato.").assertIsDisplayed()
        val code = showCode()
        compose.saveScreenshot("47-codice-pc")

        assertNull(onPc { pc.pair(code) })
        assertEquals("tu", pc.welcome.text("username"))
        assertEquals(demoAccount("Tu").toString(), pc.welcome.text("account"))
        assertEquals(2, pc.welcome.getValue("followed").jsonArray.size)
        waitForText("Connesso")
        compose.onNodeWithTag(PC_CODE_TAG).assertDoesNotExist()
        compose.saveScreenshot("48-pc-collegato")

        // The code was good for one computer only.
        assertEquals("code", onPc { DemoPc(base64(ByteArray(16) { 8 })).pair(code) })

        pc.close()
        waitForText("Non connesso")
        assertNull(onPc { pc.open() })
        waitForText("Connesso")

        lifecycleObserver.onStop(compose.activity)
        waitForText("Non connesso")
    }

    @Test
    fun `three wrong codes make the code useless`() {
        openPcs()
        val code = showCode()
        val wrong = code.dropLast(1) + if (code.last() == '0') '1' else '0'

        repeat(3) { assertEquals("proof", onPc { DemoPc(base64(ByteArray(16) { 7 })).pair(wrong) }) }

        waitForText("Collega un PC")
        // Nobody to wait for any more, so the door is closed even to the right code.
        waitFor { runCatching { DemoPc(base64(ByteArray(16) { 6 })).pair(code) }.exceptionOrNull() is ConnectException }
    }

    @Test
    fun `a post goes out only after the user confirms it on the phone`() {
        link()
        pc.send("""{"kind":"publish","id":1,"posts":[{"text":"Scritto dal PC","media":[{"isGif":false,"base64":"${photo()}"}]}],"replyTo":null,"quote":null}""")
        waitForText("PC di prova vuole pubblicare")
        assertTrue(postsOfMine().none { it.text == "Scritto dal PC" })
        compose.onNodeWithText("Scritto dal PC").assertIsDisplayed()
        assertPhotosAreShown()
        compose.saveScreenshot("49-conferma-pc")

        compose.onNodeWithText("Pubblica").performClick()

        assertEquals("true", onPc { pc.answerTo(1) }.text("isOk"))
        val published = postsOfMine().single { it.text == "Scritto dal PC" }
        assertEquals(1, published.media.size)
        assertNotNull(published.media.single().hash)
    }

    @Test
    fun `refusing on the phone publishes nothing and tells the computer`() {
        link()
        pc.send("""{"kind":"publish","id":1,"posts":[{"text":"No","media":[]}],"replyTo":null,"quote":null}""")
        waitForText("PC di prova vuole pubblicare")
        compose.onNodeWithText("Non pubblicare").performClick()

        assertEquals("NotConfirmed", onPc { pc.answerTo(1) }.text("failure"))
        assertTrue(postsOfMine().none { it.text == "No" })
    }

    @Test
    fun `the question goes away with the computer`() {
        link()
        pc.send("""{"kind":"publish","id":1,"posts":[{"text":"Troppo tardi","media":[]}],"replyTo":null,"quote":null}""")
        waitForText("PC di prova vuole pubblicare")
        pc.close()

        compose.waitUntil(WAIT) { compose.onAllNodesWithText("PC di prova vuole pubblicare").fetchSemanticsNodes().isEmpty() }
        assertTrue(postsOfMine().none { it.text == "Troppo tardi" })
    }

    @Test
    fun `a like and a follow go out at once, and the computer hears whom the user follows`() {
        val post = network.addPost("Chiara", "Da apprezzare")
        link()
        pc.send("""{"kind":"react","id":1,"reaction":"like","post":${json(post)},"isOn":true}""")
        assertEquals("true", onPc { pc.answerTo(1) }.text("isOk"))
        assertEquals(listOf(post), runBlocking { network.own().first() }.map { it.post })

        pc.send("""{"kind":"follow","id":2,"account":"${demoAccount("Chiara")}","isOn":true}""")
        val heard = onPc { generateSequence { pc.read() }.first { it.text("kind") == "followed" } }
        assertTrue(heard.getValue("followed").toString().contains(demoAccount("Chiara").toString()))
    }

    @Test
    fun `deleting and changing the profile wait for the user`() {
        val mine = network.addPost("Tu", "Da eliminare")
        val another = network.addPost("Chiara", "Non mio")
        link()
        pc.send("""{"kind":"delete","id":1,"post":${json(another)}}""")
        assertEquals("false", onPc { pc.answerTo(1) }.text("isOk"))

        pc.send("""{"kind":"delete","id":2,"post":${json(mine)}}""")
        waitForText("PC di prova vuole eliminare un post")
        compose.onNodeWithText("Elimina").performClick()
        assertEquals("true", onPc { pc.answerTo(2) }.text("isOk"))
        assertTrue(postsOfMine().none { it.ref == mine })

        pc.send("""{"kind":"profile","id":3,"changes":{"name":"Tullia","bio":null,"avatar":"${photo()}","cover":3,"coverPhoto":null}}""")
        waitForText("PC di prova vuole modificare il tuo profilo")
        assertPhotosAreShown()
        compose.saveScreenshot("50-profilo-dal-pc")
        compose.onNodeWithText("Salva").performClick()
        assertEquals("true", onPc { pc.answerTo(3) }.text("isOk"))
        val profile = network.profiles.value.getValue(demoAccount("Tu"))
        assertEquals("Tullia" to 3, profile.name to profile.cover)
        assertNotNull(profile.avatar)
    }

    @Test
    fun `unlinking closes the door, and another account never opens it`() {
        link()
        pc.close()
        accounts.save(SayLoAccount("ada", demoAccount("Ada")))
        openPcs()
        compose.onNodeWithText("Nessun PC collegato.").assertIsDisplayed()
        showCode()
        assertEquals("account", onPc { pc.open() })

        accounts.save(SayLoAccount(DEMO_USERNAME, demoAccount("Tu")))
        openPcs()
        waitForText("Non connesso")
        assertNull(onPc { pc.open() })
        waitForText("Connesso")
        compose.onNodeWithText("Scollega").performClick()

        assertTrue(onPc { pc.isClosedByPhone() })
        waitForText("Nessun PC collegato.")
        assertTrue(runCatching { onPc { pc.open() } }.getOrDefault("unknown") == "unknown")
    }

    @Test
    fun `without a local network there is no code`() {
        localNetwork.current.value = null
        openPcs()
        compose.onNodeWithText("Collega un PC").performClick()
        waitForText("Collega il telefono al Wi-Fi per aggiungere un PC.")
    }

    /**
     * Lets the real XLo for PC in: it runs only on request, with XLO_PC_CODE naming the file where the code goes.
     * test/phone.test.ts of XLo for PC does the other half.
     */
    @Test
    fun `the real app for PC links and publishes`() {
        val codeFile = System.getenv("XLO_PC_CODE")
        assumeTrue(codeFile != null)
        openPcs()
        File(checkNotNull(codeFile)).writeText(showCode())

        compose.waitUntil(300_000) { compose.onAllNodesWithText("Pubblica").fetchSemanticsNodes().isNotEmpty() }
        assertPhotosAreShown()
        compose.saveScreenshot("51-conferma-pc-vero")
        compose.onNodeWithText("Pubblica").performClick()
        waitFor { postsOfMine().any { it.text == "Dal vero XLo per PC" } }
        assertEquals(1, postsOfMine().first { it.text == "Dal vero XLo per PC" }.media.size)
        waitFor { runBlocking { network.own().first() }.isNotEmpty() }
        waitForText("Nessun PC collegato.")
    }

    private fun link() {
        openPcs()
        val code = showCode()
        assertNull(onPc { pc.pair(code) })
        waitForText("Connesso")
    }

    private fun openPcs() {
        compose.waitForIdle()
        if (compose.onAllNodesWithTag(MENU_AVATAR_TAG).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
            compose.onNodeWithText("PC collegati").performClick()
        }
        compose.waitForIdle()
    }

    private fun showCode(): String {
        compose.onNodeWithText("Collega un PC").performClick()
        compose.waitUntil(WAIT) { compose.onAllNodesWithTag(PC_CODE_TAG).fetchSemanticsNodes().isNotEmpty() }

        return compose.onNodeWithTag(PC_CODE_TAG).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)!!.single().text
    }

    /** The screen has to go on while the computer waits for the phone. */
    private fun <T> onPc(action: () -> T): T {
        val result = CompletableFuture.supplyAsync(action)
        waitFor { result.isDone }

        return result.get()
    }

    /** The user has to see what they are asked about. */
    private fun assertPhotosAreShown() {
        repeat(20) {
            Thread.sleep(100)
            compose.waitForIdle()
        }
        compose.onNodeWithText("Questa immagine non è più sulla rete, o ora non è raggiungibile.").assertDoesNotExist()
    }

    private fun waitFor(condition: () -> Boolean) = compose.waitUntil(WAIT) {
        compose.waitForIdle()
        condition()
    }

    private fun waitForText(text: String) = compose.waitUntil(WAIT) { runCatching { compose.onNodeWithText(text).assertIsDisplayed() }.isSuccess }

    private fun postsOfMine() = runBlocking { network.feedsOf(setOf(demoAccount("Tu"))).first() }.getOrThrow().posts

    private fun json(post: PostRef) = """{"author":"${post.author}","id":"${post.id.value}"}"""

    private fun photo() = base64(checkNotNull(javaClass.getResource("/photo-with-place.jpg")).readBytes())
}
