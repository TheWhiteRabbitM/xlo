package app.xlo.android

import app.xlo.android.data.articles.RealArticleRepository
import app.xlo.android.data.network.RealKnownPostsRepository
import app.xlo.android.data.network.RealNotificationRepository
import app.xlo.android.data.saylo.SayLoFeedOwner
import app.xlo.android.di.SocialModule
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.NotificationRepository
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.domain.articles.ArticleRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import io.paritytech.polkadotapp.feature_posts_api.domain.BookmarkRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestions
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.OwnMediaRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.PostPublisher
import io.paritytech.polkadotapp.feature_posts_api.domain.ProfileRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.ReactionRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.SavedPostsRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.TimelineRepository
import io.paritytech.polkadotapp.feature_posts_impl.di.PostsFeatureModule

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [SocialModule::class, PostsFeatureModule::class])
interface DemoModule {
    @Binds
    fun bindPostPublisher(impl: DemoSocialNetwork): PostPublisher

    @Binds
    fun bindProfileRepository(impl: DemoSocialNetwork): ProfileRepository

    @Binds
    fun bindFeedQuestions(impl: DemoSocialNetwork): FeedQuestions

    @Binds
    fun bindOwnMediaRepository(impl: DemoSocialNetwork): OwnMediaRepository

    @Binds
    fun bindPostMediaRepository(impl: DemoMediaStorage): PostMediaRepository

    @Binds
    fun bindReactionRepository(impl: DemoSocialNetwork): ReactionRepository

    @Binds
    fun bindSavedPostsRepository(impl: DemoSocialNetwork): SavedPostsRepository

    @Binds
    fun bindTimelineRepository(impl: DemoSocialNetwork): TimelineRepository

    @Binds
    fun bindFollowRepository(impl: DemoSocialNetwork): FollowRepository

    @Binds
    fun bindBookmarkRepository(impl: DemoSocialNetwork): BookmarkRepository

    @Binds
    fun bindAuthorDirectory(impl: DemoSocialNetwork): AuthorDirectory

    @Binds
    fun bindKnownPostsRepository(impl: RealKnownPostsRepository): KnownPostsRepository

    @Binds
    fun bindNotificationRepository(impl: RealNotificationRepository): NotificationRepository

    @Binds
    fun bindArticleRepository(impl: RealArticleRepository): ArticleRepository

    @Binds
    fun bindFeedOwner(impl: SayLoFeedOwner): FeedOwner
}
