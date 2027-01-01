package app.xlo.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.domain.MAX_SHARED_CHARS
import app.xlo.android.domain.SharedTextInbox
import app.xlo.android.presentation.navigation.XloNavHost
import dagger.hilt.android.AndroidEntryPoint
import io.paritytech.polkadotapp.design.components.surface.PolkadotSurface
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import javax.inject.Inject

@AndroidEntryPoint
class XloActivity : AppCompatActivity() {
    @Inject
    lateinit var sharedTexts: SharedTextInbox

    private var isNotificationsAsked by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            isNotificationsAsked = intent.asksForNotifications()
            takeSharedText(intent)
        }

        setContent {
            val sharedText by sharedTexts.waiting.collectAsStateWithLifecycle()

            PolkadotTheme {
                PolkadotSurface(
                    modifier = Modifier.fillMaxSize(),
                    color = PolkadotTheme.colors.bg.surface.main,
                ) {
                    XloNavHost(isNotificationsAsked, onNotificationsOpened = { isNotificationsAsked = false }, sharedText, onSharedTextOpened = sharedTexts::clear)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.asksForNotifications()) isNotificationsAsked = true
        takeSharedText(intent)
    }

    private fun takeSharedText(intent: Intent) {
        intent.sharedTextOrNull()?.takeIf { it.length <= MAX_SHARED_CHARS }?.let(sharedTexts::put)
    }

    private fun Intent.asksForNotifications(): Boolean = runCatching { getBooleanExtra(OPEN_NOTIFICATIONS, false) }.getOrDefault(false)

    companion object {
        const val OPEN_NOTIFICATIONS = "openNotifications"
    }
}
