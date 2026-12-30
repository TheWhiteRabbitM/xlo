package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import kotlinx.coroutines.flow.Flow

interface KnownPostsRepository {
    /**
     * What everybody publishes now, as far as this phone can see. Until the usernames are loaded it holds only the
     * user and the people they follow. What the user hid or blocked is left out.
     */
    fun feeds(): Flow<Result<PublicFeeds>>

    /** Like [feeds], but it says nothing until the usernames are loaded and their posts have been asked for. */
    fun feedsOfEverybody(): Flow<Result<PublicFeeds>>

    /**
     * What [author] publishes, with what the user hid too. It comes from everybody's posts, so that the node does not
     * learn whose page is open. Only somebody without a username is asked for alone.
     */
    fun feedOf(author: AccountId): Flow<Result<PublicFeeds>>

    /** Asks the network now, even while the app is closed. */
    suspend fun fresh(): Result<PublicFeeds>
}
