package com.mystreamer.tv.server

import com.mystreamer.tv.data.model.PlayRequest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamUrlPolicyTest {
    private val ip = "192.168.1.12"
    private fun request(url: String) = PlayRequest(url, "Movie.mp4", 1000, "video/mp4", "medium")
    @Test fun acceptsPhoneStream() {
        assertTrue(StreamUrlPolicy.isValid(request("http://192.168.1.12:8080/stream?token=abc"), ip))
    }
    @Test fun acceptsMp4ExtensionCaseInsensitively() {
        val play = request("http://192.168.1.12:8080/stream?token=abc")
        assertTrue(StreamUrlPolicy.isValid(play.copy(title = "MOVIE.MP4"), ip))
        assertTrue(StreamUrlPolicy.isValid(play.copy(title = "audio.Mp4", mimeType = "audio/mp4"), ip))
    }
    @Test fun rejectsM4aAndOtherFileExtensions() {
        val play = request("http://192.168.1.12:8080/stream?token=abc")
        listOf("track.m4a", "track.M4A", "clip.m4v", "clip.mkv", "clip.avi", "clip.webm", "clip.mp4.m4a", "clip.mp4.txt", "clip")
            .forEach { assertFalse("Unexpectedly accepted $it", StreamUrlPolicy.isValid(play.copy(title = it), ip)) }
        // .m4a and audio-only .mp4 can share an audio/mp4 MIME type; the filename still matters.
        assertFalse(StreamUrlPolicy.isValid(play.copy(title = "track.m4a", mimeType = "audio/mp4"), ip))
    }
    @Test fun rejectsNonMp4MimeEvenWhenFilenameEndsInMp4() {
        val play = request("http://192.168.1.12:8080/stream?token=abc")
        listOf("application/x-mpegURL", "application/dash+xml", "video/webm", "application/octet-stream", "")
            .forEach { assertFalse("Unexpectedly accepted $it", StreamUrlPolicy.isValid(play.copy(mimeType = it), ip)) }
    }
    @Test fun rejectsOtherHostsAndUnsafeUris() {
        listOf("http://192.168.1.13:8080/stream", "http://localhost:8080/stream", "https://192.168.1.12:8080/stream",
            "file:///etc/passwd", "http://user@192.168.1.12:8080/stream", "http://192.168.1.12:8080/stream#frag", "http://192.168.1.12/stream")
            .forEach { assertFalse(it, StreamUrlPolicy.isValid(request(it), ip)) }
    }
    @Test fun rejectsInvalidMetadata() {
        assertFalse(StreamUrlPolicy.isValid(request("http://192.168.1.12:8080/stream").copy(title = ""), ip))
        assertFalse(StreamUrlPolicy.isValid(request("http://192.168.1.12:8080/stream").copy(duration = -1), ip))
        assertFalse(StreamUrlPolicy.isValid(request("http://192.168.1.12:8080/stream").copy(bufferProfile = "huge"), ip))
    }
}
