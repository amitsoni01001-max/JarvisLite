package com.jarvislite.app.voice

import com.jarvislite.app.model.NoiseCancellationLevel
import com.jarvislite.app.model.VoiceCaptureMode

/**
 * Pure-Kotlin stability, throttling, VAD calibration, and native-crash recovery policy for mic capture.
 * Kept free of Android framework imports so it is directly unit-testable offline and in JUnit.
 */
object MicStabilityPolicy {

    const val STAGE_DIRECT_AUDIO_INIT = "DirectAudioRecorder:init"
    const val STAGE_DIRECT_AUDIO_START = "DirectAudioRecorder:start"
    const val STAGE_SPEECH_RECOGNIZER = "SpeechRecognizer:start"

    const val RMS_EMIT_INTERVAL_MS = 85L
    const val SPEECH_RMS_EMIT_INTERVAL_MS = 120L
    const val VOICE_TOGGLE_DEBOUNCE_MS = 220L
    const val OVERLAY_IDLE_FRAME_MS = 100L
    const val OVERLAY_ACTIVE_FRAME_MS = 50L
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

    /**
     * Runs the 512-pt FFT spectral speech check only while hunting for onset in NC mode on loud chunks.
     */
    fun shouldRunSpeechFft(
        speechDetected: Boolean,
        level: NoiseCancellationLevel,
        rms: Float,
        onsetThreshold: Float
    ): Boolean = !speechDetected && level != NoiseCancellationLevel.OFF && rms >= onsetThreshold

    /**
     * Ignores rapid double-taps on Reactor/Orb mic triggers to prevent AudioFlinger start/stop thrash.
     */
    fun shouldDebounceVoiceToggle(
        nowMs: Long,
        lastToggleMs: Long,
        minDebounceMs: Long = VOICE_TOGGLE_DEBOUNCE_MS
    ): Boolean = lastToggleMs > 0L && (nowMs - lastToggleMs) in 0 until minDebounceMs

    /**
     * Filters high-frequency non-window-change accessibility churn from system UI, TTS, and keyboards.
     * Caller must still check SensitiveAppBlocklist before calling this helper.
     */
    fun shouldIgnoreTransientAccessibilityPackage(
        packageName: String?,
        isWindowStateChanged: Boolean
    ): Boolean {
        if (isWindowStateChanged || packageName.isNullOrBlank()) return false
        val pkg = packageName.lowercase()
        return pkg == "com.android.systemui" ||
            pkg == "com.google.android.tts" ||
            pkg.contains("inputmethod") ||
            pkg.contains("honeyboard")
    }

    /**
     * Returns 0ms (paused) when Jarvis's own foreground UI is visible and the HUD panel is collapsed,
     * eliminating SurfaceFlinger contention with the main Arc Reactor.
     */
    fun computeOverlayFrameIntervalMs(
        isUiVisible: Boolean,
        hudExpanded: Boolean,
        isReadyPhase: Boolean
    ): Long = when {
        isUiVisible && !hudExpanded -> 0L
        isReadyPhase -> OVERLAY_IDLE_FRAME_MS
        else -> OVERLAY_ACTIVE_FRAME_MS
    }

    /**
     * Capped exponential backoff so Auto-Listen recovers continuously without busy-looping
     * and never silently stops while the toggle shows Continuous ON.
     */
    fun computeAutoListenBackoffMs(consecutiveErrors: Int): Long = when {
        consecutiveErrors <= 1 -> 1_500L
        consecutiveErrors == 2 -> 3_000L
        consecutiveErrors == 3 -> 5_000L
        consecutiveErrors == 4 -> 8_000L
        else -> 12_000L
    }

    /**
     * Alternates between explicit Google Speech service (avoiding buggy com.google.android.as)
     * and system default SpeechRecognizer after a hard provider failure.
     */
    fun shouldUseExplicitGoogleRecognizerFirst(preferSystemDefault: Boolean): Boolean =
        !preferSystemDefault

    /**
     * Speech onset RMS threshold calibrated for raw AudioSource.MIC (2x–3x quieter than VOICE_RECOGNITION).
     */
    fun speechOnsetThreshold(ambientRms: Float, level: NoiseCancellationLevel): Float {
        val safeAmbient = ambientRms.coerceIn(0.005f, 0.12f)
        return when (level) {
            NoiseCancellationLevel.OFF ->
                maxOf(0.022f, safeAmbient * 1.50f + 0.008f).coerceAtMost(0.18f)
            NoiseCancellationLevel.STANDARD ->
                maxOf(0.026f, safeAmbient * 1.58f + 0.010f).coerceAtMost(0.20f)
            NoiseCancellationLevel.AGGRESSIVE ->
                maxOf(0.045f, safeAmbient * 1.85f + 0.016f).coerceAtMost(0.24f)
        }
    }

    /**
     * Speech sustain RMS threshold calibrated for raw AudioSource.MIC so natural pauses stay open.
     */
    fun speechSustainThreshold(ambientRms: Float, level: NoiseCancellationLevel): Float {
        val safeAmbient = ambientRms.coerceIn(0.005f, 0.12f)
        return when (level) {
            NoiseCancellationLevel.OFF ->
                maxOf(0.011f, safeAmbient * 1.12f + 0.004f).coerceAtMost(0.10f)
            NoiseCancellationLevel.STANDARD ->
                maxOf(0.013f, safeAmbient * 1.15f + 0.005f).coerceAtMost(0.11f)
            NoiseCancellationLevel.AGGRESSIVE ->
                maxOf(0.020f, safeAmbient * 1.25f + 0.007f).coerceAtMost(0.13f)
        }
    }
}
