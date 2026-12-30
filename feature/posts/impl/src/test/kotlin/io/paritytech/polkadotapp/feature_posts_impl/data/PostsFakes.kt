package io.paritytech.polkadotapp.feature_posts_impl.data

import io.novasama.substrate_sdk_android.encrypt.SignatureWrapper
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.PostPublisher
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedTopics
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostDraft
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedEntry
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedPost
import io.paritytech.polkadotapp.feature_statement_store_api.data.Statement
import io.paritytech.polkadotapp.feature_statement_store_api.data.StatementStoreService
import io.paritytech.polkadotapp.feature_statement_store_api.data.StatementsPage
import io.paritytech.polkadotapp.feature_statement_store_api.data.TopicFilter
import io.paritytech.polkadotapp.feature_statement_store_api.data.models.StatementStoreMessageProof
import io.paritytech.polkadotapp.feature_statement_store_api.domain.StatementStoreMessageProver
import io.novasama.substrate_sdk_android.koltinx_serialization_scale.binary.BinaryScale
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

internal val ALICE: AccountId = ByteArray(32) { 1 }.toDataByteArray()
internal val BOB: AccountId = ByteArray(32) { 2 }.toDataByteArray()

internal val TOPICS = FeedTopics("app.xlo.test")

private val VALID = SignatureWrapper.Sr25519(ByteArray(64) { 1 })
private val FORGED = SignatureWrapper.Sr25519(ByteArray(64) { 0 })
private val UNREADABLE = SignatureWrapper.Sr25519(ByteArray(3))

internal fun feedOf(
    signer: AccountId,
    vararg posts: FeedEntry,
    topicOf: AccountId = signer,
    expiry: ULong = 1u,
    forged: Boolean = false,
): Statement = Statement(
    proof = StatementStoreMessageProof(if (forged) FORGED else VALID, signer.value),
    body = Statement.Body(
        channel = TOPICS.feedTopic(topicOf),
        expiry = expiry,
        topic1 = TOPICS.feedTopic(topicOf),
        data = encodeV1(posts.toList()),
    ),
)

// What the first version of XLo published.
internal fun encodeV1(entries: List<FeedEntry>): ByteArray = byteArrayOf(1) + BinaryScale.encodeToByteArray(ListSerializer(FeedEntry.serializer()), entries)

internal fun Statement.withUnreadableSignature() = Statement(StatementStoreMessageProof(UNREADABLE, proof.publicKey), body)

internal object FakeProver : StatementStoreMessageProver {
    override suspend fun generateMessageProof(statementBody: Statement.Body) = error("XLo never signs")

    override suspend fun verifyMessageProof(statementBody: Statement.Body, proof: StatementStoreMessageProof) =
        proof.signature.signature.also { require(it.size == 64) { "Not a signature" } }.contentEquals(VALID.signature)

    override suspend fun verifyBytes(data: ByteArray, proof: StatementStoreMessageProof) = error("Not used")
}

// Like SayLo: signs for one account and refuses a feed built from an outdated one.
internal class FakeFeedOwner(private val me: AccountId, private val store: FakeStatementStore) : FeedOwner {
    val failures = ArrayDeque<FeedPublishFailure>()
    var publications = 0
    var lastPhoto: ByteArray? = null
    override val account = MutableStateFlow<AccountId?>(me)

    override suspend fun publish(feed: ByteArray, current: ByteArray?, photo: ByteArray): Result<Unit> {
        lastPhoto = photo
        publications++
        failures.removeFirstOrNull()?.let { return Result.failure(FeedPublishException(it)) }
        val stored = store.stored.lastOrNull { it.proof.publicKey.contentEquals(me.value) }
        if (!(stored?.body?.data contentEquals current)) return Result.failure(FeedPublishException(FeedPublishFailure.Conflict))

        val topic = TOPICS.feedTopic(me)
        val body = Statement.Body(channel = topic, expiry = (stored?.body?.expiry ?: 0u) + 1u, topic1 = topic, data = feed)
        return store.submitStatement(Statement(StatementStoreMessageProof(VALID, me.value), body))
    }
}

// Like a node: a statement replaces the one with the same signer and channel only when its expiry is higher.
internal class FakeStatementStore : StatementStoreService {
    val stored = mutableListOf<Statement>()
    val pages = MutableSharedFlow<Result<StatementsPage>>(replay = 10)
    val subscriptions = mutableListOf<TopicFilter>()
    var fetchError: Throwable? = null

    override suspend fun submitStatement(statement: Statement): Result<Unit> = runCatching {
        val previous = stored.firstOrNull {
            it.proof.publicKey.contentEquals(statement.proof.publicKey) && it.body.channel.contentEquals(statement.body.channel)
        }
        check(previous == null || statement.body.expiry > previous.body.expiry) { "ChannelPriorityTooLow" }
        stored.remove(previous)
        stored.add(statement)
    }

    override suspend fun submitStatementOnce(statement: Statement) = submitStatement(statement)

    override suspend fun fetchStatements(filter: TopicFilter): Result<List<Statement>> {
        return fetchError?.let { Result.failure(it) } ?: Result.success(stored.toList())
    }

    override fun subscribeStatements(filter: TopicFilter): Flow<Result<StatementsPage>> {
        subscriptions += filter
        return pages
    }
}

internal fun entry(createdAtSeconds: Long, text: String) = FeedEntry(createdAtSeconds, text, replyTo = null)

internal fun FeedEntry.postId(author: AccountId) = FeedPost(this, media = emptyList(), quote = null).postId(author)

internal fun draft(text: String) = PostDraft(text, replyTo = null, quote = null, media = emptyList())

internal suspend fun PostPublisher.publishText(text: String) = publish(listOf(draft(text)))

