package com.mystreamer.tv.ui.main

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.viewModels
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.Presenter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mystreamer.tv.data.db.RecentVideo
import com.mystreamer.tv.data.model.PlaybackState
import com.mystreamer.tv.util.NetworkUtils
import com.mystreamer.tv.util.MediaFormatPolicy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@AndroidEntryPoint
class MainFragment : BrowseSupportFragment() {
    private val model: MainTVViewModel by viewModels()
    private val rows = ArrayObjectAdapter(ListRowPresenter())
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        title = "MyStreamer TV"
        headersState = HEADERS_DISABLED
        brandColor = Color.rgb(24, 21, 31)
        adapter = rows
        setOnItemViewClickedListener { _, _, _, _ ->
            Toast.makeText(requireContext(), "Choose media in the phone app to play it here.", Toast.LENGTH_SHORT).show()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(model.pairing.pin, model.repository.recent, model.nsd.message, model.receiver.error, model.player.state) { pin, recent, message, error, player ->
                    ScreenData(pin, recent, message, error, player)
                }.collect { updateRows(it) }
            }
        }
    }
    private fun updateRows(data: ScreenData) {
        val presenter = CardPresenter()
        val first = ArrayObjectAdapter(presenter)
        val ip = NetworkUtils.wifiIpv4(requireContext()) ?: "not connected to Wi-Fi"
        val playing = if (data.player.state != "idle" && data.player.title.isNotBlank()) "Now playing: ${data.player.title}" else "Waiting for connection…"
        first.add(TVCard(playing, data.error ?: "${data.message}\nIP: $ip   •   Port: 9090"))
        first.add(TVCard("Pairing code: ${data.pin}", "On your phone, select this TV and enter this code.\nKeep this app open while streaming."))
        val recent = ArrayObjectAdapter(presenter)
        // History from older versions may include formats the app no longer supports.
        val mp4Recents = data.recent.filter { MediaFormatPolicy.isMp4File(it.title) }
        if (mp4Recents.isEmpty()) recent.add(TVCard("Nothing played yet", "Recently played titles appear here."))
        else mp4Recents.forEach {
            val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it.playedAt))
            recent.add(TVCard(it.title, "Played $date\nSelect the file again on your phone to replay."))
        }
        rows.clear()
        rows.add(ListRow(HeaderItem(0, "Connection"), first))
        rows.add(ListRow(HeaderItem(1, "Recently played"), recent))
    }
    private data class ScreenData(val pin: String, val recent: List<RecentVideo>, val message: String, val error: String?, val player: PlaybackState)
    private data class TVCard(val title: String, val description: String)
    private class CardPresenter : Presenter() {
        override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
            val density = parent.resources.displayMetrics.density
            val text = TextView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams((380 * density).toInt(), (150 * density).toInt())
                setPadding((22 * density).toInt(), (18 * density).toInt(), (22 * density).toInt(), (18 * density).toInt())
                gravity = Gravity.CENTER_VERTICAL
                textSize = 19f
                setTextColor(Color.WHITE)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                isFocusable = true; isFocusableInTouchMode = true
                background = shape(false, density)
                setOnFocusChangeListener { view, focused ->
                    view.background = shape(focused, density)
                    view.animate().scaleX(if (focused) 1.04f else 1f).scaleY(if (focused) 1.04f else 1f).setDuration(120).start()
                }
            }
            return ViewHolder(text)
        }
        override fun onBindViewHolder(viewHolder: ViewHolder, item: Any) {
            val card = item as TVCard
            (viewHolder.view as TextView).text = "${card.title}\n\n${card.description}"
        }
        override fun onUnbindViewHolder(viewHolder: ViewHolder) { (viewHolder.view as TextView).text = "" }
        private fun shape(focused: Boolean, density: Float) = GradientDrawable().apply {
            cornerRadius = 12 * density
            setColor(if (focused) Color.rgb(88, 55, 119) else Color.rgb(39, 37, 46))
            if (focused) setStroke((3 * density).toInt(), Color.rgb(187, 134, 252))
        }
    }
}
