package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestion
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestionException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestions
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedTopics
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.OwnFeedStorage
import io.paritytech.polkadotapp.feature_statement_store_api.data.Statement
import io.paritytech.polkadotapp.feature_statement_store_api.data.StatementStoreService
import io.paritytech.polkadotapp.feature_statement_store_api.data.TopicFilter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val FETCH_TIMEOUT = 20.seconds
private val PUBLISH_INTERVAL = 11.seconds

// A node may not have yet what this phone has just sent.
private val ARRIVAL_TIME = 10.minutes

/** @property onNetwork what the network has now; [complete] is what the user last published, even if the network lost it. */
class OwnFeed(val author: AccountId, val onNetwork: Feed, val complete: Feed)

class FeedEdit(val feed: Feed, val newestKept: Int)

/**
 * The only way to change the user's feed. The account can hold only 15 statements, shared with chats, so posts and
 * profile are a single one that replaces itself. If the current feed cannot be read, the edit fails instead of
 * overwriting it. A new chat message can push the feed off the network: the local copy brings it back with the next edit,
 * after asking the user, who may have deleted some of those posts from another phone.
 */
@Singleton
class OwnFeedEditor @Inject constructor(
    private val feedOwner: FeedOwner,
    private val statementStoreService: StatementStoreService,
    private val feedStatementVerifier: FeedStatementVerifier,
    private val feedCodec: FeedCodec,
    private val feedTopics: FeedTopics,
    private val ownFeedStorage: OwnFeedStorage,
    private val latestOwnFeed: LatestOwnFeed,
) : FeedQuestions {
    private val editLock = Mutex()
    private val accepted = ConcurrentHashMap.newKeySet<FeedQuestion>()
    private val publishedAt = MutableStateFlow(emptyMap<AccountId, TimeMark>())

    /** When this phone last published, for each account. */
    val publications: StateFlow<Map<AccountId, TimeMark>> = publishedAt

    /** Publishes what [change] returns; null means that the feed is already as wanted. */
    suspend fun edit(change: (OwnFeed) -> FeedEdit?): Result<AccountId> {
        val author = feedOwner.account.value ?: return Result.failure(FeedPublishException(FeedPublishFailure.NotAllowed))

        return editLock.withLock {
            currentStatement(author).flatMap { current ->
                val onNetwork = current?.let { feedCodec.decode(it.body.data) } ?: Result.success(Feed.EMPTY)

                onNetwork
                    .flatMap { published ->
                        val complete = if (isOutdated(author, current)) ownFeedStorage.feedOf(author) else published
                        val edit = change(OwnFeed(author, published, complete))
                        if (edit == null) Result.success(Unit) else ask(lostPosts(author, current, complete)).flatMap { publish(author, edit, current) }
                    }
                    .map { author }
            }
        }
    }

    override fun answer(question: FeedQuestion, isYes: Boolean): Result<Unit> = runCatching {
        when {
            isYes -> accepted += question
            question is FeedQuestion.Lost -> {
                ownFeedStorage.forgetPosts(question.author)
                latestOwnFeed.update(question.author, latestOwnFeed.of(question.author).copy(posts = emptyList()))
            }
        }
    }

    private fun ask(question: FeedQuestion?): Result<Unit> {
        return if (question == null || question in accepted) Result.success(Unit) else Result.failure(FeedQuestionException(question))
    }

    private fun lostPosts(author: AccountId, current: Statement?, complete: Feed): FeedQuestion? {
        val isOnItsWay = publishedAt.value[author]?.let { it.elapsedNow() < ARRIVAL_TIME } == true
        return if (current != null || isOnItsWay || complete.posts.isEmpty()) null else FeedQuestion.Lost(author, complete.posts.size)
    }

    // Whoever writes a post is told while they write it.
    private fun leavingPosts(author: AccountId, edit: FeedEdit, fitting: Feed): FeedQuestion? {
        val leaving = edit.feed.posts.size - fitting.posts.size
        return if (edit.newestKept > 0 || leaving <= 0) null else FeedQuestion.Leaving(author, leaving)
    }

    private suspend fun publish(author: AccountId, edit: FeedEdit, current: Statement?): Result<Unit> {
        val feed = feedCodec.encodeFitting(edit.feed, edit.newestKept) ?: return Result.failure(FeedPublishException(FeedPublishFailure.TooLong))

        val replaced = current?.body?.data
        val photo = edit.feed.profile?.avatar?.value ?: ByteArray(0)
        return feedCodec.decode(feed).flatMap { fitting ->
            ask(leavingPosts(author, edit, fitting))
                .flatMap { publishInTime(feed, replaced, photo) }
                .onSuccess {
                    ownFeedStorage.save(author, feed, replaced)
                    publishedAt.update { it + (author to TimeSource.Monotonic.markNow()) }
                    latestOwnFeed.update(author, fitting)
                    accepted.clear()
                }
        }
    }

    // SayLo refuses two feeds in a few seconds, which happens to whoever writes a post right after a like.
    private suspend fun publishInTime(feed: ByteArray, replaced: ByteArray?, photo: ByteArray): Result<Unit> {
        val first = feedOwner.publish(feed, replaced, photo)
        if ((first.exceptionOrNull() as? FeedPublishException)?.failure != FeedPublishFailure.TooOften) return first

        delay(PUBLISH_INTERVAL)
        return feedOwner.publish(feed, replaced, photo)
    }

    // A node that is late still has a feed that this phone replaced. Anything else was published later, maybe from another phone.
    private fun isOutdated(author: AccountId, current: Statement?) = current == null || ownFeedStorage.isReplaced(author, current.body.data)

    private suspend fun currentStatement(author: AccountId): Result<Statement?> {
        val filter = TopicFilter.MatchAll(listOf(feedTopics.feedTopic(author)))

        val fetched = withTimeoutOrNull(FETCH_TIMEOUT) { statementStoreService.fetchStatements(filter) }
            ?: Result.failure(FeedPublishException(FeedPublishFailure.Offline))

        return fetched.map { statements ->
            statements
                .filter { feedStatementVerifier.authorOf(it) == author }
                .maxByOrNull { it.body.expiry }
        }
    }
}
