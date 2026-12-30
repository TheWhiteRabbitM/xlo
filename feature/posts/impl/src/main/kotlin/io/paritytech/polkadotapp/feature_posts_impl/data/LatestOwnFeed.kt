package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.OwnFeedStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/** The feed of the user as this phone last read or published it. */
@Singleton
class LatestOwnFeed @Inject constructor(private val ownFeedStorage: OwnFeedStorage) {
    private val latest = MutableStateFlow(emptyMap<AccountId, Feed>())

    fun of(author: AccountId): Feed = latest.value[author] ?: ownFeedStorage.feedOf(author)

    fun feedOf(author: AccountId): Flow<Feed> = latest.map { it[author] ?: ownFeedStorage.feedOf(author) }

    fun update(author: AccountId, feed: Feed) = latest.update { it + (author to feed) }
}
