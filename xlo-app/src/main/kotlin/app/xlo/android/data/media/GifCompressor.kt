package app.xlo.android.data.media

import android.graphics.Bitmap
import app.xlo.android.domain.GifTooLongException
import javax.inject.Inject

const val MAX_MEDIA_BYTES = 95_000

private class GifSize(val side: Int, val framesPerSecond: Int, val quality: Int)

private val SIZES = listOf(
    GifSize(side = 360, framesPerSecond = 12, quality = 50),
    GifSize(side = 300, framesPerSecond = 10, quality = 40),
    GifSize(side = 240, framesPerSecond = 10, quality = 30),
    GifSize(side = 200, framesPerSecond = 8, quality = 25),
    GifSize(side = 160, framesPerSecond = 6, quality = 20),
    GifSize(side = 120, framesPerSecond = 5, quality = 10),
)

class GifCompressor @Inject constructor() {
    /** A GIF that already fits only loses its metadata, a larger one becomes a smaller animated WebP. */
    fun compress(gif: ByteArray): CompressedImage {
        val reader = GifReader(gif)

        val clean = reader.withoutMetadata()

        return if (clean.size <= MAX_MEDIA_BYTES) {
            CompressedImage(clean, reader.width, reader.height)
        } else {
            SIZES.firstNotNullOfOrNull { reader.compressInto(it) } ?: throw GifTooLongException()
        }
    }

    private fun GifReader.compressInto(size: GifSize): CompressedImage? {
        val ratio = minOf(1f, size.side / maxOf(width, height).toFloat())
        val targetWidth = (width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (height * ratio).toInt().coerceAtLeast(1)
        val webp = AnimatedWebp(targetWidth, targetHeight)

        for (frame in frames().atMost(size.framesPerSecond)) {
            val bitmap = Bitmap.createBitmap(frame.pixels, width, height, Bitmap.Config.ARGB_8888).fitInto(size.side)
            webp.add(bitmap.toWebp(size.quality), frame.delayMillis)
            if (webp.size > MAX_MEDIA_BYTES) return null
        }

        return webp.toByteArray().takeIf { it.size <= MAX_MEDIA_BYTES }?.let { CompressedImage(it, targetWidth, targetHeight) }
    }

    // A skipped frame leaves its time to the one before it, so the animation keeps its speed.
    private fun Sequence<GifFrame>.atMost(framesPerSecond: Int): Sequence<GifFrame> = sequence {
        var shown: GifFrame? = null

        forEach { frame ->
            val current = shown
            shown = when {
                current == null -> frame
                current.delayMillis * framesPerSecond < 1000 -> GifFrame(current.pixels, current.delayMillis + frame.delayMillis)
                else -> frame.also { yield(current) }
            }
        }
        shown?.let { yield(it) }
    }
}
