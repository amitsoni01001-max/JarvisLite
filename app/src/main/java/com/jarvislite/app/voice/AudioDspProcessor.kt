package com.jarvislite.app.voice

import com.jarvislite.app.model.NoiseCancellationLevel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin audio DSP processor for 16 kHz mono 16-bit PCM:
 * - 1st-order ~120 Hz high-pass filter (cuts DC offset, AC hum, fan rumble, and thumps).
 * - Periodic Hann-windowed 512-pt Radix-2 Cooley-Tukey FFT.
 * - Speech-band energy ratio + zero-crossing rate VAD gating to reject stray room noise.
 * - Adaptive spectral subtraction noise cancellation with soft RMS noise gate.
 * - Near-field-only gentle speech normalization (never boosts distant quiet chatter).
 */
object AudioDspProcessor {

    const val SAMPLE_RATE = 16_000
    const val FFT_SIZE = 512
    const val HOP_SIZE = 256
    const val HIGH_PASS_ALPHA = 0.954f // ~120 Hz cutoff at 16 kHz

    // Speech core band: 250 Hz .. 3406 Hz at 16 kHz / 512-pt FFT (31.25 Hz per bin).
    const val SPEECH_BIN_START = 8
    const val SPEECH_BIN_END = 109

    val HANN_WINDOW: FloatArray = FloatArray(FFT_SIZE) { n ->
        (0.5 * (1.0 - cos(2.0 * PI * n / FFT_SIZE))).toFloat()
    }

    data class ChunkSpeechMetrics(
        val rmsNormalized: Float,
        val zeroCrossingRate: Float,
        val speechBandRatio: Float,
        val peakAbs: Int
    )

    /**
     * Stateful 1st-order high-pass filter for streaming audio chunks inside DirectAudioRecorder.
     */
    class HighPassFilterState(private val alpha: Float = HIGH_PASS_ALPHA) {
        private var prevX = 0f
        private var prevY = 0f

        fun reset() {
            prevX = 0f
            prevY = 0f
        }

        fun processChunk(raw: ShortArray, count: Int, out: ShortArray) {
            val safeCount = min(count.coerceAtLeast(0), min(raw.size, out.size))
            for (i in 0 until safeCount) {
                val x = raw[i].toFloat()
                val y = alpha * (prevY + x - prevX)
                prevX = x
                prevY = y
                out[i] = y.toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
        }
    }

    /**
     * Iterative in-place Radix-2 Cooley-Tukey FFT. Array lengths must match and be a power of 2.
     */
    fun fftInPlace(real: FloatArray, imag: FloatArray, inverse: Boolean = false) {
        val n = real.size
        if (n <= 1 || n != imag.size || (n and (n - 1)) != 0) return

        // Bit-reversal permutation.
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }

        val angleSign = if (inverse) 2.0 * PI else -2.0 * PI
        var len = 2
        while (len <= n) {
            val halfLen = len shr 1
            val angleStep = angleSign / len
            val wStepR = cos(angleStep).toFloat()
            val wStepI = sin(angleStep).toFloat()

            var start = 0
            while (start < n) {
                var wR = 1f
                var wI = 0f
                for (k in 0 until halfLen) {
                    val evenIdx = start + k
                    val oddIdx = evenIdx + halfLen
                    val oddR = real[oddIdx]
                    val oddI = imag[oddIdx]

                    val tR = wR * oddR - wI * oddI
                    val tI = wR * oddI + wI * oddR

                    val evenR = real[evenIdx]
                    val evenI = imag[evenIdx]
                    real[oddIdx] = evenR - tR
                    imag[oddIdx] = evenI - tI
                    real[evenIdx] = evenR + tR
                    imag[evenIdx] = evenI + tI

                    val nextWR = wR * wStepR - wI * wStepI
                    wI = wR * wStepI + wI * wStepR
                    wR = nextWR
                }
                start += len
            }
            len = len shl 1
        }

        if (inverse) {
            val invN = 1f / n.toFloat()
            for (i in 0 until n) {
                real[i] *= invN
                imag[i] *= invN
            }
        }
    }

    /**
     * Stateless 1st-order ~120 Hz high-pass filter over a PCM buffer.
     */
    fun applyHighPassFilter(input: ShortArray, length: Int = input.size): ShortArray {
        val safeLen = length.coerceIn(0, input.size)
        val out = ShortArray(safeLen)
        if (safeLen == 0) return out
        val state = HighPassFilterState(HIGH_PASS_ALPHA)
        state.processChunk(input, safeLen, out)
        return out
    }

    /**
     * Computes RMS, peak, zero-crossing rate, and 250–3406 Hz speech-band energy ratio on a chunk.
     */
    fun analyzeChunk(filteredSamples: ShortArray, count: Int): ChunkSpeechMetrics {
        val safeCount = count.coerceIn(0, filteredSamples.size)
        if (safeCount == 0) {
            return ChunkSpeechMetrics(0f, 0f, 0f, 0)
        }
        val rmsNorm = WavEncoder.computeRmsNormalized(filteredSamples, safeCount)
        val peakAbs = WavEncoder.computePeakAbs(filteredSamples, safeCount)

        var zeroCrossings = 0
        var prevSign = filteredSamples[0] >= 0
        for (i in 1 until safeCount) {
            val curSign = filteredSamples[i] >= 0
            if (curSign != prevSign) {
                zeroCrossings++
                prevSign = curSign
            }
        }
        val zcr = if (safeCount > 1) zeroCrossings.toFloat() / (safeCount - 1).toFloat() else 0f

        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        val copyLen = min(safeCount, FFT_SIZE)
        for (i in 0 until copyLen) {
            real[i] = (filteredSamples[i].toFloat() / Short.MAX_VALUE.toFloat()) * HANN_WINDOW[i]
        }
        fftInPlace(real, imag, inverse = false)

        var speechEnergy = 0.0
        var totalEnergy = 0.0
        val half = FFT_SIZE / 2
        for (k in 1 until half) {
            val power = (real[k] * real[k] + imag[k] * imag[k]).toDouble()
            totalEnergy += power
            if (k in SPEECH_BIN_START..SPEECH_BIN_END) {
                speechEnergy += power
            }
        }
        val speechRatio = if (totalEnergy > 1e-12) {
            (speechEnergy / totalEnergy).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        return ChunkSpeechMetrics(
            rmsNormalized = rmsNorm,
            zeroCrossingRate = zcr,
            speechBandRatio = speechRatio,
            peakAbs = peakAbs
        )
    }

    /**
     * Decides whether a chunk looks like foreground human speech rather than rumble, hiss, or clicks.
     */
    fun isSpeechLikeChunk(
        metrics: ChunkSpeechMetrics,
        onsetThreshold: Float,
        level: NoiseCancellationLevel
    ): Boolean {
        return when (level) {
            NoiseCancellationLevel.OFF -> metrics.rmsNormalized >= onsetThreshold
            NoiseCancellationLevel.STANDARD -> {
                metrics.rmsNormalized >= onsetThreshold &&
                    metrics.zeroCrossingRate in 0.010f..0.46f &&
                    metrics.speechBandRatio >= 0.30f
            }
            NoiseCancellationLevel.AGGRESSIVE -> {
                metrics.rmsNormalized >= onsetThreshold &&
                    metrics.zeroCrossingRate in 0.012f..0.38f &&
                    metrics.speechBandRatio >= 0.40f &&
                    metrics.peakAbs >= 550
            }
        }
    }

    /**
     * Estimates stationary ambient noise magnitude spectrum (size = 257) from calibration samples.
     */
    fun estimateNoiseSpectrum(ambientPcm: ShortArray, length: Int = ambientPcm.size): FloatArray {
        val bins = FFT_SIZE / 2 + 1
        val avgMag = FloatArray(bins)
        val safeLen = length.coerceIn(0, ambientPcm.size)
        if (safeLen == 0) return avgMag

        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        var frameCount = 0

        if (safeLen < FFT_SIZE) {
            for (i in 0 until safeLen) {
                real[i] = (ambientPcm[i].toFloat() / Short.MAX_VALUE.toFloat()) * HANN_WINDOW[i]
            }
            fftInPlace(real, imag, inverse = false)
            for (k in 0 until bins) {
                avgMag[k] = sqrt(real[k] * real[k] + imag[k] * imag[k])
            }
            return avgMag
        }

        var pos = 0
        while (pos + FFT_SIZE <= safeLen) {
            real.fill(0f)
            imag.fill(0f)
            for (i in 0 until FFT_SIZE) {
                real[i] = (ambientPcm[pos + i].toFloat() / Short.MAX_VALUE.toFloat()) * HANN_WINDOW[i]
            }
            fftInPlace(real, imag, inverse = false)
            for (k in 0 until bins) {
                avgMag[k] += sqrt(real[k] * real[k] + imag[k] * imag[k])
            }
            frameCount++
            pos += HOP_SIZE
        }

        if (frameCount > 0) {
            val invFrames = 1f / frameCount.toFloat()
            for (k in 0 until bins) {
                avgMag[k] *= invFrames
            }
        }
        return avgMag
    }

    /**
     * Applies high-pass filtering + overlap-add STFT spectral subtraction + soft RMS noise gate.
     */
    fun denoisePcm(
        rawPcm: ShortArray,
        noiseMagnitudeSpectrum: FloatArray?,
        level: NoiseCancellationLevel
    ): ShortArray {
        if (rawPcm.isEmpty()) return ShortArray(0)
        if (level == NoiseCancellationLevel.OFF) {
            return rawPcm.copyOf()
        }

        val highPassed = applyHighPassFilter(rawPcm, rawPcm.size)
        if (highPassed.size < FFT_SIZE ||
            noiseMagnitudeSpectrum == null ||
            noiseMagnitudeSpectrum.size < FFT_SIZE / 2 + 1
        ) {
            return highPassed
        }

        val len = highPassed.size
        val bins = FFT_SIZE / 2 + 1
        val alpha = if (level == NoiseCancellationLevel.AGGRESSIVE) 1.20f else 0.75f
        val beta = 0.14f

        var noiseMagAvg = 0.0
        for (k in 1 until bins - 1) {
            noiseMagAvg += noiseMagnitudeSpectrum[k].toDouble()
        }
        val noiseFloorProxy = ((noiseMagAvg / (bins - 2).coerceAtLeast(1)) / FFT_SIZE.toDouble())
            .toFloat()
            .coerceAtLeast(0.002f)

        val paddedLen = ((len + HOP_SIZE - 1) / HOP_SIZE) * HOP_SIZE + FFT_SIZE
        val inputFloat = FloatArray(paddedLen)
        for (i in 0 until len) {
            inputFloat[i] = highPassed[i].toFloat() / Short.MAX_VALUE.toFloat()
        }

        val outputFloat = FloatArray(paddedLen)
        val windowSum = FloatArray(paddedLen)
        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)

        var pos = 0
        while (pos + FFT_SIZE <= paddedLen) {
            var frameSq = 0.0
            for (i in 0 until FFT_SIZE) {
                val sample = inputFloat[pos + i]
                frameSq += (sample * sample).toDouble()
                real[i] = sample * HANN_WINDOW[i]
                imag[i] = 0f
            }
            val frameRms = sqrt(frameSq / FFT_SIZE.toDouble()).toFloat()

            fftInPlace(real, imag, inverse = false)

            // Spectral subtraction on bins 0..N/2, mirrored to preserve real inverse FFT.
            for (k in 0 until bins) {
                val re = real[k]
                val im = imag[k]
                val mag = sqrt(re * re + im * im)
                val noiseMag = noiseMagnitudeSpectrum[k]
                val cleanMag = max(mag - alpha * noiseMag, beta * mag)
                val gain = if (mag > 1e-7f) (cleanMag / mag) else 0f
                val newRe = re * gain
                val newIm = im * gain
                real[k] = newRe
                imag[k] = newIm
                if (k in 1 until (FFT_SIZE / 2)) {
                    val mirror = FFT_SIZE - k
                    real[mirror] = newRe
                    imag[mirror] = -newIm
                }
            }

            fftInPlace(real, imag, inverse = true)

            val quietThreshold = if (level == NoiseCancellationLevel.AGGRESSIVE) {
                max(0.006f, noiseFloorProxy * 1.15f)
            } else {
                0.006f
            }
            val gateGain = if (frameRms < quietThreshold) 0.25f else 1.0f

            for (i in 0 until FFT_SIZE) {
                val idx = pos + i
                // Analysis window was already applied; accumulate directly with periodic Hann weight sum.
                outputFloat[idx] += real[i] * gateGain
                windowSum[idx] += HANN_WINDOW[i]
            }
            pos += HOP_SIZE
        }

        val result = ShortArray(len)
        for (i in 0 until len) {
            val denom = windowSum[i]
            val normalized = if (denom > 0.2f) outputFloat[i] / denom else outputFloat[i]
            val sampleInt = (normalized * Short.MAX_VALUE.toFloat()).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            result[i] = sampleInt.toShort()
        }
        return result
    }

    /**
     * Gentle near-field-only normalization: boosts clear foreground speech (peak >= minPeak)
     * up to maxGain while leaving distant quiet chatter completely unboosted.
     */
    fun normalizeNearFieldSpeech(
        samples: ShortArray,
        minPeak: Int = 750,
        maxGain: Float = 2.8f,
        targetPeak: Float = 18_500f
    ): ShortArray {
        val out = samples.copyOf()
        if (out.isEmpty()) return out
        val peak = WavEncoder.computePeakAbs(out, out.size)
        if (peak < minPeak || peak >= targetPeak.toInt()) {
            return out
        }
        val gain = (targetPeak / peak.toFloat()).coerceIn(1.0f, maxGain)
        for (i in out.indices) {
            val scaled = (out[i].toFloat() * gain).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = scaled.toShort()
        }
        return out
    }
}
