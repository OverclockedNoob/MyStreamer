package com.mystreamer.tv.server

import android.util.Log
import com.google.gson.Gson
import com.mystreamer.tv.discovery.NsdRegistrationManager
import com.mystreamer.tv.player.ExoPlayerManager
import com.mystreamer.tv.security.PairingManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReceiverController @Inject constructor(
    private val gson: Gson,
    private val pairing: PairingManager,
    private val player: ExoPlayerManager,
    private val nsd: NsdRegistrationManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var server: TVCommandServer? = null
    private var generation = 0
    private var starting = false
    val error = MutableStateFlow<String?>(null)
    fun start() {
        if (server != null || starting) return
        starting = true
        val currentGeneration = ++generation
        scope.launch {
            var instance: TVCommandServer? = null
            try {
                instance = withContext(Dispatchers.IO) { TVCommandServer(PORT, gson, pairing, player).also { it.start(30_000, true) } }
                if (currentGeneration != generation) { withContext(Dispatchers.IO) { instance.stop() }; return@launch }
                server = instance
                starting = false
                error.value = null
                nsd.register(PORT)
            } catch (e: Exception) {
                instance?.stop()
                starting = false
                Log.e("TVServer", "Cannot start receiver", e)
                error.value = "Cannot start receiver on port $PORT. Close other apps using this port and reopen MyStreamer."
            }
        }
    }
    fun stop() {
        generation++
        starting = false
        nsd.unregister()
        val old = server
        server = null
        scope.launch(Dispatchers.IO) { old?.stop() }
    }
    companion object { const val PORT = 9090 }
}
