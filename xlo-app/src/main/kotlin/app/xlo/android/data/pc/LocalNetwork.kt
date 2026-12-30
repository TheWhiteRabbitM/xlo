package app.xlo.android.data.pc

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.net.Inet4Address
import java.net.InetAddress
import javax.inject.Inject

interface LocalNetwork {
    /** Where the computers of the same Wi-Fi or cable find this phone. Null when there is none. */
    fun address(): Flow<InetAddress?>
}

class RealLocalNetwork @Inject constructor(@param:ApplicationContext private val context: Context) : LocalNetwork {
    override fun address(): Flow<InetAddress?> = callbackFlow {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val addresses = LinkedHashMap<Network, InetAddress>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                val address = linkProperties.linkAddresses.map { it.address }.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                if (address == null) addresses.remove(network) else addresses[network] = address
                trySend(addresses.values.firstOrNull())
            }

            override fun onLost(network: Network) {
                addresses.remove(network)
                trySend(addresses.values.firstOrNull())
            }
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()

        trySend(null)
        connectivity.registerNetworkCallback(request, callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }
        .distinctUntilChanged()
}
