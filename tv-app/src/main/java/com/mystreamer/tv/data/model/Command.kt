package com.mystreamer.tv.data.model

data class Command(
    val action: String = "",
    val position: Long = 0,
    val ms: Long = 10000,
    val url: String? = null,
    val title: String? = null,
    val duration: Long = 0,
    val mimeType: String? = null,
    val bufferProfile: String? = null,
)
