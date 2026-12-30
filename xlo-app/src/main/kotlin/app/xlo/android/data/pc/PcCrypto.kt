package app.xlo.android.data.pc

import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECFieldFp
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

const val PC_WIRE_VERSION = 1

/** The first for the public XLo, the second for the test one. */
val PC_PORTS = listOf(48613, 48614)

const val PC_CODE_SECRET_BYTES = 5

private const val CODE_ROUNDS = 120_000
private const val CODE_LETTERS = 16
private const val BITS_PER_LETTER = 5
private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
private const val INFO = "xlo-pc:v1"
private const val CURVE = "secp256r1"
private const val HMAC = "HmacSHA256"
private const val KEY_BYTES = 32
private const val KEYS = 5
private const val NONCE_BYTES = 12
private const val TAG_BITS = 128

/** What both sides derive from the first two messages. Same as wire.ts of XLo for PC, whose docs/LINK.md explains it. */
class PcKeys(val pcProof: ByteArray, val phoneProof: ByteArray, val toPhone: ByteArray, val toPc: ByteArray, val pairing: ByteArray)

/** The address of the phone, which of [PC_PORTS] it listens on, and the secret, in 16 letters. */
fun pcCode(address: ByteArray, port: Int, secret: ByteArray): String {
    val value = BigInteger(1, address + PC_PORTS.indexOf(port).toByte() + secret)
    val letters = List(CODE_LETTERS) { ALPHABET[value.shiftRight(BITS_PER_LETTER * (CODE_LETTERS - 1 - it)).toInt() and 31] }

    return letters.chunked(4).joinToString("-") { it.joinToString("") }
}

fun newPcKeyPair(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec(CURVE)) }.generateKeyPair()

fun pcTranscript(pcHello: ByteArray, phoneHello: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").run {
    update(ByteBuffer.allocate(Int.SIZE_BYTES).putInt(pcHello.size).array())
    update(pcHello)
    digest(phoneHello)
}

/** The slow rounds make guessing the code useless in the few minutes it lives. */
fun secretOfPcCode(secret: ByteArray, transcript: ByteArray): ByteArray {
    val mac = hmac(secret)
    var round = mac.doFinal(transcript + byteArrayOf(0, 0, 0, 1))
    val result = round.copyOf()
    repeat(CODE_ROUNDS - 1) {
        round = mac.doFinal(round)
        for (index in result.indices) result[index] = (result[index].toInt() xor round[index].toInt()).toByte()
    }

    return result
}

fun derivePcKeys(own: PrivateKey, otherPublicKey: ByteArray, secret: ByteArray, transcript: ByteArray): PcKeys {
    val other = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(otherPublicKey)) as ECPublicKey
    check(other.isOnCurveOf(newCurve)) { "Not a P-256 key" }
    val shared = KeyAgreement.getInstance("ECDH").run {
        init(own)
        doPhase(other, true)
        generateSecret()
    }

    return expandPcKeys(shared, secret, transcript)
}

fun expandPcKeys(shared: ByteArray, secret: ByteArray, transcript: ByteArray): PcKeys {
    val expand = hmac(hmac(transcript).doFinal(shared + secret))
    val keys = (1..KEYS).runningFold(ByteArray(0)) { last, count -> expand.doFinal(last + INFO.encodeToByteArray() + count.toByte()) }.drop(1)

    return PcKeys(keys[0], keys[1], keys[2], keys[3], keys[4])
}

fun pcProofOf(key: ByteArray, transcript: ByteArray): ByteArray = hmac(key).doFinal(transcript)

/** Each message has its number, so that none can be repeated, dropped or moved. */
class PcSealer(private val key: ByteArray) {
    private var count = 0L

    fun seal(message: ByteArray): ByteArray = cipherOf(Cipher.ENCRYPT_MODE, key, count++).doFinal(message)
}

class PcOpener(private val key: ByteArray) {
    private var count = 0L

    fun open(sealed: ByteArray): ByteArray = cipherOf(Cipher.DECRYPT_MODE, key, count++).doFinal(sealed)
}

private val newCurve by lazy { newPcKeyPair().public as ECPublicKey }

private fun ECPublicKey.isOnCurveOf(known: ECPublicKey): Boolean {
    val prime = (known.params.curve.field as ECFieldFp).p
    val isSameCurve = params.curve.field == known.params.curve.field && params.curve.a == known.params.curve.a && params.curve.b == known.params.curve.b &&
        params.generator == known.params.generator
    val right = (w.affineX.pow(3) + params.curve.a * w.affineX + params.curve.b).mod(prime)

    return isSameCurve && w.affineX < prime && w.affineY < prime && w.affineY.pow(2).mod(prime) == right
}

private fun hmac(key: ByteArray): Mac = Mac.getInstance(HMAC).apply { init(SecretKeySpec(key, HMAC)) }

private fun cipherOf(mode: Int, key: ByteArray, count: Long): Cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
    val nonce = ByteBuffer.allocate(NONCE_BYTES).putInt(0).putLong(count).array()
    init(mode, SecretKeySpec(key, 0, KEY_BYTES, "AES"), GCMParameterSpec(TAG_BITS, nonce))
}
