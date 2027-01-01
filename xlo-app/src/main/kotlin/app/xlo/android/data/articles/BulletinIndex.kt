package app.xlo.android.data.articles

import app.xlo.android.domain.articles.ArticleId
import dagger.Lazy
import io.novasama.substrate_sdk_android.extensions.fromHex
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.chains.multiNetwork.ChainRegistry
import io.paritytech.polkadotapp.chains.multiNetwork.KnownChains
import io.paritytech.polkadotapp.chains.multiNetwork.getSocket
import io.paritytech.polkadotapp.chains.network.rpc.BulkRetriever
import io.paritytech.polkadotapp.chains.network.rpc.retrieveAllValues
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.common.utils.blake2b128
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_ipfs_api.Cid
import kotlinx.coroutines.withTimeout
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime

// The keys are written here because reading them from the chain would take its whole description, and a connection that never closes.
private const val TRANSACTIONS = "0x0e7b504e5df47062be129a8958a7a127ab1e1015a9876a8ce71a2f1cfd772bc9"
private const val TRANSACTION_BY_CONTENT_HASH = "0x0e7b504e5df47062be129a8958a7a1270c617bffba7da44e5fd383575a9258b4"
private const val RENEWALS = "0xd8da9f3ea560809d05ab17c558e5bc281f742d55369a4a915d0e2253f55fff35"
private const val RETENTION_PERIOD = "0x0e7b504e5df47062be129a8958a7a1278d69b77f53c8c31f3b84d472fdb7de2b"
private const val BLOCK_NUMBER = "0x26aa394eea5630e07c48ae0c9558cef702a5c1b19ab7a04f536c519aca4983ac"

private const val BLOCK_SECONDS = 6
private const val NUMBER_BYTES = 4
private val ANSWER_TIMEOUT = 40.seconds

data class IndexedFile(val id: ArticleId, val size: Long, val expiresAtSeconds: Long)

interface FileIndex {
    /** The files that can hold an article, the last stored first. */
    suspend fun files(): Result<List<IndexedFile>>

    /** When each file leaves the network, in seconds; null for one that is no longer there. */
    suspend fun expiriesOf(ids: Set<ArticleId>): Result<Map<ArticleId, Long?>>
}

/** What the Bulletin chain knows of its files. A node could leave some out or give a wrong date, but not change what they say. */
class BulletinIndex @Inject constructor(
    private val chainRegistry: Lazy<ChainRegistry>,
    private val knownChains: KnownChains,
    private val bulkRetriever: BulkRetriever,
    private val currentTimeContext: CurrentTimeContext,
) : FileIndex {
    override suspend fun files(): Result<List<IndexedFile>> = runCancellableCatching {
        withTimeout(ANSWER_TIMEOUT) {
            val clock = clock()
            bulkRetriever.retrieveAllValues(chainRegistry.get().getSocket(knownChains.bulletIn), TRANSACTIONS)
                .flatMap { (key, value) -> value?.let { storedFiles(block = key.fromHex().lastNumber(), value = it.fromHex()) }.orEmpty() }
                .groupBy { it.id }
                .map { (_, copies) -> copies.maxBy { it.block } }
                .sortedByDescending { it.block }
                .map { IndexedFile(it.id, it.size, clock.expiryOf(it.block, isRenewalPaid = false)) }
                .filter { it.expiresAtSeconds > clock.nowSeconds }
        }
    }

    override suspend fun expiriesOf(ids: Set<ArticleId>): Result<Map<ArticleId, Long?>> = runCancellableCatching {
        withTimeout(ANSWER_TIMEOUT) {
            val clock = clock()
            val files = ids.toList()
            val positions = values(files.map { TRANSACTION_BY_CONTENT_HASH + it.mapKey() })
            val renewals = values(files.map { RENEWALS + it.mapKey() })

            files.indices.associate { index ->
                val expiry = positions[index]?.let { clock.expiryOf(it.firstNumber(), isRenewalPaid = renewals[index].isPaid()) }
                files[index] to expiry?.takeIf { it > clock.nowSeconds }
            }
        }
    }

    private fun ArticleId.mapKey(): String = Cid.decode(cid).hash.let { (it.blake2b128() + it).toHexString(withPrefix = false) }

    // Who renews it, whether every time, and whether the next time is already paid: only that one is sure to happen.
    private fun ByteArray?.isPaid(): Boolean = this != null && last() == 1.toByte()

    @OptIn(ExperimentalTime::class)
    private suspend fun clock(): Clock {
        val (block, retention) = values(listOf(BLOCK_NUMBER, RETENTION_PERIOD)).map { checkNotNull(it) { "The chain does not say it" }.firstNumber() }

        return Clock(currentTimeContext.currentTime().epochSeconds, block, retention)
    }

    private suspend fun values(keys: List<String>): List<ByteArray?> {
        val answers = bulkRetriever.queryKeys(chainRegistry.get().getSocket(knownChains.bulletIn), keys)

        return keys.map { answers[it]?.fromHex() }
    }

    private class Clock(val nowSeconds: Long, private val block: Long, private val retention: Long) {
        fun expiryOf(storedAt: Long, isRenewalPaid: Boolean): Long {
            val lastBlock = storedAt + if (isRenewalPaid) 2 * retention else retention

            return nowSeconds + (lastBlock - block) * BLOCK_SECONDS
        }
    }
}

private fun ByteArray.firstNumber(): Long = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN).unsignedInt()

private fun ByteArray.lastNumber(): Long = copyOfRange(size - NUMBER_BYTES, size).firstNumber()
