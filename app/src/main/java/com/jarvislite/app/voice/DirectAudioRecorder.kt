package com.jarvislite.app.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.jarvislite.app.model.NoiseCancellationLevel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min

/**
 * Direct microphone recorder using Android AudioRecord (16kHz, 16-bit mono PCM -> WAV).
 *
 * v10.0.2 ZERO-CRASH & RESPONSIVE AUTO-LISTEN:
 * - Removes hardware NoiseSuppressor/AcousticEchoCanceler JNI calls (major SIGABRT/SIGSEGV trigger on OEM HALs).
 * - Uses OEM-safe AudioSource priority (MIC -> VOICE_RECOGNITION -> DEFAULT, never VOICE_COMMUNICATION).
 * - Unblocks blocking read() immediately on cancel(), serializes recorder reopen, and uses raw-MIC VAD thresholds.
 */
class DirectAudioRecorder(
    private val onListeningChanged: (Boolean) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onSpeechDetectedChanged: (Boolean) -> Unit,
    private val onStatusUpdate: (String) -> Unit,
    private val onAudioCaptured: (wavBytes: ByteArray, cleanPcm: ShortArray, durationMs: Long) -> Unit,
    private val onError: (String) -> Unit,
    private val onMicSilencedByOs: (String) -> Unit = {},
    private val onNativeAttemptStart: (String) -> Unit = {},
    private val onNativeAttemptClear: () -> Unit = {}
) {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        isRecordingActive = false
        runCatching { onNativeAttemptClear() }
        scope.launch(Dispatchers.Main.immediate) {
            onRmsChanged(0f)
            onSpeechDetectedChanged(false)
            onListeningChanged(false)
            onError("Mic capture error: ${throwable.message ?: throwable.javaClass.simpleName}")
        }
    }
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private var recordingJob: Job? = null
    private val sessionSeq = AtomicLong(0L)
    private val stopRequested = AtomicBoolean(false)
    private val cancelRequested = AtomicBoolean(false)

    @Volatile
    private var isRecordingActive = false

    @Volatile
    private var activeRecorder: AudioRecord? = null

    fun isRecording(): Boolean = isRecordingActive

    @SuppressLint("MissingPermission")
    fun startRecording(
        noSpeechTimeoutMs: Long = DEFAULT_NO_SPEECH_TIMEOUT_MS,
        noiseCancellationLevel: NoiseCancellationLevel = NoiseCancellationLevel.STANDARD,
        silenceAutoStopMs: Long = DEFAULT_SILENCE_AUTO_STOP_MS,
        shortSpeechSilenceMs: Long = DEFAULT_SHORT_SPEECH_SILENCE_MS,
        statusLabel: String = "Listening... Speak now",
        enrollmentMode: Boolean = false,
        allowSoftSpeechFallback: Boolean = true
    ) {
        if (isRecordingActive) return
        val previousJob = recordingJob
        val mySession = sessionSeq.incrementAndGet()
        stopRequested.set(false)
        cancelRequested.set(false)

        recordingJob = scope.launch {
            var recorder: AudioRecord? = null
            var nativeAttemptCleared = false

            fun clearNativeAttemptOnce() {
                if (!nativeAttemptCleared) {
                    nativeAttemptCleared = true
                    runCatching { onNativeAttemptClear() }
                }
            }

            fun releaseRecorder() {
                val target = recorder
                recorder = null
                if (activeRecorder === target) {
                    activeRecorder = null
                }
                if (target != null) {
                    runCatching { target.stop() }
                    runCatching { target.release() }
                }
            }

            try {
                if (previousJob != null && previousJob.isActive) {
                    withTimeoutOrNull(300L) { previousJob.join() }
                }
                if (sessionSeq.get() != mySession || cancelRequested.get()) {
                    return@launch
                }

                val sampleRate = WavEncoder.DEFAULT_SAMPLE_RATE
                val channelConfig = AudioFormat.CHANNEL_IN_MONO
                val audioFormat = AudioFormat.ENCODING_PCM_16BIT
                val minBufBytes = runCatching {
                    AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
                }.getOrDefault(-1)
                if (minBufBytes <= 0) {
                    emitMain { onError("AudioRecord unavailable on this device (buffer=$minBufBytes).") }
                    return@launch
                }

                val bufferBytes = max(minBufBytes * 2, sampleRate / 5 * 2) // >= 200ms buffer
                runCatching { onNativeAttemptStart(MicStabilityPolicy.STAGE_DIRECT_AUDIO_INIT) }
                val created = createRecorder(sampleRate, channelConfig, audioFormat, bufferBytes)
                if (created == null) {
                    clearNativeAttemptOnce()
                    emitMain {
                        onError("Could not initialize microphone AudioRecord. Check Mic permission or close other mic apps.")
                    }
                    return@launch
                }

                recorder = created.first
                activeRecorder = created.first
                var activeSource = created.second
                var retriedAlternateSource = false

                val maxSec = if (enrollmentMode) ENROLLMENT_MAX_DURATION_SECONDS else MAX_DURATION_SECONDS
                val maxSamples = sampleRate * maxSec
                var captured = ShortArray(min(maxSamples, sampleRate * 6)) // Grow dynamically (~192KB initial instead of 1.12MB)
                var totalSamples = 0
                val rawChunk = ShortArray(CHUNK_SAMPLES)
                val filteredChunk = ShortArray(CHUNK_SAMPLES)
                val hpFilter = AudioDspProcessor.HighPassFilterState()
                val effectiveSilenceStopMs = if (enrollmentMode) ENROLLMENT_SILENCE_AUTO_STOP_MS else silenceAutoStopMs
                val calibSamples = ShortArray(sampleRate / 2) // up to 500ms genuinely quiet ambient frames
                var calibSampleCount = 0

                val requiredOnsetChunks = when (noiseCancellationLevel) {
                    NoiseCancellationLevel.OFF -> 2
                    NoiseCancellationLevel.STANDARD -> 2
                    NoiseCancellationLevel.AGGRESSIVE -> 3
                }

                val activeRecorderInit = recorder ?: run {
                    clearNativeAttemptOnce()
                    emitMain { onError("Microphone unavailable.") }
                    return@launch
                }
                runCatching { onNativeAttemptStart(MicStabilityPolicy.STAGE_DIRECT_AUDIO_START) }
                activeRecorderInit.startRecording()
                if (activeRecorderInit.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    clearNativeAttemptOnce()
                    emitMain { onError("Microphone failed to enter RECORDING state.") }
                    return@launch
                }

                isRecordingActive = true
                emitMain {
                    onListeningChanged(true)
                    onSpeechDetectedChanged(false)
                    onStatusUpdate(if (enrollmentMode) "Recording voice sample..." else statusLabel)
                }

                var startTimeMs = System.currentTimeMillis()
                var lastRmsEmitMs = 0L
                var calibRmsSum = 0f
                var calibCount = 0
                var ambientRms = 0.015f
                var maxPeakAbs = 0
                var maxObservedRms = 0f
                var speechLikeChunksTotal = 0
                var consecutiveLoudChunks = 0

                var speechDetected = false
                var speechStartMs = 0L
                var speechStartSample = 0
                var lastLoudMs = 0L
                var lastLoudSample = 0
                var lastReportedSec = 0
                var silencedByOs = false

                while (!cancelRequested.get() && sessionSeq.get() == mySession && totalSamples < maxSamples) {
                    val activeRec = recorder ?: break
                    val readCount = runCatching {
                        activeRec.read(rawChunk, 0, rawChunk.size)
                    }.getOrDefault(AudioRecord.ERROR_INVALID_OPERATION)
                    if (readCount < 0) {
                        clearNativeAttemptOnce()
                        if (!stopRequested.get() && !cancelRequested.get() && sessionSeq.get() == mySession) {
                            emitMain { onError("AudioRecord read error ($readCount). Switching to safe mic mode.") }
                            return@launch
                        }
                        break
                    }
                    if (readCount == 0) {
                        if (stopRequested.get()) break
                        delay(15L)
                        continue
                    }
                    clearNativeAttemptOnce()

                    // Keep raw PCM in captured[] from sample 0 so first syllable is never clipped.
                    val copyLen = min(readCount, maxSamples - totalSamples)
                    val needed = totalSamples + copyLen
                    if (needed > captured.size) {
                        val grown = min(maxSamples, max(needed, captured.size * 2))
                        captured = captured.copyOf(grown)
                    }
                    System.arraycopy(rawChunk, 0, captured, totalSamples, copyLen)
                    totalSamples += copyLen

                    val activeChunk = if (noiseCancellationLevel != NoiseCancellationLevel.OFF) {
                        hpFilter.processChunk(rawChunk, readCount, filteredChunk)
                        filteredChunk
                    } else {
                        rawChunk
                    }

                    val rms = WavEncoder.computeRmsNormalized(activeChunk, readCount)
                    val peakAbs = WavEncoder.computePeakAbs(activeChunk, readCount)
                    if (peakAbs > maxPeakAbs) maxPeakAbs = peakAbs
                    if (rms > maxObservedRms) maxObservedRms = rms

                    val nowMs = System.currentTimeMillis()
                    val elapsedMs = nowMs - startTimeMs

                    if (MicStabilityPolicy.shouldEmitRms(nowMs, lastRmsEmitMs, MicStabilityPolicy.SPEECH_RMS_EMIT_INTERVAL_MS)) {
                        lastRmsEmitMs = nowMs
                        runCatching { onRmsChanged(rms) }
                    }

                    // Seamless 1-time fallback between MIC and VOICE_RECOGNITION if zero frames arrive (no hardware FX).
                    if (elapsedMs >= ZERO_RETRY_MIC_MS &&
                        maxPeakAbs == 0 &&
                        !retriedAlternateSource &&
                        !stopRequested.get()
                    ) {
                        retriedAlternateSource = true
                        val fallbackSource = if (activeSource == MediaRecorder.AudioSource.MIC) {
                            MediaRecorder.AudioSource.VOICE_RECOGNITION
                        } else {
                            MediaRecorder.AudioSource.MIC
                        }
                        val fallbackRec = runCatching {
                            AudioRecord(
                                fallbackSource,
                                sampleRate,
                                channelConfig,
                                audioFormat,
                                bufferBytes
                            )
                        }.getOrNull()
                        if (fallbackRec != null && fallbackRec.state == AudioRecord.STATE_INITIALIZED) {
                            releaseRecorder()
                            recorder = fallbackRec
                            activeRecorder = fallbackRec
                            activeSource = fallbackSource
                            runCatching { fallbackRec.startRecording() }
                            hpFilter.reset()
                            totalSamples = 0
                            calibSampleCount = 0
                            calibRmsSum = 0f
                            calibCount = 0
                            maxPeakAbs = 0
                            maxObservedRms = 0f
                            consecutiveLoudChunks = 0
                            speechLikeChunksTotal = 0
                            lastReportedSec = 0
                            startTimeMs = System.currentTimeMillis()
                            lastRmsEmitMs = 0L
                            continue
                        } else {
                            fallbackRec?.let { runCatching { it.release() } }
                        }
                    }

                    // Immediate detection of Android/OEM background mic silencing (all-zero frames).
                    if (elapsedMs >= ZERO_AUDIO_DETECT_MS && maxPeakAbs == 0 && !stopRequested.get()) {
                        silencedByOs = true
                        break
                    }

                    if (elapsedMs > STARTUP_SETTLE_MS) {
                        // Collect genuinely quiet frames ONLY for calibration so user speech never poisons ambientRms!
                        if (!speechDetected && rms < 0.055f && calibSampleCount < calibSamples.size) {
                            calibRmsSum += rms
                            calibCount++
                            ambientRms = (calibRmsSum / calibCount.coerceAtLeast(1)).coerceIn(0.005f, 0.08f)
                            val space = calibSamples.size - calibSampleCount
                            if (space > 0) {
                                val toCopy = min(readCount, space)
                                System.arraycopy(activeChunk, 0, calibSamples, calibSampleCount, toCopy)
                                calibSampleCount += toCopy
                            }
                        }

                        val onsetThreshold = MicStabilityPolicy.speechOnsetThreshold(ambientRms, noiseCancellationLevel)
                        val sustainThreshold = MicStabilityPolicy.speechSustainThreshold(ambientRms, noiseCancellationLevel)

                        if (!speechDetected) {
                            val chunkLooksSpeech = if (MicStabilityPolicy.shouldRunSpeechFft(speechDetected, noiseCancellationLevel, rms, onsetThreshold)) {
                                val metrics = AudioDspProcessor.analyzeChunk(activeChunk, readCount)
                                AudioDspProcessor.isSpeechLikeChunk(metrics, onsetThreshold, noiseCancellationLevel)
                            } else {
                                noiseCancellationLevel == NoiseCancellationLevel.OFF && rms >= onsetThreshold
                            }
                            if (chunkLooksSpeech) {
                                speechLikeChunksTotal++
                                consecutiveLoudChunks++
                                if (consecutiveLoudChunks >= requiredOnsetChunks) {
                                    speechDetected = true
                                    speechStartMs = nowMs
                                    speechStartSample = (totalSamples - copyLen * requiredOnsetChunks)
                                        .coerceAtLeast(0)
                                    lastLoudMs = nowMs
                                    lastLoudSample = totalSamples
                                    lastReportedSec = 0
                                    emitMain {
                                        onSpeechDetectedChanged(true)
                                        onStatusUpdate(if (enrollmentMode) "Capturing sample..." else "जी सर, सुन रही हूँ... बोलिए")
                                    }
                                }
                            } else {
                                consecutiveLoudChunks = 0
                            }
                        } else if (rms >= sustainThreshold) {
                            lastLoudMs = nowMs
                            lastLoudSample = totalSamples
                        }
                    }

                    if (stopRequested.get()) {
                        break
                    }

                    if (speechDetected) {
                        val speechDuration = nowMs - speechStartMs
                        val silenceDuration = nowMs - lastLoudMs
                        if (!enrollmentMode) {
                            val sec = (speechDuration / 1000L).toInt()
                            if (sec >= 3 && sec % 3 == 0 && sec != lastReportedSec) {
                                lastReportedSec = sec
                                emitMain { onStatusUpdate("जी सर, सुन रही हूँ (${sec}s)... बोलिए") }
                            }
                        }
                        // Adaptive silence window: allow natural breaths in long Hindi/Hinglish multi-step sentences.
                        val dynamicStopMs = if (speechDuration < SHORT_SPEECH_BOUNDARY_MS) {
                            max(effectiveSilenceStopMs, shortSpeechSilenceMs)
                        } else {
                            effectiveSilenceStopMs
                        }
                        if (speechDuration >= MIN_SPEECH_MS && silenceDuration >= dynamicStopMs) {
                            break
                        }
                    } else if (elapsedMs >= noSpeechTimeoutMs) {
                        break
                    }
                }

                if (sessionSeq.get() == mySession) {
                    isRecordingActive = false
                    runCatching { onRmsChanged(0f) }
                    emitMain {
                        onSpeechDetectedChanged(false)
                        onListeningChanged(false)
                    }
                }

                if (cancelRequested.get() || sessionSeq.get() != mySession) {
                    return@launch
                }

                if (silencedByOs) {
                    emitMain {
                        onMicSilencedByOs(
                            "Microphone returned silent zeros (blocked by Android/OEM background policy or another app)."
                        )
                    }
                    return@launch
                }

                val durationMs = System.currentTimeMillis() - startTimeMs
                val userStopped = stopRequested.get()
                val hasManualSpeech = userStopped && totalSamples >= sampleRate / 4 && maxPeakAbs >= 300
                val hasSoftSpeechFallback = allowSoftSpeechFallback &&
                    !speechDetected &&
                    !userStopped &&
                    speechLikeChunksTotal >= 2 &&
                    maxPeakAbs >= 350 &&
                    maxObservedRms >= (ambientRms * 1.6f + 0.012f) &&
                    totalSamples >= sampleRate / 3

                if (!speechDetected && !hasManualSpeech && !hasSoftSpeechFallback) {
                    emitMain { onError("No voice detected. Speak closer to mic and try again.") }
                    return@launch
                }
                if (totalSamples < sampleRate / 4) {
                    emitMain { onError("Audio too short. Tap orb and speak your command.") }
                    return@launch
                }

                // 160ms pre-roll / 160ms post-roll trim keeps first & last consonants intact.
                val padSamples = sampleRate / 6
                val trimStart: Int
                val trimEnd: Int
                if (speechDetected) {
                    trimStart = (speechStartSample - padSamples).coerceIn(0, totalSamples)
                    trimEnd = (lastLoudSample + padSamples).coerceIn(trimStart, totalSamples)
                } else {
                    trimStart = 0
                    trimEnd = totalSamples
                }
                val trimLen = (trimEnd - trimStart).coerceAtLeast(0)
                if (trimLen < sampleRate / 6) {
                    emitMain { onError("Audio too short. Tap orb and speak your command.") }
                    return@launch
                }

                val rawSlice = ShortArray(trimLen)
                System.arraycopy(captured, trimStart, rawSlice, 0, trimLen)

                val calibRmsAvg = if (calibCount > 0) calibRmsSum / calibCount else 1f
                val noiseSpectrum = if (
                    noiseCancellationLevel != NoiseCancellationLevel.OFF &&
                    calibSampleCount >= AudioDspProcessor.FFT_SIZE &&
                    calibRmsAvg < 0.065f
                ) {
                    AudioDspProcessor.estimateNoiseSpectrum(calibSamples, calibSampleCount)
                } else {
                    null
                }

                val denoised = AudioDspProcessor.denoisePcm(rawSlice, noiseSpectrum, noiseCancellationLevel)
                val maxBoost = if (noiseCancellationLevel == NoiseCancellationLevel.AGGRESSIVE) 2.8f else 4.0f
                val cleanPcm = AudioDspProcessor.normalizeNearFieldSpeech(
                    samples = denoised,
                    minPeak = 450,
                    maxGain = maxBoost,
                    targetPeak = 20_000f
                )
                val wavBytes = WavEncoder.encodePcm16Mono(cleanPcm, cleanPcm.size, sampleRate)
                val trimmedDurationMs = (cleanPcm.size * 1000L) / sampleRate
                emitMain { onAudioCaptured(wavBytes, cleanPcm, max(durationMs, trimmedDurationMs)) }
            } catch (e: Throwable) {
                isRecordingActive = false
                runCatching { onRmsChanged(0f) }
                emitMain {
                    onSpeechDetectedChanged(false)
                    onListeningChanged(false)
                    onError("Mic capture error: ${e.message ?: e.javaClass.simpleName}")
                }
            } finally {
                if (sessionSeq.get() == mySession) {
                    isRecordingActive = false
                }
                clearNativeAttemptOnce()
                releaseRecorder()
            }
        }
    }

    /**
     * Stops recording cleanly and delivers whatever audio was captured immediately.
     */
    fun stopAndSubmit() {
        stopRequested.set(true)
    }

    /**
     * Cancels recording immediately without blocking the caller/Main Thread on AudioRecord.stop().
     */
    fun cancel() {
        sessionSeq.incrementAndGet()
        cancelRequested.set(true)
        stopRequested.set(true)
        val old = activeRecorder
        activeRecorder = null
        isRecordingActive = false
        recordingJob?.cancel()
        recordingJob = null
        if (old != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { old.stop() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRecorder(
        sampleRate: Int,
        channelConfig: Int,
        audioFormat: Int,
        bufferBytes: Int
    ): Pair<AudioRecord, Int>? {
        val sources = MicStabilityPolicy.preferredAudioSourceIds()
        for (source in sources) {
            val rec = runCatching {
                AudioRecord(source, sampleRate, channelConfig, audioFormat, bufferBytes)
            }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                return rec to source
            }
            rec?.let { runCatching { it.release() } }
        }
        return null
    }

    private suspend fun emitMain(block: () -> Unit) {
        withContext(Dispatchers.Main.immediate) {
            block()
        }
    }

    companion object {
        const val DEFAULT_NO_SPEECH_TIMEOUT_MS = 8500L
        const val DEFAULT_SILENCE_AUTO_STOP_MS = 2200L
        const val DEFAULT_SHORT_SPEECH_SILENCE_MS = 2500L
        const val FAST_SILENCE_AUTO_STOP_MS = 1100L
        const val STANDARD_SILENCE_AUTO_STOP_MS = 1500L
        private const val SHORT_SPEECH_BOUNDARY_MS = 1800L
        private const val ENROLLMENT_SILENCE_AUTO_STOP_MS = 720L
        private const val CHUNK_SAMPLES = 512 // 32ms per read at 16kHz -> fast onset reaction
        private const val STARTUP_SETTLE_MS = 64L
        private const val ZERO_RETRY_MIC_MS = 450L
        private const val ZERO_AUDIO_DETECT_MS = 950L
        private const val MIN_SPEECH_MS = 280L
        private const val MAX_DURATION_SECONDS = MicStabilityPolicy.SAFE_MAX_RECORDING_SECONDS
        private const val ENROLLMENT_MAX_DURATION_SECONDS = 4
    }
}
