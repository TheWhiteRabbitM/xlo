@file:OptIn(ExperimentalCoroutinesApi::class, ExperimentalTime::class)

package io.paritytech.polkadotapp.feature_posts_impl.data

import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.OldTestPosts
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.OwnFeedStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class RealReactionRepositoryTest {
    private val store = FakeStatementStore()
    private val owner = FakeFeedOwner(ALICE, store)
    private val saved = mutableMapOf<String, String?>()
    private val preferences = mockk<Preferences>(relaxed = true) {
        every { putString(any(), any()) } answers { saved[firstArg()] = secondArg() }
        every { getString(any()) } answers { saved[firstArg()] }
    }

    private val storage = OwnFeedStorage(preferences, FeedCodec(), OldTestPosts(mayExist = false))
    private val latest = LatestOwnFeed(storage)
    private val editor = OwnFeedEditor(owner, store, FeedStatementVerifier(FakeProver, TOPICS), FeedCodec(), TOPICS, storage, latest)
    private var now = 100L
    private val reactions = repository()
    private val publisher = RealPostPublisher(editor, owner, latest, FeedCodec()) { Instant.fromEpochSeconds(now++) }
    private val first = PostRef(BOB, entry(1, "first").postId(BOB))
    private val second = PostRef(BOB, entry(2, "second").postId(BOB))

    @Test
    fun `a like survives a restart and can be taken back`() = runTest {
        reactions.set(PostReactionKind.Like, first, isOn = true).getOrThrow()
        assertEquals(listOf(first), repository().own().first().map { it.post })

        reactions.set(PostReactionKind.Like, first, isOn = false).getOrThrow()
        assertTrue(repository().own().first().isEmpty())
        assertTrue(publishedLikes().isEmpty())
    }

    @Test
    fun `a like taken back stays away when the network loses the feed`() = runTest {
        publisher.publishText("mine").getOrThrow()
        reactions.set(PostReactionKind.Like, first, isOn = true).getOrThrow()
        reactions.set(PostReactionKind.Like, first, isOn = false).getOrThrow()
        store.stored.clear()

        publisher.publishText("later").getOrThrow()

        assertTrue(publishedLikes().isEmpty())
    }

    @Test
    fun `quick taps show at once and go out together`() = runTest {
        val taps = listOf(
            async { reactions.set(PostReactionKind.Like, first, isOn = true) },
            async { reactions.set(PostReactionKind.Like, second, isOn = true) },
            async { reactions.set(PostReactionKind.Share, first, isOn = true) },
        )
        runCurrent()
        assertEquals(3, reactions.own().first().size)
        assertEquals(0, owner.publications)

        taps.forEach { it.await().getOrThrow() }

        assertEquals(1, owner.publications)
        assertEquals(setOf(first, second), publishedLikes().toSet())
    }

    @Test
    fun `a tap that is not published goes back`() = runTest {
        owner.failures += FeedPublishFailure.Offline

        assertTrue(reactions.set(PostReactionKind.Like, first, isOn = true).isFailure)

        assertTrue(reactions.own().first().isEmpty())
    }

    @Test
    fun `every tap knows that the feed was refused, so that all are tried again`() = runTest {
        owner.failures += FeedPublishFailure.Locked
        val taps = listOf(first, second).map { post ->
            async {
                val refused = reactions.set(PostReactionKind.Like, post, isOn = true)
                assertTrue(refused.isFailure)
                reactions.set(PostReactionKind.Like, post, isOn = true).getOrThrow()
            }
        }
        taps.forEach { it.await() }

        assertEquals(setOf(first, second), publishedLikes().toSet())
        assertEquals(2, owner.publications)
    }

    @Test
    fun `a like and its regret publish nothing`() = runTest {
        val on = async { reactions.set(PostReactionKind.Like, first, isOn = true) }
        runCurrent()
        reactions.set(PostReactionKind.Like, first, isOn = false).getOrThrow()
        on.await().getOrThrow()

        assertEquals(0, owner.publications)
    }

    @Test
    fun `a new post keeps the likes and a new like keeps the posts`() = runTest {
        reactions.set(PostReactionKind.Like, first, isOn = true).getOrThrow()
        publisher.publishText("mine").getOrThrow()
        reactions.set(PostReactionKind.Like, second, isOn = true).getOrThrow()

        assertEquals(setOf(first, second), publishedLikes().toSet())
        assertEquals(listOf("mine"), feed().posts.map { it.entry.text })
    }

    private fun repository() = RealReactionRepository(owner, LatestOwnFeed(storage), editor) { Instant.fromEpochSeconds(now++) }

    private fun feed() = FeedCodec().decode(store.stored.single().body.data).getOrThrow()

    private fun publishedLikes() = feed().reactionsOf(ALICE).filter { it.kind == PostReactionKind.Like }.map { it.post }
}
