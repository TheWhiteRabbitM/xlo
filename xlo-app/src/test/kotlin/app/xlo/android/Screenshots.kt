package app.xlo.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import java.io.File

// captureToImage() waits for a hardware frame that never comes under Robolectric, so the view draws itself.
internal fun AndroidComposeTestRule<ActivityScenarioRule<XloActivity>, XloActivity>.saveScreenshot(name: String): Bitmap {
    waitForIdle()
    return runOnUiThread {
        val view = activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        // Sheets and dialogs are windows of their own, above the one of the activity.
        WindowInspector.getGlobalWindowViews().forEach { it.draw(Canvas(bitmap)) }
        saveBitmap(bitmap, name)
        bitmap
    }
}

internal fun saveBitmap(bitmap: Bitmap, name: String) {
    val file = File(System.getProperty("xlo.screenshots"), "$name.png").apply { parentFile?.mkdirs() }
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
