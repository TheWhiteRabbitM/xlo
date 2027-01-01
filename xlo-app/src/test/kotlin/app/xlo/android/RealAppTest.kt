package app.xlo.android

import android.content.Context
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.startup.InitializationProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.xlo.android.data.alerts.AlertsWorker
import dagger.hilt.android.EntryPointAccessors
import io.novasama.substrate_sdk_android.encrypt.Sr25519
import app.xlo.android.presentation.home.compose.FOR_YOU_LIST_TAG
import app.xlo.android.presentation.home.compose.MENU_AVATAR_TAG
import io.paritytech.polkadotapp.common.data.app.AppLifecycleState
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.File
import java.time.Duration

private const val FOLLOWING_EMPTY = "Cerca qualcuno per nome utente e seguilo: qui vedrai i suoi post."
// Published by the author of XLo.
private const val SAYLO_ARTICLE = "bafk2bzaced7unnsodyosoe3gd3xqavewqtv4nh3va366qfbgeq73vyhdy6oxo"
private const val ONLINE_UNTIL = "Online fino al"
private const val LIVE_TIMEOUT_MS = 120_000L

/** The app as it is installed, with none of the fakes of the other tests. It never publishes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w411dp-h891dp-xhdpi", application = XloApp::class, shadows = [PlainDatabase::class, TrustingSignatures::class])
class RealAppTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `the installed app opens without an account`() {
        ActivityScenario.launch(XloActivity::class.java).use {
            compose.onNodeWithText("Leggere è libero. Per scrivere serve un nome utente.").assertIsDisplayed()
        }
    }

    /** Reads the real network, so it runs only on request, with XLO_LIVE=1. With XLO_LIVE_GUEST=1 nobody is signed in. */
    @Test
    fun `articles, posts and usernames come from the real network`() {
        assumeTrue(System.getenv("XLO_LIVE") == "1")
        val isGuest = System.getenv("XLO_LIVE_GUEST") == "1"
        if (!isGuest) signInAsNobody()
        // Android starts the providers of the manifest before the app, Robolectric does not start this one.
        Robolectric.setupContentProvider(InitializationProvider::class.java)

        ActivityScenario.launch(XloActivity::class.java).use { scenario ->
            readArticles(goBack = {
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                compose.waitForIdle()
            })

            val usernames = File(context.filesDir, "confirmed_usernames.txt")

            val openedAt = System.currentTimeMillis()
            waitFor("a post for the user") { compose.onAllNodesWithContentDescription("Mi piace").fetchSemanticsNodes().isNotEmpty() }
            println("LIVE For you after ${System.currentTimeMillis() - openedAt} ms, new voices=${compose.onAllNodesWithText("Voce nuova").fetchSemanticsNodes().size}")
            val word = wordOfAPost()
            compose.onNodeWithText("Seguiti").performClick()

            waitFor("an answer about the posts") { compose.onAllNodesWithText(FOLLOWING_EMPTY).fetchSemanticsNodes().isNotEmpty() }
            waitFor("the usernames") { usernames.exists() }

            word?.let {
                val startedAt = System.currentTimeMillis()
                compose.onNodeWithContentDescription("Cerca").performClick()
                compose.onNode(hasSetTextAction()).performTextInput(it)
                waitFor("a post of a stranger") {
                    runCatching { compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Mi piace")) }.isSuccess
                }
                println("LIVE post of a stranger after ${System.currentTimeMillis() - startedAt} ms")
            }

            // A public image that another app stored: XLo itself never uploads anything here.
            System.getenv("XLO_LIVE_HASH")?.let { hash ->
                val image = runBlocking { ApplicationProvider.getApplicationContext<XloApp>().postMediaRepository.fileOf(hash.hexToDataByteArray()) }
                println("LIVE image=${image.map { it.length() }}")
                assertTrue(image.isSuccess)
            }

            println("LIVE usernames=${usernames.readLines().size}")
            assertTrue(usernames.readLines().size > 100)

            val people = File(context.filesDir, "confirmed_people_usernames.txt")
            waitFor("the usernames of the People chain") { people.exists() }
            println("LIVE usernames only on the People chain=${people.readLines().filter { it.isNotBlank() }.size}")
        }

        if (!isGuest) lookForNewsWhileClosed()
    }

    /** The signatures are not checked here, see [TrustingSignatures]: this is about finding and reading the files. */
    private fun readArticles(goBack: () -> Unit) {
        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        val startedAt = System.currentTimeMillis()
        compose.onNodeWithText("Articoli").performClick()
        waitFor("an article") { compose.onAllNodesWithText(ONLINE_UNTIL, substring = true).fetchSemanticsNodes().isNotEmpty() }
        println("LIVE first article after ${System.currentTimeMillis() - startedAt} ms")
        waitFor("the end of the list") { compose.onAllNodesWithText("Cerco gli articoli…").fetchSemanticsNodes().isEmpty() }
        val rows = compose.onAllNodes(hasText(ONLINE_UNTIL, substring = true) and hasClickAction())
        println("LIVE list after ${System.currentTimeMillis() - startedAt} ms")
        rows.fetchSemanticsNodes().forEach { row -> println("LIVE article ${row.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text }}") }

        rows[0].performClick()
        waitFor("the text of an article") { compose.onAllNodesWithText("Firmato da questo account, non modificato").fetchSemanticsNodes().isNotEmpty() }
        waitFor("its expiry") { hasExpiry() }
        goBack()

        compose.onNode(hasSetTextAction()).performTextInput("https://publishing.dot.li/#$SAYLO_ARTICLE")
        compose.onNodeWithText("Apri").performClick()
        waitFor("the article about SayLo") { compose.onAllNodesWithText("SayLo, a private messenger on Polkadot").fetchSemanticsNodes().isNotEmpty() }
        waitFor("its expiry, too") { hasExpiry() }
        println("LIVE " + compose.onAllNodesWithText(ONLINE_UNTIL, substring = true).fetchSemanticsNodes().map { node -> node.config[SemanticsProperties.Text].map { it.text } })
        goBack()
        goBack()
    }

    private fun hasExpiry() = compose.onAllNodesWithText(ONLINE_UNTIL, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun signInAsNobody() {
        val certificate = requireNotNull(javaClass.getResourceAsStream("/saylo-debug.cer")).readBytes()
        installApp(context, "app.saylo.android.debug", certificate, canConnect = false)
        context.getSharedPreferences("polkadot_prefs_v2", Context.MODE_PRIVATE).edit()
            .putString("saylo_username", "nobody")
            .putString("saylo_account_id", demoAccount("nobody").toString())
            .commit()
    }

    /** A word that somebody the user does not follow wrote in a post, null if the posts on the screen have none. */
    private fun wordOfAPost(): String? {
        return compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag(FOR_YOU_LIST_TAG))).fetchSemanticsNodes()
            .mapNotNull { post ->
                // The text comes after the line with the username and the time.
                post.config.getOrElse(SemanticsProperties.Text) { emptyList() }
                    .map { it.text }
                    .dropWhile { " · " !in it }
                    .drop(1)
                    .firstOrNull { !it.startsWith("In risposta a") }
            }
            .flatMap { text -> Regex("\\p{L}{4,}").findAll(text).map { it.value } }
            .maxByOrNull { it.length }
            .also { println("LIVE word=$it") }
    }

    // The connection is off here: the check has to turn it on by itself.
    private fun lookForNewsWhileClosed() {
        val app = EntryPointAccessors.fromApplication(context, AlertsWorker.Dependencies::class.java)
        // Android waits a moment before it says that the app is closed, and here its clock stands still.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        waitFor("the app in background") { app.appLifecycleObserver().getCurrentState() == AppLifecycleState.BACKGROUND }
        Thread.sleep(5_000)
        context.getSharedPreferences("polkadot_prefs_v2", Context.MODE_PRIVATE).edit().putBoolean("XloAlertsOn", true).commit()

        val startedAt = System.currentTimeMillis()
        val check = CoroutineScope(Dispatchers.IO).async { app.checkAlerts()() }
        waitFor("the news while closed") { check.isCompleted }
        println("LIVE check while closed: ${runBlocking { check.await() }}, ${System.currentTimeMillis() - startedAt} ms")
    }

    private fun waitFor(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + LIVE_TIMEOUT_MS
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "The network did not give $what" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(200)
        }
    }
}

/** The library that checks the signatures exists only for Android: here every signature is taken as good. */
@Implements(Sr25519::class, isInAndroidSdk = false)
class TrustingSignatures {
    companion object {
        @JvmStatic
        @Implementation
        @Suppress("FunctionName", "ktlint:standard:function-naming")
        fun __staticInitializer__() = Unit

        @JvmStatic
        @Implementation
        @Suppress("UNUSED_PARAMETER")
        fun verify(signature: ByteArray, message: ByteArray, publicKey: ByteArray): Boolean = true
    }
}

/** SQLCipher exists only for Android, so here the database is a plain one. */
@Implements(className = "io.paritytech.polkadotapp.database.encryption.EncryptedOpenHelperFactory", isInAndroidSdk = false)
class PlainDatabase {
    @Implementation
    fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
        return FrameworkSQLiteOpenHelperFactory().create(configuration)
    }
}
