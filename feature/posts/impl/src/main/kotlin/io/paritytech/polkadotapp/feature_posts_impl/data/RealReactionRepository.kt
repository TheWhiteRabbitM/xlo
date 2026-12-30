package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import io.paritytech.polkadotapp.feature_posts_api.domain.ReactionRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReaction
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedReaction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime

// Long enough for a few taps in a row to go out as a single feed.
private val GATHERING_TIME = 1.5.seconds

private data class ReactionKey(val kind: PostReactionKind, val post: PostRef)

/** @property result known once a feed with this change was published or refused. */
private class Wanted(val isOn: Boolean, val atSeconds: Long, val result: CompletableDeferred<Result<Unit>>)

@Singleton
class RealReactionRepository @Inject constructor(
    private val feedOwner: FeedOwner,
    private val latestOwnFeed: LatestOwnFeed,
    private val ownFeedEditor: OwnFeedEditor,
    private val currentTimeContext: CurrentTimeContext,
) : ReactionRepository {

    private val wanted = MutableStateFlow(emptyMap<ReactionKey, Wanted>())
    private val publishLock = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun own(): Flow<List<PostReaction>> = feedOwner.account.flatMapLatest { me ->
        if (me == null) {
            flowOf(emptyList())
        } else {
            combine(latestOwnFeed.feedOf(me), wanted) { feed, wanted -> feed.with(wanted).reactionsOf(me) }
        }
    }

    // It goes on when the screen is closed, because the heart is already lit.
    override suspend fun set(kind: PostReactionKind, post: PostRef, isOn: Boolean): Result<Unit> = withContext(NonCancellable) {
        val key = ReactionKey(kind, post)
        val mine = Wanted(isOn, nowSeconds(), CompletableDeferred())
        val changedMind = wanted.getAndUpdate { it + (key to mine) }[key]
        changedMind?.result?.complete(Result.success(Unit))
        delay(GATHERING_TIME)

        publishLock.withLock {
            if (!mine.result.isCompleted) publish(wanted.value)
        }
        mine.result.await()
    }

    fun onFeedRead(author: AccountId, feed: Feed) {
        if (author == feedOwner.account.value) latestOwnFeed.update(author, feed)
    }

    private suspend fun publish(batch: Map<ReactionKey, Wanted>) {
        var changed = Feed.EMPTY

        val result = ownFeedEditor.edit { own ->
            changed = own.complete.with(batch)
            if (changed == own.onNetwork) null else FeedEdit(changed, newestKept = 0)
        }
            .map { author -> latestOwnFeed.update(author, changed) }

        wanted.update { now -> now.filterNot { (key, value) -> batch[key] === value } }
        batch.values.forEach { it.result.complete(result) }
    }

    private fun Feed.with(wanted: Map<ReactionKey, Wanted>) = copy(
        shares = shares.with(wanted, PostReactionKind.Share),
        likes = likes.with(wanted, PostReactionKind.Like),
    )

    private fun List<FeedReaction>.with(wanted: Map<ReactionKey, Wanted>, kind: PostReactionKind): List<FeedReaction> {
        val changes = wanted.filterKeys { it.kind == kind }.mapKeys { it.key.post.toFeedReplyRef() }
        val alreadyOn = filter { changes[it.post]?.isOn != false }
        val known = alreadyOn.map { it.post }.toSet()
        val added = changes.filter { (post, change) -> change.isOn && post !in known }.map { (post, change) -> FeedReaction(change.atSeconds, post) }

        return (added + alreadyOn).sortedByDescending { it.createdAtSeconds }
    }

    @OptIn(ExperimentalTime::class)
    private fun nowSeconds(): Long = currentTimeContext.currentTime().epochSeconds
}

fun Feed.reactionsOf(author: AccountId): List<PostReaction> {
    return shares.mapNotNull { it.toReactionOrNull(PostReactionKind.Share, author) } + likes.mapNotNull { it.toReactionOrNull(PostReactionKind.Like, author) }
}
