package app.xlo.android

import app.xlo.android.domain.EntryReason
import app.xlo.android.domain.TimelineEntry
import app.xlo.android.domain.forYou
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReaction
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.system.measureTimeMillis

private const val NOW = 2_000_000L
private const val HOUR = 3_600L

class ForYouTest {
    private val me = demoAccount("me")
    private val friend = demoAccount("friend")

    @Test
    fun `the newest of equal posts comes first`() {
        val feeds = feeds(post("a", hoursAgo = 30), post("b", hoursAgo = 1), post("c", hoursAgo = 5))

        assertEquals(listOf("b", "c", "a"), forYou(feeds).texts())
    }

    @Test
    fun `many people count more than one person who does everything`() {
        val crowd = post("crowd", hoursAgo = 3)
        val single = post("single", hoursAgo = 3)
        val likes = listOf("x", "y", "z").map { like(it, crowd) }
        val repeated = listOf(like("w", single), share("w", single))

        assertEquals("crowd", forYou(PublicFeeds(listOf(single, crowd), likes + repeated)).first().post.text)
    }

    @Test
    fun `who the user follows counts more and is named`() {
        val liked = post("liked by a friend", hoursAgo = 3)
        val other = post("liked by a stranger", hoursAgo = 3)
        val entries = forYou(PublicFeeds(listOf(other, liked), listOf(like("x", other), PostReaction(PostReactionKind.Like, friend, liked.ref, NOW))))

        assertEquals("liked by a friend", entries.first().post.text)
        assertEquals(friend, (entries.first().reason as EntryReason.LikedBy).account)
        assertEquals(1, (entries.last().reason as EntryReason.People).count)
    }

    @Test
    fun `an author does not raise their own post`() {
        val post = post("mine is the best", hoursAgo = 1)

        assertEquals(EntryReason.NewVoice, forYou(PublicFeeds(listOf(post), listOf(like("mine is the best", post)))).single().reason)
    }

    @Test
    fun `one author does not fill the list`() {
        val many = (1..6).map { post("loud $it", hoursAgo = 1, author = "loud") }
        val entries = forYou(feeds(*(many + listOf("a", "b", "c", "d", "e", "f").map { post(it, hoursAgo = 20) }).toTypedArray()))

        val places = entries.take(8).mapIndexedNotNull { index, entry -> index.takeIf { entry.post.author == demoAccount("loud") } }
        assertTrue(places.toString(), places.zipWithNext().all { (first, second) -> second - first > 3 })
        assertEquals(12, entries.size)
    }

    @Test
    fun `a new voice gets a place among popular posts`() {
        val popular = (1..8).map { post("popular $it", hoursAgo = 1) }
        val likes = popular.flatMap { post -> (1..5).map { like("fan $it", post) } }
        val entries = forYou(PublicFeeds(popular + post("quiet", hoursAgo = 40), likes))

        assertEquals(3, entries.indexOfFirst { it.post.text == "quiet" })
    }

    @Test
    fun `one new voice does not take the places of the others`() {
        val popular = (1..20).map { post("popular $it", hoursAgo = 1) }
        val likes = popular.flatMap { post -> (1..5).map { like("fan $it", post) } }
        val loud = (1..20).map { post("loud $it", hoursAgo = 2, author = "loud") }
        val entries = forYou(PublicFeeds(popular + loud + post("quiet", hoursAgo = 200), likes))

        assertEquals(demoAccount("loud"), entries[3].post.author)
        assertEquals("quiet", entries[7].post.text)
    }

    @Test
    fun `answers and the user's old posts are left out, the post just written is first`() {
        val question = post("question", hoursAgo = 1)
        val answer = post("answer", hoursAgo = 1, replyTo = question.ref)
        val old = post("old", hoursAgo = 2, author = "me")
        val just = post("just written", hoursAgo = 0, author = "me")

        val entries = forYou(feeds(question, answer, old, just))

        assertEquals(listOf("just written", "question"), entries.texts())
        assertNull(entries.first().reason)
    }

    @Test
    fun `nobody published yet`() = assertTrue(forYou(PublicFeeds.EMPTY).isEmpty())

    @Test
    fun `everybody's posts are put in order quickly`() {
        val posts = (1..4_000).flatMap { author -> (1..5).map { post("$author/$it", hoursAgo = (author * it % 300).toLong(), author = "a$author") } }
        val reactions = (1..40_000).map { like("a${it % 4_000}", posts[it * 7 % posts.size]) }
        val feeds = PublicFeeds(posts, reactions)
        var size = 0
        val millis = measureTimeMillis { size = forYou(feeds).size }

        println("FOR YOU ${posts.size} posts, ${reactions.size} reactions: $millis ms")
        assertEquals(200, size)
        assertTrue("$millis ms", millis < 5_000)
    }

    private fun forYou(feeds: PublicFeeds) = feeds.forYou(me, followed = setOf(friend), nowSeconds = NOW)

    private fun List<TimelineEntry>.texts() = map { it.post.text }

    private fun feeds(vararg posts: PublicPost) = PublicFeeds(posts.toList(), reactions = emptyList())

    private fun post(text: String, hoursAgo: Long, author: String = text, replyTo: PostRef? = null) = PublicPost(
        id = PublicPostId(text),
        author = account(author),
        text = text,
        createdAtSeconds = NOW - hoursAgo * HOUR,
        replyTo = replyTo,
        quote = null,
        media = emptyList(),
    )

    private fun like(person: String, post: PublicPost) = PostReaction(PostReactionKind.Like, account(person), post.ref, NOW)

    private fun share(person: String, post: PublicPost) = PostReaction(PostReactionKind.Share, account(person), post.ref, NOW)

    private fun account(name: String): AccountId = demoAccount(name)
}
