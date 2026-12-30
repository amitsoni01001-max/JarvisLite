package com.jarvislite.app

import com.jarvislite.app.model.NoiseCancellationLevel
import com.jarvislite.app.voice.AudioDspProcessor
import com.jarvislite.app.voice.WavEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class AudioDspProcessorTest {

    private fun sineWave(freqHz: Double, samples: Int, amplitude: Double, sampleRate: Int = 16_000): ShortArray {
        return ShortArray(samples) { n ->
            (amplitude * sin(2.0 * PI * freqHz * n / sampleRate)).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    @Test
    fun fftRoundTripRestoresOriginalSignal() {
        val n = AudioDspProcessor.FFT_SIZE
        val orig = FloatArray(n) { i -> sin(2.0 * PI * 12.0 * i / n).toFloat() * 0.7f }
        val real = orig.copyOf()
        val imag = FloatArray(n)

        AudioDspProcessor.fftInPlace(real, imag, inverse = false)
        AudioDspProcessor.fftInPlace(real, imag, inverse = true)

        for (i in 0 until n) {
            assertTrue("Mismatch at $i: ${orig[i]} vs ${real[i]}", abs(orig[i] - real[i]) < 1e-3f)
            assertTrue("Imag residual at $i: ${imag[i]}", abs(imag[i]) < 1e-3f)
        }
    }

    @Test
    fun highPassAttenuates50HzHumWhilePreserving1kHzSpeech() {
        val hum = sineWave(50.0, 4096, 12_000.0)
        val speech = sineWave(1000.0, 4096, 12_000.0)

        val humFiltered = AudioDspProcessor.applyHighPassFilter(hum)
        val speechFiltered = AudioDspProcessor.applyHighPassFilter(speech)

        // Compare steady-state tail after initial transient.
        val humRmsIn = WavEncoder.computeRmsNormalized(hum.copyOfRange(1024, 4096), 3072)
        val humRmsOut = WavEncoder.computeRmsNormalized(humFiltered.copyOfRange(1024, 4096), 3072)
        val speechRmsIn = WavEncoder.computeRmsNormalized(speech.copyOfRange(1024, 4096), 3072)
        val speechRmsOut = WavEncoder.computeRmsNormalized(speechFiltered.copyOfRange(1024, 4096), 3072)

        assertTrue("Expected 50Hz hum heavily attenuated ($humRmsOut vs $humRmsIn)", humRmsOut < humRmsIn * 0.50f)
        assertTrue("Expected 1kHz speech preserved ($speechRmsOut vs $speechRmsIn)", speechRmsOut > speechRmsIn * 0.85f)
    }

    @Test
    fun speechLikeChunkAcceptsVoiceBandAndRejectsNoiseAndRumble() {
        val voice = sineWave(700.0, 512, 8_000.0)
        val rumble = sineWave(60.0, 512, 8_000.0)
        val rng = Random(42)
        val whiteNoise = ShortArray(512) { rng.nextInt(-8_000, 8_000).toShort() }

        val voiceMetrics = AudioDspProcessor.analyzeChunk(voice, voice.size)
        val rumbleMetrics = AudioDspProcessor.analyzeChunk(rumble, rumble.size)
        val noiseMetrics = AudioDspProcessor.analyzeChunk(whiteNoise, whiteNoise.size)

        assertTrue(
            "Voice-band tone should pass Aggressive VAD: $voiceMetrics",
            AudioDspProcessor.isSpeechLikeChunk(voiceMetrics, 0.08f, NoiseCancellationLevel.AGGRESSIVE)
        )
        assertFalse(
            "60Hz rumble should be rejected: $rumbleMetrics",
            AudioDspProcessor.isSpeechLikeChunk(rumbleMetrics, 0.08f, NoiseCancellationLevel.AGGRESSIVE)
        )
        assertFalse(
            "Flat white noise should be rejected: $noiseMetrics",
            AudioDspProcessor.isSpeechLikeChunk(noiseMetrics, 0.08f, NoiseCancellationLevel.AGGRESSIVE)
        )
    }

    @Test
    fun denoiseReducesStationaryNoiseFloor() {
        val rng = Random(123)
        val ambientNoise = ShortArray(3072) { rng.nextInt(-2_200, 2_200).toShort() }
        val noiseSpec = AudioDspProcessor.estimateNoiseSpectrum(ambientNoise, ambientNoise.size)

        val cleaned = AudioDspProcessor.denoisePcm(ambientNoise, noiseSpec, NoiseCancellationLevel.AGGRESSIVE)
        val rmsBefore = WavEncoder.computeRmsNormalized(ambientNoise, ambientNoise.size)
        val rmsAfter = WavEncoder.computeRmsNormalized(cleaned, cleaned.size)
        assertTrue("Expected noise RMS reduced ($rmsAfter vs $rmsBefore)", rmsAfter < rmsBefore * 0.65f)
    }

    @Test
    fun nearFieldNormalizationLeavesDistantNoiseUnboosted() {
        val distant = ShortArray(256) { 350 } // below minPeak 750
        val untouched = AudioDspProcessor.normalizeNearFieldSpeech(distant)
        assertEquals(350, untouched[0].toInt())

        val clearSoft = ShortArray(256) { 4_000 }
        val boosted = AudioDspProcessor.normalizeNearFieldSpeech(clearSoft, minPeak = 750, maxGain = 2.8f)
        val peakAfter = WavEncoder.computePeakAbs(boosted, boosted.size)
        assertTrue("Expected soft near-field boosted near 11200, got $peakAfter", peakAfter in 10_500..11_500)
    }
}
