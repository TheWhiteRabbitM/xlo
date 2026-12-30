package io.paritytech.polkadotapp.feature_posts_api.domain.model

import io.paritytech.polkadotapp.common.domain.model.AccountId

enum class PostReactionKind { Share, Like }

/** @property author who reacted to [post], not who wrote it. */
data class PostReaction(
    val kind: PostReactionKind,
    val author: AccountId,
    val post: PostRef,
    val createdAtSeconds: Long,
)
