package com.jarvislite.app.voice

import kotlin.math.sqrt

/**
 * Pure Kotlin PCM-to-WAV encoder and normalized RMS calculator.
 * Encodes 16-bit signed mono PCM audio with a standard 44-byte RIFF/WAVE header.
 */
object WavEncoder {

    const val DEFAULT_SAMPLE_RATE = 16_000
    private const val HEADER_SIZE = 44

    fun encodePcm16Mono(
        samples: ShortArray,
        length: Int,
        sampleRate: Int = DEFAULT_SAMPLE_RATE
    ): ByteArray {
        val safeLength = length.coerceIn(0, samples.size)
        val dataSize = safeLength * 2
        val totalSize = HEADER_SIZE + dataSize
        val byteRate = sampleRate * 2 // 1 channel * 16 bits / 8 = 2 bytes per sample

        val out = ByteArray(totalSize)
        // RIFF chunk descriptor
        out[0] = 'R'.code.toByte()
        out[1] = 'I'.code.toByte()
        out[2] = 'F'.code.toByte()
        out[3] = 'F'.code.toByte()
        writeIntLE(out, 4, 36 + dataSize)
        out[8] = 'W'.code.toByte()
        out[9] = 'A'.code.toByte()
        out[10] = 'V'.code.toByte()
        out[11] = 'E'.code.toByte()

        // fmt sub-chunk
        out[12] = 'f'.code.toByte()
        out[13] = 'm'.code.toByte()
        out[14] = 't'.code.toByte()
        out[15] = ' '.code.toByte()
        writeIntLE(out, 16, 16) // PCM subchunk size
        writeShortLE(out, 20, 1) // AudioFormat = 1 (PCM)
        writeShortLE(out, 22, 1) // NumChannels = 1 (Mono)
        writeIntLE(out, 24, sampleRate)
        writeIntLE(out, 28, byteRate)
        writeShortLE(out, 32, 2) // BlockAlign = 2
        writeShortLE(out, 34, 16) // BitsPerSample = 16

        // data sub-chunk
        out[36] = 'd'.code.toByte()
        out[37] = 'a'.code.toByte()
        out[38] = 't'.code.toByte()
        out[39] = 'a'.code.toByte()
        writeIntLE(out, 40, dataSize)

        var offset = HEADER_SIZE
        for (i in 0 until safeLength) {
            val s = samples[i].toInt()
            out[offset++] = (s and 0xFF).toByte()
            out[offset++] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }

    fun encodePcm16MonoSlice(
        samples: ShortArray,
        startIndex: Int,
        length: Int,
        sampleRate: Int = DEFAULT_SAMPLE_RATE
    ): ByteArray {
        val safeStart = startIndex.coerceIn(0, samples.size)
        val safeLength = length.coerceIn(0, samples.size - safeStart)
        val dataSize = safeLength * 2
        val totalSize = HEADER_SIZE + dataSize
        val byteRate = sampleRate * 2

        val out = ByteArray(totalSize)
        out[0] = 'R'.code.toByte()
        out[1] = 'I'.code.toByte()
        out[2] = 'F'.code.toByte()
        out[3] = 'F'.code.toByte()
        writeIntLE(out, 4, 36 + dataSize)
        out[8] = 'W'.code.toByte()
        out[9] = 'A'.code.toByte()
        out[10] = 'V'.code.toByte()
        out[11] = 'E'.code.toByte()

        out[12] = 'f'.code.toByte()
        out[13] = 'm'.code.toByte()
        out[14] = 't'.code.toByte()
        out[15] = ' '.code.toByte()
        writeIntLE(out, 16, 16)
        writeShortLE(out, 20, 1)
        writeShortLE(out, 22, 1)
        writeIntLE(out, 24, sampleRate)
        writeIntLE(out, 28, byteRate)
        writeShortLE(out, 32, 2)
        writeShortLE(out, 34, 16)

        out[36] = 'd'.code.toByte()
        out[37] = 'a'.code.toByte()
        out[38] = 't'.code.toByte()
        out[39] = 'a'.code.toByte()
        writeIntLE(out, 40, dataSize)

        var offset = HEADER_SIZE
        val end = safeStart + safeLength
        for (i in safeStart until end) {
            val s = samples[i].toInt()
            out[offset++] = (s and 0xFF).toByte()
            out[offset++] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }

    /**
     * Returns max absolute PCM sample amplitude safely (handles Short.MIN_VALUE without overflow).
     */
    fun computePeakAbs(samples: ShortArray, count: Int): Int {
        val safeCount = count.coerceIn(0, samples.size)
        var peak = 0
        for (i in 0 until safeCount) {
            val v = samples[i].toInt()
            val absV = if (v < 0) -v else v
            if (absV > peak) peak = absV
        }
        return peak
    }

    /**
     * Extracts [startIndex, startIndex + length) and applies gentle auto-gain boost
     * for soft/arm's-length speech (peak in 250..12000 -> target peak 20000, max 6x gain).
     */
    fun normalizePcmForSpeech(
        samples: ShortArray,
        startIndex: Int,
        length: Int
    ): ShortArray {
        val safeStart = startIndex.coerceIn(0, samples.size)
        val safeLength = length.coerceIn(0, samples.size - safeStart)
        val slice = ShortArray(safeLength)
        if (safeLength == 0) return slice
        System.arraycopy(samples, safeStart, slice, 0, safeLength)

        val peak = computePeakAbs(slice, safeLength)
        if (peak !in 250..12_000) {
            return slice
        }

        val gain = (20_000f / peak.toFloat()).coerceIn(1.0f, 6.0f)
        for (i in 0 until safeLength) {
            val scaled = (slice[i].toFloat() * gain).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            slice[i] = scaled.toShort()
        }
        return slice
    }

    /**
     * Computes a smooth normalized loudness level in [0f, 1f] suitable for Voice Orb animation
     * and adaptive Voice Activity Detection (VAD).
     */
    fun computeRmsNormalized(samples: ShortArray, count: Int): Float {
        val safeCount = count.coerceIn(0, samples.size)
        if (safeCount == 0) return 0f
        var sumSq = 0.0
        for (i in 0 until safeCount) {
            val v = samples[i].toDouble() / Short.MAX_VALUE.toDouble()
            sumSq += v * v
        }
        val rms = sqrt(sumSq / safeCount.toDouble()).toFloat()
        // Boost typical phone speech RMS (~0.02 - 0.25) into a responsive 0..1 curve.
        return (rms * 4.0f).coerceIn(0f, 1f)
    }

    private fun writeIntLE(buffer: ByteArray, offset: Int, value: Int) {
        buffer[offset] = (value and 0xFF).toByte()
        buffer[offset + 1] = ((value shr 8) and 0xFF).toByte()
        buffer[offset + 2] = ((value shr 16) and 0xFF).toByte()
        buffer[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buffer: ByteArray, offset: Int, value: Int) {
        buffer[offset] = (value and 0xFF).toByte()
        buffer[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }
}
