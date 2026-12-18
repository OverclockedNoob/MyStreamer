package com.mystreamer.phone.util

/** File extensions are checked independently of MIME: .m4a can also be audio/mp4. */
object FileUtils {
    fun isMp4File(name: String?): Boolean = name?.endsWith(".mp4", ignoreCase = true) == true

    /** The collection tells us whether MediaStore indexed the MP4 as audio or video. */
    fun mp4MimeType(isAudio: Boolean): String = if (isAudio) "audio/mp4" else "video/mp4"
}
