package app.xlo.android

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.xlo.android.di.SayLoGatewayModule
import app.xlo.android.domain.DraftRepository
import app.xlo.android.domain.HomeTabsRepository
import app.xlo.android.domain.MAX_SHARED_CHARS
import app.xlo.android.domain.SharedTextInbox
import app.xlo.android.domain.WritePostTarget
import app.xlo.android.domain.saylo.SayLoAccount
import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoGateway
import app.xlo.android.domain.toSharedText
import app.xlo.android.presentation.writePost.compose.WRITE_POST_FIELD_TAG
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import javax.inject.Inject

private const val LINK = "https://publishing.dot.li/#bafk2bzacea6qjakb5uvm24wyh2d7mfehcgg2fzx3xchtq2ms6b5njdwp5obou"
private const val FAMILY = "\uD83D\uDC69\u200D\uD83D\uDC67"
private const val SCOTLAND = "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC73\uDB40\uDC63\uDB40\uDC74\uDB40\uDC7F"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w411dp-h891dp-xhdpi", application = HiltTestApplication::class)
@HiltAndroidTest
@UninstallModules(SayLoGatewayModule::class)
class SharedTextTest {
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
    lateinit var drafts: DraftRepository

    @Inject
    lateinit var network: DemoSocialNetwork

    @Inject
    lateinit var inbox: SharedTextInbox

    private val me = demoAccount("Tu")

    @Before
    fun prepare() {
        hilt.inject()
        homeTabs.selectForYou(false)
    }

    @Test
    fun `hidden characters are removed, those of emoji and lines stay`() {
        assertEquals("ab\n\tc", " a\u202Eb\r\n\tc\u0000\u200B\uFEFF ".toSharedText())
        assertEquals(FAMILY, FAMILY.toSharedText())
        assertEquals("\u2764\uFE0F", "\u2764\uFE0F".toSharedText())
        assertEquals(SCOTLAND, SCOTLAND.toSharedText())
        assertEquals("Hi", "Hi${SCOTLAND.drop(2)}".toSharedText())
        assertEquals("a b", "a\uD83D b".toSharedText())
        listOf("", " \n", "\u200B", "\u200D", "\u202E\u2066").forEach { assertNull(it.toSharedText()) }
    }

    @Test
    fun `Android offers XLo for a text, and not to XLo itself`() {
        val found = compose.activity.packageManager.queryIntentActivities(share("x").setComponent(null).setPackage(compose.activity.packageName), 0)
        assertEquals(listOf(ShareActivity::class.java.name), found.map { it.activityInfo.name })

        val excluded = Intent().withoutXlo(compose.activity).getParcelableArrayExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, ComponentName::class.java)
        assertEquals(ShareActivity::class.java.name, excluded?.single()?.className)
    }

    @Test
    fun `the received text goes to the XLo that is open`() {
        val receiver = receive(share("Da leggere\u202E $LINK"))

        val next = shadowOf(receiver).nextStartedActivity
        assertEquals(XloActivity::class.java.name, next.component?.className)
        assertEquals("Da leggere $LINK", next.sharedTextOrNull())
        assertTrue(next.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0 && next.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0)
        assertTrue(receiver.isFinishing)
    }

    @Test
    fun `without a usable text it says so`() {
        listOf(share("\u200B"), Intent(Intent.ACTION_SEND).setType("text/plain"), share("x").putExtra(Intent.EXTRA_TEXT, 7)).forEach {
            assertNull(shadowOf(receive(it)).nextStartedActivity)
            assertEquals("Non c'è testo da condividere.", ShadowToast.getTextOfLatestToast())
        }

        assertNull(shadowOf(receive(share("a".repeat(MAX_SHARED_CHARS + 1)))).nextStartedActivity)
        assertEquals("Questo testo è davvero troppo lungo per un post.", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a received text waits in a post, and only the user publishes it`() {
        signIn()
        deliver(share("Da leggere $LINK"))

        waitFor("Da leggere $LINK")
        compose.saveScreenshot("69-testo-da-un-altra-app")
        assertEquals(emptyList<String>(), myPosts().filter { LINK in it })

        compose.onNodeWithText("Pubblica").performClick()
        compose.waitUntil(10_000) { myPosts().any { it == "Da leggere $LINK" } }
    }

    @Test
    fun `a text that is too long is shown whole and cannot be published`() {
        signIn()
        deliver(share("a".repeat(1_034)))

        waitFor("a".repeat(1_034))
        compose.onNodeWithText("Ci sono 10 caratteri di troppo. Accorcia il testo per continuare.").assertIsDisplayed()
        compose.onNodeWithText("Pubblica").assertIsNotEnabled()
    }

    @Test
    fun `a received text does not touch the draft being written`() {
        signIn()
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("La mia bozza")
        deliver(share(LINK))
        waitFor(LINK)

        compose.onNodeWithContentDescription("Chiudi").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).assertTextContains("La mia bozza")
        compose.onNodeWithText("Pubblica").assertIsEnabled()
        compose.waitUntil(10_000) { drafts.draftOf(me, WritePostTarget(replyTo = null, quote = null, sharedText = null)).singleOrNull()?.text == "La mia bozza" }
    }

    @Test
    fun `the same text does not come back when the app is made again or opened from the recent ones`() {
        val intent = share("Una volta sola").setClass(compose.activity, XloActivity::class.java)
        Robolectric.buildActivity(XloActivity::class.java, intent).use { controller ->
            controller.create()
            assertEquals("Una volta sola", inbox.waiting.value)
            inbox.clear()

            controller.recreate()
            assertNull(inbox.waiting.value)
        }

        Robolectric.buildActivity(XloActivity::class.java, Intent(intent).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)).use { it.create() }
        assertNull(inbox.waiting.value)
    }

    @Test
    fun `whoever is not signed in is told, and finds the text after signing in`() {
        deliver(share("Da leggere $LINK"))
        waitFor("Per pubblicare il testo che hai condiviso, prima accedi con SayLo. Lo troverai pronto in un nuovo post.")
        compose.saveScreenshot("70-testo-prima-di-accedere")

        signIn()
        waitFor("Da leggere $LINK")
        compose.onNodeWithText("Pubblica").assertIsEnabled()
    }

    private fun share(text: String) = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

    private fun receive(intent: Intent): Activity =
        Robolectric.buildActivity(ShareActivity::class.java, intent.setClass(ApplicationProvider.getApplicationContext(), ShareActivity::class.java)).create().get()

    private fun deliver(intent: Intent) {
        InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(compose.activity, intent)
        compose.waitForIdle()
    }

    private fun signIn() {
        compose.runOnUiThread { accounts.save(SayLoAccount(DEMO_USERNAME, me)) }
        compose.waitForIdle()
    }

    private fun myPosts(): List<String> = runBlocking { network.feedsOf(setOf(me)).first().getOrThrow().posts.map { it.text } }

    private fun waitFor(text: String) = compose.waitUntil(10_000) { runCatching { compose.onNodeWithText(text).assertIsDisplayed() }.isSuccess }
}
