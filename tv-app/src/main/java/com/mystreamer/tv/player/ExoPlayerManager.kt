package com.mystreamer.tv.player

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.mystreamer.tv.data.model.PlayRequest
import com.mystreamer.tv.data.model.PlaybackState
import com.mystreamer.tv.data.repository.TVRepository
import com.mystreamer.tv.ui.player.PlayerActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Singleton
class ExoPlayerManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: TVRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val mutable = MutableStateFlow(PlaybackState())
    val state = mutable.asStateFlow()
    private var activity: WeakReference<PlayerActivity>? = null
    private var view: WeakReference<PlayerView>? = null
    private var player: ExoPlayer? = null
    private var selector: DefaultTrackSelector? = null
    private var request: PlayRequest? = null
    private var pending: PlayRequest? = null
    private var launching = false
    private var retryCount = 0
    private var retryJob: Job? = null
    private var bufferingJob: Job? = null
    private var subtitles = true

    private fun assertMain() { check(Looper.myLooper() == Looper.getMainLooper()) { "ExoPlayer must be used on the main thread" } }

    fun requestPlay(next: PlayRequest): Boolean {
        assertMain()
        pending = next
        mutable.value = PlaybackState(state = "buffering", duration = next.duration, title = next.title, volume = volume(), subtitlesEnabled = subtitles)
        val attached = activity?.get()?.takeUnless { it.isFinishing || it.isDestroyed }
        return if (attached != null) {
            loadPending()
            true
        } else {
            try {
                if (!launching) {
                    launching = true
                    context.startActivity(Intent(context, PlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                }
                true
            } catch (e: Exception) {
                launching = false
                mutable.value = mutable.value.copy(state = "idle", error = "Cannot open the TV player. Keep MyStreamer TV open.")
                Log.e(TAG, "Cannot launch player", e)
                false
            }
        }
    }

    fun attach(owner: PlayerActivity, playerView: PlayerView) {
        assertMain()
        activity = WeakReference(owner)
        view = WeakReference(playerView)
        launching = false
        loadPending()
    }

    private fun loadPending() {
        val next = pending ?: return
        val playerView = view?.get() ?: return
        pending = null
        releasePlayer()
        request = next
        retryCount = 0
        subtitles = true

        val codecSelector = MediaCodecSelector { mime, secure, tunneling ->
            val candidates = MediaCodecSelector.DEFAULT.getDecoderInfos(mime, secure, tunneling)
            if (mime.startsWith("video/")) candidates.filter { it.hardwareAccelerated && !it.softwareOnly } else candidates
        }
        val renderers = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setMediaCodecSelector(codecSelector)
            .setEnableDecoderFallback(false)
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setMaxVideoSize(1920, 1080).setMaxVideoBitrate(5_000_000)
                .setExceedVideoConstraintsIfNecessary(false).setSelectUndeterminedTextLanguage(true))
        }
        selector = trackSelector
        val config = when (next.bufferProfile) {
            "small" -> intArrayOf(10_000, 25_000, 1_500, 3_000, 12 * 1024 * 1024)
            "large" -> intArrayOf(30_000, 90_000, 3_500, 7_500, 48 * 1024 * 1024)
            else -> intArrayOf(15_000, 50_000, 2_500, 5_000, 32 * 1024 * 1024)
        }
        val loadControl = DefaultLoadControl.Builder().setBufferDurationsMs(config[0], config[1], config[2], config[3])
            .setTargetBufferBytes(config[4]).setPrioritizeTimeOverSizeThresholds(false).build()
        val instance = ExoPlayer.Builder(context, renderers).setTrackSelector(trackSelector).setLoadControl(loadControl)
            .setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000).build()
        player = instance
        playerView.player = instance
        instance.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (player !== instance) return
                if (playbackState == Player.STATE_BUFFERING) startBufferWarning(instance)
                else {
                    bufferingJob?.cancel(); bufferingJob = null
                    if (playbackState == Player.STATE_READY &&
                        (mutable.value.error?.startsWith("Slow connection") == true || mutable.value.error?.startsWith("Cannot reach phone") == true)) {
                        mutable.value = mutable.value.copy(error = null)
                    }
                }
                publish()
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { if (player === instance) publish() }
            override fun onTracksChanged(tracks: Tracks) {
                if (player !== instance) return
                if (tracks.containsType(C.TRACK_TYPE_VIDEO) && !tracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) {
                    mutable.value = mutable.value.copy(error = "Format not supported, or video exceeds the 1080p / 5 Mbps limit.")
                    instance.pause()
                }
                publish()
            }
            override fun onPlayerError(error: PlaybackException) {
                if (player !== instance) return
                Log.e(TAG, "Playback error ${error.errorCodeName}", error)
                val unsupported = error.errorCode in setOf(
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                )
                val message = if (unsupported) "Format not supported by this TV's hardware decoder."
                    else "Cannot reach phone. Make sure both devices are on the same Wi-Fi."
                mutable.value = mutable.value.copy(error = message)
                publish()
                if (!unsupported && retryCount < 3) {
                    val delayMs = 1_000L shl retryCount
                    retryCount++
                    retryJob?.cancel()
                    retryJob = scope.launch {
                        delay(delayMs)
                        if (player === instance) { instance.prepare(); instance.playWhenReady = true }
                    }
                }
            }
        })
        val dataSource = DefaultHttpDataSource.Factory().setConnectTimeoutMs(10_000).setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true).setUserAgent("MyStreamerTV/1.0")
        val item = MediaItem.Builder().setUri(next.url).setMimeType(next.mimeType).setMediaId(next.title).build()
        // Both ordinary and fragmented MP4 are supported; do not probe unrelated containers.
        val extractors = ExtractorsFactory { arrayOf(FragmentedMp4Extractor(), Mp4Extractor()) }
        val source = ProgressiveMediaSource.Factory(dataSource, extractors).createMediaSource(item)
        instance.setMediaSource(source)
        instance.prepare()
        instance.playWhenReady = true
        scope.launch(Dispatchers.IO) { runCatching { repository.record(next.title) }.onFailure { Log.w(TAG, "Cannot save recent item", it) } }
        publish()
    }

    private fun startBufferWarning(instance: ExoPlayer) {
        if (bufferingJob?.isActive == true) return
        bufferingJob = scope.launch {
            delay(15_000)
            if (player === instance && instance.playbackState == Player.STATE_BUFFERING) {
                mutable.value = mutable.value.copy(error = "Slow connection. Try moving closer to the router or use 5 GHz Wi-Fi.")
                publish()
            }
        }
    }
    fun command(action: String, position: Long = 0L, ms: Long = 10_000L) {
        assertMain()
        val instance = player
        when (action) {
            "play" -> instance?.let { if (it.playbackState == Player.STATE_ENDED) it.seekTo(0); it.play() }
            "pause" -> instance?.pause()
            "seek" -> instance?.seekTo(if (instance.duration > 0) position.coerceIn(0, instance.duration) else position.coerceAtLeast(0))
            "forward" -> instance?.seekTo((instance.currentPosition + ms).let { if (instance.duration > 0) it.coerceAtMost(instance.duration) else it })
            "rewind" -> instance?.seekTo((instance.currentPosition - ms).coerceAtLeast(0))
            "volume_up" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
            "volume_down" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
            "subtitle_toggle" -> {
                subtitles = !subtitles
                selector?.let { it.setParameters(it.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitles)) }
            }
            "stop" -> { stop(); return }
        }
        publish()
    }
    fun toggle() { assertMain(); if (player?.isPlaying == true) command("pause") else command("play") }
    fun snapshot(): PlaybackState {
        assertMain()
        val instance = player
        val stateName = if (instance == null) mutable.value.state else when (instance.playbackState) {
            Player.STATE_BUFFERING -> "buffering"
            Player.STATE_ENDED -> "ended"
            Player.STATE_READY -> if (instance.isPlaying) "playing" else "paused"
            else -> "idle"
        }
        val duration = instance?.duration?.takeIf { it >= 0 && it != C.TIME_UNSET } ?: request?.duration ?: mutable.value.duration
        return mutable.value.copy(state = stateName, position = instance?.currentPosition?.coerceAtLeast(0) ?: mutable.value.position,
            duration = duration, volume = volume(), title = request?.title ?: mutable.value.title, subtitlesEnabled = subtitles)
    }
    private fun volume(): Int {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return if (max > 0) (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max).coerceIn(0, 100) else 0
    }
    private fun publish() { mutable.value = snapshot() }
    fun stop() {
        assertMain()
        pending = null
        request = null
        launching = false
        releasePlayer()
        mutable.value = PlaybackState(volume = volume())
        activity?.get()?.finish()
    }
    fun detach(owner: PlayerActivity) {
        assertMain()
        if (activity?.get() !== owner) return
        activity = null
        view?.get()?.player = null
        view = null
        pending = null
        request = null
        launching = false
        releasePlayer()
        mutable.value = PlaybackState(volume = volume())
    }
    private fun releasePlayer() {
        retryJob?.cancel(); retryJob = null
        bufferingJob?.cancel(); bufferingJob = null
        view?.get()?.player = null
        val old = player
        player = null
        old?.release()
        selector = null
    }
    companion object { private const val TAG = "MyStreamerPlayer" }
}
