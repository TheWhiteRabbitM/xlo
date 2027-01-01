package app.xlo.android

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import app.xlo.android.domain.MAX_SHARED_CHARS
import app.xlo.android.domain.toSharedText
import app.xlo.android.presentation.common.compose.showToast
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.R as RCommon

/** Receives a text from another app and hands it to the XLo that may already be open. It has no screen. */
class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val text = intent.sharedTextOrNull()
        when {
            text == null -> showToast(RCommon.string.xlo_shared_text_none)
            text.length > MAX_SHARED_CHARS -> showToast(RCommon.string.xlo_shared_text_too_long)
            else -> startActivity(
                Intent(this, XloActivity::class.java)
                    .setAction(Intent.ACTION_SEND)
                    .putExtra(Intent.EXTRA_TEXT, text)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        finish()
    }
}

/** Null also when Android only repeats an old intent, as it does for an app opened again from the recent ones. */
fun Intent.sharedTextOrNull(): String? {
    val isRepeated = flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0

    // Another app decides what is in here, and reading something malformed throws.
    return if (action != Intent.ACTION_SEND || isRepeated) {
        null
    } else {
        runCatching { getCharSequenceExtra(Intent.EXTRA_TEXT)?.toSharedText() }.logFailure("Failed to read a shared text").getOrNull()
    }
}

/** XLo has its own way to write a post, so it is not among the other apps. */
fun Intent.withoutXlo(context: Context): Intent = putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, ShareActivity::class.java)))
