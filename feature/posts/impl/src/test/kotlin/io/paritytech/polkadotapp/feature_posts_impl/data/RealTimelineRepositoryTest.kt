@file:OptIn(ExperimentalTime::class)

package io.paritytech.polkadotapp.feature_posts_impl.data

import io.mockk.mockk
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedEntry
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedPost
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedProfile
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedReaction
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedReplyRef
import io.paritytech.polkadotapp.feature_statement_store_api.data.Statement
import io.paritytech.polkadotapp.feature_statement_store_api.data.StatementsPage
import io.paritytech.polkadotapp.feature_statement_store_api.data.TopicFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

private val NOW = Instant.fromEpochSeconds(1_000)

class RealTimelineRepositoryTest {
    private val store = FakeStatementStore()
    private val owner = FakeFeedOwner(ALICE, store).apply { account.value = null }
    private val onNetwork = OwnFeedOnNetwork()
    private val profiles = RealProfileRepository(owner, mockk(), mockk())
    private val reactions = RealReactionRepository(owner, mockk(), mockk()) { NOW }

    @Test
    fun `posts of followed accounts are merged newest first`() = runTest {
        publishPage(feedOf(ALICE, entry(3, "a3"), entry(1, "a1")), feedOf(BOB, entry(2, "b2")))

        val posts = timelineOf(ALICE, BOB).first().getOrThrow().posts

        assertEquals(listOf("a3", "b2", "a1"), posts.map { it.text })
        assertEquals(listOf(ALICE, BOB, ALICE), posts.map { it.author })
    }

    @Test
    fun `forged, misplaced and unfollowed feeds are ignored`() = runTest {
        publishPage(
            feedOf(ALICE, entry(1, "forged"), forged = true),
            feedOf(BOB, entry(1, "under alice's topic"), topicOf = ALICE),
            feedOf(BOB, entry(1, "not followed")),
        )

        assertTrue(timelineOf(ALICE).first().getOrThrow().posts.isEmpty())
    }

    @Test
    fun `a newer feed replaces the old one and a stale copy does not come back`() = runTest {
        publishPage(feedOf(ALICE, entry(1, "old"), expiry = 1u))
        publishPage(feedOf(ALICE, entry(2, "new"), expiry = 2u))
        publishPage(feedOf(ALICE, entry(1, "old"), expiry = 1u))

        val updates = timelineOf(ALICE).take(3).toList().map { page -> page.getOrThrow().posts.map { it.text } }

        assertEquals(listOf(listOf("old"), listOf("new"), listOf("new")), updates)
    }

    @Test
    fun `the profile of an author arrives with their posts`() = runTest {
        val feed = Feed(FeedProfile("Alice", "bio", avatar = null, cover = 1), posts = emptyList(), coverPhoto = null, shares = emptyList(), likes = emptyList())
        val old = feedOf(ALICE)
        publishPage(Statement(old.proof, Statement.Body(old.body.channel, 2u, old.body.topic1, data = requireNotNull(FeedCodec().encodeFitting(feed, newestKept = 0)))))

        assertTrue(timelineOf(ALICE).first().getOrThrow().posts.isEmpty())
        assertEquals("Alice", profiles.profiles.value[ALICE]?.name)
    }

    @Test
    fun `a malformed reply reference is dropped without losing the post`() = runTest {
        val broken = FeedReplyRef(author = byteArrayOf(1).toDataByteArray(), postId = BOB)
        publishPage(feedOf(ALICE, FeedEntry(1, "kept", broken)))

        val post = timelineOf(ALICE).first().getOrThrow().posts.single()

        assertEquals("kept", post.text)
        assertNull(post.replyTo)
    }

    @Test
    fun `a network failure is reported, not shown as an empty timeline`() = runTest {
        store.pages.emit(Result.failure(IllegalStateException("offline")))

        assertTrue(timelineOf(ALICE).first().isFailure)
    }

    @Test
    fun `shares, likes and quotes of others are read`() = runTest {
        val post = FeedReplyRef(BOB, BOB)
        val feed = Feed.EMPTY.copy(
            posts = listOf(FeedPost(entry(1, "look"), media = emptyList(), quote = post)),
            shares = listOf(FeedReaction(2, post)),
            likes = listOf(FeedReaction(3, post), FeedReaction(4, FeedReplyRef(byteArrayOf(1).toDataByteArray(), BOB))),
        )
        publishPage(statementOf(ALICE, feed))

        val read = timelineOf(ALICE).first().getOrThrow()

        assertEquals(PostRef(BOB, PublicPostId(BOB.toString())), read.posts.single().quote)
        assertEquals(listOf(PostReactionKind.Like, PostReactionKind.Share), read.reactions.map { it.kind })
    }

    @Test
    fun `what a stranger repeats is read once`() = runTest {
        val post = FeedPost(entry(1, "twice"), media = emptyList(), quote = null)
        val like = FeedReplyRef(BOB, BOB)
        publishPage(statementOf(ALICE, Feed.EMPTY.copy(posts = listOf(post, post), likes = listOf(FeedReaction(2, like), FeedReaction(3, like)))))

        val read = timelineOf(ALICE).first().getOrThrow()

        assertEquals(1, read.posts.size)
        assertEquals(1, read.reactions.size)
    }

    @Test
    fun `an unreadable signature does not hide the posts of the others`() = runTest {
        publishPage(feedOf(ALICE, entry(1, "broken")).withUnreadableSignature(), feedOf(BOB, entry(2, "fine")))

        assertEquals(listOf("fine"), timelineOf(ALICE, BOB).first().getOrThrow().posts.map { it.text })
    }

    @Test
    fun `a post dated in the future is not kept at the top`() = runTest {
        publishPage(feedOf(ALICE, entry(NOW.epochSeconds + 3600, "tomorrow"), entry(NOW.epochSeconds + 60, "clock a bit ahead")))

        assertEquals(listOf("clock a bit ahead"), timelineOf(ALICE).first().getOrThrow().posts.map { it.text })
    }

    @Test
    fun `nothing is shown before the last page of the first answer`() = runTest {
        store.pages.emit(Result.success(StatementsPage(listOf(feedOf(ALICE, entry(1, "a1"))), isComplete = false)))
        publishPage(feedOf(BOB, entry(2, "b2")))

        assertEquals(listOf("b2", "a1"), timelineOf(ALICE, BOB).first().getOrThrow().posts.map { it.text })
    }

    @Test
    fun `no subscription asks for more topics than a node accepts`() = runTest {
        publishPage()
        val many = Array(300) { index -> ByteArray(32) { (index shr (8 * (it % 2))).toByte() }.toDataByteArray() }

        timelineOf(*many).first()

        val sizes = store.subscriptions.map { (it as TopicFilter.MatchAny).topics.size }
        assertEquals(listOf(128, 128, 44), sizes)
    }

    @Test
    fun `a silent network becomes an error instead of endless loading`() = runTest {
        assertTrue(timelineOf(ALICE).first().isFailure)
    }

    @Test
    fun `posts with an impossible date are left out`() = runTest {
        publishPage(feedOf(ALICE, entry(Long.MIN_VALUE, "before time"), entry(-1, "before 1970"), entry(Long.MAX_VALUE, "far future"), entry(5, "real")))

        assertEquals(listOf("real"), timelineOf(ALICE).first().getOrThrow().posts.map { it.text })
    }

    @Test
    fun `following nobody gives an empty timeline`() = runTest {
        assertTrue(timelineOf().first().getOrThrow().posts.isEmpty())
    }

    private suspend fun publishPage(vararg statements: Statement) {
        store.pages.emit(Result.success(StatementsPage(statements.toList(), isComplete = true)))
    }

    private fun statementOf(author: AccountId, feed: Feed): Statement {
        val old = feedOf(author)
        return Statement(old.proof, Statement.Body(old.body.channel, 2u, old.body.topic1, data = requireNotNull(FeedCodec().encodeFitting(feed, newestKept = 0))))
    }

    private fun timelineOf(vararg authors: AccountId) =
        RealTimelineRepository(store, FeedStatementVerifier(FakeProver, TOPICS), FeedCodec(), TOPICS, profiles, reactions, owner, onNetwork) { NOW }.feedsOf(authors.toSet())
}
