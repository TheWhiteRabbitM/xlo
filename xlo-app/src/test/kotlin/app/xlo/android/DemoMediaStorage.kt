package app.xlo.android

import app.xlo.android.data.media.RealPostMediaRepository
import app.xlo.android.domain.PostMediaRepository
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Prepares the files like the app does, but sends them nowhere. */
@Singleton
class DemoMediaStorage @Inject constructor(private val real: RealPostMediaRepository) : PostMediaRepository by real {
    val expired = demoAccount("expired photo")
    val uploaded = mutableListOf<DataByteArray>()
    val opened = mutableListOf<DataByteArray>()

    var isAvailable = true
    var uploadError: FeedPublishException? = null

    override suspend fun canUpload() = isAvailable

    override suspend fun fileOf(hash: DataByteArray): Result<File> =
        if (hash == expired) Result.failure(IllegalStateException("Expired")) else real.fileOf(hash)

    override suspend fun jpegOf(hash: DataByteArray): Result<File> {
        opened += hash
        return if (hash == expired) Result.failure(IllegalStateException("Expired")) else real.jpegOf(hash)
    }

    override suspend fun upload(hash: DataByteArray): Result<Unit> = uploadError?.let { Result.failure(it) } ?: Result.success(Unit).also { uploaded += hash }
}
