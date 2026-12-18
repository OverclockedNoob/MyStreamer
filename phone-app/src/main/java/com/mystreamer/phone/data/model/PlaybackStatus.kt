package com.mystreamer.phone.data.model

data class PlaybackStatus(
    val state: String = "idle",
    val position: Long = 0L,
    val duration: Long = 0L,
    val volume: Int = 0,
    val title: String = "",
    val error: String? = null,
)
