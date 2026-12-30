package app.xlo.android.pc

import app.xlo.android.data.pc.PcOpener
import app.xlo.android.data.pc.PcSealer
import app.xlo.android.data.pc.derivePcKeys
import app.xlo.android.data.pc.pcCode
import app.xlo.android.data.pc.pcProofOf
import app.xlo.android.data.pc.pcTranscript
import app.xlo.android.data.pc.secretOfPcCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

/** The example comes from XLo for PC, which checks the same one: a change on one side alone breaks a test. */
class PcCryptoTest {
    private val example = Json.parseToJsonElement(checkNotNull(javaClass.getResource("/pc-wire-example.json")).readText()).jsonObject
    private val transcript = pcTranscript(text("pcHello").encodeToByteArray(), text("phoneHello").encodeToByteArray())
    private val secret = byteArrayOf(0x0a, 0x1b, 0x2c, 0x3d, 0x4e)

    @Test
    fun `the code says where the phone is`() {
        assertEquals(text("code"), pcCode(byteArrayOf(192.toByte(), 168.toByte(), 1, 42), TEST_PORT, secret))
    }

    @Test
    fun `phone and computer derive the same keys`() {
        assertEquals(text("transcript"), transcript.toHex())
        assertEquals(text("codeSecret"), secretOfPcCode(secret, transcript).toHex())

        val keys = derivePcKeys(privateKey("phonePrivate"), base64("pcPublic"), secretOfPcCode(secret, transcript), transcript)
        val pcKeys = derivePcKeys(privateKey("pcPrivate"), base64("phonePublic"), secretOfPcCode(secret, transcript), transcript)

        assertEquals(keys.toPc.toHex(), pcKeys.toPc.toHex())
        assertEquals(text("pairing"), keys.pairing.toHex())
        assertEquals(text("pcProof"), pcProofOf(keys.pcProof, transcript).toHex())
        assertEquals(text("phoneProof"), pcProofOf(keys.phoneProof, transcript).toHex())

        val opener = PcOpener(keys.toPhone)
        val sealed = example.getValue("sealed").jsonArray.map { it.jsonPrimitive.content.fromHex() }
        assertEquals(listOf("""{"kind":"hello","name":"PC"}""", """{"kind":"ping"}"""), sealed.map { opener.open(it).decodeToString() })
    }

    @Test
    fun `a repeated or changed message is refused`() {
        val key = ByteArray(32) { 5 }
        val sealed = PcSealer(key).seal("ciao".encodeToByteArray())
        val opener = PcOpener(key)
        opener.open(sealed)

        assertThrows(Exception::class.java) { opener.open(sealed) }
        assertThrows(Exception::class.java) { PcOpener(key).open(sealed.copyOf().also { it[0] = (it[0] + 1).toByte() }) }
    }

    @Test
    fun `a key of another curve is refused`() {
        val other = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp384r1")) }.generateKeyPair()

        assertThrows(Exception::class.java) { derivePcKeys(privateKey("phonePrivate"), other.public.encoded, secret, transcript) }
    }

    private fun text(field: String) = example.getValue(field).jsonPrimitive.content

    private fun base64(field: String): ByteArray = Base64.getDecoder().decode(text(field))

    private fun privateKey(field: String): PrivateKey = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(base64(field)))

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

    private fun String.fromHex() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
