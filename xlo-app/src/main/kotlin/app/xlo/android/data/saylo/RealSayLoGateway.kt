package app.xlo.android.data.saylo

import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.core.net.toUri
import app.xlo.android.domain.saylo.SayLoAvailability
import app.xlo.android.domain.saylo.SayLoGateway
import dagger.hilt.android.qualifiers.ApplicationContext
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.sha256
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import javax.inject.Inject

class RealSayLoGateway @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val trustedApps: TrustedSayLoApps,
) : SayLoGateway {
    override fun availability(): SayLoAvailability {
        val found = trustedApps.apps.map(::availabilityOf)

        return found.firstOrNull { it is SayLoAvailability.Ready }
            ?: found.firstOrNull { it != SayLoAvailability.NotInstalled }
            ?: SayLoAvailability.NotInstalled
    }

    override fun isStillConnected(sayLoPackage: String): Boolean? = runCatching {
        context.contentResolver
            .call("content://$sayLoPackage.connect".toUri(), STATUS_METHOD, null, null)
            ?.takeIf { it.containsKey(STATUS_CONNECTED) }
            ?.getBoolean(STATUS_CONNECTED)
    }
        .logFailure("SayLo did not answer")
        .getOrNull()

    override fun publishFeed(sayLoPackage: String, feed: ByteArray, current: ByteArray?, photo: ByteArray): Result<Unit> = runCatching {
        val request = Bundle().apply {
            putByteArray("feed", feed)
            if (current != null) putByteArray("based_on", current.blake2b256())
            putByteArray("profile_photo", photo)
        }
        val answer = context.contentResolver.call("content://$sayLoPackage.connect".toUri(), PUBLISH_METHOD, null, request)

        when {
            answer == null -> throw FeedPublishException(FeedPublishFailure.Unsupported)
            !answer.getBoolean("published") -> throw FeedPublishException(failureOf(answer.getString("error")))
        }
    }

    // A SayLo that knows the method refuses an empty file, an older one does not answer at all.
    override fun canStoreMedia(sayLoPackage: String): Boolean = runCatching { callStoreMedia(sayLoPackage, ByteArray(0)) != null }
        .getOrDefault(false)

    override fun storeMedia(sayLoPackage: String, media: ByteArray): Result<Unit> = runCatching {
        val answer = callStoreMedia(sayLoPackage, media)

        when {
            answer == null -> throw FeedPublishException(FeedPublishFailure.MediaUnsupported)
            !answer.getBoolean("stored") -> throw FeedPublishException(mediaFailureOf(answer.getString("error")), answer.mediaErrorDetail())
            !answer.getByteArray("hash").contentEquals(media.blake2b256()) -> throw FeedPublishException(FeedPublishFailure.MediaNotStored, "wrong hash")
        }
    }

    private fun callStoreMedia(sayLoPackage: String, media: ByteArray): Bundle? {
        val request = Bundle().apply { putByteArray("media", media) }

        return context.contentResolver.call("content://$sayLoPackage.connect".toUri(), STORE_MEDIA_METHOD, null, request)
    }

    // An older SayLo gives no detail.
    private fun Bundle.mediaErrorDetail(): String = listOfNotNull(getString("error"), getString("detail")).joinToString(" - ").take(MAX_DETAIL_CHARS)

    private fun mediaFailureOf(error: String?): FeedPublishFailure = when (error) {
        "not_allowed" -> FeedPublishFailure.NotAllowed
        "locked" -> FeedPublishFailure.Locked
        "no_space" -> FeedPublishFailure.NoMediaSpace
        "too_often" -> FeedPublishFailure.TooOften
        else -> FeedPublishFailure.MediaNotStored
    }

    override fun open(sayLoPackage: String): Boolean = runCatching {
        context.startActivity(checkNotNull(context.packageManager.getLaunchIntentForPackage(sayLoPackage)) { "It has no screen to open" })
    }
        .logFailure("SayLo could not be opened")
        .isSuccess

    private fun failureOf(error: String?): FeedPublishFailure = when (error) {
        "not_allowed" -> FeedPublishFailure.NotAllowed
        "locked" -> FeedPublishFailure.Locked
        "conflict" -> FeedPublishFailure.Conflict
        "no_space" -> FeedPublishFailure.NoSpace
        "no_allowance" -> FeedPublishFailure.NoAllowance
        "too_often" -> FeedPublishFailure.TooOften
        "offline" -> FeedPublishFailure.Offline
        else -> FeedPublishFailure.Unknown
    }

    private fun availabilityOf(app: TrustedSayLoApp): SayLoAvailability {
        val certificate = certificateOf(app.packageName).getOrElse { return SayLoAvailability.NotInstalled }

        return when {
            certificate != app.certificateSha256 -> SayLoAvailability.NotGenuine
            connectIntent(app.packageName).resolveActivity(context.packageManager) == null -> SayLoAvailability.Outdated
            else -> SayLoAvailability.Ready(app.packageName)
        }
    }

    private fun certificateOf(packageName: String): Result<String?> = runCatching {
        val signers = context.packageManager
            .getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            .signingInfo?.apkContentsSigners

        signers?.singleOrNull()?.toByteArray()?.sha256()?.toHexString(withPrefix = false)
    }

    private companion object {
        const val MAX_DETAIL_CHARS = 240
        const val STATUS_METHOD = "status"
        const val STORE_MEDIA_METHOD = "store_media"
        const val PUBLISH_METHOD = "publish_feed"
        const val STATUS_CONNECTED = "connected"
    }
}
