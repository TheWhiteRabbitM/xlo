package app.xlo.android.data.saylo

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.size
import app.xlo.android.domain.saylo.SayLoAccount
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray

private const val SUPPORTED_VERSION = 1
private const val ACCOUNT_ID_BYTES = 32
private const val PUBLIC_FEED = "public_feed"

fun connectIntent(sayLoPackage: String): Intent = Intent("app.saylo.action.CONNECT")
    .setPackage(sayLoPackage)
    .putExtra("permissions", arrayOf(PUBLIC_FEED))

sealed interface SayLoConnectResult {
    data class Connected(val account: SayLoAccount, val canPublish: Boolean) : SayLoConnectResult

    data object Denied : SayLoConnectResult

    data object NotReady : SayLoConnectResult

    data object Unfinished : SayLoConnectResult
}

class ConnectSayLo : ActivityResultContract<String, SayLoConnectResult>() {
    override fun createIntent(context: Context, input: String): Intent = connectIntent(input)

    override fun parseResult(resultCode: Int, intent: Intent?): SayLoConnectResult {
        if (resultCode == Activity.RESULT_OK) {
            return intent?.toAccount()?.let { SayLoConnectResult.Connected(it, intent.allowsPublishing()) } ?: SayLoConnectResult.Unfinished
        }

        return when (intent?.getStringExtra("error")) {
            "denied" -> SayLoConnectResult.Denied
            "no_account" -> SayLoConnectResult.NotReady
            else -> SayLoConnectResult.Unfinished
        }
    }

    private fun Intent.allowsPublishing(): Boolean = getStringArrayExtra("permissions")?.contains(PUBLIC_FEED) == true

    private fun Intent.toAccount(): SayLoAccount? {
        val username = getStringExtra("username")?.takeIf { it.isNotBlank() } ?: return null
        val accountId = getByteArrayExtra("account_id")?.takeIf { it.size == ACCOUNT_ID_BYTES } ?: return null

        return if (getIntExtra("version", 0) == SUPPORTED_VERSION) SayLoAccount(username, accountId.toDataByteArray()) else null
    }
}
