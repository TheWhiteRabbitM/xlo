package app.xlo.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import app.xlo.android.data.articles.blake2bId
import app.xlo.android.data.media.xloImageLoader
import app.xlo.android.di.SayLoGatewayModule
import app.xlo.android.domain.HomeTabsRepository
import app.xlo.android.domain.saylo.SayLoAccount
import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoGateway
import app.xlo.android.presentation.home.compose.HOME_LIST_TAG
import app.xlo.android.presentation.home.compose.MENU_AVATAR_TAG
import coil.Coil
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject

private const val ADA_POST = "Buongiorno! Primo post di prova su XLo ☀️"
private const val NAME_NEEDED = "Serve un nome utente"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w411dp-h891dp-xhdpi", application = HiltTestApplication::class)
@HiltAndroidTest
@UninstallModules(SayLoGatewayModule::class)
class GuestTest {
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
    lateinit var network: DemoSocialNetwork

    @Inject
    lateinit var files: DemoArticles

    @Inject
    lateinit var mediaStorage: DemoMediaStorage

    private val me = demoAccount("Tu")

    @Before
    fun prepare() {
        hilt.inject()
        Coil.setImageLoader(xloImageLoader(ApplicationProvider.getApplicationContext(), mediaStorage))
    }

    @Test
    fun `posts show at once, and what others would see needs a name`() {
        waitFor(ADA_POST)
        compose.saveScreenshot("71-senza-account")
        val before = posts().size to reactions().size

        listOf("Mi piace", "Rispondi", "Condividi").forEach { action ->
            compose.onAllNodesWithContentDescription(action)[0].performClick()
            compose.onNodeWithText(NAME_NEEDED).assertIsDisplayed()
            if (action == "Mi piace") compose.saveScreenshot("72-serve-un-nome")
            compose.onNodeWithText("Continua a leggere").performClick()
            compose.onNodeWithText(NAME_NEEDED).assertDoesNotExist()
        }
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithText(NAME_NEEDED).assertIsDisplayed()

        assertEquals(before, posts().size to reactions().size)
    }

    @Test
    fun `signing in goes back to what was being read`() {
        waitFor(ADA_POST)
        compose.onNodeWithText(ADA_POST).performClick()
        compose.onNodeWithText("Posta la tua risposta").performClick()
        compose.onAllNodesWithText("Accedi").let { it[it.fetchSemanticsNodes().lastIndex].performClick() }
        compose.onNodeWithText("Un solo account per tutte le tue app").assertIsDisplayed()

        signIn()
        compose.onNodeWithText("Posta la tua risposta").assertIsDisplayed()
        goBack()
        compose.onNodeWithText("Leggere è libero. Per scrivere serve un nome utente.").assertDoesNotExist()
    }

    @Test
    fun `profiles open, bookmarks work, and the menu has nothing that needs an account`() {
        waitFor(ADA_POST)
        compose.onAllNodesWithContentDescription("Segnalibro")[0].performClick()
        compose.waitUntil(10_000) { runBlocking { network.bookmarks().first().size == 1 } }

        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Stai leggendo senza account").assertIsDisplayed()
        compose.onNodeWithText("Profilo").assertDoesNotExist()
        compose.onNodeWithText("PC collegati").assertDoesNotExist()
        compose.saveScreenshot("73-menu-senza-account")
        goBack()

        compose.onAllNodesWithContentDescription("Profilo di Ada")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Segui già").assertIsDisplayed()
    }

    @Test
    fun `notifications explain what they are for`() {
        compose.onNodeWithContentDescription("Notifiche").performClick()
        compose.onNodeWithText("Per scriverne uno serve un nome utente.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Accedi").performClick()
        compose.onNodeWithText("Accedi con SayLo").assertIsDisplayed()
    }

    @Test
    fun `only the user's old photos are checked, and the warning comes before they leave`() {
        homeTabs.selectForYou(false)
        val (leaving, staying, gone, recent, strange) = listOf("leaving", "staying", "gone", "recent", "strange").map { demoAccount(it) }
        mediaStorage.missing += listOf(leaving, staying, gone, recent, strange)
        files.photoDays[checkNotNull(blake2bId(leaving.value))] = 2
        files.photoDays[checkNotNull(blake2bId(staying.value))] = 9
        network.addOldPost("Tu", "Foto che parte", 12, photo(leaving))
        network.addOldPost("Tu", "Foto che resta", 12, photo(staying))
        network.addOldPost("Tu", "Foto sparita", 20, photo(gone))
        network.addOldPost("Tu", "Foto nuova", 2, photo(recent))
        network.addOldPost("Ada", "Foto di Ada", 12, photo(strange))
        signIn()

        compose.waitUntil(10_000) { files.askedExpiries.isNotEmpty() }
        assertEquals(setOf(leaving, staying, gone).map { blake2bId(it.value) }.toSet(), files.askedExpiries.toSet())

        showInHome("entro 2 giorni")
        compose.saveScreenshot("74-foto-in-scadenza")
        compose.onNode(hasText("Foto che parte") and hasText("entro 2 giorni", substring = true)).assertExists()
        showInHome("non sono più sulla rete")
        compose.onNode(hasText("Foto sparita") and hasText("non sono più sulla rete", substring = true)).assertExists()
        listOf("Foto che resta", "Foto nuova", "Foto di Ada").forEach {
            showInHome(it)
            compose.onNode(hasText(it) and hasText("Le immagini di questo post", substring = true)).assertDoesNotExist()
        }
    }

    private fun photo(hash: DataByteArray) = PostMedia(PostMediaType.Image, PostMedia.uriOf(hash), width = 4, height = 3)

    private fun showInHome(text: String) = compose.onNodeWithTag(HOME_LIST_TAG).performScrollToNode(hasText(text, substring = true))

    private fun posts() = runBlocking { network.feedsOf(setOf(demoAccount("Ada"), demoAccount("Bruno"), demoAccount("Chiara"), demoAccount("Dario"), me)).first().getOrThrow().posts }

    private fun reactions() = runBlocking { network.feedsOf(setOf(demoAccount("Ada"), demoAccount("Bruno"), demoAccount("Chiara"), demoAccount("Dario"), me)).first().getOrThrow().reactions }

    private fun signIn() {
        compose.runOnUiThread { accounts.save(SayLoAccount(DEMO_USERNAME, me)) }
        compose.waitForIdle()
    }

    private fun goBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) { runCatching { compose.onNodeWithText(text).assertIsDisplayed() }.isSuccess }
}
