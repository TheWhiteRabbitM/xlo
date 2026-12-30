package io.paritytech.polkadotapp.feature_posts_api.domain.model

import io.paritytech.polkadotapp.common.domain.model.AccountId

const val MAX_POST_CHARS = 1024
const val MAX_POST_MEDIA = 4
const val MAX_THREAD_POSTS = 10

@JvmInline
value class PublicPostId(val value: String)

/** A post can only be found through its author's feed, so the id alone is not enough to reach it. */
data class PostRef(val author: AccountId, val id: PublicPostId)

class PublicPost(
    val id: PublicPostId,
    val author: AccountId,
    val text: String,
    val createdAtSeconds: Long,
    val replyTo: PostRef?,
    val quote: PostRef?,
    val media: List<PostMedia>,
) {
    val ref: PostRef get() = PostRef(author, id)
}

class PostDraft(
    val text: String,
    val replyTo: PostRef?,
    val quote: PostRef?,
    val media: List<PostMedia>,
)
