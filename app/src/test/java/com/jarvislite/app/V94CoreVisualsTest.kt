package com.jarvislite.app

import com.jarvislite.app.model.JarvisProcessingStage
import com.jarvislite.app.model.JarvisVisualPhase
import com.jarvislite.app.model.computeLightningLateralOffset
import com.jarvislite.app.model.computeSafeArcEnergyPulse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class V94CoreVisualsTest {

    @Test
    fun resolvesAllEightPhasesWithCorrectPrecedence() {
        // Shield / Stopped / Error override everything
        assertEquals(
            JarvisVisualPhase.SHIELD_ALERT,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = true,
                isStopped = false,
                isListening = true,
                processingStage = JarvisProcessingStage.AI_THINKING,
                isSpeaking = true
            )
        )
        assertEquals(
            JarvisVisualPhase.SHIELD_ALERT,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = true,
                isListening = true
            )
        )
        assertEquals(
            JarvisVisualPhase.SHIELD_ALERT,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = false,
                hasOverlayError = true,
                isListening = false
            )
        )

        // Listening overrides processing/speaking
        assertEquals(
            JarvisVisualPhase.LISTENING,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = false,
                isListening = true,
                processingStage = JarvisProcessingStage.SCREEN_SCANNING
            )
        )

        // Multi-step / Executing overrides vision/audio/thinking
        assertEquals(
            JarvisVisualPhase.EXECUTING,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = false,
                isListening = false,
                isMultiStepRunning = true,
                processingStage = JarvisProcessingStage.AI_THINKING
            )
        )
        assertEquals(
            JarvisVisualPhase.EXECUTING,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = false,
                isListening = false,
                processingStage = JarvisProcessingStage.EXECUTING_ACTION
            )
        )

        // Fine-grained processing stages
        assertEquals(
            JarvisVisualPhase.SCREEN_VISION,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = false,
                isListening = false,
                processingStage = JarvisProcessingStage.SCREEN_SCANNING,
                isProcessing = true
            )
        )
        assertEquals(
            JarvisVisualPhase.VOICE_UPLOAD,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = false,
                isListening = false,
                processingStage = JarvisProcessingStage.AUDIO_DECODING,
                isProcessing = true
            )
        )
        assertEquals(
            JarvisVisualPhase.AI_THINKING,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = false,
                isListening = false,
                processingStage = JarvisProcessingStage.NONE,
                isProcessing = true
            )
        )

        // Speaking & Ready
        assertEquals(
            JarvisVisualPhase.SPEAKING,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = false,
                isListening = false,
                isSpeaking = true
            )
        )
        assertEquals(
            JarvisVisualPhase.READY,
            JarvisVisualPhase.resolve(
                sensitiveAppActive = false,
                isStopped = false,
                isListening = false
            )
        )
    }

    @Test
    fun readyMatchesPhotoElectricCyanAndAllEightPhasesHaveDistinctIntuitiveColors() {
        val ready = JarvisVisualPhase.READY.colors
        assertEquals(0xFF00E5FFL, ready.coreArgb)
        assertEquals(0xFF7CF7FFL, ready.accentArgb)

        val uniqueCores = JarvisVisualPhase.entries.map { it.colors.coreArgb }.toSet()
        val uniqueAccents = JarvisVisualPhase.entries.map { it.colors.accentArgb }.toSet()
        assertEquals(8, uniqueCores.size)
        assertEquals(8, uniqueAccents.size)

        for (phase in JarvisVisualPhase.entries) {
            assertEquals("Core alpha must be 0xFF for $phase", 0xFFL, (phase.colors.coreArgb ushr 24) and 0xFFL)
            assertEquals("Accent alpha must be 0xFF for $phase", 0xFFL, (phase.colors.accentArgb ushr 24) and 0xFFL)
            assertTrue("colorNameEn blank for $phase", phase.colorNameEn.isNotBlank())
            assertTrue("colorNameHi blank for $phase", phase.colorNameHi.isNotBlank())
            assertTrue("labelEn blank for $phase", phase.labelEn.isNotBlank())
            assertTrue("labelHi blank for $phase", phase.labelHi.isNotBlank())
        }
    }

    @Test
    fun arcEnergyPulseNeverProducesNegativeOrOutOfRangeAlpha() {
        for (bolt in 0 until 8) {
            val seed = bolt * 0.7f
            for (step in 0..100) {
                val wave = step / 100f
                val pulse = computeSafeArcEnergyPulse(wave, seed)
                assertTrue("Pulse out of range: $pulse (bolt=$bolt, wave=$wave)", pulse in 0.55f..1.0f)
                val flareAlpha = 0.76f * pulse
                assertTrue("Flare alpha invalid: $flareAlpha", flareAlpha in 0f..1f)
                val outerAlpha = 0.34f * pulse
                assertTrue("Outer alpha invalid: $outerAlpha", outerAlpha in 0f..1f)
            }
        }
    }

    @Test
    fun lightningLateralOffsetIsZeroAtEndpointsBoundedAndLoopsSeamlessly() {
        val amp = 12.5f
        val pi2 = (PI * 2.0).toFloat()

        assertEquals(0f, computeLightningLateralOffset(0f, 0, 0, 1.2f, amp), 0f)
        assertEquals(0f, computeLightningLateralOffset(1f, 0, 22, 1.2f, amp), 0f)
        assertEquals(0f, computeLightningLateralOffset(0.5f, 1, 10, 0.8f, 0f), 0f)
        assertEquals(0f, computeLightningLateralOffset(0.5f, 1, 10, 0.8f, -5f), 0f)

        for (bolt in 0 until 8) {
            for (seg in 1..21) {
                val frac = seg / 22f
                for (step in 0..24) {
                    val animRad = (step / 24f) * pi2
                    val offset = computeLightningLateralOffset(frac, bolt, seg, animRad, amp)
                    assertTrue("Offset must be finite", offset.isFinite())
                    assertTrue("Offset exceeded amplitude: $offset", abs(offset) <= amp + 1e-4f)
                }
                val startVal = computeLightningLateralOffset(frac, bolt, seg, 0f, amp)
                val endVal = computeLightningLateralOffset(frac, bolt, seg, pi2, amp)
                assertTrue("Loop wrap mismatch: $startVal vs $endVal", abs(startVal - endVal) < 1e-4f)
            }
        }
    }
}
