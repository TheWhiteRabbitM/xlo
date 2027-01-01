package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import kotlinx.coroutines.flow.Flow

/**
 * The user's own posts that only this phone has.
 *
 * @property areArriving whether they were sent so recently that the network may still be about to show them.
 */
class SavedPosts(val posts: List<PublicPost>, val areArriving: Boolean) {
    companion object {
        val NONE = SavedPosts(posts = emptyList(), areArriving = false)
    }
}

interface SavedPostsRepository {
    /** Empty until the network has answered: nothing is called missing before. */
    fun savedPosts(): Flow<SavedPosts>

    suspend fun publishAgain(): Result<Unit>
}
