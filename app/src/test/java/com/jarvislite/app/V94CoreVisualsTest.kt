package com.jarvislite.app

import com.jarvislite.app.model.JarvisColorPreset
import com.jarvislite.app.model.JarvisCoreColorConfig
import com.jarvislite.app.model.JarvisProcessingStage
import com.jarvislite.app.model.JarvisVisualPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun classicHologramMatchesAttachedImageAndUsesEightDistinctCoreColors() {
        val config = JarvisCoreColorConfig()
        assertEquals(JarvisColorPreset.CLASSIC_HOLOGRAM, config.preset)

        val ready = config.colorsFor(JarvisVisualPhase.READY)
        assertEquals(0xFFFFB84DL, ready.coreArgb)
        assertEquals(0xFFFF4D4DL, ready.orbitArgb)

        val uniqueCores = JarvisVisualPhase.entries.map { config.colorsFor(it).coreArgb }.toSet()
        assertEquals(8, uniqueCores.size)
        assertFalse(config.hasAnyCustomOverrides())
    }

    @Test
    fun supportsCustomizationPresetSwitchAndSafeSerialization() {
        val customized = JarvisCoreColorConfig()
            .withPhaseCoreColor(JarvisVisualPhase.AI_THINKING, 0xFF00F5D4L)
            .withPhaseOrbitColor(JarvisVisualPhase.AI_THINKING, 0xFFFFD166L)
            .withPhaseCoreColor(JarvisVisualPhase.READY, 0xFF60A5FAL)

        assertTrue(customized.isCustomizedFor(JarvisVisualPhase.AI_THINKING))
        assertTrue(customized.isCustomizedFor(JarvisVisualPhase.READY))
        assertFalse(customized.isCustomizedFor(JarvisVisualPhase.SPEAKING))
        assertTrue(customized.hasAnyCustomOverrides())

        val serialized = customized.serialize()
        val restored = JarvisCoreColorConfig.deserialize(serialized)
        assertEquals(customized.preset, restored.preset)
        assertEquals(0xFF00F5D4L, restored.colorsFor(JarvisVisualPhase.AI_THINKING).coreArgb)
        assertEquals(0xFFFFD166L, restored.colorsFor(JarvisVisualPhase.AI_THINKING).orbitArgb)
        assertEquals(0xFF60A5FAL, restored.colorsFor(JarvisVisualPhase.READY).coreArgb)

        // Switching preset clears custom overrides cleanly
        val switched = restored.withPreset(JarvisColorPreset.CYBER_ICE)
        assertEquals(JarvisColorPreset.CYBER_ICE, switched.preset)
        assertFalse(switched.hasAnyCustomOverrides())
        assertEquals(0xFF00E5FFL, switched.colorsFor(JarvisVisualPhase.READY).coreArgb)

        // Malformed payload recovers cleanly to defaults
        val broken = JarvisCoreColorConfig.deserialize("garbage|preset=nope|ai_thinking=ZZZ:123|badpair")
        assertEquals(JarvisColorPreset.CLASSIC_HOLOGRAM, broken.preset)
        assertFalse(broken.hasAnyCustomOverrides())
        assertEquals(0xFFFFB84DL, broken.colorsFor(JarvisVisualPhase.READY).coreArgb)

        // Null/blank recovers cleanly
        val empty = JarvisCoreColorConfig.deserialize(null)
        assertEquals(JarvisColorPreset.CLASSIC_HOLOGRAM, empty.preset)
    }

    @Test
    fun stardustTwinkleNeverProducesNegativeOrOutOfRangeAlpha() {
        val pi2 = kotlin.math.PI.toFloat() * 2f
        for (i in 0 until 72) {
            val phase = (i * 0.63f) % pi2
            for (step in 0..100) {
                val wave = step / 100f
                val twinkle = com.jarvislite.app.model.computeSafeStardustTwinkle(wave, phase)
                assertTrue("Twinkle out of range: $twinkle (i=$i, wave=$wave)", twinkle in 0.44f..1.0f)
                val backAlpha = 0.18f * twinkle
                assertTrue("Back stardust alpha invalid: $backAlpha", backAlpha in 0f..1f)
                val frontAlpha = (0.30f + 1.0f * 0.45f) * twinkle
                assertTrue("Front stardust alpha invalid: $frontAlpha", frontAlpha in 0f..1f)
            }
        }
    }
}
