package io.paritytech.polkadotapp.feature_posts_impl.data

import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.AccountStorageFactory
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.bookmarkStorage
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.followStorage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkStorageTest {
    private val saved = mutableMapOf<String, String>()
    private val owner = FakeFeedOwner(ALICE, FakeStatementStore())
    private val photo = PostMedia(PostMediaType.Image, PostMedia.uriOf(ALICE), width = 4, height = 3)
    private val preferences = mockk<Preferences>(relaxed = true) {
        every { putString(any(), any()) } answers { saved[firstArg()] = secondArg() }
        every { getString(any()) } answers { saved[firstArg()] }
        every { removeField(any()) } answers { saved -= firstArg<String>() }
        every { keyFlow(any()) } answers { flowOf(firstArg()) }
    }

    @Test
    fun `a bookmark survives a restart and is removed by a second tap`() = runTest {
        val parent = PostRef(BOB, entry(1, "parent").postId(BOB))
        val post = PublicPost(PublicPostId(entry(2, "x").postId(ALICE).value), ALICE, "ciao 🙂", 2, parent, quote = parent, media = listOf(photo))
        RealBookmarkRepository(AccountStorageFactory(preferences, owner)).toggle(post).getOrThrow()

        val restarted = AccountStorageFactory(preferences, owner)
        val loaded = restarted.bookmarkStorage().valueOf(ALICE).single()
        assertEquals(post.ref, loaded.ref)
        assertEquals(post.text, loaded.text)
        assertEquals(parent, loaded.replyTo)
        assertEquals(parent, loaded.quote)
        assertEquals(listOf(photo), loaded.media)

        RealBookmarkRepository(restarted).toggle(post).getOrThrow()
        assertTrue(restarted.bookmarkStorage().valueOf(ALICE).isEmpty())
    }

    @Test
    fun `bookmarks saved before posts had photos are still there`() = runTest {
        val id = "11".repeat(32)
        val author = "02".repeat(32)
        // One post: id, author, time 2, text "hi", no parent.
        saved["XloBookmarks"] = "0x04" + "80$id" + "80$author" + "0200000000000000" + "086869" + "00"

        val loaded = AccountStorageFactory(preferences, owner).bookmarkStorage().valueOf(ALICE).single()

        assertEquals(PostRef(BOB, PublicPostId("0x$id")), loaded.ref)
        assertEquals("hi", loaded.text)
    }

    @Test
    fun `bookmarks saved before posts had quotes are still there`() = runTest {
        val id = "11".repeat(32)
        val author = "02".repeat(32)
        // The same post as above, then its empty list of files.
        saved["XloBookmarks"] = "2:0x04" + "80$id" + "80$author" + "0200000000000000" + "086869" + "00" + "0400"

        assertEquals("hi", AccountStorageFactory(preferences, owner).bookmarkStorage().valueOf(ALICE).single().text)
    }

    @Test
    fun `what was saved before goes to whoever is signed in, and nobody else sees it`() = runTest {
        saved["XloFollowedAccounts"] = AccountStorageFactory(preferences, owner).followStorage().let { follows ->
            follows.update { setOf(BOB) }.getOrThrow()
            requireNotNull(saved.remove("XloFollowedAccounts:$ALICE"))
        }
        owner.account.value = null
        assertTrue(follows().followed().first().isEmpty())

        owner.account.value = ALICE
        assertEquals(setOf(BOB), follows().followed().first())

        owner.account.value = BOB
        assertTrue(follows().followed().first().isEmpty())
        follows().follow(ALICE).getOrThrow()

        owner.account.value = ALICE
        assertEquals(setOf(BOB), follows().followed().first())
    }

    @Test
    fun `what was saved without an account moves to the one that signs in, once`() = runTest {
        follows().follow(ALICE).getOrThrow()
        owner.account.value = null
        assertTrue(follows().followed().first().isEmpty())
        follows().follow(BOB).getOrThrow()
        assertEquals(setOf(BOB), follows().followed().first())

        owner.account.value = ALICE
        assertEquals(setOf(ALICE, BOB), follows().followed().first())

        owner.account.value = null
        assertTrue(follows().followed().first().isEmpty())
        owner.account.value = BOB
        assertTrue(follows().followed().first().isEmpty())
    }

    private fun follows() = RealFollowRepository(AccountStorageFactory(preferences, owner))
}
