package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.OwnMediaRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.AccountStorageFactory
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.OwnFeedStorage
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.bookmarkStorage
import javax.inject.Inject

class RealOwnMediaRepository @Inject constructor(
    storageFactory: AccountStorageFactory,
    private val ownFeedStorage: OwnFeedStorage,
    private val latestOwnFeed: LatestOwnFeed,
) : OwnMediaRepository {
    private val bookmarks = storageFactory.bookmarkStorage()

    override fun mediaOf(account: AccountId): Set<DataByteArray> {
        val feeds = listOf(ownFeedStorage.feedOf(account), latestOwnFeed.of(account))
        val published = feeds.flatMap { feed -> feed.posts.flatMap { post -> post.media.map { it.hash } } + listOfNotNull(feed.coverPhoto) }
        return (published + bookmarks.valueOf(account).flatMap { post -> post.media.mapNotNull { it.hash } }).toSet()
    }
}
