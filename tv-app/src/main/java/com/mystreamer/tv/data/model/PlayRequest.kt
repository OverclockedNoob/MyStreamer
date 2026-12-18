package com.mystreamer.tv.data.model

data class PlayRequest(
    val url: String = "",
    val title: String = "",
    val duration: Long = 0,
    val mimeType: String = "application/octet-stream",
    val bufferProfile: String = "medium",
)
