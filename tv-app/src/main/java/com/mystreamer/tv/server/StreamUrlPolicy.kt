package com.mystreamer.tv.server

import com.mystreamer.tv.data.model.PlayRequest
import com.mystreamer.tv.util.MediaFormatPolicy
import java.net.URI

/** Reject arbitrary direct LAN destinations. Redirects are still possible over trusted HTTP. */
object StreamUrlPolicy {
    fun isValid(request: PlayRequest, remoteIp: String): Boolean = runCatching {
        val url = URI(request.url)
        url.scheme.equals("http", true) && url.host == remoteIp && url.port in 1..65535 &&
            url.userInfo == null && url.fragment == null && request.url.length <= 2048 &&
            request.title.isNotBlank() && request.title.length <= 300 && MediaFormatPolicy.isMp4File(request.title) &&
            request.duration >= 0 && MediaFormatPolicy.isMp4Mime(request.mimeType) &&
            request.bufferProfile in setOf("small", "medium", "large")
    }.getOrDefault(false)
}
