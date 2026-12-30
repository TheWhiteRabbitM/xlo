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
import app.xlo.android.presentation.navigation.XloNavHost
import dagger.hilt.android.AndroidEntryPoint
import io.paritytech.polkadotapp.design.components.surface.PolkadotSurface
import io.paritytech.polkadotapp.design.theme.PolkadotTheme

@AndroidEntryPoint
class XloActivity : AppCompatActivity() {
    private var isNotificationsAsked by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) isNotificationsAsked = intent.asksForNotifications()

        setContent {
            PolkadotTheme {
                PolkadotSurface(
                    modifier = Modifier.fillMaxSize(),
                    color = PolkadotTheme.colors.bg.surface.main,
                ) {
                    XloNavHost(isNotificationsAsked, onNotificationsOpened = { isNotificationsAsked = false })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.asksForNotifications()) isNotificationsAsked = true
    }

    private fun Intent.asksForNotifications(): Boolean = getBooleanExtra(OPEN_NOTIFICATIONS, false)

    companion object {
        const val OPEN_NOTIFICATIONS = "openNotifications"
    }
}
