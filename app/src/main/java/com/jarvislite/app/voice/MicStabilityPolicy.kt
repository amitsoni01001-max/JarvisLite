package com.jarvislite.app.voice

import com.jarvislite.app.model.VoiceCaptureMode

/**
 * Pure-Kotlin stability, throttling, and native-crash recovery policy for microphone capture.
 * Kept free of Android framework imports so it is directly unit-testable offline and in JUnit.
 */
object MicStabilityPolicy {

    const val STAGE_DIRECT_AUDIO_INIT = "DirectAudioRecorder:init"
    const val STAGE_DIRECT_AUDIO_START = "DirectAudioRecorder:start"
    const val STAGE_SPEECH_RECOGNIZER = "SpeechRecognizer:start"

    const val RMS_EMIT_INTERVAL_MS = 85L
    const val SAFE_MAX_RECORDING_SECONDS = 35

    const val SOURCE_DEFAULT = 0 // MediaRecorder.AudioSource.DEFAULT
    const val SOURCE_MIC = 1 // MediaRecorder.AudioSource.MIC
    const val SOURCE_VOICE_RECOGNITION = 6 // MediaRecorder.AudioSource.VOICE_RECOGNITION

    /**
     * OEM-safe AudioSource priority order. Never uses VOICE_COMMUNICATION (7),
     * which activates vendor HAL VoIP preprocessing prone to native SIGABRT/SIGSEGV on Android 12–15.
     */
    fun preferredAudioSourceIds(): List<Int> = listOf(
        SOURCE_MIC,
        SOURCE_VOICE_RECOGNITION,
        SOURCE_DEFAULT
    )

    data class MicRecoveryDecision(
        val fallbackMode: VoiceCaptureMode?,
        val suggestGoogleMicPopup: Boolean,
        val userNotice: String
    )

    fun decideRecoveryAfterNativeCrash(
        currentMode: VoiceCaptureMode,
        crashedStage: String
    ): MicRecoveryDecision {
        return when {
            crashedStage.startsWith("DirectAudioRecorder") -> MicRecoveryDecision(
                fallbackMode = VoiceCaptureMode.ANDROID_SPEECH,
                suggestGoogleMicPopup = false,
                userNotice = "Direct Audio native mic issue detected on this device ($crashedStage). Auto-switched to Safe Android Speech mode."
            )
            crashedStage.startsWith("SpeechRecognizer") -> MicRecoveryDecision(
                fallbackMode = null,
                suggestGoogleMicPopup = true,
                userNotice = "Android Speech service crashed ($crashedStage). Use Google Mic button or Direct Audio."
            )
            else -> MicRecoveryDecision(
                fallbackMode = if (currentMode != VoiceCaptureMode.ANDROID_SPEECH) {
                    VoiceCaptureMode.ANDROID_SPEECH
                } else {
                    null
                },
                suggestGoogleMicPopup = true,
                userNotice = "Previous mic session ended unexpectedly ($crashedStage). Safe mic protection active."
            )
        }
    }

    fun shouldEmitRms(
        nowMs: Long,
        lastEmitMs: Long,
        minIntervalMs: Long = RMS_EMIT_INTERVAL_MS
    ): Boolean = lastEmitMs <= 0L || (nowMs - lastEmitMs) >= minIntervalMs
}
