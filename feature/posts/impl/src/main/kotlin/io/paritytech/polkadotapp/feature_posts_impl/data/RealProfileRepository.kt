package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import io.paritytech.polkadotapp.feature_posts_api.domain.ProfileRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicProfile
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.OwnFeedStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RealProfileRepository @Inject constructor(
    feedOwner: FeedOwner,
    ownFeedStorage: OwnFeedStorage,
    private val ownFeedEditor: OwnFeedEditor,
) : ProfileRepository {
    private val known = MutableStateFlow(savedProfile(feedOwner, ownFeedStorage))

    override val profiles: StateFlow<Map<AccountId, PublicProfile>> = known

    override suspend fun save(profile: PublicProfile): Result<Unit> {
        val feedProfile = profile.toFeedProfile()

        return ownFeedEditor.edit { own ->
            val isPublished = own.onNetwork.profile == feedProfile && own.onNetwork.coverPhoto == profile.coverPhoto

            if (isPublished) null else FeedEdit(own.complete.copy(profile = feedProfile, coverPhoto = profile.coverPhoto), newestKept = 0)
        }
            .map { author -> known.update { it + (author to feedProfile.toProfile(profile.coverPhoto)) } }
    }

    fun onFeedRead(author: AccountId, feed: Feed) {
        feed.profile?.let { profile -> known.update { it + (author to profile.toProfile(feed.coverPhoto)) } }
    }

    private fun savedProfile(feedOwner: FeedOwner, ownFeedStorage: OwnFeedStorage): Map<AccountId, PublicProfile> {
        val me = feedOwner.account.value ?: return emptyMap()
        val saved = ownFeedStorage.feedOf(me)

        return saved.profile?.let { mapOf(me to it.toProfile(saved.coverPhoto)) }.orEmpty()
    }
}
