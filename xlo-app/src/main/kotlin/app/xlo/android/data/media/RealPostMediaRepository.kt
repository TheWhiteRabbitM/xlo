package app.xlo.android.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.net.toUri
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.domain.saylo.SayLoAvailability
import app.xlo.android.domain.saylo.SayLoGateway
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ipfs.multihash.Multihash
import io.novasama.substrate_sdk_android.extensions.fromHex
import io.novasama.substrate_sdk_android.wsrpc.executeAsync
import io.novasama.substrate_sdk_android.wsrpc.request.DeliveryType
import io.novasama.substrate_sdk_android.wsrpc.request.runtime.RuntimeRequest
import io.paritytech.polkadotapp.chains.multiNetwork.ChainRegistry
import io.paritytech.polkadotapp.chains.multiNetwork.KnownChains
import io.paritytech.polkadotapp.chains.multiNetwork.getSocket
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.tools_ipfs_api.Cid
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime

private const val FOLDER = "media"
private const val UPLOADED_PREFIX = "XloUploadedMedia:"
private const val MAX_SOURCE_BYTES = 50 * 1024 * 1024
private const val MAX_PIXELS = 16_000_000L
private const val JPEG_QUALITY = 92

// The only folder that other apps can be let into, see shared_files.xml.
private const val SHARED_FOLDER = "shared"

private val DOWNLOAD_TIMEOUT = 30.seconds

// A photo just prepared may not be in a draft yet.
private val UNUSED_FILE_AGE = 1.hours

// The network keeps a file for 201,600 blocks, a little more than 14 days. Until then SayLo answers that it is already stored.
private val UPLOAD_LIFETIME = 14.days + 8.hours

@Singleton
class RealPostMediaRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val gateway: SayLoGateway,
    private val chainRegistry: Lazy<ChainRegistry>,
    private val knownChains: KnownChains,
    private val preferences: Preferences,
    private val imageCompressor: ImageCompressor,
    private val gifCompressor: GifCompressor,
    private val currentTimeContext: CurrentTimeContext,
    private val dispatchers: CoroutineDispatchers,
) : PostMediaRepository {
    private val ownFiles by lazy { File(context.filesDir, FOLDER) }
    private val downloadedFiles by lazy { File(context.cacheDir, FOLDER) }

    override suspend fun canUpload(): Boolean = withContext(dispatchers.io) {
        val sayLo = gateway.availability()

        sayLo is SayLoAvailability.Ready && gateway.canStoreMedia(sayLo.sayLoPackage)
    }

    override suspend fun prepare(uri: String): Result<PostMedia> = withContext(dispatchers.computation) {
        runCancellableCatching {
            val source = read(uri)
            val isGif = GifReader.isGif(source)
            val image = if (isGif) gifCompressor.compress(source) else imageCompressor.photo(source)

            PostMedia(if (isGif) PostMediaType.Gif else PostMediaType.Image, PostMedia.uriOf(image.keep()), image.width, image.height)
        }
    }

    override suspend fun prepareAvatar(uri: String): Result<DataByteArray> = withContext(dispatchers.computation) {
        runCancellableCatching { imageCompressor.avatar(read(uri)).toDataByteArray() }
    }

    override suspend fun prepareCover(uri: String): Result<DataByteArray> = withContext(dispatchers.computation) {
        runCancellableCatching { imageCompressor.cover(read(uri)).keep() }
    }

    override suspend fun upload(hash: DataByteArray): Result<Unit> = withContext(dispatchers.io) {
        val sayLo = gateway.availability()

        when {
            wasUploaded(hash) -> Result.success(Unit)
            sayLo !is SayLoAvailability.Ready -> Result.failure(FeedPublishException(FeedPublishFailure.Unsupported))
            else -> runCancellableCatching { File(ownFiles, hash.toString()).readBytes() }
                .flatMap { gateway.storeMedia(sayLo.sayLoPackage, it) }
                .onSuccess { preferences.putLong(UPLOADED_PREFIX + hash, nowSeconds()) }
        }
    }

    override suspend fun fileOf(hash: DataByteArray): Result<File> = withContext(dispatchers.io) {
        savedFileOf(hash)?.let { Result.success(it) } ?: download(hash)
    }

    override suspend fun isOnPhone(hash: DataByteArray): Boolean = withContext(dispatchers.io) { savedFileOf(hash) != null }

    override suspend fun jpegOf(hash: DataByteArray): Result<File> = fileOf(hash).flatMap { file ->
        withContext(dispatchers.computation) {
            runCancellableCatching {
                val bitmap = checkNotNull(BitmapFactory.decodeFile(file.path)) { "Not an image XLo can read" }
                val jpeg = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }

                File(File(context.cacheDir, SHARED_FOLDER), "$hash.jpg").also { jpeg.toByteArray().saveTo(it) }
            }
        }
    }

    override suspend fun deleteUnused(needed: Set<DataByteArray>): Result<Unit> = withContext(dispatchers.io) {
        runCancellableCatching {
            val names = needed.map { it.toString() }.toSet()
            val newestDeleted = System.currentTimeMillis() - UNUSED_FILE_AGE.inWholeMilliseconds
            ownFiles.listFiles().orEmpty()
                .filter { it.name !in names && it.lastModified() < newestDeleted }
                .forEach { file -> if (file.delete()) preferences.removeField(UPLOADED_PREFIX + file.name) }
        }
    }

    private fun savedFileOf(hash: DataByteArray): File? =
        listOf(ownFiles, downloadedFiles).map { File(it, hash.toString()) }.firstOrNull { it.exists() }

    private suspend fun download(hash: DataByteArray): Result<File> = runCancellableCatching {
        val cid = Cid.buildCidV1(Cid.Codec.Raw, Multihash.Type.blake2b_256, hash.value).toString()
        val response = withTimeout(DOWNLOAD_TIMEOUT) {
            chainRegistry.get().getSocket(knownChains.bulletIn).executeAsync(
                request = RuntimeRequest(method = "bitswap_v1_get", params = listOf(cid)),
                deliveryType = DeliveryType.AT_MOST_ONCE,
            )
        }
        val bytes = checkNotNull(response.result as? String) { "The network has no such file: ${response.error?.message}" }.fromHex()

        check(bytes.blake2b256().contentEquals(hash.value)) { "The node sent another file" }
        check(bytes.size <= MAX_MEDIA_BYTES && bytes.hasReasonablePixels()) { "Not an image XLo can show" }

        File(downloadedFiles, hash.toString()).also { bytes.saveTo(it) }
    }

    private fun read(uri: String): ByteArray {
        val stream = checkNotNull(context.contentResolver.openInputStream(uri.toUri())) { "The file could not be opened" }

        return stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            generateSequence { input.read(buffer).takeIf { it >= 0 } }.forEach { count ->
                output.write(buffer, 0, count)
                check(output.size() <= MAX_SOURCE_BYTES) { "The file is too large" }
            }
            output.toByteArray()
        }
    }

    private fun CompressedImage.keep(): DataByteArray {
        val hash = bytes.blake2b256().toDataByteArray()
        bytes.saveTo(File(ownFiles, hash.toString()))

        return hash
    }

    private fun ByteArray.saveTo(file: File) {
        file.parentFile?.mkdirs()
        val unfinished = File(file.path + UUID.randomUUID())
        unfinished.writeBytes(this)
        check(unfinished.renameTo(file)) { "Rename failed" }
    }

    private fun wasUploaded(hash: DataByteArray): Boolean {
        return nowSeconds() - preferences.getLong(UPLOADED_PREFIX + hash, 0) < UPLOAD_LIFETIME.inWholeSeconds
    }

    @OptIn(ExperimentalTime::class)
    private fun nowSeconds(): Long = currentTimeContext.currentTime().epochSeconds
}

/** A tiny file can declare a huge image, which would take all the memory. */
internal fun ByteArray.hasReasonablePixels(): Boolean {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(this, 0, size, bounds)

    return bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth * bounds.outHeight.toLong() <= MAX_PIXELS
}
