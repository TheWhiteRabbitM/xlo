package io.paritytech.polkadotapp.feature_posts_impl.data.codec

import io.novasama.substrate_sdk_android.koltinx_serialization_scale.binary.BinaryScale
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import javax.inject.Inject

private const val VERSION_V1: Byte = 1
private const val VERSION_V2: Byte = 2
private const val COVER_PHOTO_EXTRA = 1
private const val QUOTES_EXTRA = 2
private const val SHARES_EXTRA = 3
private const val LIKES_EXTRA = 4
private const val MAX_POSTS = 20
private const val MAX_SHARES = 20
private const val MAX_LIKES = 30

// Fewer than these are never given up to keep an old post.
private const val KEPT_REACTIONS = 5
private const val MAX_FEED_BYTES = 8 * 1024

// The ids of the published posts and the saved bookmarks are made of these bytes: new fields go in FeedPost, and travel as extras.
@Serializable
data class FeedEntry(val createdAtSeconds: Long, val text: String, val replyTo: FeedReplyRef?)

@Serializable
data class FeedReplyRef(val author: DataByteArray, val postId: DataByteArray)

data class FeedPost(val entry: FeedEntry, val media: List<FeedMedia>, val quote: FeedReplyRef?)

@Serializable
class FeedPostContent(val entry: FeedEntry, val media: List<FeedMedia>)

@Serializable
data class FeedMedia(val kind: Int, val hash: DataByteArray, val width: Int, val height: Int)

@Serializable
data class FeedProfile(val name: String, val bio: String, val avatar: DataByteArray?, val cover: Int)

/** A share or a like of [post]. */
@Serializable
data class FeedReaction(val createdAtSeconds: Long, val post: FeedReplyRef)

/** Everything goes from the newest to the oldest. @property coverPhoto the hash of the photo at the top of the [profile]. */
data class Feed(
    val profile: FeedProfile?,
    val posts: List<FeedPost>,
    val coverPhoto: DataByteArray?,
    val shares: List<FeedReaction>,
    val likes: List<FeedReaction>,
) {
    companion object {
        val EMPTY = Feed(profile = null, posts = emptyList(), coverPhoto = null, shares = emptyList(), likes = emptyList())
    }
}

@Serializable
private class FeedPayloadV1(val entries: List<FeedEntry>)

@Serializable
private class FeedPayloadV2(val profile: FeedProfile?, val posts: List<FeedPostContent>)

/**
 * What came after the first release of version 2. It follows the posts, where the older readers do not look, and each
 * reader skips the kinds it does not know.
 */
@Serializable
private class FeedExtra(val kind: Int, val content: DataByteArray)

@Serializable
private class FeedPayloadV2WithExtras(val profile: FeedProfile?, val posts: List<FeedPostContent>, val extras: List<FeedExtra>)

/** @property index the position in the feed of the post that quotes [post]. */
@Serializable
private class FeedQuote(val index: Int, val post: FeedReplyRef)

class FeedCodec @Inject constructor() {
    /**
     * Drops the oldest reactions that do not fit, then the oldest posts, but never the profile or the [newestKept]
     * newest posts: null if those are already too much.
     */
    fun encodeFitting(feed: Feed, newestKept: Int): ByteArray? = shorterAndShorter(feed, newestKept)
        .map(::encode)
        .firstOrNull { it.size <= MAX_FEED_BYTES }

    private fun shorterAndShorter(feed: Feed, newestKept: Int): Sequence<Feed> = sequence {
        var current = feed.copy(posts = feed.posts.take(MAX_POSTS), shares = feed.shares.take(MAX_SHARES), likes = feed.likes.take(MAX_LIKES))
        yield(current)

        suspend fun SequenceScope<Feed>.shorten(from: Int, downTo: Int, cut: (Int) -> Feed) {
            for (count in from - 1 downTo downTo) {
                current = cut(count)
                yield(current)
            }
        }

        shorten(current.likes.size, downTo = KEPT_REACTIONS) { current.copy(likes = current.likes.take(it)) }
        shorten(current.shares.size, downTo = KEPT_REACTIONS) { current.copy(shares = current.shares.take(it)) }
        shorten(current.posts.size, downTo = newestKept) { current.copy(posts = current.posts.take(it)) }
        shorten(current.likes.size, downTo = 0) { current.copy(likes = current.likes.take(it)) }
        shorten(current.shares.size, downTo = 0) { current.copy(shares = current.shares.take(it)) }
    }

    fun decode(data: ByteArray): Result<Feed> = runCatching {
        val payload = data.copyOfRange(1, data.size)

        when (data[0]) {
            VERSION_V1 -> Feed.EMPTY.copy(
                posts = BinaryScale.decodeFromByteArray<FeedPayloadV1>(payload).entries.map { FeedPost(it, media = emptyList(), quote = null) },
            )
            VERSION_V2 -> decodeV2(payload)
            else -> error("Unsupported feed version")
        }
    }

    private fun decodeV2(payload: ByteArray): Feed {
        val body = BinaryScale.decodeFromByteArray<FeedPayloadV2>(payload)
        val extras = runCatching { BinaryScale.decodeFromByteArray<FeedPayloadV2WithExtras>(payload).extras }.getOrDefault(emptyList())
        val quotes = extras.listOf(QUOTES_EXTRA, FeedQuote.serializer()).associate { it.index to it.post }

        return Feed(
            profile = body.profile,
            posts = body.posts.mapIndexed { index, post -> FeedPost(post.entry, post.media, quotes[index]) },
            coverPhoto = extras.firstOrNull { it.kind == COVER_PHOTO_EXTRA }?.content,
            shares = extras.listOf(SHARES_EXTRA, FeedReaction.serializer()),
            likes = extras.listOf(LIKES_EXTRA, FeedReaction.serializer()),
        )
    }

    private fun encode(feed: Feed): ByteArray {
        val body = BinaryScale.encodeToByteArray(FeedPayloadV2(feed.profile, feed.posts.map { FeedPostContent(it.entry, it.media) }))
        val quotes = feed.posts.mapIndexedNotNull { index, post -> post.quote?.let { FeedQuote(index, it) } }
        val extras = listOfNotNull(
            feed.coverPhoto?.let { FeedExtra(COVER_PHOTO_EXTRA, it) },
            extraOf(QUOTES_EXTRA, quotes, FeedQuote.serializer()),
            extraOf(SHARES_EXTRA, feed.shares, FeedReaction.serializer()),
            extraOf(LIKES_EXTRA, feed.likes, FeedReaction.serializer()),
        )

        return byteArrayOf(VERSION_V2) + body + if (extras.isEmpty()) byteArrayOf() else BinaryScale.encodeToByteArray(extras)
    }

    private fun <T> extraOf(kind: Int, items: List<T>, serializer: KSerializer<T>): FeedExtra? {
        return if (items.isEmpty()) null else FeedExtra(kind, BinaryScale.encodeToByteArray(ListSerializer(serializer), items).toDataByteArray())
    }

    // Written by strangers: a broken extra must not hide their posts.
    private fun <T> List<FeedExtra>.listOf(kind: Int, serializer: KSerializer<T>): List<T> {
        val content = firstOrNull { it.kind == kind }?.content ?: return emptyList()
        return runCatching { BinaryScale.decodeFromByteArray(ListSerializer(serializer), content.value) }.getOrDefault(emptyList())
    }
}
