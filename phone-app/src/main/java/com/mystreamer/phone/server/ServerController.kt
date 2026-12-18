package com.mystreamer.phone.server

import android.content.Context
import android.os.ParcelFileDescriptor
import android.util.Log
import com.mystreamer.phone.data.model.VideoFile
import com.mystreamer.phone.util.FileUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ServerController @Inject constructor(@ApplicationContext private val context: Context) {
    private val published = AtomicReference<PublishedMedia?>(null)
    private var server: LocalMediaServer? = null
    private var desiredPort: Int? = null
    private val random = SecureRandom()

    data class Publication(val previous: PublishedMedia?, val current: PublishedMedia, val port: Int)

    /** Called on IO. A running server keeps its port until stopped, even if settings change. */
    @Synchronized fun publish(video: VideoFile, requestedPort: Int): Publication {
        if (!FileUtils.isMp4File(video.title)) throw IOException("Only .mp4 files are supported")
        val port = desiredPort ?: requestedPort
        val resolver = context.contentResolver
        val length = resolver.openAssetFileDescriptor(video.uri, "r")?.use { descriptor ->
            val declared = descriptor.declaredLength
            if (declared >= 0) declared else (descriptor.parcelFileDescriptor.statSize - descriptor.startOffset)
        } ?: throw IOException("Cannot open ${video.title}")
        if (length <= 0) throw IOException("Media is empty or its size is unavailable")
        val token = ByteArray(24).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        val next = PublishedMedia(token, video.mimeType, length) { start ->
            val afd = resolver.openAssetFileDescriptor(video.uri, "r") ?: throw IOException("File is no longer available")
            val input = ParcelFileDescriptor.AutoCloseInputStream(afd.parcelFileDescriptor)
            try {
                val offset = afd.startOffset + start
                // MediaStore descriptors are seekable; unlike raw filesystem paths this also works with scoped storage.
                if (offset != 0L) input.channel.position(offset)
                input
            } catch (e: Exception) {
                input.close()
                throw e
            }
        }
        val previous = published.getAndSet(next)
        try {
            desiredPort = port
            ensureStartedLocked()
            return Publication(previous, next, port)
        } catch (e: Exception) {
            published.set(previous)
            if (previous == null) desiredPort = null
            throw e
        }
    }
    @Synchronized fun rollback(publication: Publication) {
        published.compareAndSet(publication.current, publication.previous)
        if (publication.previous == null) stop()
    }
    @Synchronized fun restartIfNeeded() {
        if (published.get() != null && server?.isAlive != true) {
            try { ensureStartedLocked() } catch (error: Exception) { Log.e("MediaServer", "Restart failed", error) }
        }
    }
    private fun ensureStartedLocked() {
        if (server?.isAlive == true) return
        server?.stop()
        val port = desiredPort ?: throw IOException("Media server port unavailable")
        val instance = LocalMediaServer(port, { published.get() }) { Log.d("MediaServer", it) }
        instance.start(30_000, true)
        server = instance
        Log.i("MediaServer", "Listening on port $port")
    }
    @Synchronized fun stop() {
        published.set(null)
        server?.stop()
        server = null
        desiredPort = null
    }
}
