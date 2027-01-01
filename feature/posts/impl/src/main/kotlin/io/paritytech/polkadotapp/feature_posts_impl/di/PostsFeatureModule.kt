package io.paritytech.polkadotapp.feature_posts_impl.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.paritytech.polkadotapp.feature_posts_api.domain.BookmarkRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestions
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.OwnMediaRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.PostPublisher
import io.paritytech.polkadotapp.feature_posts_api.domain.ProfileRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.ReactionRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.SavedPostsRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.TimelineRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.OwnFeedEditor
import io.paritytech.polkadotapp.feature_posts_impl.data.RealBookmarkRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.RealFollowRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.RealOwnMediaRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.RealPostPublisher
import io.paritytech.polkadotapp.feature_posts_impl.data.RealProfileRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.RealReactionRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.RealSavedPostsRepository
import io.paritytech.polkadotapp.feature_posts_impl.data.RealTimelineRepository

@Module
@InstallIn(SingletonComponent::class)
interface PostsFeatureModule {
    @Binds
    fun bindPostPublisher(impl: RealPostPublisher): PostPublisher

    @Binds
    fun bindFeedQuestions(impl: OwnFeedEditor): FeedQuestions

    @Binds
    fun bindOwnMediaRepository(impl: RealOwnMediaRepository): OwnMediaRepository

    @Binds
    fun bindProfileRepository(impl: RealProfileRepository): ProfileRepository

    @Binds
    fun bindReactionRepository(impl: RealReactionRepository): ReactionRepository

    @Binds
    fun bindSavedPostsRepository(impl: RealSavedPostsRepository): SavedPostsRepository

    @Binds
    fun bindTimelineRepository(impl: RealTimelineRepository): TimelineRepository

    @Binds
    fun bindBookmarkRepository(impl: RealBookmarkRepository): BookmarkRepository

    @Binds
    fun bindFollowRepository(impl: RealFollowRepository): FollowRepository
}
