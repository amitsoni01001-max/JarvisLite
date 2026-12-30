package com.jarvislite.app.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fine-grained live processing stage tracked by JarvisEngine so the user can tell
 * at a glance whether Jarvis is decoding audio, scanning the screen, thinking with Gemini,
 * or actively executing device/multi-step actions.
 */
enum class JarvisProcessingStage {
    NONE,
    AUDIO_DECODING,
    SCREEN_SCANNING,
    AI_THINKING,
    EXECUTING_ACTION
}

/**
 * Primary plasma core color + bright secondary highlight accent color for a visual phase.
 */
data class PhaseColorPair(
    val coreArgb: Long,
    val accentArgb: Long
)

/**
 * All 8 visually distinct live states displayed by the Electric Arc Plasma HUD Core,
 * the Background Floating Mini Orb, and Dynamic Island status pill.
 * Fixed, high-contrast basic colors chosen for instant recognition without customization.
 */
enum class JarvisVisualPhase(
    val id: String,
    val shortChip: String,
    val labelEn: String,
    val labelHi: String,
    val detailHi: String,
    val colorNameEn: String,
    val colorNameHi: String,
    val colors: PhaseColorPair
) {
    READY(
        id = "ready",
        shortChip = "READY",
        labelEn = "Ready",
        labelHi = "तैयार",
        detailHi = "Tap ya 'Hey Jarvis' bolein",
        colorNameEn = "Electric Cyan",
        colorNameHi = "आसमानी (Cyan)",
        colors = PhaseColorPair(0xFF00E5FFL, 0xFF7CF7FFL)
    ),
    LISTENING(
        id = "listening",
        shortChip = "LISTEN",
        labelEn = "Listening",
        labelHi = "सुन रहा हूँ",
        detailHi = "Aapki awaaz sun raha hoon",
        colorNameEn = "Emerald Green",
        colorNameHi = "हरा (Green)",
        colors = PhaseColorPair(0xFF00F078L, 0xFF7CFFB2L)
    ),
    VOICE_UPLOAD(
        id = "voice_upload",
        shortChip = "VOICE",
        labelEn = "Voice AI",
        labelHi = "आवाज़ समझ रहा हूँ",
        detailHi = "Awaaz decode / samajh raha hoon",
        colorNameEn = "Cobalt Blue",
        colorNameHi = "नीला (Blue)",
        colors = PhaseColorPair(0xFF2E86FFL, 0xFF8CC5FFL)
    ),
    AI_THINKING(
        id = "ai_thinking",
        shortChip = "THINK",
        labelEn = "AI Thinking",
        labelHi = "AI सोच रहा है",
        detailHi = "Gemini brain plan bana raha hai",
        colorNameEn = "Neon Purple",
        colorNameHi = "बैंगनी (Purple)",
        colors = PhaseColorPair(0xFFA855F7L, 0xFFE0A3FFL)
    ),
    SCREEN_VISION(
        id = "screen_vision",
        shortChip = "VISION",
        labelEn = "Screen Scan",
        labelHi = "स्क्रीन देख रहा हूँ",
        detailHi = "Screen UI & screenshot padh raha hoon",
        colorNameEn = "Solar Yellow",
        colorNameHi = "पीला (Yellow)",
        colors = PhaseColorPair(0xFFFFD60AL, 0xFFFFF08AL)
    ),
    EXECUTING(
        id = "executing",
        shortChip = "EXEC",
        labelEn = "Executing",
        labelHi = "काम कर रहा हूँ",
        detailHi = "Action / Multi-step chala raha hoon",
        colorNameEn = "Blazing Orange",
        colorNameHi = "नारंगी (Orange)",
        colors = PhaseColorPair(0xFFFF7A00L, 0xFFFFB866L)
    ),
    SPEAKING(
        id = "speaking",
        shortChip = "SPEAK",
        labelEn = "Speaking",
        labelHi = "बोल रहा हूँ",
        detailHi = "Jawab bolkar suna raha hoon",
        colorNameEn = "Rose Pink",
        colorNameHi = "गुलाबी (Pink)",
        colors = PhaseColorPair(0xFFFF4DA6L, 0xFFFFA6D6L)
    ),
    SHIELD_ALERT(
        id = "shield_alert",
        shortChip = "SHIELD",
        labelEn = "Shield / Stopped",
        labelHi = "सुरक्षा / रुका",
        detailHi = "Banking/Payment shield, Stop ya Error",
        colorNameEn = "Alert Red",
        colorNameHi = "लाल (Red)",
        colors = PhaseColorPair(0xFFFF2A3BL, 0xFFFF808BL)
    );

    companion object {
        fun fromId(id: String?): JarvisVisualPhase? {
            if (id.isNullOrBlank()) return null
            return entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
        }

        fun resolve(
            sensitiveAppActive: Boolean,
            isStopped: Boolean,
            hasOverlayError: Boolean = false,
            isListening: Boolean,
            isHearingSpeech: Boolean = false,
            processingStage: JarvisProcessingStage = JarvisProcessingStage.NONE,
            isProcessing: Boolean = false,
            isMultiStepRunning: Boolean = false,
            isSpeaking: Boolean = false
        ): JarvisVisualPhase {
            return when {
                sensitiveAppActive || isStopped || hasOverlayError -> SHIELD_ALERT
                isListening || isHearingSpeech -> LISTENING
                isMultiStepRunning || processingStage == JarvisProcessingStage.EXECUTING_ACTION -> EXECUTING
                processingStage == JarvisProcessingStage.SCREEN_SCANNING -> SCREEN_VISION
                processingStage == JarvisProcessingStage.AUDIO_DECODING -> VOICE_UPLOAD
                processingStage == JarvisProcessingStage.AI_THINKING || isProcessing -> AI_THINKING
                isSpeaking -> SPEAKING
                else -> READY
            }
        }
    }
}

/**
 * Computes a smooth energy pulse multiplier strictly in [0.55, 1.0] so Compose
 * Color.copy(alpha = ...) can never receive a negative or out-of-range value.
 */
fun computeSafeArcEnergyPulse(pulseWave01: Float, seed: Float): Float {
    val wave01 = sin(pulseWave01 * PI.toFloat() * 2f + seed) * 0.5f + 0.5f
    return (0.55f + 0.45f * wave01).coerceIn(0.55f, 1f)
}

/**
 * Computes a seamless, endpoint-pinned jagged lateral offset for electric lightning bolts.
 * Integer multipliers on animRad ensure continuous 0..2*PI looping with zero jump.
 */
fun computeLightningLateralOffset(
    segmentFrac: Float,
    boltIndex: Int,
    segIndex: Int,
    animRad: Float,
    amplitude: Float
): Float {
    if (amplitude <= 0f) return 0f
    val f = segmentFrac.coerceIn(0f, 1f)
    if (f <= 0.01f || f >= 0.99f) return 0f
    val envelope = sin(f * PI.toFloat()).coerceIn(0f, 1f)
    val b = boltIndex.toFloat()
    val s = segIndex.toFloat()
    val raw =
        sin(s * 2.65f + b * 1.91f + animRad * 2.0f) * 0.48f +
            cos(s * 5.40f - b * 2.73f - animRad * 3.0f) * 0.34f +
            sin(s * 9.20f + b * 4.17f + animRad * 5.0f) * 0.18f
    return raw.coerceIn(-1f, 1f) * envelope * amplitude
}
