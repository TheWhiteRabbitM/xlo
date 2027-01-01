@file:OptIn(ExperimentalTime::class)

package io.paritytech.polkadotapp.feature_posts_impl.data

import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestion
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestionException
import io.paritytech.polkadotapp.feature_posts_api.domain.OldTestPosts
import io.paritytech.polkadotapp.feature_posts_api.domain.model.Changed
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostDraft
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.ProfileChanges
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicProfile
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedProfile
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.OwnFeedStorage
import io.paritytech.polkadotapp.feature_statement_store_api.data.Statement
import kotlinx.coroutines.flow.first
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

    private val storage = OwnFeedStorage(preferences, FeedCodec(), OldTestPosts(mayExist = false))
    private val latest = LatestOwnFeed(storage)
    private val editor = OwnFeedEditor(owner, store, FeedStatementVerifier(FakeProver, TOPICS), FeedCodec(), TOPICS, storage, latest)
    private val profiles = RealProfileRepository(owner, storage, editor)
    private val onNetwork = OwnFeedOnNetwork()
    private val savedPosts = RealSavedPostsRepository(owner, latest, storage, onNetwork, editor, FeedCodec())
    private val publisher = RealPostPublisher(editor, owner, latest, FeedCodec()) { Instant.fromEpochSeconds(now++) }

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
    fun `old test posts and likes stay out of the public space and the profile goes on`() = runTest {
        val parent = PostRef(BOB, entry(1, "parent").postId(BOB))
        publisher.publishText("only a test").getOrThrow()
        profiles.save(PublicProfile("Alice", "", avatar = null, cover = 0, coverPhoto = ALICE)).getOrThrow()
        RealReactionRepository(owner, latest, editor) { Instant.fromEpochSeconds(now++) }.set(PostReactionKind.Like, parent, isOn = true).getOrThrow()
        assertEquals(1, feed().likes.size)
        store.stored.clear()

        val newStorage = OwnFeedStorage(preferences, FeedCodec(), OldTestPosts(mayExist = true))
        val newLatest = LatestOwnFeed(newStorage)
        val newEditor = OwnFeedEditor(owner, store, FeedStatementVerifier(FakeProver, TOPICS), FeedCodec(), TOPICS, newStorage, newLatest)
        val newPublisher = RealPostPublisher(newEditor, owner, newLatest, FeedCodec()) { Instant.fromEpochSeconds(now++) }
        assertEquals("Alice", RealProfileRepository(owner, newStorage, newEditor).profiles.value[ALICE]?.name)
        assertTrue(newStorage.feedOf(ALICE).likes.isEmpty())

        newPublisher.publishText("public").getOrThrow()
        assertEquals(listOf("public"), texts())
        assertTrue(feed().likes.isEmpty())
        assertEquals("Alice", feed().profile?.name)
        assertEquals(ALICE, feed().coverPhoto)

        store.stored.clear()
        newPublisher.publishText("next").getOrThrow()
        assertEquals(listOf("next", "public"), texts())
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

    @Test
    fun `after a while the user decides whether lost posts come back`() = runTest {
        publisher.publishText("first").getOrThrow()
        store.stored.clear()
        val restarted = editor()

        val question = (publisherWith(restarted).publishText("second").exceptionOrNull() as FeedQuestionException).question
        assertEquals(FeedQuestion.Lost(ALICE, posts = 1), question)
        assertTrue(store.stored.isEmpty())

        restarted.answer(question, isYes = true).getOrThrow()
        publisherWith(restarted).publishText("second").getOrThrow()
        assertEquals(listOf("second", "first"), texts())
    }

    @Test
    fun `lost posts that are refused never come back and the profile stays`() = runTest {
        profiles.save(PublicProfile("Alice", "", avatar = null, cover = 0, coverPhoto = null)).getOrThrow()
        publisher.publishText("deleted elsewhere").getOrThrow()
        store.stored.clear()
        val restarted = editor()

        restarted.answer(FeedQuestion.Lost(ALICE, posts = 1), isYes = false).getOrThrow()
        publisherWith(restarted).publishText("new").getOrThrow()

        assertEquals(listOf("new"), texts())
        assertEquals("Alice", feed().profile?.name)
    }

    @Test
    fun `a profile that pushes old posts out asks first`() = runTest {
        repeat(9) { publisher.publishText("$it".repeat(1000)).getOrThrow() }
        val before = texts()
        val profile = PublicProfile("Alice", "x".repeat(160), avatar = ByteArray(1900) { it.toByte() }.toDataByteArray(), cover = 0, coverPhoto = null)

        val question = (profiles.save(profile).exceptionOrNull() as FeedQuestionException).question
        assertTrue(question is FeedQuestion.Leaving)
        assertEquals(before, texts())

        editor.answer(question, isYes = true).getOrThrow()
        profiles.save(profile).getOrThrow()
        assertEquals(before.dropLast(question.posts), texts())
    }

    @Test
    fun `it is known before how many posts leave`() = runTest {
        repeat(20) { publisher.publishText("post $it").getOrThrow() }

        assertEquals(1, publisher.postsLeavingWith(listOf(draft("one more"))))
        assertEquals(2, publisher.postsLeavingWith(listOf(draft("one"), draft("two"))))
        assertEquals(20, texts().size)
    }

    @Test
    fun `a name changed before the profile is read deletes nothing else`() = runTest {
        profiles.save(PublicProfile("Alice", "Hello", avatar = ALICE, cover = 3, coverPhoto = BOB)).getOrThrow()
        saved.clear()

        val fresh = editor()
        RealProfileRepository(owner, storage, fresh).save(ProfileChanges.NONE.copy(name = "Alicia")).getOrThrow()

        assertEquals(PublicProfile("Alicia", "Hello", avatar = ALICE, cover = 3, coverPhoto = BOB), feed().profile?.toProfile(feed().coverPhoto))
    }

    @Test
    fun `a post that the network did not keep stays on the phone and can be published again`() = runTest {
        publisher.publishText("kept").getOrThrow()
        val old = feedData()
        publisher.publishText("dropped").getOrThrow()

        assertTrue(savedPosts().first().posts.isEmpty())
        onNetwork.update(OwnFeedAnswer(ALICE, old))
        val arriving = savedPosts().first()
        assertEquals(listOf("dropped"), arriving.posts.map { it.text })
        assertTrue(arriving.areArriving)

        store.stored.clear()
        onNetwork.update(OwnFeedAnswer(ALICE, data = null))
        val offline = savedPosts().first { !it.areArriving }
        assertEquals(listOf("dropped", "kept"), offline.posts.map { it.text })

        savedPosts.publishAgain().getOrThrow()
        assertEquals(listOf("dropped", "kept"), texts())
        onNetwork.update(OwnFeedAnswer(ALICE, feedData()))
        assertTrue(savedPosts().first().posts.isEmpty())
    }

    @Test
    fun `what another phone deleted is not called missing`() = runTest {
        publisher.publishText("deleted elsewhere").getOrThrow()

        onNetwork.update(OwnFeedAnswer(ALICE, encodeV1(emptyList())))

        assertTrue(savedPosts().first().posts.isEmpty())
    }

    private fun savedPosts() = savedPosts.savedPosts()

    private fun feedData() = store.stored.single().body.data

    private fun editor() = OwnFeedEditor(owner, store, FeedStatementVerifier(FakeProver, TOPICS), FeedCodec(), TOPICS, storage, LatestOwnFeed(storage))

    private fun publisherWith(editor: OwnFeedEditor) = RealPostPublisher(editor, owner, latest, FeedCodec()) { Instant.fromEpochSeconds(now++) }

    private suspend fun RealProfileRepository.save(profile: PublicProfile) =
        save(ProfileChanges(profile.name, profile.bio, Changed(profile.avatar), profile.cover, Changed(profile.coverPhoto)))

    private fun feed(): Feed {
        val own = store.stored.single { it.proof.publicKey.contentEquals(ALICE.value) }
        return FeedCodec().decode(own.body.data).getOrThrow()
    }

    private fun posts() = feed().posts.map { it.toPost(ALICE) }

    private fun texts(): List<String> = posts().map { it.text }
}
