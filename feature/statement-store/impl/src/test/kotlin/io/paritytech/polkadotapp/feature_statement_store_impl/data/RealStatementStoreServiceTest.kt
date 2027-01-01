package io.paritytech.polkadotapp.feature_statement_store_impl.data

import io.paritytech.polkadotapp.common.utils.KeepAwake
import com.google.gson.Gson
import io.novasama.substrate_sdk_android.encrypt.SignatureWrapper
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.novasama.substrate_sdk_android.koltinx_serialization_scale.binary.BinaryScale
import io.novasama.substrate_sdk_android.wsrpc.SocketService
import io.novasama.substrate_sdk_android.wsrpc.request.DeliveryType
import io.novasama.substrate_sdk_android.wsrpc.request.runtime.RuntimeRequest
import io.novasama.substrate_sdk_android.wsrpc.response.RpcResponse
import io.novasama.substrate_sdk_android.wsrpc.subscription.response.SubscriptionChange
import io.paritytech.polkadotapp.chains.multiNetwork.ChainRegistry
import io.paritytech.polkadotapp.chains.multiNetwork.KnownChains
import io.paritytech.polkadotapp.chains.multiNetwork.connection.ChainConnection
import io.paritytech.polkadotapp.feature_statement_store_api.data.Statement
import io.paritytech.polkadotapp.feature_statement_store_api.data.TopicFilter
import io.paritytech.polkadotapp.feature_statement_store_api.data.models.StatementStoreMessageProof
import io.paritytech.polkadotapp.feature_statement_store_impl.data.models.scale.StatementFieldRemote
import io.paritytech.polkadotapp.feature_statement_store_impl.data.models.scale.StatementRemote
import io.paritytech.polkadotapp.feature_statement_store_impl.data.models.scale.toRemote
import io.paritytech.polkadotapp.test_shared.any
import io.paritytech.polkadotapp.test_shared.whenever
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToByteArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions

class RealStatementStoreServiceTest {
    private val chainRegistry: ChainRegistry = mock(ChainRegistry::class.java)
    private val connection: ChainConnection = mock(ChainConnection::class.java)
    private val socketService: SocketService = mock(SocketService::class.java)
    private val service = RealStatementStoreService(
        chainRegistry,
        KnownChains(people = PEOPLE, assetHub = "hub", bulletIn = "bulletin", hydration = null),
        Gson(),
        mock(KeepAwake::class.java),
    )

    @Before
    fun setUp() = runBlocking<Unit> {
        whenever(chainRegistry.getConnection(PEOPLE)).thenReturn(connection)
        whenever(connection.socketService).thenReturn(socketService)
    }

    // A light client parses every hex parameter strictly and rejects one without the 0x prefix, which
    // a full node accepts, so a missing prefix only shows on the light client: no message is sent.
    @Test
    fun `a submitted statement is sent as 0x-prefixed hex`() = runBlocking<Unit> {
        val sent = mutableListOf<RuntimeRequest>()
        whenever(socketService.executeRequest(any<RuntimeRequest>(), any<DeliveryType>(), any())).thenAnswer { invocation ->
            sent += invocation.getArgument<RuntimeRequest>(0)
            invocation.getArgument<SocketService.ResponseListener<RpcResponse>>(2)
                .onNext(RpcResponse(jsonrpc = "2.0", result = mapOf("status" to "new"), id = 1, error = null))
            mock(SocketService.Cancellable::class.java)
        }

        service.submitStatementOnce(statement()).getOrThrow()

        val encoded = sent.single().params.single() as String
        assertEquals("0x", encoded.take(2))
    }

    @Test
    fun `a statement without a topic is never sent`() = runBlocking<Unit> {
        assertTrue(service.submitStatementOnce(statement(topic = null)).isFailure)
        assertTrue(service.submitStatement(statement(topic = null)).isFailure)

        verifyNoInteractions(socketService)
    }

    @Test
    fun `statements that cannot be read do not hide the others of their page`() = runBlocking<Unit> {
        val good = hexOf(statement().toRemote())
        val withoutData = hexOf(StatementRemote(statement().toRemote().fields.filterNot { it is StatementFieldRemote.Data }))
        // A list of one field, the proof, of a kind that nobody knows.
        val unknownProof = "0x040009"
        val pages = listOf(good, withoutData, unknownProof, "0x", "not hex", good)
        whenever(socketService.subscribe(any<RuntimeRequest>(), any<SocketService.ResponseListener<SubscriptionChange>>(), any())).thenAnswer { invocation ->
            invocation.getArgument<SocketService.ResponseListener<SubscriptionChange>>(1).onNext(pageOf(pages))
            mock(SocketService.Cancellable::class.java)
        }

        assertEquals(2, service.fetchStatements(FILTER).getOrThrow().size)
        assertEquals(2, service.subscribeStatements(FILTER).first().getOrThrow().statements.size)
    }

    private fun hexOf(statement: StatementRemote) = BinaryScale.encodeToByteArray(statement).toHexString(withPrefix = true)

    private fun pageOf(statements: List<String>): SubscriptionChange {
        val result = mapOf("event" to "newStatements", "data" to mapOf("statements" to statements, "remaining" to 0))
        val message = mapOf("jsonrpc" to "2.0", "method" to "statement_statement", "params" to mapOf("result" to result, "subscription" to "1"))

        return Gson().fromJson(Gson().toJson(message), SubscriptionChange::class.java)
    }

    private fun statement(topic: ByteArray? = ByteArray(32)) = Statement(
        proof = StatementStoreMessageProof(SignatureWrapper.Sr25519(ByteArray(64)), ByteArray(32)),
        body = Statement.Body(expiry = 1u, topic1 = topic, data = byteArrayOf(1)),
    )

    private companion object {
        const val PEOPLE = "people"
        val FILTER = TopicFilter.MatchAll(listOf(ByteArray(32)))
    }
}
