package app.xlo.android.presentation.common.compose

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.xlo.android.presentation.common.SaveFailures
import io.paritytech.polkadotapp.design.utils.collectAsEffect
import io.paritytech.polkadotapp.common.R as RCommon

fun Context.showToast(@StringRes text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

@Composable
fun SaveFailuresEffect(saveFailures: SaveFailures) {
    val context = LocalContext.current
    saveFailures.events.collectAsEffect { _, _ -> context.showToast(RCommon.string.xlo_save_failed) }
}
