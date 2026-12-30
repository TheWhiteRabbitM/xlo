package io.paritytech.polkadotapp.feature_posts_impl.data.storage

import io.novasama.substrate_sdk_android.extensions.fromHex
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.data.storage.preferences.store.PreferencesSingleValueSerializer
import io.novasama.substrate_sdk_android.koltinx_serialization_scale.binary.BinaryScale
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorage
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorageFactory
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedEntry
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedMedia
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedPost
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedReplyRef
import io.paritytech.polkadotapp.feature_posts_impl.data.toFeedMedia
import io.paritytech.polkadotapp.feature_posts_impl.data.toFeedReplyRef
import io.paritytech.polkadotapp.feature_posts_impl.data.toPost
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray

private const val KEY = "XloBookmarks"
private const val WITH_MEDIA_PREFIX = "2:"
private const val WITH_QUOTES_PREFIX = "3:"

@Serializable
private class SavedBookmarksV1(val posts: List<SavedPost>)

@Serializable
private class SavedBookmarksV2(val posts: List<SavedPost>, val media: List<List<FeedMedia>>)

/** @property quotes for each post, none or one. */
@Serializable
private class SavedBookmarksV3(val posts: List<SavedPost>, val media: List<List<FeedMedia>>, val quotes: List<List<FeedReplyRef>>)

// The id is stored too: a post whose reply reference was dropped would hash to another one.
@Serializable
private class SavedPost(val id: DataByteArray, val author: DataByteArray, val entry: FeedEntry)

fun SingleValueStorageFactory.bookmarkStorage(): SingleValueStorage<List<PublicPost>> {
    return preferences(
        key = KEY,
        default = emptyList(),
        serializer = PreferencesSingleValueSerializer.from(toString = ::encode, fromString = ::decode),
    )
}

private fun encode(posts: List<PublicPost>): String {
    val saved = SavedBookmarksV3(
        posts = posts.map { it.toSaved() },
        media = posts.map { post -> post.media.mapNotNull { it.toFeedMedia() } },
        quotes = posts.map { listOfNotNull(it.quote?.toFeedReplyRef()) },
    )
    return WITH_QUOTES_PREFIX + BinaryScale.encodeToByteArray(saved).toHexString(withPrefix = true)
}

private fun decode(raw: String): List<PublicPost> = when {
    raw.startsWith(WITH_QUOTES_PREFIX) -> {
        val saved = BinaryScale.decodeFromByteArray<SavedBookmarksV3>(raw.removePrefix(WITH_QUOTES_PREFIX).fromHex())
        saved.posts.mapIndexed { index, post -> post.toPost(saved.media[index], saved.quotes[index].firstOrNull()) }
    }
    raw.startsWith(WITH_MEDIA_PREFIX) -> {
        val saved = BinaryScale.decodeFromByteArray<SavedBookmarksV2>(raw.removePrefix(WITH_MEDIA_PREFIX).fromHex())
        saved.posts.zip(saved.media) { post, media -> post.toPost(media, quote = null) }
    }
    else -> BinaryScale.decodeFromByteArray<SavedBookmarksV1>(raw.fromHex()).posts.map { it.toPost(media = emptyList(), quote = null) }
}

private fun PublicPost.toSaved() = SavedPost(
    id = id.value.hexToDataByteArray(),
    author = author,
    entry = FeedEntry(createdAtSeconds, text, replyTo?.toFeedReplyRef()),
)

private fun SavedPost.toPost(media: List<FeedMedia>, quote: FeedReplyRef?): PublicPost {
    val post = FeedPost(entry, media, quote).toPost(author)

    return PublicPost(PublicPostId(id.toString()), author, post.text, post.createdAtSeconds, post.replyTo, post.quote, post.media)
}
