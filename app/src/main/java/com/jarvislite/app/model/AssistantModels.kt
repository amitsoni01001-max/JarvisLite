package com.jarvislite.app.model

/**
 * Actions supported by the JarvisLite execution layer.
 */
enum class ActionType(val wireName: String) {
    OPEN_APP("open_app"),
    SET_TIMER("set_timer"),
    ADJUST_VOLUME("adjust_volume"),
    TOGGLE_FLASHLIGHT("toggle_flashlight"),
    SEARCH_WEB("search_web"),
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
 * Structured action parsed from Gemini's strict JSON response.
 */
data class AssistantAction(
    val action: ActionType,
    val rawActionName: String,
    val target: String,
    val spokenReply: String,
    val rawJson: String
)

enum class LogLevel {
    INFO,
    SPEECH,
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
    val reason: String
)

sealed class ExecutionResult {
    data class Success(val message: String) : ExecutionResult()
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
