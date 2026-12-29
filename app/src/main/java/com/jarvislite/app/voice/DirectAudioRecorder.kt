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
 * Works reliably in BOTH foreground AND background (with FOREGROUND_SERVICE_TYPE_MICROPHONE),
 * completely bypassing buggy Android 12–14 SpeechRecognizer services.
 * Includes adaptive ambient-noise calibration and Voice Activity Detection (VAD).
 */
class DirectAudioRecorder(
    private val onListeningChanged: (Boolean) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onSpeechDetectedChanged: (Boolean) -> Unit,
    private val onStatusUpdate: (String) -> Unit,
    private val onAudioCaptured: (wavBytes: ByteArray, durationMs: Long) -> Unit,
    private val onError: (String) -> Unit
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recordingJob: Job? = null
    private val stopRequested = AtomicBoolean(false)
    private val cancelRequested = AtomicBoolean(false)

    @Volatile
    private var isRecordingActive = false

    fun isRecording(): Boolean = isRecordingActive

    @SuppressLint("MissingPermission")
    fun startRecording() {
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
                var noiseFloorSum = 0f
                var noiseSamples = 0
                var noiseFloor = 0.03f
                var speechDetected = false
                var speechStartMs = 0L
                var lastLoudMs = 0L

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
                    val nowMs = System.currentTimeMillis()
                    val elapsedMs = nowMs - startTimeMs

                    emitMain { onRmsChanged(rms) }

                    // First 300ms calibrates ambient noise floor.
                    if (elapsedMs <= NOISE_CALIBRATION_MS) {
                        noiseFloorSum += rms
                        noiseSamples++
                        noiseFloor = (noiseFloorSum / noiseSamples.coerceAtLeast(1)).coerceIn(0.01f, 0.25f)
                    } else {
                        val threshold = max(0.08f, noiseFloor * 2.4f)
                        if (rms >= threshold) {
                            lastLoudMs = nowMs
                            if (!speechDetected) {
                                speechDetected = true
                                speechStartMs = nowMs
                                emitMain {
                                    onSpeechDetectedChanged(true)
                                    onStatusUpdate("Hearing your voice...")
                                }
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
                    } else if (elapsedMs >= NO_SPEECH_TIMEOUT_MS) {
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

                val durationMs = System.currentTimeMillis() - startTimeMs
                val userStopped = stopRequested.get()
                if (!speechDetected && !userStopped) {
                    emitMain { onError("No voice detected. Speak closer to mic and try again.") }
                    return@launch
                }
                if (totalSamples < sampleRate / 4) {
                    emitMain { onError("Audio too short. Tap orb and speak your command.") }
                    return@launch
                }

                val wavBytes = WavEncoder.encodePcm16Mono(captured, totalSamples, sampleRate)
                emitMain { onAudioCaptured(wavBytes, durationMs) }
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
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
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
        private const val CHUNK_SAMPLES = 1024 // ~64ms per read at 16kHz
        private const val NOISE_CALIBRATION_MS = 300L
        private const val MIN_SPEECH_MS = 350L
        private const val SILENCE_AUTO_STOP_MS = 1500L
        private const val NO_SPEECH_TIMEOUT_MS = 6500L
        private const val MAX_DURATION_SECONDS = 10
    }
}
