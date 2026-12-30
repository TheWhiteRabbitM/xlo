package app.xlo.android

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import app.xlo.android.di.SayLoGatewayModule
import app.xlo.android.domain.HomeTabsRepository
import app.xlo.android.domain.saylo.SayLoAccount
import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoGateway
import app.xlo.android.presentation.home.compose.FOR_YOU_LIST_TAG
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import javax.inject.Inject

/** The usernames are missing from the start, so the app is opened by the test itself. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "it-w411dp-h891dp-xhdpi", application = HiltTestApplication::class)
@HiltAndroidTest
@UninstallModules(SayLoGatewayModule::class)
class LateNamesTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @BindValue
    @JvmField
    val gateway: SayLoGateway = DemoSayLoGateway()

    @Inject
    lateinit var accounts: SayLoAccountRepository

    @Inject
    lateinit var network: DemoSocialNetwork

    @Inject
    lateinit var homeTabs: HomeTabsRepository

    @Test
    fun `the For you tab waits for the names, then lets the user try again`() {
        hilt.inject()
        accounts.save(SayLoAccount(DEMO_USERNAME, demoAccount("Tu")))
        network.areNamesHere.value = false
        homeTabs.selectForYou(true)

        ActivityScenario.launch(XloActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText("Riprova").assertDoesNotExist()

            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(41))
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Riprova").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Riprova").performClick()
            compose.waitForIdle()
            assertEquals(1, network.nameRetries)

            network.areNamesHere.value = true
            compose.waitUntil(10_000) { compose.onAllNodesWithTag(FOR_YOU_LIST_TAG).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
