package com.mystreamer.phone.server

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.mystreamer.phone.MainActivity
import com.mystreamer.phone.R
import com.mystreamer.phone.data.model.PlaybackStatus
import com.mystreamer.phone.session.SessionStore
import com.mystreamer.phone.session.StreamCoordinator
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MediaStreamingService : Service() {
    @Inject lateinit var server: ServerController
    @Inject lateinit var state: SessionStore
    @Inject lateinit var coordinator: StreamCoordinator
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.stream_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 1, Intent(this, MediaStreamingService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        startForeground(7, NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_app).setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.stream_notification)).setContentIntent(open)
            .addAction(0, getString(R.string.stream_stop), stop).setOngoing(true).build())
        // Held only for an active user-visible stream and always released in onDestroy.
        runCatching {
            wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MyStreamer:stream").apply { acquire() }
            @Suppress("DEPRECATION")
            wifiLock = (applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager)
                .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "MyStreamer:stream").apply { acquire() }
        }
        scope.launch {
            while (isActive) { delay(5_000); server.restartIfNeeded() }
        }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) scope.launch {
            coordinator.stop() // best-effort TV stop as well as releasing the phone server
            stopSelf()
        }
        return START_NOT_STICKY // no media URI is silently restored after process death
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        scope.cancel()
        server.stop()
        if (wakeLock?.isHeld == true) wakeLock?.release()
        if (wifiLock?.isHeld == true) wifiLock?.release()
        state.current.value = null
        state.streamUrl.value = null
        state.status.value = PlaybackStatus()
        state.remoteVisible.value = false
        super.onDestroy()
    }
    companion object {
        private const val CHANNEL = "local_stream"
        const val ACTION_STOP = "com.mystreamer.phone.STOP"
    }
}
