package app.xlo.android.di

import app.xlo.android.data.pc.PcServer
import app.xlo.android.domain.pc.PcLink
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface PcModule {
    @Binds
    fun bindPcLink(impl: PcServer): PcLink
}
