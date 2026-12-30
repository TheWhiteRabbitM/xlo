package app.xlo.android.data.saylo

class TrustedSayLoApp(val packageName: String, val certificateSha256: String)

class TrustedSayLoApps(val apps: List<TrustedSayLoApp>)

private val PUBLIC_SAYLO = TrustedSayLoApp(
    packageName = "app.saylo.android",
    certificateSha256 = "81a674eafd836171611586202acb9a6819a68457fdb5238c97f123962d2cc3f3",
)

private val DEBUG_SAYLO = TrustedSayLoApp(
    packageName = "app.saylo.android.debug",
    certificateSha256 = "b54659f292c401adb265048a774189be9080239938be2ee27ae5c89b576045c0",
)

fun trustedSayLoApps(isDebugBuild: Boolean): TrustedSayLoApps {
    return TrustedSayLoApps(if (isDebugBuild) listOf(DEBUG_SAYLO, PUBLIC_SAYLO) else listOf(PUBLIC_SAYLO))
}
