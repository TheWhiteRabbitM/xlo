package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReaction
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.coroutines.flow.Flow

interface ReactionRepository {
    /** The reactions of the user, with those that are still being published. */
    fun own(): Flow<List<PostReaction>>

    /**
     * Shares or likes [post], or takes it back. It shows in [own] at once and goes back if publishing fails. Only the
     * most recent reactions stay published.
     */
    suspend fun set(kind: PostReactionKind, post: PostRef, isOn: Boolean): Result<Unit>
}
