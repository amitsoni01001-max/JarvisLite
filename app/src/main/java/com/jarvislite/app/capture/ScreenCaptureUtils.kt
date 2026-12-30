package com.jarvislite.app.capture

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin helpers for safe H.264 screen recording dimensions, live duration labels,
 * and timestamped Gallery filenames.
 */
object ScreenCaptureUtils {

    fun computeSafeVideoSize(
        rawWidth: Int,
        rawHeight: Int,
        maxShortSide: Int = 720
    ): Pair<Int, Int> {
        val safeW = if (rawWidth > 0) rawWidth else 720
        val safeH = if (rawHeight > 0) rawHeight else 1280
        val clampedShort = maxShortSide.coerceAtLeast(320)

        val shortSide = min(safeW, safeH)
        val scale = if (shortSide > clampedShort) {
            clampedShort.toFloat() / shortSide.toFloat()
        } else {
            1f
        }

        val scaledW = (safeW * scale).roundToInt()
        val scaledH = (safeH * scale).roundToInt()

        // Round down to multiples of 16 so Snapdragon/MediaTek/Exynos H.264 encoders never reject the surface.
        val alignedW = ((scaledW / 16) * 16).coerceAtLeast(320)
        val alignedH = ((scaledH / 16) * 16).coerceAtLeast(320)
        return alignedW to alignedH
    }

    fun formatDuration(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val seconds = clamped % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun buildScreenshotFileName(timestampMs: Long): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))
        return "Jarvis_Screenshot_$stamp.png"
    }

    fun buildRecordingFileName(timestampMs: Long): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestampMs))
        return "Jarvis_ScreenRec_$stamp.mp4"
    }
}
