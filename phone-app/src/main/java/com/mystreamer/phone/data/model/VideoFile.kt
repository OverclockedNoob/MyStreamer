package com.mystreamer.phone.data.model

import android.net.Uri

data class VideoFile(
    val id: Long,
    val uri: Uri,
    val title: String,
    val duration: Long,
    val size: Long,
    val dateModified: Long,
    val folder: String,
    val mimeType: String,
    val isAudio: Boolean = false,
)
