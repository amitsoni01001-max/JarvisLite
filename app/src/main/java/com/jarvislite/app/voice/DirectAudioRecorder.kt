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
 * v4.0 FIXES:
 * - Prefers AudioSource.MIC first (higher gain & compatibility on Xiaomi/HyperOS, Realme, Vivo, Samsung).
 * - Skips the first 120ms startup transient, then calibrates using minimum ambient RMS floor
 *   (immune to single loud clicks/beeps).
 * - Detects OS-zeroed background mic frames (peakAbs == 0 for >= 950ms) and triggers immediate fallback.
 * - Uses sensitive hysteresis VAD with 250ms pre-roll/post-roll trimming and soft-speech auto-gain boost.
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
                var minCalibRms = Float.MAX_VALUE
                var minCalibPeak = Int.MAX_VALUE
                var noiseFloor = 0.015f
                var noisePeakAbs = 250
                var maxPeakAbs = 0
                var maxObservedRms = 0f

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
                            // Ignore speaker/hardware startup transient
                        }
                        elapsedMs <= CALIBRATION_END_MS -> {
                            if (rms < minCalibRms) minCalibRms = rms
                            if (chunkPeak < minCalibPeak) minCalibPeak = chunkPeak
                            noiseFloor = if (minCalibRms < Float.MAX_VALUE) {
                                minCalibRms.coerceIn(0.004f, 0.08f)
                            } else {
                                0.015f
                            }
                            noisePeakAbs = if (minCalibPeak < Int.MAX_VALUE) {
                                minCalibPeak.coerceIn(80, 1200)
                            } else {
                                250
                            }
                        }
                        else -> {
                            val onsetThreshold = max(0.025f, noiseFloor + 0.020f).coerceAtMost(0.13f)
                            val sustainThreshold = max(0.016f, noiseFloor + 0.011f).coerceAtMost(0.09f)
                            val peakOnset = max(650, (noisePeakAbs * 2.2f).toInt()).coerceAtMost(3500)
                            val peakSustain = (peakOnset * 0.7f).toInt()

                            if (!speechDetected && (rms >= onsetThreshold || chunkPeak >= peakOnset)) {
                                speechDetected = true
                                speechStartMs = nowMs
                                speechStartSample = (totalSamples - copyLen).coerceAtLeast(0)
                                lastLoudMs = nowMs
                                lastLoudSample = totalSamples
                                emitMain {
                                    onSpeechDetectedChanged(true)
                                    onStatusUpdate("Hearing your voice...")
                                }
                            } else if (speechDetected && (rms >= sustainThreshold || chunkPeak >= peakSustain)) {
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
                val hasManualSpeech = userStopped && totalSamples >= sampleRate / 4 && maxPeakAbs >= 250
                val hasSoftSpeech = maxPeakAbs >= 750 &&
                    maxObservedRms >= (noiseFloor + 0.016f) &&
                    totalSamples >= sampleRate / 2

                if (!speechDetected && !hasManualSpeech && !hasSoftSpeech) {
                    emitMain { onError("No voice detected. Speak closer to mic and try again.") }
                    return@launch
                }
                if (totalSamples < sampleRate / 4) {
                    emitMain { onError("Audio too short. Tap orb and speak your command.") }
                    return@launch
                }

                // Trim dead leading/trailing silence (keep 250ms pre-roll and 250ms post-roll).
                val padSamples = sampleRate / 4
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
        private const val CALIBRATION_END_MS = 320L
        private const val ZERO_AUDIO_DETECT_MS = 950L
        private const val MIN_SPEECH_MS = 280L
        private const val SILENCE_AUTO_STOP_MS = 1200L
        private const val MAX_DURATION_SECONDS = 12
    }
}
