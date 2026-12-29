package com.jarvislite.app

import com.jarvislite.app.voice.WavEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WavEncoderTest {

    @Test
    fun writesValidRiffWaveHeaderAndLittleEndianPcm() {
        val samples = shortArrayOf(0, 1000, -1000, Short.MAX_VALUE)
        val wav = WavEncoder.encodePcm16Mono(samples, samples.size, sampleRate = 16_000)

        assertEquals(44 + samples.size * 2, wav.size)
        assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals("WAVE", String(wav.copyOfRange(8, 12), Charsets.US_ASCII))
        assertEquals("fmt ", String(wav.copyOfRange(12, 16), Charsets.US_ASCII))
        assertEquals("data", String(wav.copyOfRange(36, 40), Charsets.US_ASCII))

        // Sample rate 16000 (0x00003E80) little-endian at bytes 24..27
        val sr = (wav[24].toInt() and 0xFF) or
            ((wav[25].toInt() and 0xFF) shl 8) or
            ((wav[26].toInt() and 0xFF) shl 16) or
            ((wav[27].toInt() and 0xFF) shl 24)
        assertEquals(16_000, sr)

        // Second sample (1000 = 0x03E8) little-endian at bytes 46..47
        val sample1 = (wav[46].toInt() and 0xFF) or ((wav[47].toInt()) shl 8)
        assertEquals(1000, sample1)
    }

    @Test
    fun computesNormalizedRmsBounds() {
        assertEquals(0f, WavEncoder.computeRmsNormalized(ShortArray(64), 64), 0.0001f)
        val loud = ShortArray(64) { 12_000 }
        val rms = WavEncoder.computeRmsNormalized(loud, loud.size)
        assertTrue("Expected loud RMS > 0.5, got $rms", rms > 0.5f)
        assertTrue("Expected RMS <= 1.0, got $rms", rms <= 1.0f)
    }

    @Test
    fun computesPeakAbsSafelyIncludingMinValue() {
        val samples = shortArrayOf(0, -1200, Short.MIN_VALUE, 5000)
        assertEquals(32_768, WavEncoder.computePeakAbs(samples, samples.size))
    }

    @Test
    fun encodesSliceAndNormalizesSoftSpeechOnly() {
        val padded = ShortArray(100) { i ->
            if (i in 20 until 60) 2000 else 0
        }
        val sliceWav = WavEncoder.encodePcm16MonoSlice(padded, 20, 40, sampleRate = 16_000)
        assertEquals(44 + 40 * 2, sliceWav.size)
        val firstSample = (sliceWav[44].toInt() and 0xFF) or (sliceWav[45].toInt() shl 8)
        assertEquals(2000, firstSample)

        val boosted = WavEncoder.normalizePcmForSpeech(padded, 20, 40)
        assertEquals(40, boosted.size)
        val boostedPeak = WavEncoder.computePeakAbs(boosted, boosted.size)
        assertTrue("Expected boosted peak near 12000, got $boostedPeak", boostedPeak in 11_000..12_500)

        val nearSilence = ShortArray(40) { 100 }
        val untouched = WavEncoder.normalizePcmForSpeech(nearSilence, 0, nearSilence.size)
        assertEquals(100, untouched[0].toInt())
    }
}
