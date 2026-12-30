package app.xlo.android.data.pc

import kotlinx.serialization.KSerializer
import java.io.DataInputStream
import java.net.Socket
import java.nio.ByteBuffer

private const val MAX_HELLO_BYTES = 2_048
private const val MAX_MESSAGE_BYTES = 16 * 1024 * 1024
private const val HELLO_TIMEOUT_MS = 10_000

// The computer says something every 15 seconds.
private const val SILENCE_TIMEOUT_MS = 40_000

/** The frames of one connection, sealed once both sides proved who they are. Its calls block: use it off the main thread. */
internal class PcConnection(private val socket: Socket) : AutoCloseable {
    private val input = DataInputStream(socket.getInputStream().buffered())
    private var sealer: PcSealer? = null
    private var opener: PcOpener? = null

    init {
        socket.soTimeout = HELLO_TIMEOUT_MS
        socket.tcpNoDelay = true
    }

    fun readPlain(): ByteArray = readFrame(MAX_HELLO_BYTES)

    fun writePlain(content: ByteArray) = writeFrame(content)

    fun seal(keys: PcKeys) {
        sealer = PcSealer(keys.toPc)
        opener = PcOpener(keys.toPhone)
    }

    fun onWelcomed() {
        socket.soTimeout = SILENCE_TIMEOUT_MS
    }

    fun read(): PcMessage = pcJson.decodeFromString(PcMessage.serializer(), checkNotNull(opener).open(readFrame(MAX_MESSAGE_BYTES)).decodeToString())

    @Synchronized
    fun <T> write(serializer: KSerializer<T>, message: T) = writeFrame(checkNotNull(sealer).seal(pcJson.encodeToString(serializer, message).encodeToByteArray()))

    override fun close() = socket.close()

    private fun readFrame(maxBytes: Int): ByteArray {
        val length = input.readInt()
        check(length in 0..maxBytes) { "Too long" }

        return ByteArray(length).also(input::readFully)
    }

    private fun writeFrame(content: ByteArray) {
        socket.getOutputStream().write(ByteBuffer.allocate(Int.SIZE_BYTES + content.size).putInt(content.size).put(content).array())
    }
}
