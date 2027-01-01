package app.xlo.android.data.articles

import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.toArticleId
import io.ipfs.multihash.Multihash
import io.paritytech.polkadotapp.tools_ipfs_api.Cid
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val HASH_BYTES = 32
private const val ENTRY_BYTES = 86
private const val BLAKE2B_256 = 0
private const val RAW_CODEC = 0x55L

/** @property block where the file was stored or renewed */
internal data class StoredFile(val id: ArticleId, val size: Long, val block: Long)

/** The files of one block of the Bulletin chain that can hold an article, none if the chain writes them in a way XLo does not know. */
internal fun storedFiles(block: Long, value: ByteArray): List<StoredFile> {
    val input = ByteBuffer.wrap(value).order(ByteOrder.LITTLE_ENDIAN)
    val count = input.compactOrNull()

    return if (count == null || input.remaining().toLong() != count * ENTRY_BYTES) emptyList() else List(count.toInt()) { input.file(block) }.filterNotNull()
}

private fun ByteBuffer.file(block: Long): StoredFile? {
    val entry = ByteArray(ENTRY_BYTES).also { get(it) }
    val fields = ByteBuffer.wrap(entry).order(ByteOrder.LITTLE_ENDIAN).position(HASH_BYTES) as ByteBuffer
    val hash = ByteArray(HASH_BYTES).also { fields.get(it) }
    val hashing = fields.get().toInt()
    val codec = fields.getLong()
    val size = fields.unsignedInt()

    return if (hashing == BLAKE2B_256 && codec == RAW_CODEC) blake2bId(hash)?.let { StoredFile(it, size, block) } else null
}

internal fun blake2bId(hash: ByteArray): ArticleId? = Cid.buildCidV1(Cid.Codec.Raw, Multihash.Type.blake2b_256, hash).toArticleId()

internal fun ByteBuffer.unsignedInt(): Long = getInt().toLong() and 0xFFFFFFFFL

// The fourth way to write a length is for numbers that no block can reach.
private fun ByteBuffer.compactOrNull(): Long? {
    val mode = if (hasRemaining()) get(position()).toInt() and 3 else 3
    val length = 1 shl mode
    if (mode == 3 || remaining() < length) return null

    return (0 until length).fold(0L) { number, index -> number or ((get().toLong() and 0xFF) shl (8 * index)) } shr 2
}
