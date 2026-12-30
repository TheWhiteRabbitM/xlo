package app.xlo.android.pc

import app.xlo.android.data.pc.PcKeys
import app.xlo.android.data.pc.PcOpener
import app.xlo.android.data.pc.PcSealer
import app.xlo.android.data.pc.derivePcKeys
import app.xlo.android.data.pc.newPcKeyPair
import app.xlo.android.data.pc.pcProofOf
import app.xlo.android.data.pc.pcTranscript
import app.xlo.android.data.pc.secretOfPcCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Socket
import java.util.Base64

const val TEST_PORT = 48614
private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

/** The computer's side of the link, as docs/LINK.md of XLo for PC describes it. */
class DemoPc(private val id: String) : AutoCloseable {
    private var socket: Socket? = null
    private lateinit var input: DataInputStream
    private lateinit var output: DataOutputStream
    private lateinit var sealer: PcSealer
    private lateinit var opener: PcOpener

    var keptKey: ByteArray? = null

    /** Null when the phone let it in, otherwise the reason. */
    fun pair(code: String): String? = greet("pair") { transcript -> secretOfPcCode(secretIn(code), transcript) }

    fun open(): String? = greet("open") { checkNotNull(keptKey) }

    private fun greet(kind: String, secretOf: (ByteArray) -> ByteArray): String? {
        val socket = Socket("127.0.0.1", TEST_PORT).apply { soTimeout = 15_000 }
        this.socket = socket
        input = DataInputStream(socket.getInputStream())
        output = DataOutputStream(socket.getOutputStream())

        val own = newPcKeyPair()
        val hello = """{"version":1,"kind":"$kind","id":"$id","key":"${base64(own.public.encoded)}","nonce":"${base64(ByteArray(32))}"}""".encodeToByteArray()
        writeFrame(hello)
        val phoneHello = readFrame()
        val phone = parse(phoneHello)
        phone.text("refused")?.let { return it }

        val transcript = pcTranscript(hello, phoneHello)
        val keys: PcKeys = derivePcKeys(own.private, Base64.getDecoder().decode(phone.text("key")), secretOf(transcript), transcript)
        writeFrame(pcProofOf(keys.pcProof, transcript))
        val proof = readFrame()
        if (!proof.contentEquals(pcProofOf(keys.phoneProof, transcript))) return parse(proof).text("refused")

        sealer = PcSealer(keys.toPhone)
        opener = PcOpener(keys.toPc)
        keptKey = keptKey ?: keys.pairing
        send("""{"kind":"hello","name":"PC di prova"}""")
        welcome = read()

        return null
    }

    lateinit var welcome: JsonObject

    fun send(message: String) = writeFrame(sealer.seal(message.encodeToByteArray()))

    fun read(): JsonObject = parse(opener.open(readFrame()))

    /** What the phone says about the request number [id], skipping the rest. */
    fun answerTo(id: Int): JsonObject = generateSequence { read() }.first { it.text("kind") == "answer" && it.text("id") == "$id" }

    fun isClosedByPhone(): Boolean = runCatching { generateSequence { read() }.forEach { } }.isFailure

    override fun close() {
        socket?.close()
    }

    private fun writeFrame(content: ByteArray) {
        output.writeInt(content.size)
        output.write(content)
        output.flush()
    }

    private fun readFrame() = ByteArray(input.readInt()).also(input::readFully)

    private fun parse(bytes: ByteArray) = Json.parseToJsonElement(bytes.decodeToString()).jsonObject

    private fun secretIn(code: String): ByteArray {
        val value = code.filter { it != '-' }.fold(0.toBigInteger()) { all, letter -> all.shiftLeft(5) + ALPHABET.indexOf(letter).toBigInteger() }
        return ByteArray(5) { value.shiftRight(8 * (4 - it)).toByte() }
    }
}

fun JsonObject.text(field: String): String? = this[field]?.jsonPrimitive?.content

fun base64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
