package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.AccountStorageFactory
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.followStorage
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RealFollowRepository @Inject constructor(
    storageFactory: AccountStorageFactory,
) : FollowRepository {
    private val storage = storageFactory.followStorage()


    override fun followed(): Flow<Set<AccountId>> = storage.values()

    override suspend fun follow(account: AccountId): Result<Unit> = storage.update { it + account }

    override suspend fun unfollow(account: AccountId): Result<Unit> = storage.update { it - account }
}
