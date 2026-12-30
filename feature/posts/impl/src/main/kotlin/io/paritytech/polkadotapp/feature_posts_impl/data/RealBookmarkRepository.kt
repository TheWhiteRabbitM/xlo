package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.feature_posts_api.domain.BookmarkRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.AccountStorageFactory
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.bookmarkStorage
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RealBookmarkRepository @Inject constructor(
    storageFactory: AccountStorageFactory,
) : BookmarkRepository {
    private val storage = storageFactory.bookmarkStorage()


    override fun bookmarks(): Flow<List<PublicPost>> = storage.values()

    override suspend fun toggle(post: PublicPost): Result<Unit> = storage.update { current ->
        val others = current.filter { it.ref != post.ref }
        if (others.size == current.size) listOf(post) + current else others
    }
}
