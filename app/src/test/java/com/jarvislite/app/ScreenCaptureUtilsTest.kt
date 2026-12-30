package com.jarvislite.app

import com.jarvislite.app.capture.ScreenCaptureUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenCaptureUtilsTest {

    @Test
    fun computesSafeH264EvenDimensionsPreservingAspectRatio() {
        val portrait = ScreenCaptureUtils.computeSafeVideoSize(1080, 2400, maxShortSide = 720)
        assertEquals(720, portrait.first)
        assertEquals(1600, portrait.second)
        assertEquals(0, portrait.first % 16)
        assertEquals(0, portrait.second % 16)

        val landscape = ScreenCaptureUtils.computeSafeVideoSize(2400, 1080, maxShortSide = 720)
        assertEquals(1600, landscape.first)
        assertEquals(720, landscape.second)
        assertEquals(0, landscape.first % 16)
        assertEquals(0, landscape.second % 16)

        val small = ScreenCaptureUtils.computeSafeVideoSize(480, 800, maxShortSide = 720)
        assertEquals(480, small.first)
        assertEquals(800, small.second)

        val invalid = ScreenCaptureUtils.computeSafeVideoSize(0, -100, maxShortSide = 720)
        assertEquals(720, invalid.first)
        assertEquals(1280, invalid.second)
    }

    @Test
    fun formatsDurationsCleanly() {
        assertEquals("00:00", ScreenCaptureUtils.formatDuration(-5))
        assertEquals("00:00", ScreenCaptureUtils.formatDuration(0))
        assertEquals("01:15", ScreenCaptureUtils.formatDuration(75))
        assertEquals("1:01:05", ScreenCaptureUtils.formatDuration(3665))
    }

    @Test
    fun buildsTimestampedGalleryFileNames() {
        val ts = 1_735_689_600_000L
        val shot = ScreenCaptureUtils.buildScreenshotFileName(ts)
        val rec = ScreenCaptureUtils.buildRecordingFileName(ts)
        assertTrue(shot.startsWith("Jarvis_Screenshot_") && shot.endsWith(".png"))
        assertTrue(rec.startsWith("Jarvis_ScreenRec_") && rec.endsWith(".mp4"))
    }
}
