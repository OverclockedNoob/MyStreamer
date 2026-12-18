package com.mystreamer.tv.util

/** MP4 names are checked separately from MIME because .m4a may have audio/mp4 MIME. */
object MediaFormatPolicy {
    fun isMp4File(name: String?): Boolean = name?.endsWith(".mp4", ignoreCase = true) == true

    fun isMp4Mime(mimeType: String?): Boolean =
        mimeType.equals("video/mp4", ignoreCase = true) || mimeType.equals("audio/mp4", ignoreCase = true)
}
