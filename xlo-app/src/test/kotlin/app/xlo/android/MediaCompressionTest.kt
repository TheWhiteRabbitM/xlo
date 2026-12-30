package app.xlo.android

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import app.xlo.android.data.media.GifCompressor
import app.xlo.android.data.media.GifReader
import app.xlo.android.data.media.ImageCompressor
import app.xlo.android.data.media.MAX_MEDIA_BYTES
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_AVATAR_BYTES
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class MediaCompressionTest {
    @Test
    fun `the frames of a gif are those another program sees`() {
        assertSameFrame("large.gif", index = 17, expected = "large-frame17.png")
        assertSameFrame("small.gif", index = 2, expected = "small-frame2.png")
        assertEquals(listOf(100, 200, 300, 400), GifReader(resource("small.gif")).frames().map { it.delayMillis }.toList())
    }

    @Test
    fun `a gif that fits keeps every frame and loses its comments`() {
        val gif = resource("small.gif")
        val comment = byteArrayOf(0x21, 0xFE.toByte(), 11) + "SECRET-HOME".toByteArray() + 0
        val firstBlock = 13 + (2 shl (gif[10].toInt() and 7)) * 3
        val commented = gif.copyOf(firstBlock) + comment + gif.copyOfRange(firstBlock, gif.size) + "SECRET-HOME".toByteArray()
        assertTrue(commented.contains("SECRET-HOME"))

        val prepared = GifCompressor().compress(commented)

        assertFalse(prepared.bytes.contains("SECRET"))
        assertTrue(prepared.bytes.contains("NETSCAPE2.0"))
        assertEquals(64 to 48, prepared.width to prepared.height)
        val before = GifReader(gif).frames().toList()
        val after = GifReader(prepared.bytes).frames().toList()
        assertEquals(before.map { it.delayMillis }, after.map { it.delayMillis })
        before.zip(after).forEach { (old, new) -> assertArrayEquals(old.pixels, new.pixels) }
    }

    @Test
    fun `the place and the phone a photo was taken with never leave this phone`() {
        val photo = resource("photo-with-place.jpg")
        assertTrue(photo.contains("SECRET-HOME") && photo.contains("Exif"))

        listOf(ImageCompressor().photo(photo).bytes, ImageCompressor().cover(photo).bytes, ImageCompressor().avatar(photo)).forEach { prepared ->
            assertFalse(prepared.contains("SECRET"))
            assertTrue("${prepared.chunks()}", listOf("VP8 ", "VP8L", "VP8X", "ALPH", "ICCP").containsAll(prepared.chunks()))
        }
    }

    @Test
    fun `a gif that is too large becomes a smaller animation of the same length`() {
        val gif = resource("large.gif")
        val prepared = GifCompressor().compress(gif)
        File(System.getProperty("xlo.screenshots"), "large.webp").apply { parentFile?.mkdirs() }.writeBytes(prepared.bytes)

        assertTrue(gif.size > MAX_MEDIA_BYTES)
        assertTrue(prepared.bytes.size <= MAX_MEDIA_BYTES)
        assertEquals("WEBP", String(prepared.bytes, 8, 4))
        val durations = frameDurations(prepared.bytes)
        assertTrue(durations.size > 5)
        assertEquals(20 * 80, durations.sum())
    }

    @Test
    fun `a truncated or broken gif does not hang`() {
        val gif = resource("large.gif")

        assertTrue(GifReader(gif.copyOf(gif.size / 3)).frames().count() > 0)
        assertTrue(runCatching { GifReader(ByteArray(40)) }.isFailure)
    }

    @Test
    fun `a cover is the wide middle of the photo`() {
        val wide = ImageCompressor().cover(noisyPhoto(2400, 1600))
        val tall = ImageCompressor().cover(noisyPhoto(900, 1600))

        listOf(wide, tall).forEach { cover ->
            assertEquals(2.6f, cover.width / cover.height.toFloat(), 0.05f)
            assertTrue(cover.bytes.size <= MAX_MEDIA_BYTES)
        }
    }

    @Test
    fun `a large photo is made to fit and keeps its shape`() {
        val prepared = ImageCompressor().photo(noisyPhoto(2400, 1600))

        assertTrue(prepared.bytes.size <= 90_000)
        assertEquals(1.5f, prepared.width / prepared.height.toFloat(), 0.02f)
        val decoded = BitmapFactory.decodeByteArray(prepared.bytes, 0, prepared.bytes.size)
        assertEquals(prepared.width to prepared.height, decoded.width to decoded.height)
    }

    @Test
    fun `an avatar is square and small enough for the profile`() {
        val avatar = ImageCompressor().avatar(noisyPhoto(900, 500))
        val decoded = BitmapFactory.decodeByteArray(avatar, 0, avatar.size)

        assertTrue("${avatar.size} bytes", avatar.size <= MAX_AVATAR_BYTES)
        assertEquals(decoded.width, decoded.height)
    }

    private fun assertSameFrame(gif: String, index: Int, expected: String) {
        val reader = GifReader(resource(gif))
        val pixels = reader.frames().elementAt(index).pixels
        val image = resource(expected).let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        val expectedPixels = IntArray(reader.width * reader.height).also { image.getPixels(it, 0, reader.width, 0, 0, reader.width, reader.height) }

        // What colour an invisible pixel has does not matter.
        assertArrayEquals(expectedPixels.visible(), pixels.visible())
    }

    private fun IntArray.visible() = IntArray(size) { if (Color.alpha(this[it]) == 0) 0 else this[it] }

    private fun ByteArray.contains(text: String) = String(this, Charsets.ISO_8859_1).contains(text)

    private fun ByteArray.chunks(): List<String> {
        val names = mutableListOf<String>()
        var position = 12
        while (position < size) {
            names += String(this, position, 4)
            position += 8 + int(position + 4, bytes = 4).let { it + it % 2 }
        }

        return names
    }

    private fun frameDurations(webp: ByteArray): List<Int> {
        val durations = mutableListOf<Int>()
        var position = 12
        while (position < webp.size) {
            val size = webp.int(position + 4, bytes = 4)
            if (String(webp, position, 4) == "ANMF") durations += webp.int(position + 8 + 12, bytes = 3)
            position += 8 + size + size % 2
        }

        return durations
    }

    private fun ByteArray.int(start: Int, bytes: Int) = (0 until bytes).sumOf { (this[start + it].toInt() and 0xFF) shl (8 * it) }

    private fun noisyPhoto(width: Int, height: Int): ByteArray {
        val random = Random(1)
        val pixels = IntArray(width * height) { Color.rgb(it % width * 255 / width, it / width * 255 / height, random.nextInt(64)) }
        val output = ByteArrayOutputStream()
        Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 95, output)

        return output.toByteArray()
    }

    private fun resource(name: String): ByteArray = requireNotNull(javaClass.getResourceAsStream("/$name")).readBytes()
}
