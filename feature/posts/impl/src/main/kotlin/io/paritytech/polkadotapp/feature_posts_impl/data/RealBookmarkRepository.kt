package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.data.storage.SingleValueStorageFactory
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_posts_api.domain.BookmarkRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.bookmarkStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RealBookmarkRepository @Inject constructor(
    storageFactory: SingleValueStorageFactory,
) : BookmarkRepository {
    private val storage = storageFactory.bookmarkStorage()
    private val updateLock = Mutex()

    override fun bookmarks(): Flow<List<PublicPost>> = storage.valueFlow().map { it.orEmpty() }

    override suspend fun toggle(post: PublicPost): Result<Unit> = runCancellableCatching {
        updateLock.withLock {
            val current = storage.getValue().orEmpty()
            val others = current.filter { it.ref != post.ref }
            storage.saveValue(if (others.size == current.size) listOf(post) + current else others)
        }
    }
}
