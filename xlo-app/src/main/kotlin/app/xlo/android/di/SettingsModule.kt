package app.xlo.android.di

import app.xlo.android.data.alerts.RealAlertPublisher
import app.xlo.android.data.alerts.RealAlertSettingsRepository
import app.xlo.android.data.drafts.RealDraftRepository
import app.xlo.android.data.settings.RealHomeTabsRepository
import app.xlo.android.data.settings.RealMutedRepository
import app.xlo.android.data.settings.RealPhotoSettingsRepository
import app.xlo.android.domain.AlertPublisher
import app.xlo.android.domain.AlertSettingsRepository
import app.xlo.android.domain.DraftRepository
import app.xlo.android.domain.HomeTabsRepository
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.PhotoSettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface SettingsModule {
    @Binds
    fun bindHomeTabsRepository(impl: RealHomeTabsRepository): HomeTabsRepository

    @Binds
    fun bindPhotoSettingsRepository(impl: RealPhotoSettingsRepository): PhotoSettingsRepository

    @Binds
    fun bindDraftRepository(impl: RealDraftRepository): DraftRepository

    @Binds
    fun bindMutedRepository(impl: RealMutedRepository): MutedRepository

    @Binds
    fun bindAlertSettingsRepository(impl: RealAlertSettingsRepository): AlertSettingsRepository

    @Binds
    fun bindAlertPublisher(impl: RealAlertPublisher): AlertPublisher
}
