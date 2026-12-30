@file:OptIn(ExperimentalTime::class)

package io.paritytech.polkadotapp.feature_posts_impl.data

import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostDraft
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicProfile
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedProfile
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.OwnFeedStorage
import io.paritytech.polkadotapp.feature_statement_store_api.data.Statement
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class RealPostPublisherTest {
    private val store = FakeStatementStore()
    private val owner = FakeFeedOwner(ALICE, store)
    private var now = 100L
    private val saved = mutableMapOf<String, String?>()
    private val preferences = mockk<Preferences>(relaxed = true) {
        every { putString(any(), any()) } answers { saved[firstArg()] = secondArg() }
        every { getString(any()) } answers { saved[firstArg()] }
    }

    private val storage = OwnFeedStorage(preferences, FeedCodec())
    private val editor = OwnFeedEditor(owner, store, FeedStatementVerifier(FakeProver, TOPICS), FeedCodec(), TOPICS, storage)
    private val profiles = RealProfileRepository(owner, storage, editor)
    private val publisher = RealPostPublisher(editor) { Instant.fromEpochSeconds(now++) }

    @Test
    fun `any number of posts takes a single statement`() = runTest {
        repeat(30) { publisher.publishText("post $it").getOrThrow() }

        assertEquals(1, store.stored.size)
        assertEquals((29 downTo 10).map { "post $it" }, texts())
    }

    @Test
    fun `an unreadable network never overwrites the feed`() = runTest {
        publisher.publishText("kept").getOrThrow()
        store.fetchError = IllegalStateException("offline")

        assertTrue(publisher.publishText("lost").isFailure)
        assertEquals(listOf("kept"), texts())
    }

    @Test
    fun `a feed from a newer version is not overwritten`() = runTest {
        val feed = feedOf(ALICE)
        val newer = Statement(feed.proof, Statement.Body(feed.body.channel, 1u, feed.body.topic1, data = byteArrayOf(9)))
        store.stored += newer

        assertTrue(publisher.publishText("hello").isFailure)
        assertEquals(listOf(newer), store.stored)
    }

    @Test
    fun `nobody signed in means nothing is published`() = runTest {
        owner.account.value = null

        assertTrue(publisher.publishText("hello").isFailure)
        assertTrue(store.stored.isEmpty())
    }

    @Test
    fun `posts dropped by the network come back with the next one`() = runTest {
        publisher.publishText("first").getOrThrow()
        store.stored.clear()

        publisher.publishText("second").getOrThrow()

        assertEquals(listOf("second", "first"), texts())
    }

    @Test
    fun `retrying a post that had gone through does not post it twice`() = runTest {
        val first = publisher.publishText("once").getOrThrow()

        assertEquals(first, publisher.publishText("once").getOrThrow())
        assertEquals(listOf("once"), texts())
    }

    @Test
    fun `strangers writing under our topic are not republished`() = runTest {
        store.stored += feedOf(BOB, entry(1, "spam"), topicOf = ALICE)

        publisher.publishText("mine").getOrThrow()

        assertEquals(listOf("mine"), texts())
    }

    @Test
    fun `blank and oversized posts are refused`() = runTest {
        assertTrue(publisher.publishText("  ").isFailure)
        assertTrue(publisher.publishText("a".repeat(1025)).isFailure)
        assertTrue(store.stored.isEmpty())
    }

    @Test
    fun `a reply keeps the reference to its parent`() = runTest {
        val parent = PostRef(BOB, entry(1, "parent").postId(BOB))

        publisher.publish(listOf(PostDraft("reply", parent, quote = null, media = emptyList()))).getOrThrow()

        assertEquals(parent, posts().single().replyTo)
    }

    @Test
    fun `files that were not stored are refused instead of being lost`() = runTest {
        val photo = PostMedia(PostMediaType.Image, "content://photo", width = 4, height = 3)

        assertTrue(publisher.publish(listOf(PostDraft("look", replyTo = null, quote = null, media = listOf(photo)))).isFailure)
        assertTrue(store.stored.isEmpty())
    }

    @Test
    fun `stored photos and gifs are published with the post`() = runTest {
        val media = listOf(PostMediaType.Image, PostMediaType.Gif).map { PostMedia(it, PostMedia.uriOf(BOB), width = 4, height = 3) }

        publisher.publish(listOf(PostDraft("", replyTo = null, quote = null, media))).getOrThrow()

        assertEquals(media, posts().single().media)
    }

    @Test
    fun `each post of a thread replies to the one before it`() = runTest {
        val ids = publisher.publish(listOf(draft("one"), draft("two"), draft("three"))).getOrThrow()

        val posts = posts().sortedBy { it.createdAtSeconds }
        assertEquals(listOf("one", "two", "three"), posts.map { it.text })
        assertEquals(ids, posts.map { it.id })
        assertEquals(listOf(null, posts[0].ref, posts[1].ref), posts.map { it.replyTo })
    }

    @Test
    fun `retrying a thread that had gone through does not post it twice`() = runTest {
        val thread = listOf(draft("one"), draft("two"), draft("three"))
        val ids = publisher.publish(thread).getOrThrow()

        assertEquals(ids, publisher.publish(thread).getOrThrow())
        assertEquals(3, posts().size)
    }

    @Test
    fun `a thread that does not fit is refused whole`() = runTest {
        publisher.publishText("before").getOrThrow()

        val refused = publisher.publish(List(4) { draft("€".repeat(1023) + it) }).exceptionOrNull()

        assertEquals(FeedPublishFailure.TooLong, (refused as FeedPublishException).failure)
        assertEquals(listOf("before"), texts())
    }

    @Test
    fun `posts keep the profile and the profile keeps the posts`() = runTest {
        val profile = PublicProfile("Alice", "Hello", avatar = ALICE, cover = 3, coverPhoto = BOB)

        publisher.publishText("before").getOrThrow()
        profiles.save(profile).getOrThrow()
        publisher.publishText("after").getOrThrow()

        assertEquals(listOf("after", "before"), texts())
        assertEquals(profile, feed().profile?.toProfile(feed().coverPhoto))
        assertEquals(profile, profiles.profiles.value[ALICE])
    }

    @Test
    fun `a profile dropped by the network comes back with the next post`() = runTest {
        profiles.save(PublicProfile("Alice", "", avatar = null, cover = 0, coverPhoto = ALICE)).getOrThrow()
        store.stored.clear()

        publisher.publishText("hello").getOrThrow()

        assertEquals("Alice", feed().profile?.name)
        assertEquals(ALICE, feed().coverPhoto)
        assertEquals("Alice", RealProfileRepository(owner, storage, editor).profiles.value[ALICE]?.name)
    }

    @Test
    fun `a quote is published with its post`() = runTest {
        val quoted = PostRef(BOB, entry(1, "parent").postId(BOB))

        val id = publisher.publish(listOf(PostDraft("so true", replyTo = null, quoted, media = emptyList()))).getOrThrow().single()

        assertEquals(quoted, posts().single().quote)
        assertEquals(id, posts().single().id)
    }

    @Test
    fun `a node that is late does not make the last post disappear`() = runTest {
        publisher.publishText("first").getOrThrow()
        val late = store.stored.single()
        publisher.publishText("second").getOrThrow()
        publisher.publishText("third").getOrThrow()
        store.stored.clear()
        store.stored += late

        publisher.publishText("fourth").getOrThrow()

        assertEquals(listOf("fourth", "third", "second", "first"), texts())
    }

    @Test
    fun `a deleted post leaves the others and the profile where they are`() = runTest {
        val profile = PublicProfile("Alice", bio = "Hi", cover = 1, avatar = null, coverPhoto = null)
        profiles.save(profile).getOrThrow()
        publisher.publishText("first").getOrThrow()
        val wrong = publisher.publishText("wrong").getOrThrow().single()
        publisher.publishText("last").getOrThrow()

        publisher.delete(PostRef(ALICE, wrong)).getOrThrow()

        assertEquals(listOf("last", "first"), texts())
        assertEquals("Alice", FeedCodec().decode(store.stored.single().body.data).getOrThrow().profile?.name)
    }

    @Test
    fun `a deleted post does not come back with the next one`() = runTest {
        val wrong = publisher.publishText("wrong").getOrThrow().single()
        val old = store.stored.toList()
        publisher.delete(PostRef(ALICE, wrong)).getOrThrow()
        store.stored.clear()
        store.stored += old

        publisher.publishText("next").getOrThrow()

        assertEquals(listOf("next"), texts())
    }

    @Test
    fun `a deleted post can be written again at once`() = runTest {
        val first = publisher.publishText("again").getOrThrow().single()
        val old = store.stored.toList()
        publisher.delete(PostRef(ALICE, first)).getOrThrow()
        store.stored.clear()
        store.stored += old

        val second = publisher.publishText("again").getOrThrow().single()

        assertTrue(first != second)
        assertEquals(listOf("again"), texts())
    }

    @Test
    fun `a post is not deleted when the feed cannot be read`() = runTest {
        val post = publisher.publishText("kept").getOrThrow().single()
        store.fetchError = IllegalStateException("offline")

        assertTrue(publisher.delete(PostRef(ALICE, post)).isFailure)
        assertEquals(listOf("kept"), texts())
    }

    @Test
    fun `every publication carries the photo of the profile`() = runTest {
        publisher.publishText("no photo yet").getOrThrow()
        assertEquals(0, owner.lastPhoto?.size)

        profiles.save(PublicProfile("Alice", bio = "", cover = 0, avatar = byteArrayOf(1, 2).toDataByteArray(), coverPhoto = null)).getOrThrow()
        publisher.publishText("with a photo").getOrThrow()

        assertEquals(listOf<Byte>(1, 2), owner.lastPhoto?.toList())
    }

    @Test
    fun `what another phone removed does not come back`() = runTest {
        publisher.publishText("removed elsewhere").getOrThrow()
        store.stored.clear()
        store.stored += feedOf(ALICE, entry(1, "kept"), expiry = 9u)

        publisher.publishText("new").getOrThrow()

        assertEquals(listOf("new", "kept"), texts())
    }

    @Test
    fun `a post right after another one waits instead of failing`() = runTest {
        owner.failures += FeedPublishFailure.TooOften

        publisher.publishText("patient").getOrThrow()

        assertEquals(listOf("patient"), texts())
    }

    @Test
    fun `a stranger's profile cannot break the screens`() {
        val hostile = FeedProfile("a\u202Eb\n\n  c", "x".repeat(5000), avatar = ByteArray(5000).toDataByteArray(), cover = 99).toProfile(coverPhoto = ByteArray(5).toDataByteArray())

        assertEquals(PublicProfile("ab c", "x".repeat(160), avatar = null, cover = 0, coverPhoto = null), hostile)
    }

    private fun feed(): Feed {
        val own = store.stored.single { it.proof.publicKey.contentEquals(ALICE.value) }
        return FeedCodec().decode(own.body.data).getOrThrow()
    }

    private fun posts() = feed().posts.map { it.toPost(ALICE) }

    private fun texts(): List<String> = posts().map { it.text }
}
