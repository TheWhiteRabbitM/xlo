package app.xlo.android.data.network

import io.novasama.substrate_sdk_android.wsrpc.SocketService
import io.novasama.substrate_sdk_android.wsrpc.state.SocketStateMachine.State
import io.paritytech.polkadotapp.chains.multiNetwork.ChainRegistry
import io.paritytech.polkadotapp.chains.multiNetwork.chain.model.ChainId
import io.paritytech.polkadotapp.chains.storage.source.query.RemoteStorageQueryContextFactory
import io.paritytech.polkadotapp.chains.storage.source.query.StorageQueryContext
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import kotlinx.coroutines.withTimeout
import java.net.URI
import javax.inject.Inject
import javax.inject.Provider
import kotlin.time.Duration.Companion.seconds

private val ANSWER_LIMIT = 40.seconds

/** Asks a node of somebody else, because a single operator could answer whatever it wants. */
class SecondNode @Inject constructor(
    private val chainRegistry: ChainRegistry,
    private val sockets: Provider<SocketService>,
    private val queryContexts: RemoteStorageQueryContextFactory,
) {
    /** Who runs the node that [chainId] is connected to, null while it is not connected. */
    suspend fun currentOperator(chainId: ChainId): String? {
        return (chainRegistry.getConnection(chainId).state.value as? State.Connected)?.let { operatorOf(it.url) }
    }

    /** Tries the operators other than [excluded], one after the other, until one answers. */
    suspend fun <R> query(chainId: ChainId, excluded: Set<String>, query: suspend StorageQueryContext.() -> R): Result<R> {
        val urls = chainRegistry.getChain(chainId).nodes.nodes.map { it.unformattedUrl }.filter { operatorOf(it) !in excluded }.shuffled()
        val nothingAsked = Result.failure<R>(IllegalStateException("No node of another operator"))

        return urls.fold(nothingAsked) { answer, url -> if (answer.isSuccess) answer else ask(url, chainId, query) }
    }

    private suspend fun <R> ask(url: String, chainId: ChainId, query: suspend StorageQueryContext.() -> R): Result<R> {
        val socket = sockets.get()

        return try {
            runCancellableCatching {
                socket.start(url)
                withTimeout(ANSWER_LIMIT) { queryContexts.createFor(socket, chainId).query() }
            }
        } finally {
            socket.stop()
        }
    }
}

/** The last two parts of the host: the nodes of one operator share them. */
internal fun operatorOf(url: String): String = URI(url).host.split('.').takeLast(2).joinToString(".")
