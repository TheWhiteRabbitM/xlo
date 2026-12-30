package app.xlo.android.di

import app.xlo.android.BuildConfig
import app.xlo.android.data.saylo.TrustedSayLoApps
import app.xlo.android.data.saylo.trustedSayLoApps
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object TrustedSayLoModule {
    @Provides
    fun provideTrustedSayLoApps(): TrustedSayLoApps = trustedSayLoApps(isDebugBuild = BuildConfig.DEBUG)
}
