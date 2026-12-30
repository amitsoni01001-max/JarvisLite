package com.jarvislite.app.model

/**
 * Actions supported by the JarvisLite v6.0 execution layer.
 */
enum class ActionType(val wireName: String) {
    OPEN_APP("open_app"),
    OPEN_CAMERA("open_camera"),
    PLAY_YOUTUBE("play_youtube"),
    MEDIA_CONTROL("media_control"),
    SET_TIMER("set_timer"),
    SET_ALARM("set_alarm"),
    ADJUST_VOLUME("adjust_volume"),
    TOGGLE_FLASHLIGHT("toggle_flashlight"),
    SEARCH_WEB("search_web"),
    NAVIGATE_MAPS("navigate_maps"),
    QUICK_NOTE("quick_note"),
    MAKE_CALL("make_call"),
    SEND_WHATSAPP("send_whatsapp"),
    OPEN_SETTINGS("open_settings"),
    DEVICE_STATUS("device_status"),
    SCREEN_CAST("screen_cast"),
    SCREEN_ACTION("screen_action"),
    NONE("none");

    companion object {
        fun fromWireName(raw: String): ActionType {
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull { it.wireName == normalized } ?: NONE
        }
    }
}

/**
 * Voice capture engine selection.
 * GEMINI_AUDIO bypasses buggy Android SpeechRecognizer and works reliably in the background.
 */
enum class VoiceCaptureMode(val id: String, val label: String) {
    AUTO("auto", "Auto (Gemini Audio + Android)"),
    GEMINI_AUDIO("gemini_audio", "Gemini Direct Audio (Best for Hindi/BG)"),
    ANDROID_SPEECH("android_speech", "Android SpeechRecognizer");

    companion object {
        fun fromId(id: String?): VoiceCaptureMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
        }
    }
}

/**
 * Structured action parsed from Gemini JSON or the instant LocalCommandParser.
 */
data class AssistantAction(
    val action: ActionType,
    val rawActionName: String,
    val target: String,
    val spokenReply: String,
    val rawJson: String,
    val transcript: String = "",
    val isLowConfidence: Boolean = false,
    val isSensitiveScreenTarget: Boolean = false
)

/**
 * Compact conversation turn kept for Gemini multi-turn context and UI display.
 */
data class ChatTurn(
    val userText: String,
    val assistantReply: String,
    val actionSummary: String,
    val timestamp: String
)

enum class LogLevel {
    INFO,
    SPEECH,
    LOCAL,
    API,
    JSON,
    SAFETY,
    EXEC,
    TTS,
    ERROR,
    KILL
}

data class DebugLogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String
)

enum class PipelineStageStatus {
    IDLE,
    RUNNING,
    SUCCESS,
    WARNING,
    ERROR
}

/**
 * Tracks all 4 stages required in the live debug console panel.
 */
data class PipelineStatus(
    val recognizedSpeech: String = "Waiting for command...",
    val speechStatus: PipelineStageStatus = PipelineStageStatus.IDLE,
    val apiStatus: String = "Idle",
    val apiStageStatus: PipelineStageStatus = PipelineStageStatus.IDLE,
    val parsedJson: String = "—",
    val jsonStatus: PipelineStageStatus = PipelineStageStatus.IDLE,
    val executionResult: String = "—",
    val executionStatus: PipelineStageStatus = PipelineStageStatus.IDLE
)

data class PendingConfirmation(
    val action: AssistantAction,
    val reason: String,
    val isStrictModePrompt: Boolean = false
)

sealed class ExecutionResult {
    data class Success(
        val message: String,
        val spokenOverride: String? = null
    ) : ExecutionResult()

    data class Blocked(val reason: String) : ExecutionResult()
    data class Error(val message: String) : ExecutionResult()
}

enum class SpeechLocaleOption(val tag: String, val label: String) {
    HINGLISH("hi-IN", "Hindi / Hinglish (hi-IN)"),
    ENGLISH_IN("en-IN", "English (en-IN)");

    companion object {
        fun fromTag(tag: String?): SpeechLocaleOption {
            return entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: HINGLISH
        }
    }
}

sealed class ApiTestResult {
    data object Idle : ApiTestResult()
    data object Testing : ApiTestResult()
    data class Success(
        val model: String,
        val latencyMs: Long,
        val reply: String
    ) : ApiTestResult()

    data class Failure(val errorMessage: String) : ApiTestResult()
}

/**
 * Compact UI element extracted from the active app's Accessibility tree for Gemini Vision grounding.
 * Coordinates are normalized to 0..1000 relative to full screen dimensions.
 */
data class ScreenElementInfo(
    val id: Int,
    val label: String,
    val classNameShort: String,
    val centerXNorm: Int,
    val centerYNorm: Int,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean
)

/**
 * Live Screen Cast snapshot combining structured UI nodes and an optional downscaled JPEG screenshot.
 */
data class ScreenSnapshot(
    val packageName: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val elements: List<ScreenElementInfo>,
    val screenshotJpeg: ByteArray? = null,
    val capturedAtMs: Long = 0L
) {
    fun toPromptContext(): String = buildString {
        append(
            "LIVE SCREEN CAST ACTIVE (app=$packageName, screen=${screenWidth}x${screenHeight}, " +
                "coords normalized 0..1000, screenshot=${if (screenshotJpeg != null) "attached" else "unavailable"}):\n"
        )
        elements.take(45).forEach { e ->
            val flags = buildString {
                if (e.clickable) append(",click")
                if (e.editable) append(",edit")
                if (e.scrollable) append(",scroll")
            }
            val cleanLabel = e.label.replace("\n", " ").replace("\"", "'").take(64)
            append("[#${e.id}] \"$cleanLabel\" (${e.classNameShort}$flags) @(${e.centerXNorm},${e.centerYNorm})\n")
        }
    }.trimEnd()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ScreenSnapshot) return false
        return packageName == other.packageName &&
            screenWidth == other.screenWidth &&
            screenHeight == other.screenHeight &&
            elements == other.elements &&
            capturedAtMs == other.capturedAtMs &&
            ((screenshotJpeg == null && other.screenshotJpeg == null) ||
                (screenshotJpeg != null && other.screenshotJpeg != null && screenshotJpeg.contentEquals(other.screenshotJpeg)))
    }

    override fun hashCode(): Int {
        var result = packageName.hashCode()
        result = 31 * result + screenWidth
        result = 31 * result + screenHeight
        result = 31 * result + elements.hashCode()
        result = 31 * result + (screenshotJpeg?.contentHashCode() ?: 0)
        result = 31 * result + capturedAtMs.hashCode()
        return result
    }
}

/**
 * Emitted whenever Accessibility executes a screen tap/click so the overlay can flash the Stark targeting reticle.
 */
data class TapVisualEvent(
    val xPx: Float,
    val yPx: Float,
    val label: String,
    val timestampMs: Long
)

/**
 * Gemini-style user-defined instruction ("Saved Rule") persisted locally and injected into Gemini prompts.
 */
data class CustomInstructionItem(
    val id: String,
    val text: String,
    val enabled: Boolean = true
)
