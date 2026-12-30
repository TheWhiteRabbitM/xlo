package app.xlo.android

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow

internal fun installApp(context: Context, packageName: String, certificate: ByteArray, canConnect: Boolean) {
    val packages = shadowOf(context.packageManager)
    val signing = Shadow.newInstanceOf(SigningInfo::class.java)
    shadowOf(signing).setSignatures(arrayOf(Signature(certificate)))
    packages.installPackage(
        PackageInfo().apply {
            this.packageName = packageName
            applicationInfo = ApplicationInfo().apply { this.packageName = packageName }
            signingInfo = signing
        }
    )
    if (canConnect) {
        val activity = ComponentName(packageName, "$packageName.Connect")
        packages.addActivityIfNotPresent(activity)
        packages.addIntentFilterForActivity(
            activity,
            IntentFilter("app.saylo.action.CONNECT").apply { addCategory(Intent.CATEGORY_DEFAULT) },
        )
    }
}
