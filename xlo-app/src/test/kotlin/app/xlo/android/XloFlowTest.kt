package app.xlo.android

import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.net.Uri
import android.os.Looper
import android.util.Base64
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.WorkManager
import app.xlo.android.data.media.xloImageLoader
import app.xlo.android.di.SayLoGatewayModule
import app.xlo.android.domain.AlertSettingsRepository
import app.xlo.android.domain.CheckAlertsUseCase
import app.xlo.android.domain.DraftPost
import app.xlo.android.domain.DraftRepository
import app.xlo.android.domain.HomeTabsRepository
import app.xlo.android.domain.Muted
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.UnusedMediaCleaner
import app.xlo.android.domain.WritePostTarget
import app.xlo.android.domain.saylo.SayLoAccount
import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoGateway
import app.xlo.android.domain.saylo.SignOutUseCase
import app.xlo.android.presentation.common.PostUiContext
import app.xlo.android.presentation.common.compose.MEDIA_VIEWER_TAG
import app.xlo.android.presentation.editProfile.compose.PROFILE_BIO_FIELD_TAG
import app.xlo.android.presentation.editProfile.compose.PROFILE_NAME_FIELD_TAG
import app.xlo.android.presentation.home.compose.FOR_YOU_LIST_TAG
import app.xlo.android.presentation.home.compose.HOME_LIST_TAG
import app.xlo.android.presentation.home.compose.MENU_AVATAR_TAG
import app.xlo.android.presentation.writePost.compose.WRITE_POST_FIELD_TAG
import coil.Coil
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.request.SuccessResult
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestion
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostDraft
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReaction
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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
import org.robolectric.shadows.ShadowToast
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Duration
import javax.inject.Inject

private val NEW_POST = WritePostTarget(replyTo = null, quote = null, sharedText = null)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w411dp-h891dp-xhdpi", application = HiltTestApplication::class)
@HiltAndroidTest
@UninstallModules(SayLoGatewayModule::class)
class XloFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<XloActivity>()

    private var canOpenSayLo = true

    @BindValue
    @JvmField
    val gateway: SayLoGateway = object : DemoSayLoGateway() {
        override fun open(sayLoPackage: String) = canOpenSayLo
    }

    @Inject
    lateinit var accounts: SayLoAccountRepository

    @Inject
    lateinit var network: DemoSocialNetwork

    @Inject
    lateinit var homeTabs: HomeTabsRepository

    @Inject
    lateinit var alertSettings: AlertSettingsRepository

    @Inject
    lateinit var checkAlerts: CheckAlertsUseCase

    @Inject
    lateinit var mediaStorage: DemoMediaStorage

    @Inject
    lateinit var drafts: DraftRepository

    @Inject
    lateinit var muted: MutedRepository

    @Inject
    lateinit var signOut: SignOutUseCase

    @Inject
    lateinit var mediaCleaner: UnusedMediaCleaner

    @Before
    fun signIn() {
        hilt.inject()
        forgetSharedFolder()
        Coil.setImageLoader(xloImageLoader(ApplicationProvider.getApplicationContext(), mediaStorage))
        homeTabs.selectForYou(false)
        accounts.save(SayLoAccount(DEMO_USERNAME, demoAccount("Tu")))
        compose.waitForIdle()
    }

    private val chiaraPost = "Se mi segui, questo post compare nella tua timeline."

    @Test
    fun `the app has its own identity`() {
        val context = compose.activity
        val permissions = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toList()

        assertEquals("app.xlo.android.debug", context.packageName)
        assertEquals("XLo", context.applicationInfo.loadLabel(context.packageManager).toString())
        assertEquals(true, "android.permission.INTERNET" in permissions)
    }

    @Test
    fun `a written post appears in the timeline`() {
        screenshot("1-home")
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithText("Pubblica").assertIsNotEnabled()

        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("Il mio primo post su XLo")
        screenshot("2-scrivi")
        compose.onNodeWithText("Pubblica").performClick()

        waitForPost("Il mio primo post su XLo")
        screenshot("3-pubblicato")
    }

    @Test
    fun `following someone brings their posts into the timeline`() {
        compose.onNodeWithText(chiaraPost).assertDoesNotExist()

        compose.onNodeWithContentDescription("Cerca").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("chi")
        screenshot("4-cerca")
        compose.onNodeWithText("Segui").performClick()
        compose.onNodeWithContentDescription("Home").performClick()

        compose.onNodeWithText(chiaraPost).assertIsDisplayed()
    }

    @Test
    fun `menu and profile open`() {
        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        screenshot("5-menu")
        goBack()
        compose.onNodeWithText("Profilo").assertIsNotDisplayed()
        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Profilo").performClick()
        compose.onNodeWithText("Sto provando XLo.").assertIsDisplayed()

        compose.onNodeWithContentDescription("Cerca").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("ada")
        compose.onNodeWithText("Ada").performClick()
        compose.onNodeWithText("Buongiorno! Primo post di prova su XLo ☀️").assertIsDisplayed()
        screenshot("6-profilo")
    }

    @Test
    fun `launcher icon draws`() {
        val icon = compose.activity.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
        val bitmap = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, bitmap.width, bitmap.height)
        icon.draw(Canvas(bitmap))
        saveBitmap(bitmap, "7-icona")

        assertNotNull(icon.monochrome)
    }

    @Test
    fun `a reply shows up under its post`() {
        compose.onNodeWithText("Buongiorno! Primo post di prova su XLo ☀️").performClick()
        compose.onNodeWithText("Buongiorno Ada! Qui si comincia bene.").assertIsDisplayed()
        screenshot("8-post")

        compose.onNodeWithText("Posta la tua risposta").performClick()
        compose.onNodeWithText("In risposta a @ada").assertIsDisplayed()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("Eccomi!")
        screenshot("9-rispondi")
        compose.onNodeWithText("Rispondi").performClick()
        waitForPost("Eccomi!")

        goBack()
        compose.onNodeWithText("Eccomi!").assertDoesNotExist()
    }

    @Test
    fun `opening notifications clears the badge`() {
        assertEquals(1, visibleBadges())

        compose.onNodeWithContentDescription("Notifiche").performClick()
        compose.onNodeWithText("Che bello averti qui! Come ti trovi?").assertIsDisplayed()
        assertEquals(0, visibleBadges())
        screenshot("10-notifiche")

        compose.onNodeWithText("Menzioni").performClick()
        compose.onNodeWithText("Un saluto a @tu, che oggi prova XLo.").assertIsDisplayed()
        compose.onNodeWithText("Che bello averti qui! Come ti trovi?").assertDoesNotExist()
    }

    // A reply, a mention, a like and a share.
    private fun visibleBadges() = compose.onAllNodesWithText("4").fetchSemanticsNodes().count { it.boundsInRoot.width > 0 }

    @Test
    fun `a like counts at once and can be taken back`() {
        compose.onNodeWithTag(MENU_AVATAR_TAG).assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Mi piace")[0].performClick()
        compose.waitForIdle()
        assertEquals(1, runBlocking { network.own().first() }.size)
        compose.onAllNodesWithText("3")[0].assertIsDisplayed()
        screenshot("27-mi-piace")

        compose.onAllNodesWithContentDescription("Mi piace")[0].performClick()
        compose.waitForIdle()
        assertTrue(runBlocking { network.own().first() }.isEmpty())
    }

    @Test
    fun `a like that needs the PIN asks SayLo, then goes out`() {
        network.nextFailure = FeedPublishFailure.Locked
        compose.onAllNodesWithContentDescription("Mi piace")[0].performClick()
        compose.waitForIdle()

        answerSayLo(Activity.RESULT_OK, sayLoIdentity("public_feed"))

        assertEquals(1, runBlocking { network.own().first() }.size)
    }

    @Test
    fun `two likes in a row open SayLo only once`() {
        network.nextFailure = FeedPublishFailure.Locked
        network.failuresLeft = 2
        repeat(2) { compose.onAllNodesWithContentDescription("Mi piace")[it].performClick() }
        compose.waitForIdle()

        answerSayLo(Activity.RESULT_OK, sayLoIdentity("public_feed"))

        assertNull(shadowOf(compose.activity).nextStartedActivityForResult)
        assertEquals(2, runBlocking { network.own().first() }.size)
    }

    @Test
    fun `a post is shared from the sheet and shows in the profile`() {
        compose.onAllNodesWithContentDescription("Condividi")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Cita").assertIsDisplayed()
        screenshot("28-foglio-condividi")
        compose.onNodeWithText("Condividi").performClick()
        waitForImages()

        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Profilo").performClick()
        compose.onNodeWithText("Hai condiviso").assertIsDisplayed()
        compose.onNodeWithText("Buongiorno! Primo post di prova su XLo ☀️").assertIsDisplayed()
        screenshot("29-condiviso-nel-profilo")
    }

    @Test
    fun `a post is quoted with a comment`() {
        compose.onAllNodesWithContentDescription("Condividi")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Cita").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("Benvenuta Ada!")
        screenshot("30-scrivi-citazione")
        compose.onNodeWithText("Pubblica").performClick()
        waitForImages()

        waitForPost("Benvenuta Ada!")
        compose.onAllNodesWithText("Buongiorno! Primo post di prova su XLo ☀️").assertCountEquals(2)
        screenshot("31-citazione")
    }

    @Test
    fun `a quoted post that left the network says so`() {
        val lost = PostRef(demoAccount("Ada"), PublicPostId("0x" + "11".repeat(32)))
        runBlocking { network.publish(listOf(PostDraft("Che ricordi", replyTo = null, quote = lost, media = emptyList()))) }
        showNewPosts("Che ricordi")

        compose.onNodeWithText("Questo post non è più sulla rete.").assertIsDisplayed()
    }

    @Test
    fun `the photos of somebody not followed are covered until a tap`() {
        compose.onNodeWithTag(HOME_LIST_TAG).performScrollToNode(hasText("@bruno ha condiviso"))
        compose.onNodeWithTag(HOME_LIST_TAG).performScrollToNode(hasText("Immagine non ancora scaricata. Tocca per vederla."))
        compose.onNodeWithContentDescription("Foto").assertDoesNotExist()
        screenshot("32-foto-coperta")

        compose.onNodeWithText("Immagine non ancora scaricata. Tocca per vederla.").performClick()
        waitForImages()

        compose.onAllNodesWithContentDescription("Foto").assertCountEquals(2)
    }

    @Test
    fun `a post goes to another app with its photo, its author and its date`() {
        publishWithPhoto("Guarda che lago")
        showNewPosts("Guarda che lago")
        val send = sendToAnotherApp(position = 0)

        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/jpeg", send.type)
        val text = send.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue(text, Regex("tu \\(@tu\\) · .*20\\d\\d.*\n\nGuarda che lago").matches(text))

        val photo = requireNotNull(send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        val bitmap = compose.activity.contentResolver.openInputStream(photo).use { BitmapFactory.decodeStream(it) }
        assertTrue(bitmap.width > 100)
        assertEquals(photo, send.clipData?.getItemAt(0)?.uri)
        assertNotEquals(0, send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    @Test
    fun `a post without photos goes to another app with its author and its date`() {
        val send = sendToAnotherApp(position = 0)

        assertEquals("text/plain", send.type)
        assertNull(send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        val text = send.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue(text, text.startsWith("Ada (@ada) · ") && text.endsWith("\n\nBuongiorno! Primo post di prova su XLo ☀️"))
    }

    @Test
    fun `the quote of a post shows its photo and takes it to another app`() {
        val photo = publishWithPhoto("Guarda che lago")
        runBlocking { network.publish(listOf(PostDraft("Lo cito", replyTo = null, quote = photo, media = emptyList()))) }
        showNewPosts("Lo cito")
        waitForImages()
        compose.onAllNodesWithContentDescription("Foto")[0].assertIsDisplayed()
        screenshot("33-citazione-con-foto")

        // Both posts have the same second, so the quote comes after.
        val send = sendToAnotherApp(position = 1)
        val text = send.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue(text, "\n\nLo cito\n\nCita tu (@tu) · " in text && text.endsWith("\n\nGuarda che lago"))
        assertEquals("image/jpeg", send.type)
    }

    @Test
    fun `a post whose photo left the network is still sent, and says so`() {
        val lost = PostMedia(PostMediaType.Image, PostMedia.uriOf(mediaStorage.expired), 1200, 800)
        runBlocking { network.publish(listOf(PostDraft("Foto persa", replyTo = null, quote = null, media = listOf(lost)))) }
        showNewPosts("Foto persa")

        assertEquals("text/plain", sendToAnotherApp(position = 0).type)
        assertEquals("Alcune foto non verranno inviate: sono ancora coperte o non sono più sulla rete.", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a covered photo is not downloaded to send its post`() {
        val hash = demoAccount("never seen photo")
        val photo = PostMedia(PostMediaType.Image, PostMedia.uriOf(hash), 1200, 800)
        val stranger = network.addPost("Dario", "Foto di uno sconosciuto", photo)
        runBlocking { network.publish(listOf(PostDraft("La cito", replyTo = null, quote = stranger, media = emptyList()))) }
        showNewPosts("La cito")

        assertEquals("text/plain", sendToAnotherApp(position = 0).type)
        assertTrue(hash !in mediaStorage.opened)
        assertEquals("Alcune foto non verranno inviate: sono ancora coperte o non sono più sulla rete.", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `the node is not told whose post or profile is open`() {
        compose.onNodeWithText("Per te").performClick()
        compose.waitForIdle()
        findForYou(chiaraPost)
        compose.onNodeWithText(chiaraPost).performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Chiara")[0].performClick()
        compose.waitForIdle()

        assertTrue(network.asked.toString(), network.asked.isNotEmpty() && network.asked.none { it.size < 4 })
    }

    @Test
    fun `the For you tab shows strangers and says why`() {
        compose.onNodeWithText("Per te").performClick()
        compose.waitForIdle()
        screenshot("34-per-te")

        findForYou("@bruno ha condiviso")
        findForYou("Voce nuova")
        findForYou(chiaraPost)
    }

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xhdpi")
    fun `the For you tab in English`() {
        network.showEnglishPosts()
        compose.onNodeWithText("For you").performClick()
        compose.waitForIdle()
        // The list keeps the posts it has until it is asked for new ones.
        compose.onNodeWithContentDescription("Home").performClick()
        waitForPost("Good morning! First test post on XLo ☀️")
        screenshot("35-for-you-en")
        compose.onAllNodesWithContentDescription("Post options")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Hide this post").assertIsDisplayed()
        screenshot("36-menu-en")
    }

    @Test
    fun `posts keep their place while they are read, until new ones are asked for`() {
        compose.onNodeWithText("Per te").performClick()
        compose.waitForIdle()
        val last = compose.onNodeWithTag(FOR_YOU_LIST_TAG)
        last.performScrollToNode(hasText(chiaraPost))
        last.performTouchInput { swipeUp() }
        compose.waitForIdle()

        network.addPost("Dario", "Appena arrivato")
        waitForPost("Nuovi post")
        compose.onNodeWithText("Appena arrivato").assertDoesNotExist()
        compose.onNodeWithText("Nuovi post").performClick()

        waitForPost("Appena arrivato")
        compose.onNodeWithText("Nuovi post").assertDoesNotExist()
    }

    @Test
    fun `an own post is deleted after a confirmation`() {
        writeAndPublish("Post sbagliato")
        waitForPost("Post sbagliato")

        compose.onAllNodesWithContentDescription("Opzioni del post")[0].performClick()
        compose.onNodeWithText("Nascondi questo post").assertDoesNotExist()
        compose.onNodeWithText("Elimina questo post").performClick()
        screenshot("39-elimina")
        compose.onNodeWithText("Annulla").performClick()
        compose.onNodeWithText("Post sbagliato").assertIsDisplayed()

        compose.onAllNodesWithContentDescription("Opzioni del post")[0].performClick()
        compose.onNodeWithText("Elimina questo post").performClick()
        compose.onNodeWithText("Elimina").performClick()

        waitForGone("Post sbagliato")
        assertEquals("Post eliminato.", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a post that could not be deleted stays and says so`() {
        writeAndPublish("Post che resta")
        waitForPost("Post che resta")
        network.nextFailure = FeedPublishFailure.Offline

        compose.onAllNodesWithContentDescription("Opzioni del post")[0].performClick()
        compose.onNodeWithText("Elimina questo post").performClick()
        compose.onNodeWithText("Elimina").performClick()
        waitForToast("Il post non è stato eliminato. Riprova.")

        compose.onNodeWithText("Post che resta").assertIsDisplayed()
    }

    @Test
    fun `links, names and tags of a post open what they say`() {
        val text = "Con @Ada al #lago: https://example.com/foto. E @nessuno?"
        writeAndPublish(text)
        waitForPost(text)
        screenshot("40-link")

        tapLink(text, "@nessuno")
        assertEquals("Nessuno ha questo nome utente.", ShadowToast.getTextOfLatestToast())

        tapLink(text, "https://example.com/foto")
        val opened = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, opened.action)
        assertEquals("https://example.com/foto", opened.dataString)

        tapLink(text, "@Ada")
        compose.onNodeWithText("Buongiorno! Primo post di prova su XLo ☀️").assertIsDisplayed()
        goBack()

        tapLink(text, "#lago")
        compose.onNode(hasSetTextAction()).assertTextContains("#lago")
        waitForPost(text)
        goBack()
        compose.onNodeWithText("Seguiti").assertIsDisplayed()
    }

    private fun tapLink(text: String, link: String) {
        compose.onNodeWithText(text, useUnmergedTree = true).performFirstLinkClick { (it.item as LinkAnnotation.Clickable).tag == link }
        compose.waitForIdle()
    }

    @Test
    fun `alerts are asked once and can be switched off`() {
        startWorkManager()
        compose.onNodeWithContentDescription("Notifiche").performClick()
        screenshot("41-avvisi")
        compose.onNodeWithText("Attiva").performClick()
        compose.onNodeWithText("Vuoi gli avvisi sul telefono?").assertDoesNotExist()
        assertEquals(2, scheduledChecks())

        compose.onNodeWithContentDescription("Home").performClick()
        openWhatYouSee()
        screenshot("42-avvisi-interruttore")
        compose.onNodeWithText("Avvisi sul telefono").assertIsOn().performClick()
        compose.onNodeWithText("Avvisi sul telefono").assertIsOff()
        assertEquals(0, scheduledChecks())
    }

    @Test
    fun `an answer that arrives while the app is closed is told once and opens the notifications`() {
        startWorkManager()
        alertSettings.setOn(true)
        lookForNews()
        assertTrue("What was there before is not news", alerts().isEmpty())

        network.addPost("Dario", "Guarda @tu, che bello")
        network.addPost("Dario", "Questo non riguarda nessuno")
        lookForNews()
        val alert = alerts().single()
        assertEquals("@dario ti ha menzionato", alert.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("Guarda @tu, che bello", alert.extras.getCharSequence(Notification.EXTRA_TEXT).toString())

        InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(compose.activity, shadowOf(alert.contentIntent).savedIntent)
        waitForPost("Guarda @tu, che bello")
        compose.onNodeWithText("Menzioni").assertIsDisplayed()
        assertTrue("Seen alerts leave the status bar", alerts().isEmpty())

        lookForNews()
        assertTrue(alerts().isEmpty())
    }

    @Test
    fun `one person cannot fill the alerts, and a chosen name does not hide the username`() {
        startWorkManager()
        alertSettings.setOn(true)
        network.setName("Dario", "Ada")
        network.addPost("Chiara", "Ciao @tu, sono Chiara")
        repeat(6) { network.addPost("Dario", "Ciao @tu, numero $it") }
        lookForNews()

        val titles = alerts().map { it.extras.getCharSequence(Notification.EXTRA_TITLE).toString() }.sorted()
        assertEquals(listOf("@chiara ti ha menzionato", "@dario (Ada) ti ha menzionato", "@dario (Ada) ti ha menzionato"), titles)
    }

    @Test
    fun `an alert that was dismissed does not come back`() {
        startWorkManager()
        alertSettings.setOn(true)
        network.addPost("Dario", "Ciao @tu")
        lookForNews()
        assertEquals(1, alerts().size)

        notificationManager().cancelAll()
        lookForNews()

        assertTrue(alerts().isEmpty())
    }

    /** Who waits without looking at the screen has to let it go on. */
    private fun waitForToast(text: String) = compose.waitUntil(10_000) {
        compose.waitForIdle()
        ShadowToast.getTextOfLatestToast() == text
    }

    private fun lookForNews() = runBlocking { checkAlerts().getOrThrow() }

    private fun notificationManager() = compose.activity.getSystemService(NotificationManager::class.java)

    private fun alerts(): List<Notification> = notificationManager().activeNotifications.map { it.notification }

    private fun startWorkManager() {
        if (!WorkManager.isInitialized()) WorkManager.initialize(compose.activity.applicationContext, Configuration.Builder().build())
    }

    private fun scheduledChecks(): Int = listOf("XloAlertsUnmetered", "XloAlertsMetered").sumOf { name ->
        WorkManager.getInstance(compose.activity).getWorkInfosForUniqueWork(name).get().count { !it.state.isFinished }
    }

    @Test
    fun `a hidden post disappears and can come back`() {
        compose.onAllNodesWithContentDescription("Opzioni del post")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Nascondi questo post").performClick()
        waitForGone("Buongiorno! Primo post di prova su XLo ☀️")

        openWhatYouSee()
        compose.onNodeWithText("1 post nascosto").assertIsDisplayed()
        compose.onNodeWithText("Mostra di nuovo").performClick()
        waitForPost("Nessun post nascosto")
        goBack()
        waitForPost("Buongiorno! Primo post di prova su XLo ☀️")
    }

    @Test
    fun `a blocked person disappears everywhere and can come back`() {
        compose.onAllNodesWithContentDescription("Opzioni del post")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Blocca @ada").performClick()
        waitForGone("Buongiorno! Primo post di prova su XLo ☀️")
        assertFalse(demoAccount("Ada") in runBlocking { network.followed().first() })

        compose.onNodeWithContentDescription("Notifiche").performClick()
        compose.onNodeWithText("Che bello averti qui! Come ti trovi?").assertDoesNotExist()

        compose.onNodeWithContentDescription("Home").performClick()
        openWhatYouSee()
        compose.onNodeWithText("@ada").assertIsDisplayed()
        screenshot("37-cosa-vedi")
        compose.onNodeWithText("Sblocca").performClick()
        waitForPost("Nessuna persona bloccata")
    }

    @Test
    fun `the For you tab can be switched off`() {
        openWhatYouSee()
        compose.onNodeWithText("Scheda Per te").performClick()
        goBack()
        waitForGone("Per te")
        compose.onNodeWithTag(HOME_LIST_TAG).assertIsDisplayed()
    }

    @Test
    fun `the banner of a stranger is covered until a tap`() {
        network.profiles.value = listOf("Ada", "Chiara").associate { demoAccount(it) to demoProfile(it) }
        openProfile("chi", "Chiara")
        val covered = compose.onAllNodesWithText("Immagine non ancora scaricata. Tocca per vederla.")
        // The banner and the photos of a post.
        covered.assertCountEquals(2)
        screenshot("38-banner-coperto")
        covered[0].performClick()
        covered.assertCountEquals(1)

        compose.onNodeWithContentDescription("Blocca @chiara").performClick()
        waitForPost("Hai bloccato questa persona: non vedi i suoi post.")
        compose.onNodeWithText("Sblocca").performClick()
        waitForGone("Hai bloccato questa persona: non vedi i suoi post.")
    }

    @Test
    fun `a picked photo is published and opens full screen`() {
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        waitForImages()
        pick("Aggiungi foto", demoPhoto("lake").toUri())
        screenshot("11-foto")

        compose.onNodeWithText("Pubblica").performClick()
        waitForImages()
        compose.onNodeWithText("Pubblica").assertDoesNotExist()
        assertEquals(1, mediaStorage.uploaded.size)
        screenshot("12-foto-pubblicata")
        compose.onAllNodesWithContentDescription("Foto")[0].performClick()
        compose.onNodeWithTag(MEDIA_VIEWER_TAG).assertIsDisplayed()
        waitForImages()
        val fullScreen = screenshot("13-foto-intera")
        assertNotEquals(Color.BLACK, fullScreen.getPixel(fullScreen.width / 2, fullScreen.height / 2))

        goBack()
        compose.onNodeWithTag(MEDIA_VIEWER_TAG).assertDoesNotExist()
    }

    @Test
    fun `a gif is published`() {
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        waitForImages()
        val gif = File(System.getProperty("java.io.tmpdir"), "xlo-large.gif")
        gif.writeBytes(requireNotNull(javaClass.getResourceAsStream("/large.gif")).readBytes())
        pick("Aggiungi una GIF", gif.toUri())
        compose.waitUntil(20_000) { compose.onAllNodesWithContentDescription("GIF").fetchSemanticsNodes().isNotEmpty() }
        screenshot("19-gif")

        compose.onNodeWithText("Pubblica").performClick()
        waitForImages()
        compose.onNodeWithText("Pubblica").assertDoesNotExist()
        assertEquals(1, mediaStorage.uploaded.size)
    }

    @Test
    fun `a photo that is not uploaded says why and stays in the draft`() {
        mediaStorage.uploadError = FeedPublishException(FeedPublishFailure.MediaNotStored, "offline - claim: timed out")
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        waitForImages()
        pick("Aggiungi foto", demoPhoto("lake").toUri())
        compose.onNodeWithText("Pubblica").performClick()
        waitForImages()

        compose.onNodeWithText("Le immagini non sono state caricate, quindi il post non è stato pubblicato. Riprova.").assertIsDisplayed()
        compose.onNodeWithText("Dettaglio: offline - claim: timed out").assertIsDisplayed()
        compose.onNodeWithContentDescription("Foto").assertIsDisplayed()
        screenshot("26-motivo-errore")
    }

    @Test
    fun `an old SayLo is asked to be updated before any photo is chosen`() {
        mediaStorage.isAvailable = false
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        waitForImages()
        compose.onNodeWithContentDescription("Aggiungi foto").performClick()

        compose.onNodeWithText("Per foto e GIF serve una versione più recente di SayLo. Aggiornala e riprova.").assertIsDisplayed()
        assertNull(shadowOf(compose.activity).nextStartedActivityForResult)
    }

    @Test
    fun `an image that left the network says so`() {
        val lost = PostMedia(PostMediaType.Image, PostMedia.uriOf(mediaStorage.expired), width = 4, height = 3)
        runBlocking { network.publish(listOf(PostDraft("Vecchia foto", replyTo = null, quote = null, media = listOf(lost)))) }
        showNewPosts("Vecchia foto")

        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Questa immagine non è più sulla rete, o ora non è raggiungibile.").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `linked posts are written together and read as a thread`() {
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithContentDescription("Aggiungi un post al thread").assertIsNotEnabled()
        listOf("Primo pezzo", "Secondo pezzo", "Terzo pezzo").forEachIndexed { index, text ->
            if (index > 0) compose.onNodeWithContentDescription("Aggiungi un post al thread").performClick()
            compose.onAllNodesWithTag(WRITE_POST_FIELD_TAG)[index].performTextInput(text)
        }
        screenshot("20-scrivi-thread")
        compose.onNodeWithText("Pubblica tutto").performClick()
        waitForImages()

        waitForPost("Primo pezzo")
        compose.onNodeWithText("Secondo pezzo").assertDoesNotExist()
        screenshot("21-thread-in-home")
        compose.onNodeWithText("Mostra questo thread").performClick()
        compose.onNodeWithText("Secondo pezzo").assertIsDisplayed()
        compose.onNodeWithText("Terzo pezzo").assertIsDisplayed()
        screenshot("22-thread")
    }

    @Test
    fun `the profile can be changed`() {
        network.nextFailure = FeedPublishFailure.Locked
        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Profilo").performClick()
        compose.onNodeWithText("Modifica profilo").performClick()
        compose.onNodeWithTag(PROFILE_NAME_FIELD_TAG).performTextInput("Tullia")
        compose.onNodeWithTag(PROFILE_BIO_FIELD_TAG).performTextInput("Provo XLo e racconto com'è.")
        compose.onNodeWithContentDescription("Copertina 3").performClick()
        pick("Scegli una foto", demoPhoto("lake").toUri())
        pick("Scegli una foto per il banner", demoPhoto("night").toUri())
        assertTrue(mediaStorage.uploaded.isEmpty())
        screenshot("23-modifica-profilo")

        compose.onNodeWithText("Salva").performScrollTo().performClick()
        waitForImages()
        answerSayLo(Activity.RESULT_OK, sayLoIdentity("public_feed"))
        waitForImages()

        assertTrue(compose.onAllNodesWithText("Tullia").fetchSemanticsNodes().any { it.boundsInRoot.width > 0 })
        assertTrue(compose.onAllNodesWithText("@tu").fetchSemanticsNodes().any { it.boundsInRoot.width > 0 })
        compose.onNodeWithText("Provo XLo e racconto com'è.").assertIsDisplayed()
        assertEquals(1, mediaStorage.uploaded.distinct().size)
        assertEquals(mediaStorage.uploaded.first(), network.profiles.value.values.single().coverPhoto)
        screenshot("24-profilo-modificato")
    }

    @Test
    fun `the language can be changed`() {
        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Lingua").performClick()
        compose.onNodeWithText("Come il telefono").assertIsSelected()
        screenshot("25-lingua")

        compose.onNodeWithText("Español").performClick()
        compose.waitForIdle()

        assertEquals("es", AppCompatDelegate.getApplicationLocales().toLanguageTags())
    }

    private fun pick(button: String, file: Uri) {
        val node = if (button == "Scegli una foto") compose.onNodeWithText(button) else compose.onNodeWithContentDescription(button)
        node.performClick()
        val request = shadowOf(compose.activity).nextStartedActivityForResult
        compose.runOnUiThread { shadowOf(compose.activity).receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(file)) }
        waitForImages()
    }

    @Test
    fun `a locked SayLo is asked to open, then the post goes out by itself`() {
        network.nextFailure = FeedPublishFailure.Locked
        writeAndPublish("Dopo il PIN")

        answerSayLo(Activity.RESULT_OK, sayLoIdentity("public_feed"))

        compose.onNodeWithText("Pubblica").assertDoesNotExist()
        waitForPost("Dopo il PIN")
    }

    @Test
    fun `a post is kept when SayLo does not let it out`() {
        network.nextFailure = FeedPublishFailure.NotAllowed
        writeAndPublish("Resta qui")

        answerSayLo(Activity.RESULT_CANCELED, Intent().putExtra("error", "denied"))

        compose.onNodeWithText("Resta qui").assertIsDisplayed()
        compose.onNodeWithText("SayLo non permette a XLo di pubblicare. Esci e accedi di nuovo.").assertIsDisplayed()
        screenshot("18-non-pubblicato")
    }

    private fun writeAndPublish(text: String) {
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput(text)
        compose.onNodeWithText("Pubblica").performClick()
        waitForImages()
    }

    private fun answerSayLo(resultCode: Int, data: Intent) {
        val request = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertEquals("app.saylo.action.CONNECT", request.action)
        compose.runOnUiThread { shadowOf(compose.activity).receiveResult(request, resultCode, data) }
        compose.waitForIdle()
    }

    private fun sayLoIdentity(vararg permissions: String) = Intent()
        .putExtra("version", 1)
        .putExtra("username", DEMO_USERNAME)
        .putExtra("account_id", demoAccount("Tu").value)
        .putExtra("permissions", permissions)

    @Test
    fun `a bookmarked post is listed in the bookmarks`() {
        compose.onAllNodesWithContentDescription("Segnalibro")[0].performClick()
        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Segnalibri").performClick()

        compose.onAllNodesWithContentDescription("Segnalibro").assertCountEquals(1)
        screenshot("14-segnalibri")
    }

    @Test
    fun `a draft is kept for its account and never shown to another one`() {
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("Solo mio")
        waitForDraft(demoAccount("Tu"), "Solo mio")

        signInAs("Ada")
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithText("Solo mio").assertDoesNotExist()
        goBack()

        signInAs("Tu", DEMO_USERNAME)
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithText("Solo mio").assertIsDisplayed()
        compose.onNodeWithText("Pubblica").performClick()
        waitForPost("Solo mio")
        compose.waitUntil(10_000) {
            compose.waitForIdle()
            drafts.draftOf(demoAccount("Tu"), NEW_POST).isEmpty()
        }
    }

    private fun waitForDraft(account: AccountId, text: String) = compose.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        drafts.draftOf(account, NEW_POST).singleOrNull()?.text == text
    }

    private fun signInAs(name: String, username: String = name.lowercase()) {
        compose.runOnUiThread { accounts.save(SayLoAccount(username, demoAccount(name))) }
        compose.waitForIdle()
    }

    @Test
    fun `hidden posts and blocked people stay with their account`() {
        val post = PostRef(demoAccount("Bruno"), PublicPostId("0x" + "22".repeat(32)))
        runBlocking {
            muted.hide(post).getOrThrow()
            assertEquals(setOf(post), muted.muted().first().posts)

            signInAs("Ada")
            assertTrue(muted.muted().first().posts.isEmpty())

            signInAs("Tu", DEMO_USERNAME)
            assertEquals(setOf(post), muted.muted().first().posts)
        }
    }

    @Test
    fun `old posts go back online only if the user says so`() {
        network.nextQuestion = FeedQuestion.Lost(demoAccount("Tu"), posts = 3)
        writeAndPublish("Nuovo dopo tanto")
        compose.onNodeWithText("Rimettere online i vecchi post?").assertIsDisplayed()
        compose.onNodeWithText("3 tuoi post non sono più sulla rete. Se ne hai cancellato qualcuno da un altro telefono, tornerebbe visibile a tutti.").assertIsDisplayed()
        screenshot("43-vecchi-post")

        compose.onNodeWithText("Lasciali fuori").performClick()
        waitForPost("Nuovo dopo tanto")
        assertEquals(listOf(false), network.answers)
    }

    @Test
    fun `posts that the network lost stay on the phone and can go back online`() {
        writeAndPublish("Questo si perde")
        waitForPost("Questo si perde")
        network.loseOwnPosts()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Non è online: lo vedi solo tu, su questo telefono.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Questo si perde").assertIsDisplayed()
        screenshot("76-post-non-online")

        network.nextFailure = FeedPublishFailure.NoSpace
        compose.onAllNodesWithText("Pubblica di nuovo")[0].performClick()
        waitForPost("Ancora non online")
        screenshot("77-ancora-non-online")
        compose.onNodeWithText("OK").performClick()

        compose.onAllNodesWithText("Pubblica di nuovo")[0].performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Pubblica di nuovo").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Questo si perde").assertIsDisplayed()
    }

    @Test
    fun `a change that removes old posts can be refused`() {
        network.nextQuestion = FeedQuestion.Leaving(demoAccount("Tu"), posts = 1)
        compose.onAllNodesWithContentDescription("Mi piace")[0].performClick()
        waitForPost("Togliere vecchi post dalla rete?")
        compose.onNodeWithText("Annulla").performClick()
        compose.waitForIdle()

        assertTrue(network.answers.isEmpty())
        assertTrue(runBlocking { network.own().first() }.isEmpty())
    }

    @Test
    fun `whoever writes is told how many old posts leave`() {
        network.leavingPosts = 2
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("Uno in più")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

        waitForPost("Per fare spazio, i tuoi 2 post più vecchi usciranno dalla rete.")
        screenshot("44-post-che-escono")
    }

    @Test
    fun `a pasted text that is too long stays, says by how much, and is not published`() {
        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("a".repeat(1030))
        compose.onNodeWithText("Ci sono 6 caratteri di troppo. Accorcia il testo per continuare.").assertIsDisplayed()
        compose.onNodeWithText("Pubblica").assertIsNotEnabled()

        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextReplacement("a".repeat(1024))
        compose.onNodeWithText("Pubblica").assertIsEnabled()
    }

    @Test
    fun `a name that is too long is not saved`() {
        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Profilo").performClick()
        compose.onNodeWithText("Modifica profilo").performClick()
        compose.onNodeWithTag(PROFILE_NAME_FIELD_TAG).performTextInput("n".repeat(51))
        compose.onNodeWithText("C'è 1 carattere di troppo. Accorcia il testo per continuare.").assertExists()
        compose.onNodeWithText("Salva").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `with the setting on also the photos of followed people wait for a tap`() {
        val hash = demoAccount("photo of a friend")
        network.addPost("Ada", "Foto di Ada", PostMedia(PostMediaType.Image, PostMedia.uriOf(hash), 1200, 800))
        openWhatYouSee()
        compose.onNodeWithText("Scarica le foto solo al tocco").performClick()
        screenshot("45-foto-al-tocco")
        goBack()

        showNewPosts("Foto di Ada")
        compose.onAllNodesWithText("Immagine non ancora scaricata. Tocca per vederla.")[0].assertIsDisplayed()
        compose.onNodeWithContentDescription("Foto").assertDoesNotExist()
    }

    @Test
    fun `nothing is read for the alerts when nobody is signed in, and leaving removes them`() {
        startWorkManager()
        alertSettings.setOn(true)
        network.addPost("Dario", "Ciao @tu")
        lookForNews()
        assertEquals(1, alerts().size)

        compose.runOnUiThread { signOut() }
        compose.waitForIdle()
        assertTrue(alerts().isEmpty())
        val questions = network.asked.size
        lookForNews()
        assertEquals(questions, network.asked.size)
        assertTrue(alerts().isEmpty())
    }

    @Test
    fun `prepared photos that nothing needs are deleted, the others and the recent ones stay`() = runBlocking {
        val folder = File(compose.activity.filesDir, "media")
        val (kept, unused) = listOf("lake", "night").map { requireNotNull(mediaStorage.prepare(demoPhoto(it).toUri().toString()).getOrThrow().hash) }
        mediaStorage.deleteUnused(emptySet()).getOrThrow()
        assertEquals(setOf(kept.toString(), unused.toString()), folder.list().orEmpty().toSet())

        folder.listFiles().orEmpty().forEach { it.setLastModified(System.currentTimeMillis() - 2 * 3_600_000) }
        drafts.save(demoAccount("Tu"), NEW_POST, listOf(DraftPost("", listOf(PostMedia(PostMediaType.Image, PostMedia.uriOf(kept), 4, 3))))).getOrThrow()
        mediaCleaner.clean()
        assertEquals(setOf(kept.toString()), folder.list().orEmpty().toSet())
    }

    @Test
    fun `an image inside a feed is shown only when it is small`() {
        assertTrue(inlineImage(side = 128) is SuccessResult)
        assertTrue(inlineImage(side = 600) is ErrorResult)
    }

    private fun inlineImage(side: Int): ImageResult {
        val bytes = ByteArrayOutputStream().also { Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.WEBP_LOSSY, 50, it) }.toByteArray()
        val uri = "data:image/webp;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        val request = Coil.imageLoader(compose.activity).enqueue(ImageRequest.Builder(compose.activity).data(uri).build())
        compose.waitUntil(10_000) {
            compose.waitForIdle()
            request.job.isCompleted
        }

        return runBlocking { request.job.await() }
    }

    @Test
    fun `without the names the search says that something may be missing`() {
        network.areNamesHere.value = false
        compose.onNodeWithContentDescription("Cerca").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Primo post")

        waitForPost("Persone e post stanno ancora arrivando: può mancare qualcosa.")
        waitForPost("Buongiorno! Primo post di prova su XLo ☀️")
        compose.onNodeWithText("Nessun risultato.").assertDoesNotExist()
        screenshot("46-ricerca-incompleta")
    }

    @Test
    fun `a name in a post is not called unknown while the names are loading`() {
        val text = "Chiedi a @chiara"
        writeAndPublish(text)
        waitForPost(text)
        network.areNamesHere.value = false
        tapLink(text, "@chiara")

        assertEquals("I nomi utente stanno ancora arrivando. Riprova tra poco.", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a change that is not saved says so`() {
        network.cannotSave = true
        compose.onNodeWithContentDescription("Cerca").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("chi")
        compose.onNodeWithText("Segui").performClick()
        waitForToast("La modifica non è stata salvata. Riprova.")
    }

    @Test
    fun `a SayLo that does not open says so`() {
        canOpenSayLo = false
        compose.onNodeWithContentDescription("Messaggi").performClick()
        compose.onNodeWithText("Apri SayLo").performClick()
        waitForToast("Impossibile aprire SayLo. Aprila dalle app del telefono.")
    }

    @Test
    fun `a screen reader finds names and states, and the menu of a post is easy to touch`() {
        compose.onNodeWithContentDescription("Menu").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Profilo di Ada")[0].assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Opzioni del post")[0].assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)

        val like = compose.onAllNodesWithContentDescription("Mi piace")[0]
        like.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Non attivo")).performClick()
        compose.waitUntil(10_000) { runCatching { like.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Attivo")) }.isSuccess }
    }

    @Test
    fun `sharing and quoting the same post counts one person`() {
        val post = PostRef(demoAccount("Ada"), PublicPostId("0x" + "33".repeat(32)))
        val quotes = listOf("Bruno", "Bruno", "Chiara").mapIndexed { index, name ->
            PublicPost(PublicPostId("0x" + "4$index".repeat(32)), demoAccount(name), "cito", 1, replyTo = null, quote = post, media = emptyList())
        }
        val share = PostReaction(PostReactionKind.Share, demoAccount("Bruno"), post, 1)
        val context = PostUiContext(PublicFeeds(quotes, listOf(share)), bookmarked = emptySet(), Muted(emptySet(), emptySet()), downloaded = emptySet(), me = null)

        assertEquals(2, context.shareCount(post))
    }

    private fun publishWithPhoto(text: String): PostRef = runBlocking {
        val photo = mediaStorage.prepare(demoPhoto("lake").toUri().toString()).getOrThrow()
        val id = network.publish(listOf(PostDraft(text, replyTo = null, quote = null, media = listOf(photo)))).getOrThrow().single()

        PostRef(demoAccount("Tu"), id)
    }

    /** Taps the icon of the post in that [position] on the screen and returns what the other app would get. */
    private fun sendToAnotherApp(position: Int): Intent {
        compose.onAllNodesWithContentDescription("Invia a un'altra app")[position].performClick()
        var chooser: Intent? = null
        compose.waitUntil(10_000) { shadowOf(compose.activity).nextStartedActivity?.also { chooser = it } != null }

        assertEquals(Intent.ACTION_CHOOSER, chooser?.action)
        return requireNotNull(chooser?.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
    }

    // Images decode on background threads that Compose does not wait for.
    private fun waitForImages() {
        repeat(10) {
            Thread.sleep(100)
            compose.waitForIdle()
        }
    }

    private fun findForYou(text: String) = compose.onNodeWithTag(FOR_YOU_LIST_TAG).performScrollToNode(hasText(text))

    private fun openWhatYouSee() {
        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Cosa vedi").performClick()
        compose.waitForIdle()
    }

    private fun openProfile(term: String, name: String) {
        compose.onNodeWithContentDescription("Cerca").performClick()
        compose.onNode(hasSetTextAction()).performTextInput(term)
        compose.onAllNodesWithText(name)[0].performClick()
        compose.waitForIdle()
    }

    private fun demoProfile(name: String) = PublicProfile(name, bio = "", cover = 1, avatar = null, coverPhoto = mediaStorage.expired)

    private fun waitForGone(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
    }

    // Posts come from a thread that Compose does not wait for.
    private fun waitForPost(text: String) {
        compose.waitUntil(10_000) { runCatching { compose.onNodeWithText(text).assertIsDisplayed() }.isSuccess }
    }

    // A post that arrives while the list is open goes above it, without moving what is being read.
    private fun showNewPosts(text: String) {
        compose.waitForIdle()
        compose.onNodeWithTag(HOME_LIST_TAG).performScrollToNode(hasText(text))
    }

    private fun goBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    }

    private fun screenshot(name: String): Bitmap = compose.saveScreenshot(name)
}
