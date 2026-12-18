package com.mystreamer.tv.data.model

data class PlaybackState(
    val state: String = "idle",
    val position: Long = 0,
    val duration: Long = 0,
    val volume: Int = 0,
    val title: String = "",
    val error: String? = null,
    val subtitlesEnabled: Boolean = true,
)
