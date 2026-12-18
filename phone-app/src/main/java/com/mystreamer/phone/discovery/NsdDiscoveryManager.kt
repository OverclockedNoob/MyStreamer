package com.mystreamer.phone.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import com.mystreamer.phone.data.model.TVDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class NsdDiscoveryManager @Inject constructor(@ApplicationContext context: Context) {
    private val manager = context.getSystemService(NsdManager::class.java)
    private val wifi = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val resolutions = Channel<NsdServiceInfo>(Channel.UNLIMITED)
    private val knownNames = ConcurrentHashMap.newKeySet<String>()
    private val mutableDevices = MutableStateFlow<List<TVDevice>>(emptyList())
    val devices = mutableDevices.asStateFlow()
    private val mutableMessage = MutableStateFlow("Searching for TVs…")
    val message = mutableMessage.asStateFlow()
    @Volatile private var active = false
    private var listener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    init {
        // Older Android NSD implementations reject overlapping resolveService calls.
        scope.launch {
            for (service in resolutions) {
                if (!active || service.serviceName !in knownNames) continue
                val resolved = resolve(service) ?: continue
                if (!active || service.serviceName !in knownNames) continue
                @Suppress("DEPRECATION") val address = resolved.host as? Inet4Address ?: continue
                val host = address.hostAddress ?: continue
                val device = TVDevice(resolved.serviceName, host, resolved.port)
                mutableDevices.value = (mutableDevices.value.filterNot { it.name == device.name } + device).sortedBy { it.name }
                mutableMessage.value = "Found ${mutableDevices.value.size} TV(s)"
            }
        }
    }
    @Synchronized fun start() {
        if (active) return
        active = true
        mutableMessage.value = "Searching for TVs…"
        try {
            multicastLock = wifi.createMulticastLock("MyStreamer:discovery").apply { setReferenceCounted(false); acquire() }
            val callback = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String) { Log.d(TAG, "Discovery started: $serviceType") }
                override fun onServiceFound(service: NsdServiceInfo) {
                    if (!active || !service.serviceType.startsWith("_mystreamer._tcp")) return
                    knownNames.add(service.serviceName)
                    resolutions.trySend(service)
                }
                override fun onServiceLost(service: NsdServiceInfo) {
                    knownNames.remove(service.serviceName)
                    mutableDevices.value = mutableDevices.value.filterNot { it.name == service.serviceName }
                    mutableMessage.value = if (mutableDevices.value.isEmpty()) "Searching for TVs…" else "Found ${mutableDevices.value.size} TV(s)"
                }
                override fun onDiscoveryStopped(serviceType: String) { Log.d(TAG, "Discovery stopped") }
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    Log.w(TAG, "Discovery failed: $errorCode")
                    mutableMessage.value = "Discovery failed ($errorCode). Enter the TV IP address manually."
                    stop()
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) { Log.w(TAG, "Stop discovery failed: $errorCode") }
            }
            listener = callback
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, callback)
        } catch (e: Exception) {
            mutableMessage.value = "Discovery unavailable. Enter the TV IP address manually."
            Log.w(TAG, "Discovery unavailable", e)
            stop()
        }
    }
    @Synchronized fun stop() {
        active = false
        listener?.let { runCatching { manager.stopServiceDiscovery(it) } }
        listener = null
        if (multicastLock?.isHeld == true) runCatching { multicastLock?.release() }
        multicastLock = null
        knownNames.clear()
        mutableDevices.value = emptyList()
    }
    @Suppress("DEPRECATION")
    private suspend fun resolve(info: NsdServiceInfo): NsdServiceInfo? = withTimeoutOrNull(5_000) {
        suspendCancellableCoroutine { continuation ->
            try {
                manager.resolveService(info, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        Log.w(TAG, "Resolve failed ($errorCode): ${serviceInfo.serviceName}")
                        if (continuation.isActive) continuation.resume(null)
                    }
                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        if (continuation.isActive) continuation.resume(serviceInfo)
                    }
                })
            } catch (e: Exception) { if (continuation.isActive) continuation.resume(null) }
        }
    }
    companion object {
        const val SERVICE_TYPE = "_mystreamer._tcp."
        private const val TAG = "TVDiscovery"
    }
}
