package app.xlo.android

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import app.xlo.android.data.saylo.RealSayLoGateway
import app.xlo.android.data.saylo.TrustedSayLoApp
import app.xlo.android.data.saylo.TrustedSayLoApps
import app.xlo.android.data.saylo.trustedSayLoApps
import app.xlo.android.di.TrustedSayLoModule
import app.xlo.android.presentation.home.compose.MENU_AVATAR_TAG
import app.xlo.android.presentation.writePost.compose.WRITE_POST_FIELD_TAG
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.common.utils.sha256
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SAYLO = "app.saylo.test"
private val GENUINE = byteArrayOf(1, 2, 3)

@HiltAndroidTest
@UninstallModules(TrustedSayLoModule::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w411dp-h891dp-xhdpi", application = HiltTestApplication::class)
class SignInWithSayLoTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<XloActivity>()

    @BindValue
    @JvmField
    val trusted = TrustedSayLoApps(listOf(TrustedSayLoApp(SAYLO, GENUINE.sha256().toHexString(withPrefix = false))))

    @Test
    fun `allowing it shows the SayLo name everywhere, and leaving takes it away`() {
        installSayLo()
        openSignIn()
        compose.saveScreenshot("15-accedi")

        tapSignIn()
        val request = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertEquals("app.saylo.action.CONNECT", request.action)
        assertEquals(SAYLO, request.`package`)
        assertEquals(listOf("public_feed"), request.getStringArrayExtra("permissions")?.toList())
        answer(request, Activity.RESULT_OK, identity())
        compose.saveScreenshot("16-collegato")

        compose.onNodeWithContentDescription("Nuovo post").performClick()
        compose.onNodeWithTag(WRITE_POST_FIELD_TAG).performTextInput("Ciao da SayLo")
        compose.onNodeWithText("Pubblica").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("@alice.01 · ora").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("@alice.01 · ora").assertIsDisplayed()
        compose.saveScreenshot("17-post-con-nome")

        compose.onNodeWithTag(MENU_AVATAR_TAG).performClick()
        compose.onNodeWithText("Account SayLo").performClick()
        compose.onNodeWithText("Esci").performClick()
        compose.onNodeWithText("Accedi").assertIsDisplayed()
        compose.onNodeWithText("@alice.01").assertDoesNotExist()
    }

    @Test
    fun `every refusal is explained`() {
        installSayLo()

        tapSignIn()
        answer(startedRequest(), Activity.RESULT_CANCELED, Intent().putExtra("error", "denied"))
        compose.onNodeWithText("Non hai dato il permesso, quindi XLo non ha ricevuto niente.").assertIsDisplayed()

        tapSignIn()
        answer(startedRequest(), Activity.RESULT_CANCELED, Intent().putExtra("error", "no_account"))
        compose.onNodeWithText("SayLo non è pronta. Aprila, poi riprova.").assertIsDisplayed()

        tapSignIn()
        answer(startedRequest(), Activity.RESULT_CANCELED, data = null)
        compose.onNodeWithText("Il collegamento non è stato completato. Riprova.").assertIsDisplayed()

        tapSignIn()
        answer(startedRequest(), Activity.RESULT_OK, identity().putExtra("account_id", ByteArray(5)))
        compose.onNodeWithText("Il collegamento non è stato completato. Riprova.").assertIsDisplayed()
    }

    @Test
    fun `without SayLo nothing is started`() {
        tapSignIn()

        compose.onNodeWithText("SayLo non è installata su questo telefono.").assertIsDisplayed()
        assertNull(shadowOf(compose.activity).nextStartedActivityForResult)
    }

    @Test
    fun `an app that only borrows SayLo's name is never asked`() {
        installSayLo(certificate = byteArrayOf(9))
        tapSignIn()

        compose.onNodeWithText("L'app SayLo su questo telefono non è quella originale, quindi XLo non l'ha aperta.").assertIsDisplayed()
        assertNull(shadowOf(compose.activity).nextStartedActivityForResult)
    }

    @Test
    fun `a SayLo without the feature asks for an update`() {
        installSayLo(canConnect = false)
        tapSignIn()

        compose.onNodeWithText("Questa versione di SayLo non sa ancora collegare altre app. Aggiorna SayLo e riprova.").assertIsDisplayed()
        assertNull(shadowOf(compose.activity).nextStartedActivityForResult)
    }

    @Test
    fun `disconnecting in SayLo signs out at the next start, no answer does not`() {
        installSayLo()
        tapSignIn()
        answer(startedRequest(), Activity.RESULT_OK, identity())

        restart()
        compose.onNodeWithContentDescription("Nuovo post").assertIsDisplayed()

        FakeStatusProvider.connected = true
        Robolectric.buildContentProvider(FakeStatusProvider::class.java).create("$SAYLO.connect")
        restart()
        compose.onNodeWithContentDescription("Nuovo post").assertIsDisplayed()

        FakeStatusProvider.connected = false
        restart()
        compose.onNodeWithText("XLo non è più collegata a SayLo, quindi sei uscito dall'account.").assertIsDisplayed()
    }

    @Test
    fun `SayLo gets the feed and its refusals reach the user`() {
        installSayLo()
        Robolectric.buildContentProvider(FakeStatusProvider::class.java).create("$SAYLO.connect")
        val gateway = RealSayLoGateway(compose.activity, trusted)

        FakeStatusProvider.publishError = null
        assertTrue(gateway.publishFeed(SAYLO, byteArrayOf(1, 2), current = byteArrayOf(3), photo = byteArrayOf(4)).isSuccess)
        assertArrayEquals(byteArrayOf(4), FakeStatusProvider.lastRequest?.getByteArray("profile_photo"))
        assertArrayEquals(byteArrayOf(1, 2), FakeStatusProvider.lastRequest?.getByteArray("feed"))
        assertArrayEquals(byteArrayOf(3).blake2b256(), FakeStatusProvider.lastRequest?.getByteArray("based_on"))

        FakeStatusProvider.publishError = "no_space"
        val refused = gateway.publishFeed(SAYLO, byteArrayOf(1), current = null, photo = ByteArray(0)).exceptionOrNull()
        assertEquals(FeedPublishFailure.NoSpace, (refused as FeedPublishException).failure)
        assertEquals(false, FakeStatusProvider.lastRequest?.containsKey("based_on"))

        FakeStatusProvider.publishError = "no_allowance"
        val notAllowed = gateway.publishFeed(SAYLO, byteArrayOf(1), current = null, photo = ByteArray(0)).exceptionOrNull()
        assertEquals(FeedPublishFailure.NoAllowance, (notAllowed as FeedPublishException).failure)
    }

    @Test
    fun `SayLo stores the files, an older one is recognised without sending any`() {
        installSayLo()
        Robolectric.buildContentProvider(FakeStatusProvider::class.java).create("$SAYLO.connect")
        val gateway = RealSayLoGateway(compose.activity, trusted)
        val photo = byteArrayOf(5, 6, 7)

        FakeStatusProvider.storesMedia = false
        assertEquals(false, gateway.canStoreMedia(SAYLO))

        FakeStatusProvider.storesMedia = true
        assertEquals(true, gateway.canStoreMedia(SAYLO))
        assertTrue(gateway.storeMedia(SAYLO, photo).isSuccess)

        FakeStatusProvider.mediaError = "no_space"
        val refused = gateway.storeMedia(SAYLO, photo).exceptionOrNull()
        FakeStatusProvider.mediaError = null
        assertEquals(FeedPublishFailure.NoMediaSpace, (refused as FeedPublishException).failure)
    }

    @Test
    fun `the reason given by SayLo reaches the user`() {
        installSayLo()
        Robolectric.buildContentProvider(FakeStatusProvider::class.java).create("$SAYLO.connect")
        val gateway = RealSayLoGateway(compose.activity, trusted)
        FakeStatusProvider.storesMedia = true

        FakeStatusProvider.mediaError = "offline"
        val withoutDetail = gateway.storeMedia(SAYLO, byteArrayOf(1)).exceptionOrNull() as FeedPublishException
        FakeStatusProvider.mediaDetail = "claim: timed out"
        val withDetail = gateway.storeMedia(SAYLO, byteArrayOf(1)).exceptionOrNull() as FeedPublishException
        FakeStatusProvider.mediaError = null
        FakeStatusProvider.mediaDetail = null
        FakeStatusProvider.storesMedia = false
        val tooOld = gateway.storeMedia(SAYLO, byteArrayOf(1)).exceptionOrNull() as FeedPublishException

        assertEquals("offline", withoutDetail.detail)
        assertEquals("offline - claim: timed out", withDetail.detail)
        assertEquals(FeedPublishFailure.MediaUnsupported, tooOld.failure)
    }

    @Test
    fun `a release build trusts only the public SayLo`() {
        val release = trustedSayLoApps(isDebugBuild = false).apps

        assertEquals(listOf("app.saylo.android"), release.map { it.packageName })
        assertEquals("81a674eafd836171611586202acb9a6819a68457fdb5238c97f123962d2cc3f3", release.single().certificateSha256)
    }

    @Test
    fun `a debug build trusts only the debug SayLo`() {
        assertEquals(listOf("app.saylo.android.debug"), trustedSayLoApps(isDebugBuild = true).apps.map { it.packageName })
    }

    private fun installSayLo(certificate: ByteArray = GENUINE, canConnect: Boolean = true) {
        installApp(compose.activity, SAYLO, certificate, canConnect)
    }

    private fun tapSignIn() {
        openSignIn()
        compose.onNodeWithText("Accedi con SayLo").performClick()
        waitForBackgroundCheck()
    }

    private fun openSignIn() {
        if (compose.onAllNodesWithText("Accedi con SayLo").fetchSemanticsNodes().isEmpty()) compose.onNodeWithText("Accedi").performClick()
        compose.waitForIdle()
    }

    private fun startedRequest(): Intent = shadowOf(compose.activity).nextStartedActivityForResult.intent

    private fun answer(request: Intent, resultCode: Int, data: Intent?) {
        compose.runOnUiThread { shadowOf(compose.activity).receiveResult(request, resultCode, data) }
        compose.waitForIdle()
    }

    private fun restart() {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForBackgroundCheck()
    }

    // SayLo is looked up on a background thread that Compose does not wait for.
    private fun waitForBackgroundCheck() {
        repeat(5) {
            Thread.sleep(50)
            compose.waitForIdle()
        }
    }

    private fun identity() = Intent()
        .putExtra("version", 1)
        .putExtra("username", "alice.01")
        .putExtra("account_id", ByteArray(32) { 7 })
}

class FakeStatusProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        return when (method) {
            "status" -> Bundle().apply { putBoolean("connected", connected) }
            "publish_feed" -> {
                lastRequest = extras
                Bundle().apply {
                    putBoolean("published", publishError == null)
                    putString("error", publishError)
                }
            }
            "store_media" -> if (storesMedia) storeMedia(requireNotNull(extras?.getByteArray("media"))) else null
            else -> null
        }
    }

    private fun storeMedia(media: ByteArray): Bundle {
        val error = if (media.isEmpty()) "invalid" else mediaError

        return Bundle().apply {
            putBoolean("stored", error == null)
            putString("error", error)
            putString("detail", mediaDetail)
            if (error == null) putByteArray("hash", media.blake2b256())
        }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        var connected = true
        var publishError: String? = null
        var storesMedia = false
        var mediaError: String? = null
        var mediaDetail: String? = null
        var lastRequest: Bundle? = null
    }
}
