package com.jarvislite.app.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min

/**
 * Direct microphone recorder using Android AudioRecord (16kHz, 16-bit mono PCM -> WAV).
 *
 * v4.1 FIXES:
 * - Replaces spike-prone peakSustain with mean-calibrated pure RMS hysteresis VAD.
 * - Requires 2 consecutive loud chunks (~128ms) before speech onset so fan gusts/clicks don't trigger recording.
 * - Cuts silent tail cleanly after 950ms and caps duration at 8s (prevents 5.7s/143KB noise uploads).
 * - Trims dead leading/trailing silence (200ms pre/post roll) and applies gentle soft-speech auto-gain.
 * - Still detects OS-zeroed background mic frames (peakAbs == 0 for >= 950ms).
 */
class DirectAudioRecorder(
    private val onListeningChanged: (Boolean) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onSpeechDetectedChanged: (Boolean) -> Unit,
    private val onStatusUpdate: (String) -> Unit,
    private val onAudioCaptured: (wavBytes: ByteArray, durationMs: Long) -> Unit,
    private val onError: (String) -> Unit,
    private val onMicSilencedByOs: (String) -> Unit = {}
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recordingJob: Job? = null
    private val stopRequested = AtomicBoolean(false)
    private val cancelRequested = AtomicBoolean(false)

    @Volatile
    private var isRecordingActive = false

    fun isRecording(): Boolean = isRecordingActive

    @SuppressLint("MissingPermission")
    fun startRecording(noSpeechTimeoutMs: Long = DEFAULT_NO_SPEECH_TIMEOUT_MS) {
        if (isRecordingActive) return
        stopRequested.set(false)
        cancelRequested.set(false)

        recordingJob = scope.launch {
            val sampleRate = WavEncoder.DEFAULT_SAMPLE_RATE
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBufBytes = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            if (minBufBytes <= 0) {
                emitMain { onError("AudioRecord unavailable on this device (buffer=$minBufBytes).") }
                return@launch
            }

            val bufferBytes = max(minBufBytes * 2, sampleRate / 5 * 2) // >= 200ms buffer
            val recorder = createRecorder(sampleRate, channelConfig, audioFormat, bufferBytes)
            if (recorder == null) {
                emitMain {
                    onError("Could not initialize microphone AudioRecord. Check Mic permission or close other mic apps.")
                }
                return@launch
            }

            val maxSamples = sampleRate * MAX_DURATION_SECONDS
            val captured = ShortArray(maxSamples)
            var totalSamples = 0
            val chunk = ShortArray(CHUNK_SAMPLES)

            try {
                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    emitMain { onError("Microphone failed to enter RECORDING state.") }
                    return@launch
                }

                isRecordingActive = true
                emitMain {
                    onListeningChanged(true)
                    onSpeechDetectedChanged(false)
                    onStatusUpdate("Listening... Speak now")
                }

                val startTimeMs = System.currentTimeMillis()
                var calibRmsSum = 0f
                var calibCount = 0
                var ambientRms = 0.02f
                var maxPeakAbs = 0
                var maxObservedRms = 0f
                var consecutiveLoudChunks = 0

                var speechDetected = false
                var speechStartMs = 0L
                var speechStartSample = 0
                var lastLoudMs = 0L
                var lastLoudSample = 0
                var silencedByOs = false

                while (!cancelRequested.get() && totalSamples < maxSamples) {
                    val readCount = recorder.read(chunk, 0, chunk.size)
                    if (readCount <= 0) {
                        if (stopRequested.get()) break
                        continue
                    }

                    val copyLen = min(readCount, maxSamples - totalSamples)
                    System.arraycopy(chunk, 0, captured, totalSamples, copyLen)
                    totalSamples += copyLen

                    val rms = WavEncoder.computeRmsNormalized(chunk, readCount)
                    val chunkPeak = WavEncoder.computePeakAbs(chunk, readCount)
                    if (chunkPeak > maxPeakAbs) maxPeakAbs = chunkPeak
                    if (rms > maxObservedRms) maxObservedRms = rms

                    val nowMs = System.currentTimeMillis()
                    val elapsedMs = nowMs - startTimeMs

                    emitMain { onRmsChanged(rms) }

                    // Immediate detection of Android/OEM background mic silencing (all-zero frames)
                    if (elapsedMs >= ZERO_AUDIO_DETECT_MS && maxPeakAbs == 0 && !stopRequested.get()) {
                        silencedByOs = true
                        break
                    }

                    when {
                        elapsedMs <= STARTUP_SETTLE_MS -> {
                            // Skip speaker/hardware startup transient
                        }
                        elapsedMs <= CALIBRATION_END_MS -> {
                            calibRmsSum += rms
                            calibCount++
                            ambientRms = (calibRmsSum / calibCount.coerceAtLeast(1)).coerceIn(0.008f, 0.12f)
                        }
                        else -> {
                            val onsetThreshold = max(0.045f, ambientRms * 1.85f + 0.018f).coerceAtMost(0.24f)
                            val sustainThreshold = max(0.030f, ambientRms * 1.40f + 0.010f).coerceAtMost(0.17f)

                            if (!speechDetected) {
                                if (rms >= onsetThreshold) {
                                    consecutiveLoudChunks++
                                    if (consecutiveLoudChunks >= ONSET_CONSECUTIVE_CHUNKS) {
                                        speechDetected = true
                                        speechStartMs = nowMs
                                        speechStartSample = (totalSamples - copyLen * ONSET_CONSECUTIVE_CHUNKS)
                                            .coerceAtLeast(0)
                                        lastLoudMs = nowMs
                                        lastLoudSample = totalSamples
                                        emitMain {
                                            onSpeechDetectedChanged(true)
                                            onStatusUpdate("Hearing your voice...")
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
                    }

                    if (stopRequested.get()) {
                        break
                    }

                    if (speechDetected) {
                        val speechDuration = nowMs - speechStartMs
                        val silenceDuration = nowMs - lastLoudMs
                        if (speechDuration >= MIN_SPEECH_MS && silenceDuration >= SILENCE_AUTO_STOP_MS) {
                            break
                        }
                    } else if (elapsedMs >= noSpeechTimeoutMs) {
                        break
                    }
                }

                isRecordingActive = false
                emitMain {
                    onRmsChanged(0f)
                    onSpeechDetectedChanged(false)
                    onListeningChanged(false)
                }

                if (cancelRequested.get()) {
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
                val hasManualSpeech = userStopped && totalSamples >= sampleRate / 4 && maxPeakAbs >= 350
                val hasSoftSpeech = !speechDetected && !userStopped &&
                    maxPeakAbs >= 1200 &&
                    maxObservedRms >= (ambientRms * 1.8f + 0.020f) &&
                    totalSamples >= sampleRate / 2

                if (!speechDetected && !hasManualSpeech && !hasSoftSpeech) {
                    emitMain { onError("No voice detected. Speak closer to mic and try again.") }
                    return@launch
                }
                if (totalSamples < sampleRate / 4) {
                    emitMain { onError("Audio too short. Tap orb and speak your command.") }
                    return@launch
                }

                // Trim dead leading/trailing silence (keep 200ms pre-roll and 200ms post-roll).
                val padSamples = sampleRate / 5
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

                val normalizedPcm = WavEncoder.normalizePcmForSpeech(captured, trimStart, trimLen)
                val wavBytes = WavEncoder.encodePcm16Mono(normalizedPcm, normalizedPcm.size, sampleRate)
                val trimmedDurationMs = (normalizedPcm.size * 1000L) / sampleRate
                emitMain { onAudioCaptured(wavBytes, max(durationMs, trimmedDurationMs)) }
            } catch (e: Exception) {
                isRecordingActive = false
                emitMain {
                    onRmsChanged(0f)
                    onSpeechDetectedChanged(false)
                    onListeningChanged(false)
                    onError("Mic capture error: ${e.message ?: e.javaClass.simpleName}")
                }
            } finally {
                isRecordingActive = false
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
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
     * Cancels recording immediately without submitting audio.
     */
    fun cancel() {
        cancelRequested.set(true)
        stopRequested.set(true)
        recordingJob?.cancel()
        recordingJob = null
        isRecordingActive = false
    }

    @SuppressLint("MissingPermission")
    private fun createRecorder(
        sampleRate: Int,
        channelConfig: Int,
        audioFormat: Int,
        bufferBytes: Int
    ): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.DEFAULT
        )
        for (source in sources) {
            val rec = runCatching {
                AudioRecord(source, sampleRate, channelConfig, audioFormat, bufferBytes)
            }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                return rec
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
        const val DEFAULT_NO_SPEECH_TIMEOUT_MS = 6500L
        private const val CHUNK_SAMPLES = 1024 // ~64ms per read at 16kHz
        private const val STARTUP_SETTLE_MS = 120L
        private const val CALIBRATION_END_MS = 360L
        private const val ZERO_AUDIO_DETECT_MS = 950L
        private const val ONSET_CONSECUTIVE_CHUNKS = 2
        private const val MIN_SPEECH_MS = 300L
        private const val SILENCE_AUTO_STOP_MS = 950L
        private const val MAX_DURATION_SECONDS = 8
    }
}
