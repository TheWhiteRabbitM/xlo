package app.xlo.android.data.media

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.core.graphics.drawable.toDrawable
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.domain.articles.ArticlePicture
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageDecoderDecoder
import coil.decode.ImageSource
import coil.decode.VideoFrameDecoder
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import okio.Buffer
import java.io.File

private const val INLINE_PREFIX = "data:image/webp;base64,"

// XLo writes at most 128: a feed that carries more was made to slow down who reads it.
private const val MAX_INLINE_SIDE = 512

/** Address of an image that is carried by the address itself. */
fun DataByteArray.toInlineImageUri(): String = INLINE_PREFIX + Base64.encodeToString(value, Base64.NO_WRAP)

fun xloImageLoader(context: Context, postMediaRepository: PostMediaRepository): ImageLoader {
    return ImageLoader.Builder(context)
        .components {
            add(PostMediaFetcher.Factory(PostMedia.Companion::hashOf, postMediaRepository::fileOf))
            add(PostMediaFetcher.Factory(ArticlePicture::hashOf, postMediaRepository::articlePictureOf))
            add(InlineImageFetcher.Factory())
            add(ImageDecoderDecoder.Factory())
            add(VideoFrameDecoder.Factory())
        }
        .build()
}

private class PostMediaFetcher(
    private val hash: DataByteArray,
    private val fileOf: suspend (DataByteArray) -> Result<File>,
    private val context: Context,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val file = fileOf(hash).getOrElse { throw it }

        return SourceResult(ImageSource(Buffer().write(file.readBytes()), context), mimeType = null, DataSource.DISK)
    }

    class Factory(
        private val hashOf: (String) -> DataByteArray?,
        private val fileOf: suspend (DataByteArray) -> Result<File>,
    ) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            return hashOf(data.toString())?.let { PostMediaFetcher(it, fileOf, options.context) }
        }
    }
}

private class InlineImageFetcher(private val encoded: String, private val context: Context) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        check(bounds.outWidth in 1..MAX_INLINE_SIDE && bounds.outHeight in 1..MAX_INLINE_SIDE) { "Not an image XLo can show" }
        // Of an animation this reads only the first frame.
        val bitmap = checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "Not an image XLo can show" }
        return DrawableResult(bitmap.toDrawable(context.resources), isSampled = false, DataSource.MEMORY)
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val address = data.toString()

            return if (address.startsWith(INLINE_PREFIX)) InlineImageFetcher(address.removePrefix(INLINE_PREFIX), options.context) else null
        }
    }
}
