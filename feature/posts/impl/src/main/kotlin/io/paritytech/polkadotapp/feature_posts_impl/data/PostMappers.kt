package io.paritytech.polkadotapp.feature_posts_impl.data

import io.novasama.substrate_sdk_android.extensions.toHexString
import io.novasama.substrate_sdk_android.koltinx_serialization_scale.binary.BinaryScale
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_MEDIA
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReaction
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedMedia
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedPost
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedPostContent
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedReaction
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedReplyRef
import kotlinx.serialization.encodeToByteArray

private const val REF_BYTES = 32
private const val IMAGE_KIND = 0
private const val GIF_KIND = 1
private const val MAX_MEDIA_SIDE = 10_000

// A post without files keeps the id it had before posts could have them. The quote is left out: it travels apart.
fun FeedPost.postId(author: AccountId): PublicPostId {
    val content = if (media.isEmpty()) BinaryScale.encodeToByteArray(entry) else BinaryScale.encodeToByteArray(FeedPostContent(entry, media))

    return PublicPostId((author.value + content).blake2b256().toHexString(withPrefix = true))
}

fun FeedPost.toPost(author: AccountId): PublicPost {
    return PublicPost(
        id = postId(author),
        author = author,
        text = entry.text.toSafeText(MAX_POST_CHARS),
        createdAtSeconds = entry.createdAtSeconds,
        replyTo = entry.replyTo?.toRefOrNull(),
        quote = quote?.toRefOrNull(),
        media = media.mapNotNull { it.toMediaOrNull() }.take(MAX_POST_MEDIA),
    )
}

fun FeedReaction.toReactionOrNull(kind: PostReactionKind, author: AccountId): PostReaction? {
    return post.toRefOrNull()?.let { PostReaction(kind, author, it, createdAtSeconds) }
}

fun PostRef.toFeedReplyRef() = FeedReplyRef(author, id.value.hexToDataByteArray())

/** Null for a file that has no public copy. */
fun PostMedia.toFeedMedia(): FeedMedia? {
    val kind = when (type) {
        PostMediaType.Image -> IMAGE_KIND
        PostMediaType.Gif -> GIF_KIND
        PostMediaType.Video -> null
    }

    return hash?.let { hash -> kind?.let { FeedMedia(it, hash, width, height) } }
}

// Written by strangers: a malformed reference must not break the rest of their feed.
private fun FeedReplyRef.toRefOrNull(): PostRef? {
    if (author.value.size != REF_BYTES || postId.value.size != REF_BYTES) return null

    return PostRef(author, PublicPostId(postId.value.toHexString(withPrefix = true)))
}

private fun FeedMedia.toMediaOrNull(): PostMedia? {
    val type = when (kind) {
        IMAGE_KIND -> PostMediaType.Image
        GIF_KIND -> PostMediaType.Gif
        else -> null
    }
    val isValid = hash.value.size == REF_BYTES && width in 1..MAX_MEDIA_SIDE && height in 1..MAX_MEDIA_SIDE

    return type?.takeIf { isValid }?.let { PostMedia(it, PostMedia.uriOf(hash), width, height) }
}
