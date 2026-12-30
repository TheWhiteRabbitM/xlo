package io.paritytech.polkadotapp.feature_posts_impl.data

import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorageFactory
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.bookmarkStorage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkStorageTest {
    private var saved: String? = null
    private val photo = PostMedia(PostMediaType.Image, PostMedia.uriOf(ALICE), width = 4, height = 3)
    private val preferences = mockk<Preferences>(relaxed = true) {
        every { putString(any(), any()) } answers { saved = secondArg() }
        every { getString(any()) } answers { saved }
        every { contains(any()) } answers { saved != null }
    }

    @Test
    fun `a bookmark survives a restart and is removed by a second tap`() = runTest {
        val parent = PostRef(BOB, entry(1, "parent").postId(BOB))
        val post = PublicPost(PublicPostId(entry(2, "x").postId(ALICE).value), ALICE, "ciao 🙂", 2, parent, quote = parent, media = listOf(photo))
        RealBookmarkRepository(SingleValueStorageFactory(preferences)).toggle(post).getOrThrow()

        val restarted = SingleValueStorageFactory(preferences)
        val loaded = restarted.bookmarkStorage().getValue().orEmpty().single()
        assertEquals(post.ref, loaded.ref)
        assertEquals(post.text, loaded.text)
        assertEquals(parent, loaded.replyTo)
        assertEquals(parent, loaded.quote)
        assertEquals(listOf(photo), loaded.media)

        RealBookmarkRepository(restarted).toggle(post).getOrThrow()
        assertTrue(restarted.bookmarkStorage().getValue().orEmpty().isEmpty())
    }

    @Test
    fun `bookmarks saved before posts had photos are still there`() = runTest {
        val id = "11".repeat(32)
        val author = "02".repeat(32)
        // One post: id, author, time 2, text "hi", no parent.
        saved = "0x04" + "80$id" + "80$author" + "0200000000000000" + "086869" + "00"

        val loaded = SingleValueStorageFactory(preferences).bookmarkStorage().getValue().orEmpty().single()

        assertEquals(PostRef(BOB, PublicPostId("0x$id")), loaded.ref)
        assertEquals("hi", loaded.text)
    }

    @Test
    fun `bookmarks saved before posts had quotes are still there`() = runTest {
        val id = "11".repeat(32)
        val author = "02".repeat(32)
        // The same post as above, then its empty list of files.
        saved = "2:0x04" + "80$id" + "80$author" + "0200000000000000" + "086869" + "00" + "0400"

        assertEquals("hi", SingleValueStorageFactory(preferences).bookmarkStorage().getValue().orEmpty().single().text)
    }
}
