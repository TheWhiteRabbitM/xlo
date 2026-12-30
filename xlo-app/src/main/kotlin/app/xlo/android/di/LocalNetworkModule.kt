package app.xlo.android.di

import app.xlo.android.data.pc.LocalNetwork
import app.xlo.android.data.pc.RealLocalNetwork
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface LocalNetworkModule {
    @Binds
    fun bindLocalNetwork(impl: RealLocalNetwork): LocalNetwork
}
