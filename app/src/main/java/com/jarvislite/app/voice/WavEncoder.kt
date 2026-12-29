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
