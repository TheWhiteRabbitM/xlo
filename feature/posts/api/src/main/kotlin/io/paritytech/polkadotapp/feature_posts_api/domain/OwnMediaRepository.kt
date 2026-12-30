package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.DataByteArray

interface OwnMediaRepository {
    /** The files of the posts, the bookmarks and the profile of [account] that this phone knows of. */
    fun mediaOf(account: AccountId): Set<DataByteArray>
}
