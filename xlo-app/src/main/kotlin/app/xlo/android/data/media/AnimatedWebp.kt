package app.xlo.android.data.media

import okio.Buffer

private const val ANIMATED_WITH_ALPHA = 0x12
private const val REPLACE_PREVIOUS = 0x02
private const val RIFF_HEADER_BYTES = 12L
private val PIXEL_CHUNKS = setOf("ALPH", "VP8 ", "VP8L")

/** Android can compress still WebP images only: this joins them into an animation that plays forever. */
class AnimatedWebp(private val width: Int, private val height: Int) {
    private val frames = Buffer()

    val size: Long get() = frames.size

    fun add(stillWebp: ByteArray, durationMillis: Int) {
        val frame = Buffer()
            .int24(0).int24(0)
            .int24(width - 1).int24(height - 1)
            .int24(durationMillis)
            .writeByte(REPLACE_PREVIOUS)
        stillWebp.pixelChunks().forEach { (name, content) -> frame.chunk(name, content) }

        frames.chunk("ANMF", frame.readByteArray())
    }

    fun toByteArray(): ByteArray {
        val content = Buffer()
            .writeUtf8("WEBP")
            .chunk("VP8X", Buffer().writeIntLe(ANIMATED_WITH_ALPHA).int24(width - 1).int24(height - 1).readByteArray())
            .chunk("ANIM", ByteArray(6))
            .write(frames.snapshot())

        return Buffer().writeUtf8("RIFF").writeIntLe(content.size.toInt()).write(content.readByteArray()).readByteArray()
    }

    private fun ByteArray.pixelChunks(): List<Pair<String, ByteArray>> {
        val source = Buffer().write(this).apply { skip(RIFF_HEADER_BYTES) }
        val chunks = mutableListOf<Pair<String, ByteArray>>()

        while (source.size >= 8) {
            val name = source.readUtf8(4)
            val size = source.readIntLe().toLong()
            chunks += name to source.readByteArray(size)
            if (size % 2 == 1L && !source.exhausted()) source.skip(1)
        }

        return chunks.filter { (name, _) -> name in PIXEL_CHUNKS }
    }

    private fun Buffer.chunk(name: String, content: ByteArray): Buffer {
        writeUtf8(name).writeIntLe(content.size).write(content)

        return if (content.size % 2 == 1) writeByte(0) else this
    }

    private fun Buffer.int24(value: Int): Buffer = writeByte(value).writeByte(value shr 8).writeByte(value shr 16)
}
