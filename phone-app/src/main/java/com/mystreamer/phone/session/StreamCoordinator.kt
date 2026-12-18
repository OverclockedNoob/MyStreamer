package com.mystreamer.phone.session

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.mystreamer.phone.data.model.PlaybackStatus
import com.mystreamer.phone.data.model.QueueItem
import com.mystreamer.phone.data.model.TVDevice
import com.mystreamer.phone.data.model.VideoFile
import com.mystreamer.phone.network.PairingStore
import com.mystreamer.phone.network.TVCommandClient
import com.mystreamer.phone.network.TvApiException
import com.mystreamer.phone.server.MediaStreamingService
import com.mystreamer.phone.server.ServerController
import com.mystreamer.phone.settings.SettingsStore
import com.mystreamer.phone.util.NetworkUtils
import com.mystreamer.phone.util.FileUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StreamCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: TVCommandClient,
    private val tokens: PairingStore,
    private val server: ServerController,
    private val settings: SettingsStore,
    val state: SessionStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val operation = Mutex()
    private val connectMutex = Mutex()
    private val queueMutex = Mutex()
    // Odd while a play/stop transition is in flight; stale poll responses are ignored.
    private val playbackVersion = AtomicLong()
    private val ids = AtomicLong()
    private val history = mutableListOf<VideoFile>()
    private var pollJob: Job? = null
    private var handledEnd = false
    private var advertisedIp: String? = null

    suspend fun connect(device: TVDevice): Boolean = connectMutex.withLock {
        try {
            client.ping(device)
            val token = tokens.get(device)
            state.device.value = device
            state.error.value = null
            if (token == null) {
                state.connected.value = false
                state.pairingDevice.value = device
                return@withLock false
            }
            val status = try { client.status(device, token) } catch (e: TvApiException) {
                if (e.code == 401 || e.code == 403) {
                    tokens.remove(device)
                    state.connected.value = false
                    state.pairingDevice.value = device
                    return@withLock false
                }
                throw e
            }
            state.status.value = status
            state.pairingDevice.value = null
            state.connected.value = true
            startPolling(device, token)
            true
        } catch (e: Exception) {
            state.connected.value = false
            state.error.value = "Cannot connect to ${device.host}:${device.port}: ${e.message ?: "network error"}"
            false
        }
    }

    suspend fun pair(pin: String): Boolean {
        val device = state.pairingDevice.value ?: return false
        if (!pin.matches(Regex("[0-9]{6}"))) { state.error.value = "Enter the six-digit code shown on the TV."; return false }
        return try {
            val token = client.pair(device, pin)
            tokens.put(device, token)
            state.device.value = device
            state.pairingDevice.value = null
            state.connected.value = true
            state.error.value = null
            startPolling(device, token)
            true
        } catch (e: Exception) {
            state.error.value = "Pairing failed: ${e.message ?: "check the code"}"
            false
        }
    }
    fun cancelPairing() { state.pairingDevice.value = null }

    private fun startPolling(device: TVDevice, token: String) {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive && state.device.value == device) {
                try {
                    val version = playbackVersion.get()
                    if (version % 2L != 0L) { delay(250); continue }
                    val status = client.status(device, token)
                    if (version != playbackVersion.get()) { delay(250); continue }
                    if (state.device.value != device) break
                    val wasDisconnected = !state.connected.value
                    state.connected.value = true
                    if (wasDisconnected && state.error.value?.startsWith("TV disconnected") == true) state.error.value = null
                    state.status.value = status
                    val media = state.current.value
                    val newIp = NetworkUtils.wifiIpv4(context)
                    if (media != null && advertisedIp != null && newIp != null && newIp != advertisedIp) {
                        // DHCP may have changed the phone's address; publish a fresh URL after reconnect.
                        runCatching { play(media, "play", rememberHistory = false) }
                    } else if (media != null && status.state == "ended" && !handledEnd) {
                        handledEnd = true
                        if (state.queue.value.isNotEmpty()) next()
                    } else if (media != null && status.state == "idle" && status.error == null) {
                        // A response started before /play must not tear down the new stream.
                        operation.withLock {
                            if (playbackVersion.get() == version && state.current.value == media) {
                                playbackVersion.incrementAndGet()
                                try { stopLocal() } finally { playbackVersion.incrementAndGet() }
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    if (e is TvApiException && (e.code == 401 || e.code == 403)) {
                        tokens.remove(device)
                        state.connected.value = false
                        state.pairingDevice.value = device
                        state.error.value = "Pairing expired. Enter the TV's code again."
                        break
                    }
                    state.connected.value = false
                    state.error.value = "TV disconnected. Check Wi-Fi; reconnecting…"
                }
                delay(1_000)
            }
        }
    }

    suspend fun play(video: VideoFile, action: String = "play", rememberHistory: Boolean = true): Boolean = operation.withLock {
        if (!FileUtils.isMp4File(video.title)) {
            state.error.value = "Only .mp4 files are supported."
            return@withLock false
        }
        val device = state.device.value
        val token = device?.let(tokens::get)
        if (device == null || token == null || !state.connected.value) {
            state.error.value = "Connect to a TV before playing."
            return@withLock false
        }
        val ip = NetworkUtils.wifiIpv4(context)
        if (ip == null) {
            state.error.value = "Connect your phone to the same Wi-Fi network as the TV."
            return@withLock false
        }
        val previous = state.current.value
        var publication: ServerController.Publication? = null
        playbackVersion.incrementAndGet()
        try {
            // An existing foreground stream already owns the service. Re-starting an FGS
            // from background on Android 12+ can be rejected during automatic queue advance.
            if (previous == null) ContextCompat.startForegroundService(context, Intent(context, MediaStreamingService::class.java))
            publication = withContext(Dispatchers.IO) { server.publish(video, settings.settings.value.port) }
            val url = "http://$ip:${publication.port}/stream?token=${publication.current.token}"
            val payload = mutableMapOf<String, Any>("url" to url, "title" to video.title, "duration" to video.duration,
                "mimeType" to video.mimeType, "bufferProfile" to settings.settings.value.buffer)
            if (action == "play") client.play(device, token, payload)
            else { payload["action"] = action; client.command(device, token, payload) }
            if (rememberHistory && previous != null && previous.uri != video.uri) {
                history.add(previous)
                if (history.size > 100) history.removeAt(0)
            }
            advertisedIp = ip
            state.streamUrl.value = url
            handledEnd = false
            state.current.value = video
            state.status.value = PlaybackStatus(state = "buffering", duration = video.duration, title = video.title)
            state.remoteVisible.value = true
            state.error.value = null
            true
        } catch (e: Exception) {
            publication?.let { withContext(Dispatchers.IO) { server.rollback(it) } }
            if (previous == null) context.stopService(Intent(context, MediaStreamingService::class.java))
            state.error.value = "Could not start streaming: ${e.message ?: "unknown error"}"
            false
        } finally {
            playbackVersion.incrementAndGet()
        }
    }
    suspend fun command(action: String, value: Long? = null) {
        val device = state.device.value ?: return
        val token = tokens.get(device) ?: return
        try {
            val payload = mutableMapOf<String, Any>("action" to action)
            if (value != null) payload[if (action == "seek") "position" else "ms"] = value
            client.command(device, token, payload)
        } catch (e: Exception) { state.error.value = "Command failed: ${e.message ?: "TV unreachable"}" }
    }
    suspend fun stop() {
        operation.withLock {
            playbackVersion.incrementAndGet()
            try {
                val device = state.device.value
                val token = device?.let(tokens::get)
                if (device != null && token != null) runCatching { client.command(device, token, mapOf("action" to "stop")) }
                stopLocal()
            } finally { playbackVersion.incrementAndGet() }
        }
    }
    private suspend fun stopLocal() {
        withContext(Dispatchers.IO) { server.stop() }
        context.stopService(Intent(context, MediaStreamingService::class.java))
        advertisedIp = null
        state.streamUrl.value = null
        state.current.value = null
        state.status.value = PlaybackStatus()
        state.remoteVisible.value = false
    }
    suspend fun disconnect() {
        stop()
        pollJob?.cancel()
        pollJob = null
        state.device.value = null
        state.connected.value = false
        state.pairingDevice.value = null
        state.error.value = null
    }
    fun enqueue(video: VideoFile): Boolean {
        if (!FileUtils.isMp4File(video.title)) {
            state.error.value = "Only .mp4 files are supported."
            return false
        }
        state.queue.value = state.queue.value + QueueItem(ids.incrementAndGet(), video)
        return true
    }
    fun removeQueue(id: Long) { state.queue.value = state.queue.value.filterNot { it.id == id } }
    fun moveQueue(id: Long, delta: Int) {
        val list = state.queue.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        val other = index + delta
        if (index >= 0 && other in list.indices) {
            val item = list.removeAt(index); list.add(other, item); state.queue.value = list
        }
    }
    suspend fun next() = queueMutex.withLock {
        val queue = state.queue.value
        val next = queue.firstOrNull() ?: run { state.error.value = "The queue is empty."; return@withLock }
        state.queue.value = queue.drop(1)
        if (!play(next.video, "next")) state.queue.value = listOf(next) + state.queue.value
    }
    suspend fun previous() = queueMutex.withLock {
        if (history.isEmpty()) { state.error.value = "No previous item."; return@withLock }
        val previous = history.removeAt(history.lastIndex)
        val current = state.current.value
        if (play(previous, "previous", rememberHistory = false)) {
            if (current != null) state.queue.value = listOf(QueueItem(ids.incrementAndGet(), current)) + state.queue.value
        } else history.add(previous)
    }
}
