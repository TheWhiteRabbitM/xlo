package app.xlo.android.di

import app.xlo.android.data.saylo.RealSayLoGateway
import app.xlo.android.domain.saylo.SayLoGateway
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface SayLoGatewayModule {
    @Binds
    fun bindSayLoGateway(impl: RealSayLoGateway): SayLoGateway
}
