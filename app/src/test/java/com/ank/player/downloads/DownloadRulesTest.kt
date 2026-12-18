package com.ank.player.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRulesTest {
    @Test
    fun youtubeHostsAreRecognizedAndRejectedByDirectDownloader() {
        assertTrue(DownloadRules.isYouTubeUrl("https://youtube.com/watch?v=abc"))
        assertTrue(DownloadRules.isYouTubeUrl("https://www.youtube.com/shorts/abc"))
        assertTrue(DownloadRules.isYouTubeUrl("https://youtu.be/abc"))
        assertTrue(DownloadRules.isYouTubeUrl("https://music.youtube.com"))
        assertFalse(DownloadRules.isYouTubeUrl("https://notyoutube.com/video.mp4"))
        assertNotNull(DownloadRules.validateDirectVideoUrl("https://www.youtube.com/watch?v=abc"))
    }

    @Test
    fun directHttpLinksAreAcceptedAndMalformedLinksAreRejected() {
        assertNull(DownloadRules.validateDirectVideoUrl("https://cdn.example.org/movie.mp4"))
        assertNull(DownloadRules.validateDirectVideoUrl("http://media.example.org/file.webm"))
        assertNotNull(DownloadRules.validateDirectVideoUrl("file:///storage/movie.mp4"))
        assertNotNull(DownloadRules.validateDirectVideoUrl("not-a-url"))
    }

    @Test
    fun storagePreflightKeepsReserveAndAllowsUnknownSizeForIncrementalChecks() {
        val reserve = 8L * 1024L * 1024L
        assertTrue(DownloadRules.hasEnoughStorage(40L * 1024L * 1024L, 32L * 1024L * 1024L))
        assertFalse(DownloadRules.hasEnoughStorage(39L * 1024L * 1024L, 32L * 1024L * 1024L))
        assertTrue(DownloadRules.hasEnoughStorage(1L, -1L))
        assertFalse(DownloadRules.hasEnoughStorage(-1L, 100L))
        assertFalse(DownloadRules.hasEnoughStorage(Long.MAX_VALUE, Long.MAX_VALUE))
        assertFalse(DownloadRules.hasEnoughStorage(20L, 1L, reserveBytes = -1L))
        assertTrue(DownloadRules.hasEnoughStorage(20L, 10L, reserveBytes = 10L))
    }

    @Test
    fun progressIsBoundedAndHandlesUnknownSizes() {
        assertEquals(50, DownloadRules.progressPercent(50, 100))
        assertEquals(100, DownloadRules.progressPercent(140, 100))
        assertEquals(0, DownloadRules.progressPercent(50, -1))
        assertEquals(0, DownloadRules.progressPercent(-4, 100))
    }

    @Test
    fun filenamesAreSafeAndNeverBlank() {
        assertEquals("lesson_video", DownloadRules.safeFileName("lesson/video"))
        assertEquals("video-descargado", DownloadRules.safeFileName("   "))
    }
}
