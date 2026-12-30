package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicProfile
import kotlinx.coroutines.flow.StateFlow

interface ProfileRepository {
    /** The profiles found in the feeds read so far. An account that never wrote one is missing. */
    val profiles: StateFlow<Map<AccountId, PublicProfile>>

    /** Publishes the profile of the user, together with their posts. Fails with [FeedPublishException]. */
    suspend fun save(profile: PublicProfile): Result<Unit>
}
