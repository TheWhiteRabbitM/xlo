package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import io.paritytech.polkadotapp.feature_posts_api.domain.PostPublisher
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_MEDIA
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_THREAD_POSTS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostDraft
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedEntry
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedPost
import javax.inject.Inject
import kotlin.time.ExperimentalTime

private const val RETRY_WINDOW_SECONDS = 5 * 60

class RealPostPublisher @Inject constructor(
    private val ownFeedEditor: OwnFeedEditor,
    private val feedOwner: FeedOwner,
    private val latestOwnFeed: LatestOwnFeed,
    private val feedCodec: FeedCodec,
    private val currentTimeContext: CurrentTimeContext,
) : PostPublisher {
    override suspend fun publish(thread: List<PostDraft>): Result<List<PublicPostId>> {
        if (thread.isEmpty() || thread.size > MAX_THREAD_POSTS) return Result.failure(IllegalArgumentException("A thread has 1 to $MAX_THREAD_POSTS posts"))
        if (!thread.all { it.isValid() }) return Result.failure(IllegalArgumentException("Empty post, too long, or with files that are not stored"))

        val now = nowSeconds()
        var published = emptyList<FeedPost>()

        return ownFeedEditor.edit { own ->
            // A node that is late still has what was deleted.
            val alreadyPublished = own.onNetwork.posts.filter { it in own.complete.posts }.recentCopyOf(thread, own.author, now)
            published = alreadyPublished ?: thread.toPosts(own.author, now)

            if (alreadyPublished != null) null else FeedEdit(own.complete.copy(posts = published.reversed() + own.complete.posts), newestKept = published.size)
        }
            .map { author -> published.map { it.postId(author) } }
    }

    override suspend fun postsLeavingWith(thread: List<PostDraft>): Int {
        val author = feedOwner.account.value ?: return 0
        val current = latestOwnFeed.of(author)
        val added = thread.toPosts(author, nowSeconds()).reversed()
        val fitting = feedCodec.encodeFitting(current.copy(posts = added + current.posts), newestKept = added.size)?.let { feedCodec.decode(it).getOrNull() }
        return if (fitting == null) 0 else current.posts.size - (fitting.posts.size - added.size)
    }

    override suspend fun delete(post: PostRef): Result<Unit> {
        return ownFeedEditor.edit { own ->
            val reference = post.toFeedReplyRef()
            val left = own.complete.copy(
                posts = own.complete.posts.filterNot { it.postId(own.author) == post.id },
                shares = own.complete.shares.filterNot { it.post == reference },
                likes = own.complete.likes.filterNot { it.post == reference },
            )

            if (left == own.onNetwork) null else FeedEdit(left, newestKept = 0)
        }
            .map { }
    }

    private fun PostDraft.isValid(): Boolean {
        val hasContent = text.isNotBlank() || media.isNotEmpty()

        return hasContent && text.length <= MAX_POST_CHARS && media.size <= MAX_POST_MEDIA && media.all { it.toFeedMedia() != null }
    }

    private fun List<PostDraft>.toPosts(author: AccountId, now: Long): List<FeedPost> {
        val posts = mutableListOf<FeedPost>()

        forEachIndexed { index, draft ->
            val replyTo = posts.lastOrNull()?.let { PostRef(author, it.postId(author)) } ?: draft.replyTo
            val entry = FeedEntry(now - (lastIndex - index), draft.text, replyTo?.toFeedReplyRef())
            posts += FeedPost(entry, draft.media.mapNotNull { it.toFeedMedia() }, draft.quote?.toFeedReplyRef())
        }

        return posts
    }

    // An attempt that got no answer may have gone through: trying again must not post twice.
    private fun List<FeedPost>.recentCopyOf(thread: List<PostDraft>, author: AccountId, now: Long): List<FeedPost>? {
        val copies = mutableListOf<FeedPost>()

        thread.forEach { draft ->
            val replyTo = copies.lastOrNull()?.let { PostRef(author, it.postId(author)) } ?: draft.replyTo
            copies += firstOrNull { it.isRecentCopyOf(draft, replyTo, now) } ?: return null
        }

        return copies
    }

    private fun FeedPost.isRecentCopyOf(draft: PostDraft, replyTo: PostRef?, now: Long): Boolean {
        val sameContent = entry.text == draft.text && media == draft.media.mapNotNull { it.toFeedMedia() } && quote == draft.quote?.toFeedReplyRef()

        return sameContent && entry.replyTo == replyTo?.toFeedReplyRef() && now - entry.createdAtSeconds < RETRY_WINDOW_SECONDS
    }

    @OptIn(ExperimentalTime::class)
    private fun nowSeconds(): Long = currentTimeContext.currentTime().epochSeconds
}
