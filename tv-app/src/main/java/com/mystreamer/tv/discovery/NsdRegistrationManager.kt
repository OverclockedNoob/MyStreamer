package com.mystreamer.tv.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NsdRegistrationManager @Inject constructor(@ApplicationContext context: Context) {
    private val manager = context.getSystemService(NsdManager::class.java)
    private val mutableMessage = MutableStateFlow("Starting receiver…")
    val message = mutableMessage.asStateFlow()
    private var registration: NsdManager.RegistrationListener? = null
    @Synchronized fun register(port: Int) {
        if (registration != null) return
        val info = NsdServiceInfo().apply { serviceName = "MyStreamerTV"; serviceType = "_mystreamer._tcp."; setPort(port) }
        val callback = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) { mutableMessage.value = "Ready as ${serviceInfo.serviceName}" }
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e("TVDiscovery", "Registration failed: $errorCode")
                mutableMessage.value = "Discovery failed. Connect using the TV IP address."
            }
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) { mutableMessage.value = "Receiver stopped" }
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) { Log.w("TVDiscovery", "Unregister failed: $errorCode") }
        }
        registration = callback
        try { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, callback) }
        catch (e: Exception) { registration = null; mutableMessage.value = "Discovery unavailable. Enter the TV IP address on your phone."; Log.e("TVDiscovery", "Register failed", e) }
    }
    @Synchronized fun unregister() {
        registration?.let { runCatching { manager.unregisterService(it) } }
        registration = null
    }
}
