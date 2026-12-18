package com.mystreamer.phone.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileUtilsTest {
    @Test fun acceptsOnlyMp4ExtensionsRegardlessOfCase() {
        listOf("Movie.mp4", "CLIP.MP4", "clip.Mp4", "my.movie.final.mp4", "音楽.mp4").forEach {
            assertTrue("Expected MP4: $it", FileUtils.isMp4File(it))
        }
    }

    @Test fun rejectsM4aAndEveryOtherExtension() {
        listOf("song.m4a", "film.m4v", "video.mkv", "video.avi", "video.webm", "track.mp3",
            "clip.mp4.m4a", "clip.mp4.txt", "clipmp4", "clip.mp4/", "clip.mp4?x=1", "clip.", "").forEach {
            assertFalse("Expected rejection: $it", FileUtils.isMp4File(it))
        }
        assertFalse(FileUtils.isMp4File(null))
    }

    @Test fun choosesMp4MimeForMediaStoreCollection() {
        assertEquals("video/mp4", FileUtils.mp4MimeType(false))
        assertEquals("audio/mp4", FileUtils.mp4MimeType(true))
    }
}
