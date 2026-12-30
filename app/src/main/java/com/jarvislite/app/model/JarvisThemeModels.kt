package com.jarvislite.app.model

import java.util.Locale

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
 * Core neural sphere color + surrounding atomic orbital rings color for a visual phase.
 */
data class PhaseColorPair(
    val coreArgb: Long,
    val orbitArgb: Long
)

/**
 * All 8 visually distinct live states displayed by the 3D Holographic Neural Core,
 * the Background Floating Mini Orb, Dynamic Island status pill, and Core Color Studio legend.
 */
enum class JarvisVisualPhase(
    val id: String,
    val shortChip: String,
    val labelEn: String,
    val labelHi: String,
    val detailHi: String
) {
    READY(
        id = "ready",
        shortChip = "READY",
        labelEn = "Ready",
        labelHi = "तैयार",
        detailHi = "Tap ya 'Hey Jarvis' bolein"
    ),
    LISTENING(
        id = "listening",
        shortChip = "LISTEN",
        labelEn = "Listening",
        labelHi = "सुन रहा हूँ",
        detailHi = "Aapki awaaz sun raha hoon"
    ),
    VOICE_UPLOAD(
        id = "voice_upload",
        shortChip = "VOICE",
        labelEn = "Voice AI",
        labelHi = "आवाज़ समझ रहा हूँ",
        detailHi = "Awaaz decode / samajh raha hoon"
    ),
    AI_THINKING(
        id = "ai_thinking",
        shortChip = "THINK",
        labelEn = "AI Thinking",
        labelHi = "AI सोच रहा है",
        detailHi = "Gemini brain plan bana raha hai"
    ),
    SCREEN_VISION(
        id = "screen_vision",
        shortChip = "VISION",
        labelEn = "Screen Scan",
        labelHi = "स्क्रीन देख रहा हूँ",
        detailHi = "Screen UI & screenshot padh raha hoon"
    ),
    EXECUTING(
        id = "executing",
        shortChip = "EXEC",
        labelEn = "Executing",
        labelHi = "काम कर रहा हूँ",
        detailHi = "Action / Multi-step chala raha hoon"
    ),
    SPEAKING(
        id = "speaking",
        shortChip = "SPEAK",
        labelEn = "Speaking",
        labelHi = "बोल रहा हूँ",
        detailHi = "Jawab bolkar suna raha hoon"
    ),
    SHIELD_ALERT(
        id = "shield_alert",
        shortChip = "SHIELD",
        labelEn = "Shield / Stopped",
        labelHi = "सुरक्षा / रुका",
        detailHi = "Banking/Payment shield, Stop ya Error"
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

data class JarvisSwatchOption(
    val name: String,
    val argb: Long
)

/**
 * 16 luminous holographic color swatches offered inside Core Design & Color Studio.
 */
val JARVIS_COLOR_SWATCHES: List<JarvisSwatchOption> = listOf(
    JarvisSwatchOption("Solar Gold", 0xFFFFB84DL),
    JarvisSwatchOption("Coral Red", 0xFFFF4D4DL),
    JarvisSwatchOption("Electric Emerald", 0xFF10F088L),
    JarvisSwatchOption("Aqua Mint", 0xFF5CFFE0L),
    JarvisSwatchOption("Electric Cyan", 0xFF00E5FFL),
    JarvisSwatchOption("Cobalt Blue", 0xFF3B82F6L),
    JarvisSwatchOption("Royal Violet", 0xFF9D4EDDL),
    JarvisSwatchOption("Neon Magenta", 0xFFE879F9L),
    JarvisSwatchOption("Plasma Teal", 0xFF00F5D4L),
    JarvisSwatchOption("Laser Gold", 0xFFFFD166L),
    JarvisSwatchOption("Blazing Orange", 0xFFFF7A00L),
    JarvisSwatchOption("Bright Amber", 0xFFFFD60AL),
    JarvisSwatchOption("Sky Pearl", 0xFF60A5FAL),
    JarvisSwatchOption("Crimson Alert", 0xFFFF2E43L),
    JarvisSwatchOption("Hot Rose", 0xFFFF8FA3L),
    JarvisSwatchOption("Pure Ice", 0xFFE2F8FFL)
)

/**
 * 1-tap theme presets for the 3D Holographic Neural Sphere & Orbital Rings.
 * CLASSIC_HOLOGRAM matches the user's attached golden-amber sphere + coral-red dual orbits in READY.
 */
enum class JarvisColorPreset(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val palette: Map<JarvisVisualPhase, PhaseColorPair>
) {
    CLASSIC_HOLOGRAM(
        id = "classic_hologram",
        displayName = "Classic Hologram",
        subtitle = "Gold sphere · Coral orbits",
        palette = mapOf(
            JarvisVisualPhase.READY to PhaseColorPair(0xFFFFB84DL, 0xFFFF4D4DL),
            JarvisVisualPhase.LISTENING to PhaseColorPair(0xFF10F088L, 0xFF5CFFE0L),
            JarvisVisualPhase.VOICE_UPLOAD to PhaseColorPair(0xFF00E5FFL, 0xFF3B82F6L),
            JarvisVisualPhase.AI_THINKING to PhaseColorPair(0xFF9D4EDDL, 0xFFE879F9L),
            JarvisVisualPhase.SCREEN_VISION to PhaseColorPair(0xFF00F5D4L, 0xFFFFD166L),
            JarvisVisualPhase.EXECUTING to PhaseColorPair(0xFFFF7A00L, 0xFFFFD60AL),
            JarvisVisualPhase.SPEAKING to PhaseColorPair(0xFF60A5FAL, 0xFFA5F3FCL),
            JarvisVisualPhase.SHIELD_ALERT to PhaseColorPair(0xFFFF2E43L, 0xFFFF8FA3L)
        )
    ),
    CYBER_ICE(
        id = "cyber_ice",
        displayName = "Cyber Ice",
        subtitle = "Cyan sphere · Gold orbits",
        palette = mapOf(
            JarvisVisualPhase.READY to PhaseColorPair(0xFF00E5FFL, 0xFFFFD166L),
            JarvisVisualPhase.LISTENING to PhaseColorPair(0xFF10F088L, 0xFF00F5D4L),
            JarvisVisualPhase.VOICE_UPLOAD to PhaseColorPair(0xFF3B82F6L, 0xFF5CFFE0L),
            JarvisVisualPhase.AI_THINKING to PhaseColorPair(0xFF9D4EDDL, 0xFF00E5FFL),
            JarvisVisualPhase.SCREEN_VISION to PhaseColorPair(0xFF5CFFE0L, 0xFFFFB84DL),
            JarvisVisualPhase.EXECUTING to PhaseColorPair(0xFFFF7A00L, 0xFF00E5FFL),
            JarvisVisualPhase.SPEAKING to PhaseColorPair(0xFFE879F9L, 0xFFE2F8FFL),
            JarvisVisualPhase.SHIELD_ALERT to PhaseColorPair(0xFFFF2E43L, 0xFFFF8FA3L)
        )
    ),
    CRIMSON_PULSE(
        id = "crimson_pulse",
        displayName = "Crimson Pulse",
        subtitle = "Coral sphere · Gold orbits",
        palette = mapOf(
            JarvisVisualPhase.READY to PhaseColorPair(0xFFFF4D4DL, 0xFFFFB84DL),
            JarvisVisualPhase.LISTENING to PhaseColorPair(0xFF10F088L, 0xFFFFD166L),
            JarvisVisualPhase.VOICE_UPLOAD to PhaseColorPair(0xFF00E5FFL, 0xFFFF8FA3L),
            JarvisVisualPhase.AI_THINKING to PhaseColorPair(0xFFE879F9L, 0xFF9D4EDDL),
            JarvisVisualPhase.SCREEN_VISION to PhaseColorPair(0xFF00F5D4L, 0xFFFF7A00L),
            JarvisVisualPhase.EXECUTING to PhaseColorPair(0xFFFFD60AL, 0xFFFF4D4DL),
            JarvisVisualPhase.SPEAKING to PhaseColorPair(0xFF60A5FAL, 0xFFFF8FA3L),
            JarvisVisualPhase.SHIELD_ALERT to PhaseColorPair(0xFFFF2E43L, 0xFFE2F8FFL)
        )
    ),
    EMERALD_MATRIX(
        id = "emerald_matrix",
        displayName = "Emerald Matrix",
        subtitle = "Emerald sphere · Gold orbits",
        palette = mapOf(
            JarvisVisualPhase.READY to PhaseColorPair(0xFF10F088L, 0xFFFFD166L),
            JarvisVisualPhase.LISTENING to PhaseColorPair(0xFF5CFFE0L, 0xFF10F088L),
            JarvisVisualPhase.VOICE_UPLOAD to PhaseColorPair(0xFF00E5FFL, 0xFF3B82F6L),
            JarvisVisualPhase.AI_THINKING to PhaseColorPair(0xFF9D4EDDL, 0xFF00F5D4L),
            JarvisVisualPhase.SCREEN_VISION to PhaseColorPair(0xFFFFD60AL, 0xFF00F5D4L),
            JarvisVisualPhase.EXECUTING to PhaseColorPair(0xFFFF7A00L, 0xFFFFB84DL),
            JarvisVisualPhase.SPEAKING to PhaseColorPair(0xFF60A5FAL, 0xFF5CFFE0L),
            JarvisVisualPhase.SHIELD_ALERT to PhaseColorPair(0xFFFF2E43L, 0xFFFF8FA3L)
        )
    ),
    AURORA_PRISM(
        id = "aurora_prism",
        displayName = "Aurora Prism",
        subtitle = "Violet sphere · Cyan orbits",
        palette = mapOf(
            JarvisVisualPhase.READY to PhaseColorPair(0xFF9D4EDDL, 0xFF00E5FFL),
            JarvisVisualPhase.LISTENING to PhaseColorPair(0xFF10F088L, 0xFFE879F9L),
            JarvisVisualPhase.VOICE_UPLOAD to PhaseColorPair(0xFF3B82F6L, 0xFF00F5D4L),
            JarvisVisualPhase.AI_THINKING to PhaseColorPair(0xFFE879F9L, 0xFFFFD166L),
            JarvisVisualPhase.SCREEN_VISION to PhaseColorPair(0xFF00F5D4L, 0xFF9D4EDDL),
            JarvisVisualPhase.EXECUTING to PhaseColorPair(0xFFFF7A00L, 0xFFE879F9L),
            JarvisVisualPhase.SPEAKING to PhaseColorPair(0xFF60A5FAL, 0xFFE2F8FFL),
            JarvisVisualPhase.SHIELD_ALERT to PhaseColorPair(0xFFFF2E43L, 0xFFFF8FA3L)
        )
    );

    companion object {
        fun fromId(id: String?): JarvisColorPreset {
            return entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: CLASSIC_HOLOGRAM
        }
    }
}

/**
 * Persisted preset + per-phase Core/Orbit custom overrides.
 */
data class JarvisCoreColorConfig(
    val preset: JarvisColorPreset = JarvisColorPreset.CLASSIC_HOLOGRAM,
    val customOverrides: Map<JarvisVisualPhase, PhaseColorPair> = emptyMap()
) {
    fun colorsFor(phase: JarvisVisualPhase): PhaseColorPair {
        return customOverrides[phase]
            ?: preset.palette[phase]
            ?: PhaseColorPair(0xFFFFB84DL, 0xFFFF4D4DL)
    }

    fun withPreset(newPreset: JarvisColorPreset): JarvisCoreColorConfig {
        return JarvisCoreColorConfig(preset = newPreset, customOverrides = emptyMap())
    }

    fun withPhaseCoreColor(phase: JarvisVisualPhase, coreArgb: Long): JarvisCoreColorConfig {
        val current = colorsFor(phase)
        val updated = PhaseColorPair(coreArgb = coreArgb and 0xFFFFFFFFL, orbitArgb = current.orbitArgb)
        return copy(customOverrides = customOverrides + (phase to updated))
    }

    fun withPhaseOrbitColor(phase: JarvisVisualPhase, orbitArgb: Long): JarvisCoreColorConfig {
        val current = colorsFor(phase)
        val updated = PhaseColorPair(coreArgb = current.coreArgb, orbitArgb = orbitArgb and 0xFFFFFFFFL)
        return copy(customOverrides = customOverrides + (phase to updated))
    }

    fun isCustomizedFor(phase: JarvisVisualPhase): Boolean {
        val override = customOverrides[phase] ?: return false
        val base = preset.palette[phase] ?: return true
        return override != base
    }

    fun hasAnyCustomOverrides(): Boolean = customOverrides.any { (phase, pair) ->
        preset.palette[phase] != pair
    }

    fun serialize(): String {
        val parts = mutableListOf("v1", "preset=${preset.id}")
        for (phase in JarvisVisualPhase.entries) {
            val pair = customOverrides[phase] ?: continue
            val cHex = String.format(Locale.US, "%08X", pair.coreArgb and 0xFFFFFFFFL)
            val oHex = String.format(Locale.US, "%08X", pair.orbitArgb and 0xFFFFFFFFL)
            parts.add("${phase.id}=$cHex:$oHex")
        }
        return parts.joinToString("|")
    }

    companion object {
        fun deserialize(raw: String?): JarvisCoreColorConfig {
            if (raw.isNullOrBlank()) return JarvisCoreColorConfig()
            val tokens = raw.split("|")
            var preset = JarvisColorPreset.CLASSIC_HOLOGRAM
            val overrides = linkedMapOf<JarvisVisualPhase, PhaseColorPair>()
            for (token in tokens) {
                val trimmed = token.trim()
                val eq = trimmed.indexOf('=')
                if (eq <= 0 || eq >= trimmed.lastIndex) continue
                val key = trimmed.substring(0, eq).trim()
                val value = trimmed.substring(eq + 1).trim()
                if (key.equals("preset", ignoreCase = true)) {
                    preset = JarvisColorPreset.fromId(value)
                } else {
                    val phase = JarvisVisualPhase.fromId(key) ?: continue
                    val pairTokens = value.split(":")
                    if (pairTokens.size != 2) continue
                    val core = pairTokens[0].trim().toLongOrNull(16) ?: continue
                    val orbit = pairTokens[1].trim().toLongOrNull(16) ?: continue
                    overrides[phase] = PhaseColorPair(
                        coreArgb = (core and 0xFFFFFFFFL),
                        orbitArgb = (orbit and 0xFFFFFFFFL)
                    )
                }
            }
            return JarvisCoreColorConfig(preset = preset, customOverrides = overrides)
        }
    }
}

/**
 * Computes a smooth twinkling multiplier strictly in [0.45, 1.0] so Compose Color.copy(alpha = ...)
 * can never receive a negative value on any frame or dust phase.
 */
fun computeSafeStardustTwinkle(synapseWave: Float, dustPhase: Float): Float {
    val wave01 = kotlin.math.sin(synapseWave * kotlin.math.PI.toFloat() * 2f + dustPhase) * 0.5f + 0.5f
    return (0.45f + 0.55f * wave01).coerceIn(0.15f, 1f)
}
