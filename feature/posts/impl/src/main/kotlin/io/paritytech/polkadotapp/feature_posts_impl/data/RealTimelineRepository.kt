package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedTopics
import io.paritytech.polkadotapp.feature_posts_api.domain.TimelineRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import io.paritytech.polkadotapp.feature_statement_store_api.data.Statement
import io.paritytech.polkadotapp.feature_statement_store_api.data.StatementStoreService
import io.paritytech.polkadotapp.feature_statement_store_api.data.StatementsPage
import io.paritytech.polkadotapp.feature_statement_store_api.data.TopicFilter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.retryWhen
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime

// The nodes refuse a subscription to more topics than this.
private const val MAX_TOPICS = 128
private const val MAX_FEED_BYTES = 8 * 1024
private const val MAX_FEED_POSTS = 20
private const val MAX_FEED_REACTIONS = 100
private const val MAX_RETRY_DOUBLINGS = 4

private val ANSWER_TIMEOUT = 15.seconds
private val RETRY_DELAY = 5.seconds
private val MAX_CLOCK_ERROR = 10.minutes

private class KnownFeed(val expiry: ULong, val feed: Feed)

private sealed interface FeedEvent {
    class Page(val group: Int, val content: Result<StatementsPage>) : FeedEvent

    data object TimeIsUp : FeedEvent
}

@Singleton
class RealTimelineRepository @Inject constructor(
    private val statementStoreService: StatementStoreService,
    private val feedStatementVerifier: FeedStatementVerifier,
    private val feedCodec: FeedCodec,
    private val feedTopics: FeedTopics,
    private val profileRepository: RealProfileRepository,
    private val reactionRepository: RealReactionRepository,
    private val feedOwner: FeedOwner,
    private val ownFeedOnNetwork: OwnFeedOnNetwork,
    private val currentTimeContext: CurrentTimeContext,
) : TimelineRepository {
    private val knownFeeds = ConcurrentHashMap<AccountId, KnownFeed>()

    override fun feedsOf(authors: Set<AccountId>): Flow<Result<PublicFeeds>> {
        if (authors.isEmpty()) return flowOf(Result.success(PublicFeeds.EMPTY))

        return observe(authors).retryWhen { cause, attempt ->
            if (authors.none(knownFeeds::containsKey)) emit(Result.failure(cause))
            delay(RETRY_DELAY * (1 shl attempt.coerceAtMost(MAX_RETRY_DOUBLINGS.toLong()).toInt()))
            true
        }
    }

    // Nothing is shown before every group has answered, or posts would jump around while they arrive.
    private fun observe(authors: Set<AccountId>): Flow<Result<PublicFeeds>> = flow {
        val groups = authors.chunked(MAX_TOPICS)
        val pages = groups.mapIndexed { group, members ->
            statementStoreService.subscribeStatements(TopicFilter.MatchAny(members.map(feedTopics::feedTopic))).map { FeedEvent.Page(group, it) }
        }
        val timeout = flow {
            delay(ANSWER_TIMEOUT)
            emit(FeedEvent.TimeIsUp)
        }

        val answered = mutableSetOf<Int>()
        var lastError: Throwable = IllegalStateException("The network did not answer")
        var isTimeUp = false
        var ownFeed: Statement? = null

        merge(timeout, *pages.toTypedArray()).collect { event ->
            val wasReady = isTimeUp || answered.size == groups.size

            when (event) {
                FeedEvent.TimeIsUp -> isTimeUp = true
                is FeedEvent.Page -> {
                    event.content
                        .onSuccess { page ->
                            val me = feedOwner.account.value
                            val own = page.statements.filter { statement -> putIfNewer(statement, authors).let { it != null && it == me } }
                            ownFeed = (own + listOfNotNull(ownFeed)).maxByOrNull { it.body.expiry }
                            // The feed kept from an earlier answer does not count: the network may have dropped it since.
                            if (me != null && me in groups[event.group] && (page.isComplete || ownFeed != null)) {
                                ownFeedOnNetwork.update(OwnFeedAnswer(me, ownFeed?.body?.data))
                            }
                        }
                        .onFailure { lastError = it }
                    if (event.content.fold(onSuccess = { it.isComplete }, onFailure = { true })) answered += event.group
                }
            }

            val isReady = isTimeUp || answered.size == groups.size
            val hasFeeds = authors.any(knownFeeds::containsKey)
            val hasFailed = !hasFeeds && (answered.isEmpty() || (event as? FeedEvent.Page)?.content?.isFailure == true)

            when {
                !isReady || (event == FeedEvent.TimeIsUp && wasReady) -> Unit
                hasFailed -> emit(Result.failure(lastError))
                else -> emit(Result.success(feedsKnownOf(authors)))
            }
        }
    }

    /** The author of [statement], null if it is not a feed of one of the [authors]. */
    private suspend fun putIfNewer(statement: Statement, authors: Set<AccountId>): AccountId? {
        if (statement.body.data.size > MAX_FEED_BYTES) return null
        val author = feedStatementVerifier.authorOf(statement)?.takeIf { it in authors } ?: return null
        val expiry = statement.body.expiry
        val known = knownFeeds[author]

        if (known == null || expiry > known.expiry) {
            val feed = feedCodec.decode(statement.body.data).getOrNull()
            knownFeeds[author] = KnownFeed(expiry, feed ?: Feed.EMPTY)

            if (feed != null) {
                profileRepository.onFeedRead(author, feed)
                reactionRepository.onFeedRead(author, feed)
            }
        }

        return author
    }

    @OptIn(ExperimentalTime::class)
    private fun feedsKnownOf(authors: Set<AccountId>): PublicFeeds {
        val feeds = authors.mapNotNull { author -> knownFeeds[author]?.let { author to it.feed } }
        // Strangers can write anything: the same post twice would break a list, and an impossible date would keep a post at the top.
        val possible = 0..(currentTimeContext.currentTime() + MAX_CLOCK_ERROR).epochSeconds

        return PublicFeeds(
            posts = feeds.flatMap { (author, feed) -> feed.posts.take(MAX_FEED_POSTS).map { it.toPost(author) } }
                .filter { it.createdAtSeconds in possible }
                .distinctBy { it.ref }
                .sortedByDescending { it.createdAtSeconds },
            reactions = feeds.flatMap { (author, feed) -> feed.reactionsOf(author).take(MAX_FEED_REACTIONS) }
                .filter { it.createdAtSeconds in possible }
                .distinctBy { Triple(it.kind, it.author, it.post) }
                .sortedByDescending { it.createdAtSeconds },
        )
    }
}
