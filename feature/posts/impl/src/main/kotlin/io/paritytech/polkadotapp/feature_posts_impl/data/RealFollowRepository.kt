package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.data.storage.SingleValueStorageFactory
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.followStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RealFollowRepository @Inject constructor(
    storageFactory: SingleValueStorageFactory,
) : FollowRepository {
    private val storage = storageFactory.followStorage()
    private val updateLock = Mutex()

    override fun followed(): Flow<Set<AccountId>> = storage.valueFlow().map { it ?: emptySet() }

    override suspend fun follow(account: AccountId): Result<Unit> = runCancellableCatching {
        updateLock.withLock { storage.saveValue(current() + account) }
    }

    override suspend fun unfollow(account: AccountId): Result<Unit> = runCancellableCatching {
        updateLock.withLock { storage.saveValue(current() - account) }
    }

    private suspend fun current(): Set<AccountId> = storage.getValue() ?: emptySet()
}
