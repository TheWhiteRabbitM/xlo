package app.xlo.android.data.media

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import androidx.core.graphics.scale
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_AVATAR_BYTES
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import javax.inject.Inject

// Each image takes a whole storage reservation however small it is, so there is nothing to gain from less.
private const val MAX_PHOTO_BYTES = 90_000

private val PHOTO_SIDES = listOf(1280, 1080, 800, 640, 480, 320)
private val COVER_SIDES = listOf(1500, 1280, 1080, 800, 640, 480)
private const val COVER_RATIO = 2.6f
private val PHOTO_QUALITIES = listOf(80, 65, 50)
private val AVATAR_SIDES = listOf(128, 96, 64)
private val AVATAR_QUALITIES = listOf(70, 50, 30, 15)

class CompressedImage(val bytes: ByteArray, val width: Int, val height: Int)

class ImageCompressor @Inject constructor() {
    // Drawing the photo again leaves behind everything else in the file, such as where it was taken.
    fun photo(source: ByteArray): CompressedImage {
        val original = decode(source, PHOTO_SIDES.first())

        return PHOTO_SIDES.firstNotNullOf { side -> original.fitInto(side).compressInto(MAX_PHOTO_BYTES, PHOTO_QUALITIES) }
    }

    /** The middle of the photo, as wide as the top of a profile. */
    fun cover(source: ByteArray): CompressedImage {
        val original = decode(source, maxSide = 2560)
        val width = minOf(original.width, (original.height * COVER_RATIO).toInt())
        val height = minOf(original.height, (original.width / COVER_RATIO).toInt().coerceAtLeast(1))
        val middle = Bitmap.createBitmap(original, (original.width - width) / 2, (original.height - height) / 2, width, height)

        return COVER_SIDES.firstNotNullOf { side -> middle.fitInto(side).compressInto(MAX_PHOTO_BYTES, PHOTO_QUALITIES) }
    }

    fun avatar(source: ByteArray): ByteArray {
        val original = decode(source, maxSide = 512)
        val side = minOf(original.width, original.height)
        val square = Bitmap.createBitmap(original, (original.width - side) / 2, (original.height - side) / 2, side, side)

        return AVATAR_SIDES.firstNotNullOf { square.scale(it, it).compressInto(MAX_AVATAR_BYTES, AVATAR_QUALITIES) }.bytes
    }

    private fun decode(source: ByteArray, maxSide: Int): Bitmap {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(source))) { decoder, info, _ ->
            val ratio = minOf(1f, maxSide / maxOf(info.size.width, info.size.height).toFloat())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize((info.size.width * ratio).toInt().coerceAtLeast(1), (info.size.height * ratio).toInt().coerceAtLeast(1))
        }
    }

    private fun Bitmap.compressInto(maxBytes: Int, qualities: List<Int>): CompressedImage? {
        return qualities.firstNotNullOfOrNull { quality -> toWebp(quality).takeIf { it.size <= maxBytes } }
            ?.let { CompressedImage(it, width, height) }
    }
}

internal fun Bitmap.fitInto(maxSide: Int): Bitmap {
    val ratio = maxSide / maxOf(width, height).toFloat()

    return if (ratio >= 1) this else scale((width * ratio).toInt().coerceAtLeast(1), (height * ratio).toInt().coerceAtLeast(1))
}

@Suppress("DEPRECATION")
internal fun Bitmap.toWebp(quality: Int): ByteArray {
    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
    val output = ByteArrayOutputStream()
    check(compress(format, quality, output)) { "The image could not be compressed" }

    return output.toByteArray()
}
