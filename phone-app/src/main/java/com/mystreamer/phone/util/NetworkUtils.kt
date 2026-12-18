package com.mystreamer.phone.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address

object NetworkUtils {
    /** Do not use the default route: it may be cellular or a VPN while Wi-Fi has no internet. */
    fun wifiIpv4(context: Context): String? {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val active = cm.activeNetwork
        val networks = listOfNotNull(active) + cm.allNetworks.filter { it != active }
        return networks.asSequence().filter { network ->
            cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.flatMap { network ->
            cm.getLinkProperties(network)?.linkAddresses.orEmpty().asSequence()
        }.map { it.address }.filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }?.hostAddress
    }
}
