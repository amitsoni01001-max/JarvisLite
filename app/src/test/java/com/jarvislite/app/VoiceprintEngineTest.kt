package com.jarvislite.app

import com.jarvislite.app.model.VoiceLockSensitivity
import com.jarvislite.app.model.VoiceProfile
import com.jarvislite.app.voice.VoiceprintEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class VoiceprintEngineTest {

    /**
     * Synthesizes a periodic vocal-tract-like wave with speaker-specific pitch and formant harmonics.
     */
    private fun synthSpeaker(
        f0Hz: Double,
        formantWeights: List<Double>,
        amplitude: Double,
        samples: Int = 16_000,
        sampleRate: Int = 16_000
    ): ShortArray {
        return ShortArray(samples) { n ->
            val t = n.toDouble() / sampleRate.toDouble()
            var acc = 0.0
            formantWeights.forEachIndexed { idx, w ->
                val harmonic = idx + 1
                acc += w * sin(2.0 * PI * f0Hz * harmonic * t)
            }
            (acc * amplitude).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    @Test
    fun matchesSameSpeakerAcrossVolumeAndRejectsDifferentSpeaker() {
        val ownerWeights = listOf(1.0, 0.75, 0.35, 0.15, 0.08, 0.03)
        val intruderWeights = listOf(0.25, 0.40, 1.0, 0.90, 0.65, 0.45, 0.30, 0.18)

        val sample1 = synthSpeaker(130.0, ownerWeights, amplitude = 5_000.0)
        val sample2 = synthSpeaker(132.0, ownerWeights, amplitude = 6_200.0)
        val sample3 = synthSpeaker(128.0, ownerWeights, amplitude = 4_800.0)
        val testSameLoud = synthSpeaker(131.0, ownerWeights, amplitude = 9_000.0)
        val testDifferent = synthSpeaker(260.0, intruderWeights, amplitude = 6_000.0)

        val e1 = (VoiceprintEngine.extractEmbedding(sample1) as VoiceprintEngine.VoiceprintExtractionResult.Success).embedding
        val e2 = (VoiceprintEngine.extractEmbedding(sample2) as VoiceprintEngine.VoiceprintExtractionResult.Success).embedding
        val e3 = (VoiceprintEngine.extractEmbedding(sample3) as VoiceprintEngine.VoiceprintExtractionResult.Success).embedding

        val centroid = VoiceprintEngine.createCentroidEmbedding(listOf(e1, e2, e3))
        val consistency = VoiceprintEngine.computeConsistencyScore(listOf(e1, e2, e3), centroid)
        assertTrue("Expected high enrollment consistency >= 0.90, got $consistency", consistency >= 0.90f)

        val profile = VoiceProfile(
            id = "vp_owner",
            name = "My Voice",
            isOwner = true,
            embedding = centroid.toList(),
            sampleCount = 3,
            enabled = true
        )

        val sameMatch = VoiceprintEngine.verify(testSameLoud, listOf(profile), VoiceLockSensitivity.BALANCED)
        val diffMatch = VoiceprintEngine.verify(testDifferent, listOf(profile), VoiceLockSensitivity.BALANCED)

        assertTrue("Same speaker should match: $sameMatch", sameMatch.matched)
        assertEquals("My Voice", sameMatch.speakerName)
        assertTrue("Same speaker score (${sameMatch.bestScore}) must exceed 0.88", sameMatch.bestScore >= 0.88f)
        assertFalse("Different speaker must be rejected: $diffMatch", diffMatch.matched)
        assertTrue(
            "Expected clear gap between same (${sameMatch.bestScore}) and diff (${diffMatch.bestScore})",
            sameMatch.bestScore - diffMatch.bestScore >= 0.15f
        )
    }

    @Test
    fun rejectsSilenceAsInsufficientSpeech() {
        val silence = ShortArray(8_000) { 0 }
        val result = VoiceprintEngine.extractEmbedding(silence)
        assertTrue(result is VoiceprintEngine.VoiceprintExtractionResult.InsufficientSpeech)
    }

    @Test
    fun detectsWakeWordsInEnglishAndDevanagari() {
        assertTrue(VoiceprintEngine.containsWakeWord("Jarvis torch on karo"))
        assertTrue(VoiceprintEngine.containsWakeWord("Hey Jarvis, what time is it?"))
        assertTrue(VoiceprintEngine.containsWakeWord("ओके जार्विस यूट्यूब खोलो"))
        assertTrue(VoiceprintEngine.containsWakeWord("जर्विस वॉल्यूम बढ़ाओ"))
        assertFalse(VoiceprintEngine.containsWakeWord("kal subah bazaar jana hai"))
        assertFalse(VoiceprintEngine.containsWakeWord(""))
    }
}
