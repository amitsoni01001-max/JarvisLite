package com.jarvislite.app

import com.jarvislite.app.model.NoiseCancellationLevel
import com.jarvislite.app.voice.MicStabilityPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for v10.0.2 Auto-Listen backoff, raw-MIC VAD calibration,
 * and SpeechRecognizer provider alternation.
 */
class V102PerformanceAndAutoListenTest {

    @Test
    fun autoListenBackoff_scalesAndCapsWithoutStopping() {
        assertEquals(1_500L, MicStabilityPolicy.computeAutoListenBackoffMs(0))
        assertEquals(1_500L, MicStabilityPolicy.computeAutoListenBackoffMs(1))
        assertEquals(3_000L, MicStabilityPolicy.computeAutoListenBackoffMs(2))
        assertEquals(5_000L, MicStabilityPolicy.computeAutoListenBackoffMs(3))
        assertEquals(8_000L, MicStabilityPolicy.computeAutoListenBackoffMs(4))
        assertEquals(12_000L, MicStabilityPolicy.computeAutoListenBackoffMs(5))
        assertEquals(12_000L, MicStabilityPolicy.computeAutoListenBackoffMs(25))
    }

    @Test
    fun vadThresholds_acceptQuietMicSpeechAndStayHysteretic() {
        val ambient = 0.010f
        val offOnset = MicStabilityPolicy.speechOnsetThreshold(ambient, NoiseCancellationLevel.OFF)
        val offSustain = MicStabilityPolicy.speechSustainThreshold(ambient, NoiseCancellationLevel.OFF)
        val stdOnset = MicStabilityPolicy.speechOnsetThreshold(ambient, NoiseCancellationLevel.STANDARD)
        val stdSustain = MicStabilityPolicy.speechSustainThreshold(ambient, NoiseCancellationLevel.STANDARD)
        val aggOnset = MicStabilityPolicy.speechOnsetThreshold(ambient, NoiseCancellationLevel.AGGRESSIVE)
        val aggSustain = MicStabilityPolicy.speechSustainThreshold(ambient, NoiseCancellationLevel.AGGRESSIVE)

        // Quiet raw MIC speech around 0.030f RMS must trigger onset in OFF and STANDARD modes
        assertTrue("OFF onset $offOnset should trigger on 0.030f RMS", offOnset <= 0.030f)
        assertTrue("STANDARD onset $stdOnset should trigger on 0.030f RMS", stdOnset <= 0.030f)
        // AGGRESSIVE should stay stricter than STANDARD
        assertTrue("AGGRESSIVE onset $aggOnset should exceed STANDARD $stdOnset", aggOnset > stdOnset)
        // Sustain must always stay strictly below onset for natural pause hysteresis
        assertTrue(offSustain < offOnset)
        assertTrue(stdSustain < stdOnset)
        assertTrue(aggSustain < aggOnset)
    }

    @Test
    fun speechRecognizerPreference_alternatesBetweenExplicitGoogleAndSystemDefault() {
        assertTrue(MicStabilityPolicy.shouldUseExplicitGoogleRecognizerFirst(preferSystemDefault = false))
        assertFalse(MicStabilityPolicy.shouldUseExplicitGoogleRecognizerFirst(preferSystemDefault = true))
    }
}
