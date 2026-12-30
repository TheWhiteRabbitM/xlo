package app.xlo.android.di

import app.xlo.android.BuildConfig
import app.xlo.android.data.network.XloLifecycleObserver
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import io.paritytech.polkadotapp.common.data.network.IdentityBackendUrlProvider
import io.paritytech.polkadotapp.common.presentation.AppLifecycleObserver
import io.paritytech.polkadotapp.database.migrations.ChatMessageContentMigration
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedTopics
import io.paritytech.polkadotapp.feature_posts_api.domain.OldTestPosts
import io.paritytech.polkadotapp.feature_statement_store_api.domain.StatementStoreMessageProver
import io.paritytech.polkadotapp.feature_statement_store_impl.domain.KeypairSigningStatementStoreMessageProver

private const val PUBLISHER_PACKAGE = "app.xlo.android"

/** What the modules inherited from SayLo expect from the app that hosts them. */
@Module
@InstallIn(SingletonComponent::class)
interface NetworkSupportModule {
    @Binds
    fun bindAppLifecycleObserver(impl: XloLifecycleObserver): AppLifecycleObserver

    @Multibinds
    fun chatMigrations(): Set<ChatMessageContentMigration<*, *>>

    companion object {
        @Provides
        fun provideFeedProver(): StatementStoreMessageProver = KeypairSigningStatementStoreMessageProver { error("XLo has no keys: it only verifies") }

        @Provides
        fun provideFeedTopics(): FeedTopics = FeedTopics(PUBLISHER_PACKAGE)

        @Provides
        fun provideOldTestPosts(): OldTestPosts = OldTestPosts(mayExist = BuildConfig.DEBUG)

        @Provides
        fun provideIdentityBackendUrlProvider(): IdentityBackendUrlProvider = object : IdentityBackendUrlProvider {
            override suspend fun getBaseUrl(): Result<String> = Result.failure(IllegalStateException("XLo has no backend"))
        }
    }
}
