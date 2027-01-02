package com.jarvislite.app.ai

/**
 * Metadata for a curated Gemini API model preset exposed in Settings and Chat.
 */
data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val badge: String,
    val description: String
)

/**
 * Pure-Kotlin catalog and parameter guardrails for Google's latest Gemini 4, Helium,
 * and Gemini 3.x models on the `generateContent` REST endpoint.
 */
object GeminiModelCatalog {

    const val DEFAULT_MODEL_ID = "gemini-helium"

    val CURATED_MODELS: List<GeminiModelOption> = listOf(
        GeminiModelOption(
            id = "gemini-helium",
            displayName = "Gemini Helium",
            badge = "Best Default",
            description = "Fast frontier model · Free & Paid · Best all-rounder"
        ),
        GeminiModelOption(
            id = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            badge = "Agentic · Free",
            description = "Fast everyday agent & coding · Free & Paid"
        ),
        GeminiModelOption(
            id = "gemini-4-neon",
            displayName = "Gemini 4 Neon",
            badge = "Pro Fast",
            description = "Frontier intelligence · fast complex tasks"
        ),
        GeminiModelOption(
            id = "gemini-4-carbon",
            displayName = "Gemini 4 Carbon",
            badge = "Flagship",
            description = "Deepest reasoning for hardest multi-step tasks"
        ),
        GeminiModelOption(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            badge = "Fast Flash",
            description = "Balanced multimodal Flash model"
        ),
        GeminiModelOption(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            badge = "Fastest Lite",
            description = "Ultra-low latency & lowest cost"
        )
    )

    private val EXCLUDED_MODEL_MARKERS = listOf(
        "embedding",
        "tts",
        "image",
        "live",
        "transcribe",
        "lyria",
        "robotics",
        "decision",
        "aqa",
        "imagen",
        "veo",
        "omni"
    )

    /**
     * Gemini 4, Helium, 3.x, and 2.5 ignore or discourage custom temperature overrides.
     */
    fun shouldOmitTemperature(modelId: String): Boolean {
        val m = modelId.trim().removePrefix("models/").lowercase()
        return m.startsWith("gemini-4") ||
            m.startsWith("gemini-helium") ||
            m.startsWith("gemini-3") ||
            m.startsWith("gemini-2.5")
    }

    /**
     * Returns a valid `thinkingConfig.thinkingLevel` string for the given model family,
     * or `null` to omit `thinkingConfig` safely for unknown/legacy models.
     *
     * Guardrail: NEVER returns "minimal" for gemini-4-hydrogen, gemini-4-neon,
     * gemini-4-carbon, gemini-3.8-flash, or gemini-3.7-flash (returns HTTP 400).
     */
    fun thinkingLevelFor(
        modelId: String,
        isDetailedChat: Boolean = false,
        isTaskPlanning: Boolean = false
    ): String? {
        val m = modelId.trim().removePrefix("models/").lowercase()
        return when {
            m.startsWith("gemini-helium") -> {
                if (isTaskPlanning || isDetailedChat) "low" else "minimal"
            }
            m.startsWith("gemini-4-hydrogen") ||
                m.startsWith("gemini-4-neon") ||
                m.startsWith("gemini-4-carbon") -> {
                if (isTaskPlanning) "medium" else "low"
            }
            m.startsWith("gemini-3.5-flash-lite") ||
                m.startsWith("gemini-3.1-flash-lite") ||
                m.startsWith("gemini-3.6-flash") -> {
                if (isTaskPlanning || isDetailedChat) "low" else "minimal"
            }
            m.startsWith("gemini-3.8-flash") ||
                m.startsWith("gemini-3.7-flash") -> {
                "low"
            }
            else -> null
        }
    }

    /**
     * Gemini 4 & Helium count thinking + output tokens together against maxOutputTokens,
     * so give generous headroom for long chat answers and multi-step task plans.
     */
    fun maxOutputTokensFor(isDetailedChat: Boolean, isTaskPlanning: Boolean): Int {
        return if (isDetailedChat || isTaskPlanning) 8192 else 4096
    }

    /**
     * Filters live `/v1beta/models` results to usable general-purpose chat/multimodal Gemini models.
     */
    fun isSupportedChatModelId(id: String): Boolean {
        val clean = id.trim().removePrefix("models/").lowercase()
        if (!clean.startsWith("gemini-")) return false
        return EXCLUDED_MODEL_MARKERS.none { marker -> clean.contains(marker) }
    }
}
