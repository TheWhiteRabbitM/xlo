package app.xlo.android.pc

import app.xlo.android.data.pc.LocalNetwork
import app.xlo.android.di.LocalNetworkModule
import dagger.Binds
import dagger.Module
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import kotlinx.coroutines.flow.MutableStateFlow
import java.net.InetAddress
import javax.inject.Inject
import javax.inject.Singleton

/** A Wi-Fi that reaches only this computer. */
@Singleton
class DemoLocalNetwork @Inject constructor() : LocalNetwork {
    val current = MutableStateFlow<InetAddress?>(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))

    override fun address() = current
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [LocalNetworkModule::class])
interface DemoLocalNetworkModule {
    @Binds
    fun bindLocalNetwork(impl: DemoLocalNetwork): LocalNetwork
}
