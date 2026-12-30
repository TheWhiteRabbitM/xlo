package io.paritytech.polkadotapp.feature_posts_impl.data.codec

import io.novasama.substrate_sdk_android.extensions.fromHex
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.feature_posts_impl.data.ALICE
import io.paritytech.polkadotapp.feature_posts_impl.data.entry
import io.paritytech.polkadotapp.feature_posts_impl.data.postId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedCodecTest {
    private val codec = FeedCodec()
    private val profile = FeedProfile("Alice", "bio", avatar = ALICE, cover = 2)
    private val photo = FeedMedia(kind = 0, hash = ALICE, width = 4, height = 3)

    @Test
    fun `a feed survives a round trip`() {
        val feed = Feed(profile, listOf(FeedPost(entry(2, "ciao è 🙂"), listOf(photo), quote = null), post(1, "reply", FeedReplyRef(ALICE, ALICE))), coverPhoto = null, shares = emptyList(), likes = emptyList())

        assertEquals(feed, codec.decode(codec.encodeFitting(feed, newestKept = 1)!!).getOrThrow())
    }

    @Test
    fun `a cover photo follows what older versions read, which stays as it was`() {
        val plain = Feed(profile, listOf(post(1, "hi")), coverPhoto = null, shares = emptyList(), likes = emptyList())
        val before = codec.encodeFitting(plain, newestKept = 1)!!
        val after = codec.encodeFitting(plain.copy(coverPhoto = ALICE), newestKept = 1)!!

        assertEquals(before.toHexString(), after.copyOf(before.size).toHexString())
        assertEquals(plain.copy(coverPhoto = ALICE), codec.decode(after).getOrThrow())
        assertEquals(plain, codec.decode(before + byteArrayOf(4, 9)).getOrThrow())
    }

    @Test
    fun `an extra of a later version is skipped`() {
        val plain = Feed(profile, listOf(post(1, "hi")), coverPhoto = null, shares = emptyList(), likes = emptyList())
        val feed = codec.encodeFitting(plain, newestKept = 1)!! + "0x0463000000081122".fromHex()

        assertEquals(plain, codec.decode(feed).getOrThrow())
    }

    @Test
    fun `posts published by the first version are read and keep their id`() {
        // One post: time 2, text "hi", no parent.
        val content = "0200000000000000" + "086869" + "00"

        val old = codec.decode("0x0104$content".fromHex()).getOrThrow()
        val republished = codec.decode(codec.encodeFitting(old, newestKept = 1)!!).getOrThrow()

        assertEquals(Feed(profile = null, posts = listOf(post(2, "hi")), coverPhoto = null, shares = emptyList(), likes = emptyList()), old)
        assertEquals((ALICE.value + "0x$content".fromHex()).blake2b256().toHexString(withPrefix = true), republished.posts.single().postId(ALICE).value)
    }

    @Test
    fun `the photos of a post are part of its id`() {
        val text = post(1, "hi")

        assertNotEquals(text.postId(ALICE), text.copy(media = listOf(photo)).postId(ALICE))
    }

    @Test
    fun `oldest posts drop out above the count limit`() {
        val posts = (30L downTo 1L).map { post(it, "post $it") }

        assertEquals(posts.take(20), fitting(Feed(null, posts, coverPhoto = null, shares = emptyList(), likes = emptyList()), newestKept = 1)?.posts)
    }

    @Test
    fun `oldest posts drop out above the size limit and the profile stays`() {
        val posts = (10L downTo 1L).map { post(it, "€".repeat(1024)) }

        assertTrue(codec.encodeFitting(Feed(profile, posts, coverPhoto = null, shares = emptyList(), likes = emptyList()), newestKept = 1)!!.size <= 8 * 1024)
        assertEquals(Feed(profile, posts.take(2), coverPhoto = null, shares = emptyList(), likes = emptyList()), fitting(Feed(profile, posts, coverPhoto = null, shares = emptyList(), likes = emptyList()), newestKept = 1))
        assertNull(fitting(Feed(profile, posts, coverPhoto = null, shares = emptyList(), likes = emptyList()), newestKept = 3))
    }

    @Test
    fun `quotes, shares and likes come back and older versions still read the posts`() {
        val plain = Feed.EMPTY.copy(profile = profile, posts = listOf(post(3, "look"), post(2, "plain"), post(1, "again")))
        val full = plain.copy(
            posts = plain.posts.mapIndexed { index, post -> if (index == 1) post else post.copy(quote = ref(index)) },
            coverPhoto = ALICE,
            shares = listOf(FeedReaction(5, ref(1))),
            likes = listOf(FeedReaction(6, ref(2)), FeedReaction(4, ref(3))),
        )
        val before = codec.encodeFitting(plain, newestKept = 1)!!
        val after = codec.encodeFitting(full, newestKept = 1)!!

        assertEquals(before.toHexString(), after.copyOf(before.size).toHexString())
        assertEquals(full, codec.decode(after).getOrThrow())
        assertEquals(plain.posts.map { it.postId(ALICE) }, full.posts.map { it.postId(ALICE) })
    }

    @Test
    fun `old likes make room before any post does`() {
        val posts = (7L downTo 1L).map { post(it, "a".repeat(1000)) }
        val likes = (30L downTo 1L).map { FeedReaction(it, ref(it.toInt())) }

        val published = fitting(Feed.EMPTY.copy(posts = posts, likes = likes), newestKept = 1)!!

        assertEquals(posts, published.posts)
        assertTrue(published.likes.size in 5..29)
        assertEquals(likes.take(published.likes.size), published.likes)
    }

    @Test
    fun `reactions never keep a new post out`() {
        val posts = (5L downTo 1L).map { post(it, "€".repeat(900)) }
        val likes = (30L downTo 1L).map { FeedReaction(it, ref(it.toInt())) }

        assertEquals(posts.take(3), fitting(Feed.EMPTY.copy(posts = posts, likes = likes, shares = likes), newestKept = 3)?.posts)
    }

    private fun ref(seed: Int) = FeedReplyRef(ALICE, ByteArray(32) { seed.toByte() }.toDataByteArray())

    @Test
    fun `unknown version and garbage are failures`() {
        assertTrue(codec.decode(byteArrayOf()).isFailure)
        assertTrue(codec.decode(byteArrayOf(9, 0)).isFailure)
        assertTrue(codec.decode(byteArrayOf(1, 4, 1)).isFailure)
    }

    private fun fitting(feed: Feed, newestKept: Int) = codec.encodeFitting(feed, newestKept)?.let { codec.decode(it).getOrThrow() }

    private fun post(createdAtSeconds: Long, text: String, replyTo: FeedReplyRef? = null) =
        FeedPost(FeedEntry(createdAtSeconds, text, replyTo), media = emptyList(), quote = null)
}
