package com.mystreamer.phone.session

import com.mystreamer.phone.data.model.PlaybackStatus
import com.mystreamer.phone.data.model.QueueItem
import com.mystreamer.phone.data.model.TVDevice
import com.mystreamer.phone.data.model.VideoFile
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionStore @Inject constructor() {
    val device = MutableStateFlow<TVDevice?>(null)
    val connected = MutableStateFlow(false)
    val pairingDevice = MutableStateFlow<TVDevice?>(null)
    val current = MutableStateFlow<VideoFile?>(null)
    // Exposed only through an explicit copy action for local range diagnostics.
    val streamUrl = MutableStateFlow<String?>(null)
    val status = MutableStateFlow(PlaybackStatus())
    val queue = MutableStateFlow<List<QueueItem>>(emptyList())
    val error = MutableStateFlow<String?>(null)
    val remoteVisible = MutableStateFlow(false)
}
