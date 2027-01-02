package com.jarvislite.app

import com.jarvislite.app.model.NoiseCancellationLevel
import com.jarvislite.app.voice.MicStabilityPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V103AntiHangVoiceAndOrbTest {

    @Test
    fun shouldRunSpeechFft_onlyWhenHuntingOnsetInNoiseCancelModeAboveThreshold() {
        assertTrue(
            MicStabilityPolicy.shouldRunSpeechFft(
                speechDetected = false,
                level = NoiseCancellationLevel.STANDARD,
                rms = 0.04f,
                onsetThreshold = 0.03f
            )
        )
        assertFalse(
            MicStabilityPolicy.shouldRunSpeechFft(
                speechDetected = true,
                level = NoiseCancellationLevel.STANDARD,
                rms = 0.12f,
                onsetThreshold = 0.03f
            )
        )
        assertFalse(
            MicStabilityPolicy.shouldRunSpeechFft(
                speechDetected = false,
                level = NoiseCancellationLevel.OFF,
                rms = 0.12f,
                onsetThreshold = 0.03f
            )
        )
        assertFalse(
            MicStabilityPolicy.shouldRunSpeechFft(
                speechDetected = false,
                level = NoiseCancellationLevel.AGGRESSIVE,
                rms = 0.02f,
                onsetThreshold = 0.05f
            )
        )
    }

    @Test
    fun shouldDebounceVoiceToggle_blocksRapidDoubleTapsAndAllowsNormalTaps() {
        assertFalse(MicStabilityPolicy.shouldDebounceVoiceToggle(nowMs = 1000L, lastToggleMs = 0L))
        assertTrue(MicStabilityPolicy.shouldDebounceVoiceToggle(nowMs = 1100L, lastToggleMs = 1000L))
        assertTrue(MicStabilityPolicy.shouldDebounceVoiceToggle(nowMs = 1219L, lastToggleMs = 1000L))
        assertFalse(MicStabilityPolicy.shouldDebounceVoiceToggle(nowMs = 1220L, lastToggleMs = 1000L))
        assertFalse(MicStabilityPolicy.shouldDebounceVoiceToggle(nowMs = 950L, lastToggleMs = 1000L))
    }

    @Test
    fun shouldIgnoreTransientAccessibilityPackage_ignoresNonWindowNoiseAndKeepsWindowChanges() {
        assertTrue(MicStabilityPolicy.shouldIgnoreTransientAccessibilityPackage("com.android.systemui", false))
        assertTrue(MicStabilityPolicy.shouldIgnoreTransientAccessibilityPackage("com.google.android.tts", false))
        assertTrue(MicStabilityPolicy.shouldIgnoreTransientAccessibilityPackage("com.google.android.inputmethod.latin", false))
        assertTrue(MicStabilityPolicy.shouldIgnoreTransientAccessibilityPackage("com.samsung.android.honeyboard", false))
        assertFalse(MicStabilityPolicy.shouldIgnoreTransientAccessibilityPackage("com.android.systemui", true))
        assertFalse(MicStabilityPolicy.shouldIgnoreTransientAccessibilityPackage("com.whatsapp", false))
        assertFalse(MicStabilityPolicy.shouldIgnoreTransientAccessibilityPackage(null, false))
    }

    @Test
    fun computeOverlayFrameIntervalMs_pausesWhenAppVisibleAndCollapsedOtherwiseThrottles() {
        assertEquals(0L, MicStabilityPolicy.computeOverlayFrameIntervalMs(isUiVisible = true, hudExpanded = false, isReadyPhase = true))
        assertEquals(0L, MicStabilityPolicy.computeOverlayFrameIntervalMs(isUiVisible = true, hudExpanded = false, isReadyPhase = false))
        assertEquals(
            MicStabilityPolicy.OVERLAY_IDLE_FRAME_MS,
            MicStabilityPolicy.computeOverlayFrameIntervalMs(isUiVisible = false, hudExpanded = false, isReadyPhase = true)
        )
        assertEquals(
            MicStabilityPolicy.OVERLAY_ACTIVE_FRAME_MS,
            MicStabilityPolicy.computeOverlayFrameIntervalMs(isUiVisible = false, hudExpanded = false, isReadyPhase = false)
        )
        assertEquals(
            MicStabilityPolicy.OVERLAY_ACTIVE_FRAME_MS,
            MicStabilityPolicy.computeOverlayFrameIntervalMs(isUiVisible = true, hudExpanded = true, isReadyPhase = false)
        )
    }
}
