package app.xlo.android.data.articles

import dagger.Lazy
import io.ipfs.multihash.Multihash
import io.novasama.substrate_sdk_android.extensions.fromHex
import io.novasama.substrate_sdk_android.wsrpc.executeAsync
import io.novasama.substrate_sdk_android.wsrpc.request.DeliveryType
import io.novasama.substrate_sdk_android.wsrpc.request.runtime.RuntimeRequest
import io.paritytech.polkadotapp.chains.multiNetwork.ChainRegistry
import io.paritytech.polkadotapp.chains.multiNetwork.KnownChains
import io.paritytech.polkadotapp.chains.multiNetwork.getSocket
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_ipfs_api.Cid
import kotlinx.coroutines.withTimeout
import java.security.MessageDigest
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

private val DOWNLOAD_TIMEOUT = 30.seconds

/** Reads the files of the Bulletin chain. The bytes are those the address was made from, whatever the node answers. */
class BulletinFiles @Inject constructor(
    private val chainRegistry: Lazy<ChainRegistry>,
    private val knownChains: KnownChains,
) {
    suspend fun read(cid: Cid): Result<ByteArray> = runCancellableCatching {
        val response = withTimeout(DOWNLOAD_TIMEOUT) {
            chainRegistry.get().getSocket(knownChains.bulletIn).executeAsync(
                request = RuntimeRequest(method = "bitswap_v1_get", params = listOf(cid.toString())),
                deliveryType = DeliveryType.AT_MOST_ONCE,
            )
        }
        val bytes = checkNotNull(response.result as? String) { "The network has no such file: ${response.error?.message}" }.fromHex()

        check(bytes.hashedAs(cid.type).contentEquals(cid.hash)) { "The node sent another file" }
        bytes
    }

    private fun ByteArray.hashedAs(type: Multihash.Type): ByteArray = when (type) {
        Multihash.Type.blake2b_256 -> blake2b256()
        Multihash.Type.sha2_256 -> MessageDigest.getInstance("SHA-256").digest(this)
        else -> error("Unknown hash $type")
    }
}
