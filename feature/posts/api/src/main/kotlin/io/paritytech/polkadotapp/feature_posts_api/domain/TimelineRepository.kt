package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import kotlinx.coroutines.flow.Flow

interface TimelineRepository {
    /**
     * What [authors] keep published, updated live. A failure means the network could not be read, not that there are
     * no posts.
     */
    fun feedsOf(authors: Set<AccountId>): Flow<Result<PublicFeeds>>
}
