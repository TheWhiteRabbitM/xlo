package app.xlo.android.data.media

import okio.Buffer

private const val HEADER_BYTES = 13
private const val EXTENSION = 0x21
private const val IMAGE = 0x2C
private const val TRAILER = 0x3B
private const val GRAPHIC_CONTROL = 0xF9
private const val APPLICATION = 0xFF
private const val LOOP_APPLICATION = "NETSCAPE2.0"
private const val MAX_CODES = 4096
private const val MAX_PIXELS = 4_000_000

// What browsers do with GIFs that ask for no delay at all.
private const val SHORTEST_DELAY_MILLIS = 20
private const val DEFAULT_DELAY_MILLIS = 100

class GifFrame(val pixels: IntArray, val delayMillis: Int)

/** Android can play a GIF but not hand out its frames, which are needed to make it smaller. */
class GifReader(private val bytes: ByteArray) {
    val width = short(6)
    val height = short(8)

    init {
        require(isGif(bytes) && width > 0 && height > 0 && width * height.toLong() <= MAX_PIXELS) { "Not a GIF that can be read" }
    }

    fun frames(): Sequence<GifFrame> = sequence {
        val canvas = IntArray(width * height)
        val globalColors = if (byte(10) and 0x80 != 0) colors(HEADER_BYTES, byte(10)) else IntArray(0)
        var position = HEADER_BYTES + globalColors.size * 3
        var control = GraphicControl(disposal = 0, delayMillis = DEFAULT_DELAY_MILLIS, transparent = -1)

        while (position < bytes.size) {
            when (byte(position)) {
                EXTENSION -> {
                    if (byte(position + 1) == GRAPHIC_CONTROL) control = graphicControl(position + 3)
                    position = afterBlocks(position + 2)
                }

                IMAGE -> {
                    val image = Image(position + 1, globalColors)
                    val before = if (control.disposal == 3) canvas.copyOf() else null
                    image.drawOn(canvas, control.transparent)
                    yield(GifFrame(canvas.copyOf(), control.delayMillis))

                    before?.copyInto(canvas)
                    if (control.disposal == 2) image.clearFrom(canvas)
                    control = GraphicControl(disposal = 0, delayMillis = DEFAULT_DELAY_MILLIS, transparent = -1)
                    position = afterBlocks(image.dataStart + 1)
                }

                else -> position = bytes.size
            }
        }
    }

    /** The same animation without comments, notes left by other apps and anything hidden after its end. */
    fun withoutMetadata(): ByteArray {
        val output = Buffer()
        var position = HEADER_BYTES + if (byte(10) and 0x80 != 0) (2 shl (byte(10) and 7)) * 3 else 0
        output.write(bytes, 0, position)

        while (position < bytes.size && (byte(position) == EXTENSION || byte(position) == IMAGE)) {
            val start = position
            if (byte(position) == EXTENSION) {
                position = afterBlocks(position + 2).coerceAtMost(bytes.size)
                when (byte(start + 1)) {
                    GRAPHIC_CONTROL -> output.write(bytes, start, position - start)
                    APPLICATION -> if (isLoop(start)) output.writeLoop(start)
                }
            } else {
                val flags = byte(position + 9)
                val colorBytes = if (flags and 0x80 != 0) (2 shl (flags and 7)) * 3 else 0
                position = afterBlocks(position + 10 + colorBytes + 1).coerceAtMost(bytes.size)
                output.write(bytes, start, position - start)
            }
        }

        return output.writeByte(TRAILER).readByteArray()
    }

    private fun isLoop(start: Int): Boolean {
        return start + 19 <= bytes.size && String(bytes, start + 3, LOOP_APPLICATION.length, Charsets.US_ASCII) == LOOP_APPLICATION && byte(start + 14) == 3
    }

    private fun Buffer.writeLoop(start: Int) = writeByte(EXTENSION).writeByte(APPLICATION).writeByte(LOOP_APPLICATION.length).writeUtf8(LOOP_APPLICATION)
        .writeByte(3).writeByte(1).writeShortLe(short(start + 16)).writeByte(0)

    private class GraphicControl(val disposal: Int, val delayMillis: Int, val transparent: Int)

    private fun graphicControl(start: Int): GraphicControl {
        val flags = byte(start)
        val delay = short(start + 1) * 10

        return GraphicControl(
            disposal = flags shr 2 and 7,
            delayMillis = if (delay < SHORTEST_DELAY_MILLIS) DEFAULT_DELAY_MILLIS else delay,
            transparent = if (flags and 1 != 0) byte(start + 3) else -1,
        )
    }

    private inner class Image(start: Int, globalColors: IntArray) {
        private val left = short(start)
        private val top = short(start + 2)
        private val imageWidth = short(start + 4)
        private val imageHeight = short(start + 6)
        private val flags = byte(start + 8)
        private val ownColors = if (flags and 0x80 != 0) colors(start + 9, flags) else null
        private val palette = ownColors ?: globalColors
        val dataStart = start + 9 + (ownColors?.size ?: 0) * 3

        init {
            require(imageWidth * imageHeight.toLong() <= MAX_PIXELS) { "The frame is too large" }
        }

        fun drawOn(canvas: IntArray, transparent: Int) {
            val indices = decompress(dataStart, imageWidth * imageHeight)
            val rows = if (flags and 0x40 != 0) interlacedRows() else (0 until imageHeight).toList()

            rows.forEachIndexed { storedRow, row ->
                for (column in 0 until imageWidth) {
                    val index = indices[storedRow * imageWidth + column].toInt() and 0xFF
                    val isInside = left + column < width && top + row < height
                    if (isInside && index != transparent && index < palette.size) canvas[(top + row) * width + left + column] = palette[index]
                }
            }
        }

        fun clearFrom(canvas: IntArray) {
            for (row in top until minOf(top + imageHeight, height)) {
                val end = minOf(left + imageWidth, width)
                if (left < end) canvas.fill(0, row * width + left, row * width + end)
            }
        }

        private fun interlacedRows(): List<Int> {
            return listOf(0 to 8, 4 to 8, 2 to 4, 1 to 2).flatMap { (first, step) -> (first until imageHeight step step).toList() }
        }
    }

    // LZW, with codes that grow from the least significant bit.
    private fun decompress(start: Int, pixels: Int): ByteArray {
        val output = ByteArray(pixels)
        val prefix = IntArray(MAX_CODES)
        val suffix = ByteArray(MAX_CODES)
        val stack = ByteArray(MAX_CODES + 1)
        val minimumSize = byte(start).coerceIn(1, 8)
        val clear = 1 shl minimumSize
        for (code in 0 until clear) suffix[code] = code.toByte()

        var codeSize = minimumSize + 1
        var next = clear + 2
        var previous = -1
        var first: Byte = 0
        var written = 0
        var bits = 0
        var bitCount = 0
        val input = dataOf(start + 1).iterator()

        while (written < pixels) {
            while (bitCount < codeSize && input.hasNext()) {
                bits = bits or (input.next() shl bitCount)
                bitCount += 8
            }
            if (bitCount < codeSize) break
            val code = bits and (1 shl codeSize) - 1
            bits = bits ushr codeSize
            bitCount -= codeSize

            if (code == clear) {
                codeSize = minimumSize + 1
                next = clear + 2
                previous = -1
                continue
            }
            if (code == clear + 1 || code > next || (previous < 0 && code >= clear)) break

            var depth = 0
            var current = code
            if (code == next) {
                stack[depth++] = first
                current = previous
            }
            while (current >= clear) {
                stack[depth++] = suffix[current]
                current = prefix[current]
            }
            first = suffix[current]
            stack[depth++] = first
            while (depth > 0 && written < pixels) output[written++] = stack[--depth]

            if (previous >= 0 && next < MAX_CODES) {
                prefix[next] = previous
                suffix[next] = first
                next++
                if (next == 1 shl codeSize && codeSize < 12) codeSize++
            }
            previous = code
        }

        return output
    }

    private fun dataOf(start: Int): Sequence<Int> = sequence {
        var position = start
        while (byte(position) != 0) {
            val size = byte(position)
            for (offset in 1..size) yield(byte(position + offset))
            position += size + 1
        }
    }

    private fun afterBlocks(start: Int): Int {
        var position = start
        while (byte(position) != 0) position += byte(position) + 1

        return position + 1
    }

    private fun colors(start: Int, flags: Int): IntArray = IntArray(2 shl (flags and 7)) { index ->
        val color = start + index * 3
        (0xFF shl 24) or (byte(color) shl 16) or (byte(color + 1) shl 8) or byte(color + 2)
    }

    // A file cut short ends like a complete one instead of failing.
    private fun byte(position: Int): Int = if (position < bytes.size) bytes[position].toInt() and 0xFF else 0

    private fun short(position: Int): Int = byte(position) or (byte(position + 1) shl 8)

    companion object {
        fun isGif(bytes: ByteArray): Boolean = bytes.size > HEADER_BYTES && String(bytes, 0, 4, Charsets.US_ASCII) == "GIF8"
    }
}
