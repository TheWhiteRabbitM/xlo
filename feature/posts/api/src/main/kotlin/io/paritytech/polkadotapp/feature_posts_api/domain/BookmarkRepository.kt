package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import kotlinx.coroutines.flow.Flow

interface BookmarkRepository {
    /** Copies kept on the device, newest first: they stay readable after the author's feed drops the post. */
    fun bookmarks(): Flow<List<PublicPost>>

    suspend fun toggle(post: PublicPost): Result<Unit>
}
