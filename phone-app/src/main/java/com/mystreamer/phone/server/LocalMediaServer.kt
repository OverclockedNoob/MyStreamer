package com.mystreamer.phone.server

import fi.iki.elonen.NanoHTTPD
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.security.MessageDigest

/** Immutable snapshot: existing requests keep reading the file they started with. */
data class PublishedMedia(
    val token: String,
    val mimeType: String,
    val size: Long,
    val openAt: (Long) -> InputStream,
)

data class ByteRange(val start: Long, val end: Long) {
    val length: Long get() = end - start + 1
}

object HttpRanges {
    /** RFC 9110 single byte ranges; multipart ranges are deliberately rejected with 416. */
    fun parse(header: String, size: Long): ByteRange? {
        if (size <= 0 || !header.startsWith("bytes=", ignoreCase = true)) return null
        val spec = header.substringAfter('=').trim()
        if (',' in spec || spec.count { it == '-' } != 1) return null
        val left = spec.substringBefore('-').trim()
        val right = spec.substringAfter('-').trim()
        if (left.isEmpty()) {
            val suffix = right.toLongOrNull()?.takeIf { it > 0 } ?: return null
            return ByteRange((size - suffix.coerceAtMost(size)), size - 1)
        }
        if (!left.all(Char::isDigit) || (right.isNotEmpty() && !right.all(Char::isDigit))) return null
        val start = left.toLongOrNull() ?: return null
        if (start < 0 || start >= size) return null
        val requestedEnd = if (right.isEmpty()) size - 1 else right.toLongOrNull() ?: return null
        if (requestedEnd < start) return null
        return ByteRange(start, requestedEnd.coerceAtMost(size - 1))
    }
}

private class BoundedStream(input: InputStream, private var remaining: Long) : FilterInputStream(input) {
    override fun read(): Int {
        if (remaining <= 0) return -1
        val value = super.read()
        if (value >= 0) remaining--
        return value
    }
    override fun read(buffer: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (remaining <= 0) return -1
        val read = super.read(buffer, off, minOf(len.toLong(), remaining).toInt())
        if (read > 0) remaining -= read
        return read
    }
}

/** No Android dependency: this server is exercised with real HTTP requests in local JVM tests. */
class LocalMediaServer(
    port: Int,
    private val current: () -> PublishedMedia?,
    private val log: (String) -> Unit = {},
) : NanoHTTPD(port) {
    override fun serve(session: IHTTPSession): Response {
        // Do not log the query string: it contains the per-stream secret.
        log("${session.remoteIpAddress} ${session.method} ${session.uri} range=${session.headers["range"] ?: "none"}")
        if (session.uri != "/stream") return text(Response.Status.NOT_FOUND, "Not found")
        if (session.method != Method.GET && session.method != Method.HEAD) return text(Response.Status.METHOD_NOT_ALLOWED, "Use GET or HEAD")
        val media = current() ?: return text(Response.Status.NOT_FOUND, "No media selected")
        val supplied = session.parameters["token"]?.singleOrNull().orEmpty()
        if (!MessageDigest.isEqual(media.token.toByteArray(), supplied.toByteArray())) return text(Response.Status.FORBIDDEN, "Forbidden")
        val header = session.headers["range"]
        val range = if (header != null) HttpRanges.parse(header, media.size) else null
        if (header != null && range == null) {
            return text(Response.Status.RANGE_NOT_SATISFIABLE, "Invalid or unsatisfiable range").apply {
                addHeader("Content-Range", "bytes */${media.size}")
                addHeader("Accept-Ranges", "bytes")
            }
        }
        val start = range?.start ?: 0L
        val length = range?.length ?: media.size
        return try {
            val input = if (session.method == Method.HEAD || length == 0L) ByteArrayInputStream(ByteArray(0))
                else BoundedStream(BufferedInputStream(media.openAt(start), 8192), length)
            newFixedLengthResponse(if (range == null) Response.Status.OK else Response.Status.PARTIAL_CONTENT,
                media.mimeType, input, length).apply {
                addHeader("Accept-Ranges", "bytes")
                addHeader("Cache-Control", "no-store")
                if (range != null) addHeader("Content-Range", "bytes ${range.start}-${range.end}/${media.size}")
            }
        } catch (error: Exception) {
            log("Media open failed: ${error.javaClass.simpleName}: ${error.message}")
            text(Response.Status.INTERNAL_ERROR, "Cannot open selected media")
        }
    }
    private fun text(status: Response.Status, message: String) = newFixedLengthResponse(status, MIME_PLAINTEXT, message)
}
