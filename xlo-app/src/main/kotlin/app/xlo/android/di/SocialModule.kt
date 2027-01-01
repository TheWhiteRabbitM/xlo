package app.xlo.android.di

import app.xlo.android.data.network.RealAuthorDirectory
import app.xlo.android.data.network.RealKnownPostsRepository
import app.xlo.android.data.network.RealNotificationRepository
import app.xlo.android.data.saylo.SayLoFeedOwner
import app.xlo.android.data.media.RealPostMediaRepository
import app.xlo.android.data.articles.RealArticleRepository
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.articles.ArticleRepository
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.NotificationRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner

@Module
@InstallIn(SingletonComponent::class)
interface SocialModule {
    @Binds
    fun bindAuthorDirectory(impl: RealAuthorDirectory): AuthorDirectory

    @Binds
    fun bindKnownPostsRepository(impl: RealKnownPostsRepository): KnownPostsRepository

    @Binds
    fun bindNotificationRepository(impl: RealNotificationRepository): NotificationRepository

    @Binds
    fun bindPostMediaRepository(impl: RealPostMediaRepository): PostMediaRepository

    @Binds
    fun bindArticleRepository(impl: RealArticleRepository): ArticleRepository

    @Binds
    fun bindFeedOwner(impl: SayLoFeedOwner): FeedOwner
}
