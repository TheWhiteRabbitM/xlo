package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import kotlinx.coroutines.flow.Flow

interface FollowRepository {
    /** The accounts the user follows. Kept locally on the device; there is no on-chain follow graph. */
    fun followed(): Flow<Set<AccountId>>

    suspend fun follow(account: AccountId): Result<Unit>

    suspend fun unfollow(account: AccountId): Result<Unit>
}
