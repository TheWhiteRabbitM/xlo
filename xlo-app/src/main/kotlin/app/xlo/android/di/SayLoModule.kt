package app.xlo.android.di

import app.xlo.android.data.saylo.RealSayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoAccountRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface SayLoModule {
    @Binds
    fun bindSayLoAccountRepository(impl: RealSayLoAccountRepository): SayLoAccountRepository
}
