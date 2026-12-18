package com.mystreamer.tv.ui.player

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.ui.PlayerView
import com.mystreamer.tv.R
import com.mystreamer.tv.data.model.PlaybackState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

@AndroidEntryPoint
class PlayerActivity : FragmentActivity() {
    private val model: PlayerViewModel by viewModels()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var titleView: TextView
    private lateinit var stateView: TextView
    private lateinit var timeView: TextView
    private lateinit var errorView: TextView
    private lateinit var progress: ProgressBar
    private lateinit var controls: View
    private val hide = Runnable { titleView.visibility = View.GONE; controls.visibility = View.GONE }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        setContentView(R.layout.activity_player)
        titleView = findViewById(R.id.player_title)
        stateView = findViewById(R.id.player_state)
        timeView = findViewById(R.id.player_time)
        errorView = findViewById(R.id.player_error)
        progress = findViewById(R.id.player_progress)
        controls = findViewById(R.id.player_controls)
        model.manager.attach(this, findViewById<PlayerView>(R.id.player_view))
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { model.state.collect { render(it) } }
                launch { while (isActive) { render(model.manager.snapshot()); delay(500) } }
            }
        }
        showOverlay()
    }
    private fun render(state: PlaybackState) {
        titleView.text = state.title
        stateView.text = state.state.replaceFirstChar { it.uppercase() } + "  ·  OK play/pause  ·  ◀/▶ seek 10s"
        timeView.text = "${format(state.position)}  /  ${format(state.duration)}"
        progress.progress = if (state.duration > 0) (1000.0 * state.position / state.duration).toInt().coerceIn(0, 1000) else 0
        errorView.text = state.error.orEmpty()
        errorView.visibility = if (state.error.isNullOrBlank()) View.GONE else View.VISIBLE
    }
    private fun format(ms: Long): String {
        val seconds = ms.coerceAtLeast(0) / 1000
        return String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60)
    }
    private fun showOverlay() {
        titleView.visibility = View.VISIBLE; controls.visibility = View.VISIBLE
        handler.removeCallbacks(hide); handler.postDelayed(hide, 3_000)
    }
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> model.manager.toggle()
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> model.manager.command("rewind")
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> model.manager.command("forward")
            KeyEvent.KEYCODE_MEDIA_PLAY -> model.manager.command("play")
            KeyEvent.KEYCODE_MEDIA_PAUSE -> model.manager.command("pause")
            KeyEvent.KEYCODE_BACK -> { model.manager.stop(); return true }
            else -> return super.onKeyDown(keyCode, event)
        }
        showOverlay()
        return true
    }
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        model.manager.detach(this)
        super.onDestroy()
    }
}
