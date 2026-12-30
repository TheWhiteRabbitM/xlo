package app.xlo.android.data.media

import android.content.Context
import android.net.Uri
import android.util.Base64
import app.xlo.android.domain.PostMediaRepository
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageDecoderDecoder
import coil.decode.ImageSource
import coil.decode.VideoFrameDecoder
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import okio.Buffer

private const val INLINE_PREFIX = "data:image/webp;base64,"

/** Address of an image that is carried by the address itself. */
fun DataByteArray.toInlineImageUri(): String = INLINE_PREFIX + Base64.encodeToString(value, Base64.NO_WRAP)

fun xloImageLoader(context: Context, postMediaRepository: PostMediaRepository): ImageLoader {
    return ImageLoader.Builder(context)
        .components {
            add(PostMediaFetcher.Factory(postMediaRepository))
            add(InlineImageFetcher.Factory())
            add(ImageDecoderDecoder.Factory())
            add(VideoFrameDecoder.Factory())
        }
        .build()
}

private class PostMediaFetcher(
    private val hash: DataByteArray,
    private val repository: PostMediaRepository,
    private val context: Context,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val file = repository.fileOf(hash).getOrElse { throw it }

        return SourceResult(ImageSource(Buffer().write(file.readBytes()), context), mimeType = null, DataSource.DISK)
    }

    class Factory(private val repository: PostMediaRepository) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            return PostMedia.hashOf(data.toString())?.let { PostMediaFetcher(it, repository, options.context) }
        }
    }
}

private class InlineImageFetcher(private val encoded: String, private val context: Context) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        check(bytes.hasReasonablePixels()) { "Not an image XLo can show" }

        return SourceResult(ImageSource(Buffer().write(bytes), context), mimeType = null, DataSource.MEMORY)
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val address = data.toString()

            return if (address.startsWith(INLINE_PREFIX)) InlineImageFetcher(address.removePrefix(INLINE_PREFIX), options.context) else null
        }
    }
}
