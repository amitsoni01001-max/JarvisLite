package com.jarvislite.app.voice

import com.jarvislite.app.model.VoiceLockSensitivity
import com.jarvislite.app.model.VoiceProfile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pure-Kotlin on-device Voice Lock speaker verification engine (zero ML dependencies).
 *
 * Extracts a 30-dim L2-normalized acoustic embedding from voiced 16 kHz PCM frames:
 * - 0..12:  MFCC C1..C13 means (loudness-invariant vocal tract timbre)
 * - 13..25: MFCC C1..C13 stddevs (articulation variability)
 * - 26:     median log-F0 pitch (normalized around 150 Hz)
 * - 27:     stddev log-F0 pitch
 * - 28:     mean normalized spectral centroid
 * - 29:     mean normalized 85% spectral rolloff
 */
object VoiceprintEngine {

    const val EMBEDDING_DIM = 30
    const val NUM_MEL_FILTERS = 24
    const val NUM_MFCC = 13
    const val MIN_VOICED_FRAMES = 6
    const val MAX_PROFILES = 8
    const val SAMPLE_RATE = AudioDspProcessor.SAMPLE_RATE

    private const val FFT_SIZE = AudioDspProcessor.FFT_SIZE
    private const val HOP_SIZE = AudioDspProcessor.HOP_SIZE
    private const val NUM_BINS = FFT_SIZE / 2 + 1
    private const val MEL_MIN_HZ = 120.0
    private const val MEL_MAX_HZ = 7200.0

    private val melFilterbank: Array<FloatArray> = buildMelFilterbank(
        numFilters = NUM_MEL_FILTERS,
        numBins = NUM_BINS,
        sampleRate = SAMPLE_RATE,
        minHz = MEL_MIN_HZ,
        maxHz = MEL_MAX_HZ
    )

    // DCT-II basis for C1..C13 (skipping C0 energy term for loudness invariance).
    private val dctMatrix: Array<FloatArray> = Array(NUM_MFCC) { cepIdx ->
        val c = cepIdx + 1
        FloatArray(NUM_MEL_FILTERS) { m ->
            cos(PI * c * (m + 0.5) / NUM_MEL_FILTERS).toFloat()
        }
    }

    sealed class VoiceprintExtractionResult {
        data class Success(val embedding: FloatArray, val voicedFrames: Int) : VoiceprintExtractionResult() {
            override fun equals(other: Any?): Boolean {
                if (this === other) return true
                if (other !is Success) return false
                return voicedFrames == other.voicedFrames && embedding.contentEquals(other.embedding)
            }

            override fun hashCode(): Int = 31 * embedding.contentHashCode() + voicedFrames
        }

        data class InsufficientSpeech(val reason: String) : VoiceprintExtractionResult()
    }

    data class VoiceMatchResult(
        val matched: Boolean,
        val speakerName: String?,
        val profileId: String?,
        val bestScore: Float,
        val threshold: Float,
        val reason: String
    )

    fun extractEmbedding(
        pcm: ShortArray,
        sampleRate: Int = SAMPLE_RATE
    ): VoiceprintExtractionResult {
        if (pcm.size < FFT_SIZE) {
            return VoiceprintExtractionResult.InsufficientSpeech("Audio too short for voice recognition.")
        }

        val filtered = AudioDspProcessor.applyHighPassFilter(pcm, pcm.size)
        val totalFrames = ((filtered.size - FFT_SIZE) / HOP_SIZE) + 1
        if (totalFrames < MIN_VOICED_FRAMES) {
            return VoiceprintExtractionResult.InsufficientSpeech("Speak clearly for at least 1 second.")
        }

        val frameRmsList = FloatArray(totalFrames)
        var maxFrameRms = 0f
        for (f in 0 until totalFrames) {
            val start = f * HOP_SIZE
            var sumSq = 0.0
            for (i in 0 until FFT_SIZE) {
                val s = filtered[start + i].toDouble() / Short.MAX_VALUE.toDouble()
                sumSq += s * s
            }
            val rms = sqrt(sumSq / FFT_SIZE.toDouble()).toFloat()
            frameRmsList[f] = rms
            if (rms > maxFrameRms) maxFrameRms = rms
        }

        if (maxFrameRms < 0.012f) {
            return VoiceprintExtractionResult.InsufficientSpeech("Voice too quiet for speaker recognition.")
        }

        val voicedThreshold = max(0.010f, maxFrameRms * 0.16f)
        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        val power = FloatArray(NUM_BINS)
        val logMel = FloatArray(NUM_MEL_FILTERS)

        val mfccSum = DoubleArray(NUM_MFCC)
        val mfccSumSq = DoubleArray(NUM_MFCC)
        var centroidSum = 0.0
        var rolloffSum = 0.0
        var voicedCount = 0
        val logF0Values = mutableListOf<Double>()

        val minLag = (sampleRate / 400).coerceAtLeast(16) // 400 Hz max pitch
        val maxLag = (sampleRate / 70).coerceAtMost(FFT_SIZE - 32) // 70 Hz min pitch

        for (f in 0 until totalFrames) {
            if (frameRmsList[f] < voicedThreshold) continue
            val start = f * HOP_SIZE

            var meanVal = 0.0
            for (i in 0 until FFT_SIZE) {
                meanVal += filtered[start + i].toDouble() / Short.MAX_VALUE.toDouble()
            }
            meanVal /= FFT_SIZE.toDouble()

            for (i in 0 until FFT_SIZE) {
                val raw = filtered[start + i].toDouble() / Short.MAX_VALUE.toDouble()
                real[i] = (raw * AudioDspProcessor.HANN_WINDOW[i]).toFloat()
                imag[i] = 0f
            }
            AudioDspProcessor.fftInPlace(real, imag, inverse = false)

            var speechEnergy = 0.0
            var totalEnergy = 0.0
            var weightedBinSum = 0.0
            for (k in 0 until NUM_BINS) {
                val p = (real[k] * real[k] + imag[k] * imag[k]).toDouble()
                power[k] = p.toFloat()
                if (k >= 1 && k < NUM_BINS - 1) {
                    totalEnergy += p
                    weightedBinSum += k * p
                    if (k in AudioDspProcessor.SPEECH_BIN_START..AudioDspProcessor.SPEECH_BIN_END) {
                        speechEnergy += p
                    }
                }
            }

            if (totalEnergy <= 1e-10) continue
            val speechRatio = speechEnergy / totalEnergy
            if (speechRatio < 0.35) continue

            // Spectral centroid (normalized 0..1).
            val centroidNorm = (weightedBinSum / totalEnergy) / (NUM_BINS - 1).toDouble()
            centroidSum += centroidNorm.coerceIn(0.0, 1.0)

            // 85% spectral rolloff (normalized 0..1).
            val rolloffTarget = totalEnergy * 0.85
            var cumEnergy = 0.0
            var rolloffBin = NUM_BINS - 1
            for (k in 1 until NUM_BINS - 1) {
                cumEnergy += power[k].toDouble()
                if (cumEnergy >= rolloffTarget) {
                    rolloffBin = k
                    break
                }
            }
            rolloffSum += rolloffBin.toDouble() / (NUM_BINS - 1).toDouble()

            // 24 log-Mel filter energies -> 13 MFCCs (C1..C13).
            for (m in 0 until NUM_MEL_FILTERS) {
                val weights = melFilterbank[m]
                var melE = 0.0
                for (k in 0 until NUM_BINS) {
                    val w = weights[k]
                    if (w > 0f) {
                        melE += (w * power[k]).toDouble()
                    }
                }
                logMel[m] = ln(max(melE, 1e-8)).toFloat()
            }

            for (c in 0 until NUM_MFCC) {
                val dctRow = dctMatrix[c]
                var coeff = 0.0
                for (m in 0 until NUM_MEL_FILTERS) {
                    coeff += (dctRow[m] * logMel[m]).toDouble()
                }
                mfccSum[c] += coeff
                mfccSumSq[c] += coeff * coeff
            }

            // Normalized autocorrelation pitch estimate (70..400 Hz).
            var bestLag = -1
            var bestCorr = 0.0
            for (lag in minLag..maxLag) {
                val count = FFT_SIZE - lag
                var dot = 0.0
                var e1 = 0.0
                var e2 = 0.0
                for (i in 0 until count) {
                    val x1 = (filtered[start + i].toDouble() / Short.MAX_VALUE.toDouble()) - meanVal
                    val x2 = (filtered[start + i + lag].toDouble() / Short.MAX_VALUE.toDouble()) - meanVal
                    dot += x1 * x2
                    e1 += x1 * x1
                    e2 += x2 * x2
                }
                val denom = sqrt(e1 * e2)
                if (denom > 1e-7) {
                    val corr = dot / denom
                    if (corr > bestCorr) {
                        bestCorr = corr
                        bestLag = lag
                    }
                }
            }
            if (bestLag > 0 && bestCorr >= 0.35) {
                val f0Hz = sampleRate.toDouble() / bestLag.toDouble()
                logF0Values.add(ln(f0Hz / 150.0))
            }

            voicedCount++
        }

        if (voicedCount < MIN_VOICED_FRAMES) {
            return VoiceprintExtractionResult.InsufficientSpeech("Speak clearly for at least 1 second.")
        }

        val vec = FloatArray(EMBEDDING_DIM)
        val invCount = 1.0 / voicedCount.toDouble()

        // 0..12 MFCC means, 13..25 MFCC stddevs.
        for (c in 0 until NUM_MFCC) {
            val mean = mfccSum[c] * invCount
            val variance = (mfccSumSq[c] * invCount - mean * mean).coerceAtLeast(0.0)
            val std = sqrt(variance)
            vec[c] = mean.toFloat()
            vec[NUM_MFCC + c] = (std * 0.45).toFloat()
        }

        // 26 median logF0, 27 stddev logF0.
        if (logF0Values.isNotEmpty()) {
            val sortedF0 = logF0Values.sorted()
            val mid = sortedF0.size / 2
            val medianF0 = if (sortedF0.size % 2 == 0) {
                (sortedF0[mid - 1] + sortedF0[mid]) * 0.5
            } else {
                sortedF0[mid]
            }
            val meanF0 = logF0Values.average()
            val varF0 = logF0Values.sumOf { (it - meanF0) * (it - meanF0) } / logF0Values.size.toDouble()
            vec[26] = (medianF0 * 1.8).toFloat()
            vec[27] = (sqrt(varF0.coerceAtLeast(0.0)) * 0.7).toFloat()
        }

        // 28 spectral centroid mean, 29 spectral rolloff mean.
        vec[28] = ((centroidSum * invCount) * 1.2).toFloat()
        vec[29] = ((rolloffSum * invCount) * 0.8).toFloat()

        return VoiceprintExtractionResult.Success(
            embedding = l2Normalize(vec),
            voicedFrames = voicedCount
        )
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            val x = a[i].toDouble()
            val y = b[i].toDouble()
            if (!x.isFinite() || !y.isFinite()) return 0f
            dot += x * y
            normA += x * x
            normB += y * y
        }
        val denom = sqrt(normA * normB)
        if (denom <= 1e-9) return 0f
        return (dot / denom).toFloat().coerceIn(-1f, 1f)
    }

    fun cosineSimilarity(a: FloatArray, b: List<Float>): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        val bArr = FloatArray(b.size) { b[it] }
        return cosineSimilarity(a, bArr)
    }

    fun createCentroidEmbedding(samples: List<FloatArray>): FloatArray {
        val valid = samples.filter { it.size == EMBEDDING_DIM }
        if (valid.isEmpty()) return FloatArray(EMBEDDING_DIM)
        val avg = FloatArray(EMBEDDING_DIM)
        val inv = 1f / valid.size.toFloat()
        for (sample in valid) {
            for (i in 0 until EMBEDDING_DIM) {
                val v = sample[i]
                if (v.isFinite()) {
                    avg[i] += v * inv
                }
            }
        }
        return l2Normalize(avg)
    }

    fun computeConsistencyScore(samples: List<FloatArray>, centroid: FloatArray): Float {
        val valid = samples.filter { it.size == EMBEDDING_DIM }
        if (valid.isEmpty() || centroid.size != EMBEDDING_DIM) return 0f
        var sum = 0f
        for (sample in valid) {
            sum += cosineSimilarity(sample, centroid).coerceAtLeast(0f)
        }
        return (sum / valid.size.toFloat()).coerceIn(0f, 1f)
    }

    fun verify(
        pcm: ShortArray,
        profiles: List<VoiceProfile>,
        sensitivity: VoiceLockSensitivity
    ): VoiceMatchResult {
        val activeProfiles = profiles.filter { it.enabled && it.embedding.size == EMBEDDING_DIM }
        if (activeProfiles.isEmpty()) {
            return VoiceMatchResult(
                matched = true,
                speakerName = null,
                profileId = null,
                bestScore = 1f,
                threshold = sensitivity.threshold,
                reason = "No active voice profiles"
            )
        }

        val queryEmbedding = when (val extraction = extractEmbedding(pcm, SAMPLE_RATE)) {
            is VoiceprintExtractionResult.InsufficientSpeech -> {
                return VoiceMatchResult(
                    matched = false,
                    speakerName = null,
                    profileId = null,
                    bestScore = 0f,
                    threshold = sensitivity.threshold,
                    reason = extraction.reason
                )
            }
            is VoiceprintExtractionResult.Success -> extraction.embedding
        }
        var bestProfile: VoiceProfile? = null
        var bestScore = -1f
        for (profile in activeProfiles) {
            val score = cosineSimilarity(queryEmbedding, profile.embedding)
            if (score > bestScore) {
                bestScore = score
                bestProfile = profile
            }
        }
        val clampedScore = bestScore.coerceIn(0f, 1f)
        val matched = clampedScore >= sensitivity.threshold
        return if (matched && bestProfile != null) {
            VoiceMatchResult(
                matched = true,
                speakerName = bestProfile.name,
                profileId = bestProfile.id,
                bestScore = clampedScore,
                threshold = sensitivity.threshold,
                reason = "Matched ${bestProfile.name} (${(clampedScore * 100).toInt()}%)"
            )
        } else {
            VoiceMatchResult(
                matched = false,
                speakerName = bestProfile?.name,
                profileId = bestProfile?.id,
                bestScore = clampedScore,
                threshold = sensitivity.threshold,
                reason = "Speaker similarity ${(clampedScore * 100).toInt()}% below ${(sensitivity.threshold * 100).toInt()}% threshold"
            )
        }
    }

    /**
     * Checks whether a recognized transcript invokes the Jarvis wake word.
     */
    fun containsWakeWord(transcript: String): Boolean {
        val lower = transcript.lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (lower.isEmpty()) return false
        val words = lower.split(' ').filter { it.isNotEmpty() }
        if (words.any { isFuzzyJarvisWord(it) }) return true
        return WAKE_PHRASES.any { token ->
            if (token.contains(' ')) {
                lower.contains(token)
            } else {
                words.any { it == token } || lower.contains(token)
            }
        }
    }

    /**
     * Strips leading/trailing/inline Jarvis wake phrases so only the spoken command remains.
     * Returns "" if the user only called "Jarvis" with no follow-up command.
     */
    fun extractCommandAfterWakeWord(transcript: String): String {
        val raw = transcript.trim()
        if (raw.isEmpty()) return ""
        val leadingMatch = LEADING_WAKE_REGEX.find(raw)
        if (leadingMatch != null) {
            return raw.substring(leadingMatch.range.last + 1)
                .trimStart(',', '.', ':', ';', '!', '?', '—', '–', '-', ' ')
                .trim()
        }
        val stripped = INLINE_WAKE_REGEX.replace(raw, " ")
            .replace(Regex("\\s+"), " ")
            .trim(',', '.', ':', ';', '!', '?', '—', '–', '-', ' ')
            .trim()
        if (stripped != raw) return stripped

        // Fuzzy leading wake word stripping (e.g., "Hey Jarvus torch on karo" -> "torch on karo")
        val tokens = raw.split(Regex("\\s+")).toMutableList()
        if (tokens.isNotEmpty()) {
            val firstClean = tokens[0].lowercase().replace(Regex("[^\\p{L}\\p{M}]"), "")
            val secondClean = tokens.getOrNull(1)?.lowercase()?.replace(Regex("[^\\p{L}\\p{M}]"), "").orEmpty()
            if (isFuzzyJarvisWord(firstClean)) {
                return tokens.drop(1).joinToString(" ")
                    .trimStart(',', '.', ':', ';', '!', '?', '—', '–', '-', ' ')
                    .trim()
            }
            if (firstClean in WAKE_PREFIX_WORDS && isFuzzyJarvisWord(secondClean)) {
                return tokens.drop(2).joinToString(" ")
                    .trimStart(',', '.', ':', ';', '!', '?', '—', '–', '-', ' ')
                    .trim()
            }
        }
        return stripped
    }

    private fun isFuzzyJarvisWord(word: String): Boolean {
        if (word.length !in 5..8) return false
        val first = word[0]
        if (first != 'j' && first != 'z') return false
        if (word == "jarvis") return true
        return levenshteinDistance(word, "jarvis") <= 1
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }

    private val WAKE_PREFIX_WORDS = setOf(
        "hey", "hai", "hay", "he", "ok", "okay", "hi", "hello", "are", "sun", "suno",
        "हे", "हाय", "है", "ओके", "अरे", "सुनो", "हेलो"
    )

    private val WAKE_PHRASES = listOf(
        "hey jarvis",
        "hai jarvis",
        "hay jarvis",
        "he jarvis",
        "ok jarvis",
        "okay jarvis",
        "hi jarvis",
        "hello jarvis",
        "are jarvis",
        "sun jarvis",
        "suno jarvis",
        "jarvis",
        "jarvish",
        "jarves",
        "jarvas",
        "jarviz",
        "jarbas",
        "jarbis",
        "jervis",
        "jaarvis",
        "jarwis",
        "jarviss",
        "zarvis",
        "charvis",
        "हे जार्विस",
        "हाय जार्विस",
        "है जार्विस",
        "ओके जार्विस",
        "अरे जार्विस",
        "सुनो जार्विस",
        "हेलो जार्विस",
        "जार्विस",
        "जर्विस",
        "जार्बिस",
        "जाविस",
        "जार्विश",
        "जारविस",
        "जेर्विस"
    )

    private val LEADING_WAKE_REGEX = Regex(
        "^(?:(?:hey|hai|hay|he|ok|okay|hi|hello|are|sun|suno|हे|हाय|है|ओके|अरे|सुनो|हेलो)\\s+)?(?:jarvis|jarvish|jarves|jarvas|jarviz|jarbas|jarbis|jervis|jaarvis|jarwis|jarviss|zarvis|charvis|जार्विस|जर्विस|जार्बिस|जाविस|जार्विश|जारविस|जेर्विस)(?=[\\s,.:;!?\\-—–]|$)",
        RegexOption.IGNORE_CASE
    )

    private val INLINE_WAKE_REGEX = Regex(
        "(?:(?<![\\p{L}\\p{M}])(?:(?:hey|hai|hay|he|ok|okay|hi|hello|are|sun|suno|हे|हाय|है|ओके|अरे|सुनो|हेलो)\\s+)?(?:jarvis|jarvish|jarves|jarvas|jarviz|jarbas|jarbis|jervis|jaarvis|jarwis|jarviss|zarvis|charvis|जार्विस|जर्विस|जार्बिस|जाविस|जार्विश|जारविस|जेर्विस)(?![\\p{L}\\p{M}]))",
        RegexOption.IGNORE_CASE
    )

    private fun l2Normalize(vec: FloatArray): FloatArray {
        var sumSq = 0.0
        for (i in vec.indices) {
            val v = if (vec[i].isFinite()) vec[i] else 0f
            vec[i] = v
            sumSq += (v * v).toDouble()
        }
        val norm = sqrt(sumSq).toFloat()
        if (norm > 1e-6f) {
            for (i in vec.indices) {
                vec[i] /= norm
            }
        }
        return vec
    }

    private fun hzToMel(hz: Double): Double = 2595.0 * log10(1.0 + hz / 700.0)
    private fun melToHz(mel: Double): Double = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)

    private fun buildMelFilterbank(
        numFilters: Int,
        numBins: Int,
        sampleRate: Int,
        minHz: Double,
        maxHz: Double
    ): Array<FloatArray> {
        val melMin = hzToMel(minHz)
        val melMax = hzToMel(maxHz)
        val melStep = (melMax - melMin) / (numFilters + 1)
        val binPoints = IntArray(numFilters + 2) { i ->
            val hz = melToHz(melMin + i * melStep)
            (((FFT_SIZE + 1) * hz) / sampleRate.toDouble()).toInt().coerceIn(0, numBins - 1)
        }

        return Array(numFilters) { m ->
            val weights = FloatArray(numBins)
            val left = binPoints[m]
            val center = max(left + 1, binPoints[m + 1])
            val right = max(center + 1, binPoints[m + 2]).coerceAtMost(numBins - 1)

            for (k in left until center) {
                weights[k] = ((k - left).toFloat() / (center - left).coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
            }
            for (k in center..right) {
                weights[k] = ((right - k).toFloat() / (right - center).coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
            }
            weights
        }
    }
}
