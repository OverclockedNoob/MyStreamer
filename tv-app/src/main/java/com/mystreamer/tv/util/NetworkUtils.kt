package com.mystreamer.tv.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address

object NetworkUtils {
    fun wifiIpv4(context: Context): String? {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        return cm.allNetworks.asSequence().filter {
            cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.flatMap { cm.getLinkProperties(it)?.linkAddresses.orEmpty().asSequence() }
            .map { it.address }.filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }?.hostAddress
    }
}
