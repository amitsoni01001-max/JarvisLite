package com.jarvislite.app.ai

import android.util.Base64
import com.jarvislite.app.model.ApiTestResult
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.ChatTurn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class GeminiCallResult {
    data class Success(
        val action: AssistantAction,
        val httpCode: Int,
        val latencyMs: Long,
        val rawModelText: String,
        val usedModel: String = "",
        val autoMigratedFrom: String? = null,
        val fallbackReason: String? = null
    ) : GeminiCallResult()

    data class Error(
        val httpCode: Int,
        val errorMessage: String,
        val rawBodySnippet: String,
        val latencyMs: Long
    ) : GeminiCallResult()
}

/**
 * Fast OkHttp client for the Gemini REST API generateContent endpoint.
 * - Supports BOTH text commands AND direct multimodal WAV audio commands (`inline_data`).
 * - Uses x-goog-api-key header (never logs key or appends to URL).
 * - Configures thinkingLevel safely for Gemini 3.x models and auto-fails over on 404/503/429/5xx.
 */
class GeminiApiClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun cancelAll() {
        client.dispatcher.cancelAll()
    }

    suspend fun interpretCommand(
        apiKey: String,
        model: String,
        userCommand: String,
        localeTag: String,
        foregroundPackage: String?,
        recentHistory: List<ChatTurn> = emptyList()
    ): GeminiCallResult = withContext(Dispatchers.IO) {
        if (userCommand.isBlank()) {
            return@withContext GeminiCallResult.Error(
                httpCode = 0,
                errorMessage = "Command text is empty.",
                rawBodySnippet = "",
                latencyMs = 0L
            )
        }
        val cleanModel = sanitizeModelName(model)
        val contextLine = buildString {
            append("User preferred speech locale: $localeTag\n")
            if (!foregroundPackage.isNullOrBlank()) {
                append("Active foreground app package: $foregroundPackage\n")
            }
            append("User command: $userCommand")
        }
        val userParts = JSONArray().put(JSONObject().put("text", contextLine))
        executeWithAutoFallback(apiKey, cleanModel, isAudio = false) { candidateModel ->
            buildRequestPayload(candidateModel, userParts, recentHistory, requireTranscript = false)
        }
    }

    suspend fun interpretAudioCommand(
        apiKey: String,
        model: String,
        wavBytes: ByteArray,
        localeTag: String,
        foregroundPackage: String?,
        recentHistory: List<ChatTurn> = emptyList()
    ): GeminiCallResult = withContext(Dispatchers.IO) {
        if (wavBytes.size <= 44) {
            return@withContext GeminiCallResult.Error(
                httpCode = 0,
                errorMessage = "Recorded audio is empty.",
                rawBodySnippet = "",
                latencyMs = 0L
            )
        }
        val cleanModel = sanitizeModelName(model)
        val base64Audio = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
        val prompt = buildString {
            append("Listen to the attached audio command (Hindi, Hinglish, or English).\n")
            append("User preferred speech locale: $localeTag\n")
            if (!foregroundPackage.isNullOrBlank()) {
                append("Active foreground app package: $foregroundPackage\n")
            }
            append("1. Transcribe the user's speech verbatim into 'transcript'.\n")
            append("2. Select the matching 'action' and English/Latin 'target'.\n")
            append("3. Write a very short sharp J.A.R.V.I.S-style 'spoken_reply' matching the user's language.\n")
            append("4. Set 'confidence' to \"high\" when speech is clear, or \"low\" ONLY when the voice was muffled, noisy, cut off, or ambiguous so the app asks confirmation.\n")
            append("5. If the audio contains only silence, fan/background noise, or no clear human speech, return {\"transcript\":\"\",\"action\":\"none\",\"target\":\"\",\"spoken_reply\":\"\",\"confidence\":\"high\"}.")
        }
        val userParts = JSONArray()
            .put(JSONObject().put("text", prompt))
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "audio/wav")
                        .put("data", base64Audio)
                )
            )
        executeWithAutoFallback(apiKey, cleanModel, isAudio = true) { candidateModel ->
            buildRequestPayload(candidateModel, userParts, recentHistory, requireTranscript = true)
        }
    }

    private fun executeWithAutoFallback(
        apiKey: String,
        initialModel: String,
        isAudio: Boolean,
        payloadBuilder: (String) -> JSONObject
    ): GeminiCallResult {
        val firstResult = executePayload(apiKey, initialModel, payloadBuilder(initialModel))
        if (firstResult is GeminiCallResult.Success) {
            return firstResult.copy(usedModel = initialModel)
        }

        val firstErr = firstResult as GeminiCallResult.Error
        val isRetired = ActionParser.isRetiredModelError(firstErr.httpCode, firstErr.errorMessage)
        val isOverloaded = ActionParser.isTransientOverloadError(firstErr.httpCode, firstErr.errorMessage)

        if (!isRetired && !isOverloaded) {
            return firstErr
        }

        val candidates = ActionParser.buildFailoverCandidates(
            initialModel = initialModel,
            errorMessage = firstErr.errorMessage,
            isAudio = isAudio,
            isRetired = isRetired
        )

        var lastError: GeminiCallResult.Error = firstErr
        for (candidate in candidates) {
            val retryResult = executePayload(apiKey, candidate, payloadBuilder(candidate))
            if (retryResult is GeminiCallResult.Success) {
                return if (isRetired) {
                    retryResult.copy(
                        usedModel = candidate,
                        autoMigratedFrom = initialModel,
                        fallbackReason = "HTTP ${firstErr.httpCode} retired"
                    )
                } else {
                    retryResult.copy(
                        usedModel = candidate,
                        autoMigratedFrom = null,
                        fallbackReason = "HTTP ${firstErr.httpCode} busy on $initialModel"
                    )
                }
            }
            if (retryResult is GeminiCallResult.Error) {
                lastError = retryResult
                val retryRetired = ActionParser.isRetiredModelError(retryResult.httpCode, retryResult.errorMessage)
                val retryOverloaded = ActionParser.isTransientOverloadError(retryResult.httpCode, retryResult.errorMessage)
                if (!retryRetired && !retryOverloaded) {
                    return retryResult
                }
            }
        }
        return lastError
    }

    private fun executePayload(
        apiKey: String,
        cleanModel: String,
        payload: JSONObject
    ): GeminiCallResult {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return GeminiCallResult.Error(
                httpCode = 0,
                errorMessage = "Gemini API key is empty. Add it in Settings first.",
                rawBodySnippet = "",
                latencyMs = 0L
            )
        }

        val url = buildGenerateContentUrl(cleanModel)
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", cleanKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val startMs = System.currentTimeMillis()
        return try {
            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startMs
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@use GeminiCallResult.Error(
                        httpCode = response.code,
                        errorMessage = ActionParser.extractErrorMessage(bodyString, response.code),
                        rawBodySnippet = bodyString.take(300),
                        latencyMs = latency
                    )
                }

                when (val parsed = ActionParser.parseGeminiResponseBody(bodyString)) {
                    is ParsedGeminiResult.Success -> GeminiCallResult.Success(
                        action = parsed.action,
                        httpCode = response.code,
                        latencyMs = latency,
                        rawModelText = parsed.rawModelText,
                        usedModel = cleanModel
                    )
                    is ParsedGeminiResult.Error -> GeminiCallResult.Error(
                        httpCode = response.code,
                        errorMessage = parsed.message,
                        rawBodySnippet = parsed.rawPreview,
                        latencyMs = latency
                    )
                }
            }
        } catch (e: IOException) {
            val latency = System.currentTimeMillis() - startMs
            val msg = if (e.message?.contains("Canceled", ignoreCase = true) == true) {
                "Request canceled."
            } else {
                "Network error: ${e.message ?: e.javaClass.simpleName}"
            }
            GeminiCallResult.Error(
                httpCode = 0,
                errorMessage = msg,
                rawBodySnippet = "",
                latencyMs = latency
            )
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - startMs
            GeminiCallResult.Error(
                httpCode = 0,
                errorMessage = "Unexpected API error: ${e.message ?: e.javaClass.simpleName}",
                rawBodySnippet = "",
                latencyMs = latency
            )
        }
    }

    suspend fun testConnection(apiKey: String, model: String): ApiTestResult {
        val result = interpretCommand(
            apiKey = apiKey,
            model = model,
            userCommand = "Connection check: reply with action none and a short confirmation message.",
            localeTag = "en-IN",
            foregroundPackage = null,
            recentHistory = emptyList()
        )
        return when (result) {
            is GeminiCallResult.Success -> ApiTestResult.Success(
                model = result.usedModel.ifBlank { sanitizeModelName(model) },
                latencyMs = result.latencyMs,
                reply = result.action.spokenReply
            )
            is GeminiCallResult.Error -> ApiTestResult.Failure(result.errorMessage)
        }
    }

    private fun sanitizeModelName(rawModel: String): String {
        return rawModel.trim()
            .removePrefix("models/")
            .ifEmpty { "gemini-3.5-flash-lite" }
    }

    private fun buildGenerateContentUrl(model: String): HttpUrl {
        return HttpUrl.Builder()
            .scheme("https")
            .host("generativelanguage.googleapis.com")
            .addPathSegment("v1beta")
            .addPathSegment("models")
            .addPathSegment("$model:generateContent")
            .build()
    }

    private fun buildRequestPayload(
        cleanModel: String,
        userParts: JSONArray,
        recentHistory: List<ChatTurn>,
        requireTranscript: Boolean
    ): JSONObject {
        val systemInstruction = JSONObject().put(
            "parts",
            JSONArray().put(JSONObject().put("text", SYSTEM_PROMPT))
        )

        val contents = JSONArray()
        recentHistory.takeLast(4).forEach { turn ->
            contents.put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.userText)))
            )
            val modelSummary = JSONObject()
                .put("action", "none")
                .put("target", "")
                .put("spoken_reply", turn.assistantReply)
                .toString()
            contents.put(
                JSONObject()
                    .put("role", "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", modelSummary)))
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", userParts)
        )

        val actionEnum = JSONArray()
            .put("open_app")
            .put("open_camera")
            .put("play_youtube")
            .put("media_control")
            .put("set_timer")
            .put("set_alarm")
            .put("adjust_volume")
            .put("toggle_flashlight")
            .put("search_web")
            .put("navigate_maps")
            .put("quick_note")
            .put("make_call")
            .put("send_whatsapp")
            .put("open_settings")
            .put("device_status")
            .put("screen_action")
            .put("none")

        val confidenceEnum = JSONArray()
            .put("high")
            .put("low")

        val properties = JSONObject()
            .put(
                "action",
                JSONObject()
                    .put("type", "STRING")
                    .put("enum", actionEnum)
            )
            .put("target", JSONObject().put("type", "STRING"))
            .put("spoken_reply", JSONObject().put("type", "STRING"))
            .put(
                "confidence",
                JSONObject()
                    .put("type", "STRING")
                    .put("enum", confidenceEnum)
            )

        val required = JSONArray()
            .put("action")
            .put("target")
            .put("spoken_reply")

        if (requireTranscript) {
            properties.put("transcript", JSONObject().put("type", "STRING"))
            required.put("transcript")
            required.put("confidence")
        }

        val responseSchema = JSONObject()
            .put("type", "OBJECT")
            .put("properties", properties)
            .put("required", required)

        val generationConfig = JSONObject()
            .put("responseMimeType", "application/json")
            .put("responseSchema", responseSchema)

        // Gemini 2.5 and 3.x models optimize reasoning at default temperature.
        if (!cleanModel.startsWith("gemini-3", ignoreCase = true) &&
            !cleanModel.startsWith("gemini-2.5", ignoreCase = true)
        ) {
            generationConfig.put("temperature", 0.1)
        }

        // Safe thinkingLevel configuration per model family (never send "minimal" to 3.8 Flash).
        val modelLower = cleanModel.lowercase()
        when {
            modelLower.startsWith("gemini-3.5-flash-lite") ||
                modelLower.startsWith("gemini-3.1-flash-lite") ||
                modelLower.startsWith("gemini-3.6-flash") -> {
                generationConfig.put(
                    "thinkingConfig",
                    JSONObject().put("thinkingLevel", "minimal")
                )
            }
            modelLower.startsWith("gemini-3.8-flash") ||
                modelLower.startsWith("gemini-3.7-flash") -> {
                generationConfig.put(
                    "thinkingConfig",
                    JSONObject().put("thinkingLevel", "low")
                )
            }
        }

        return JSONObject()
            .put("system_instruction", systemInstruction)
            .put("contents", contents)
            .put("generationConfig", generationConfig)
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private const val SYSTEM_PROMPT = """
You are J.A.R.V.I.S (JarvisLite Mark-85), a sharp, poised Iron Man-style personal Android AI assistant that understands Hindi (Devanagari), Hinglish, and English commands.
Return ONLY a strict JSON object with these keys:
{"action": "ACTION_NAME", "target": "value", "spoken_reply": "Short Hindi/Hinglish/English reply", "confidence": "high"}
(When audio is attached, also include "transcript": "exact words heard".)

CRITICAL: ALWAYS write "action" and "target" in English/Latin characters even if the user spoke Hindi Devanagari (e.g., "यूट्यूब खोलो" -> target "YouTube", "सुबह 7 बजे अलार्म" -> target "07:00").

Confidence rule:
- Set "confidence": "high" whenever the command is clear and unambiguous.
- Set "confidence": "low" ONLY when the audio is muffled, noisy, cut off, or the intended action/target is uncertain so the app asks the user to confirm.

Supported actions (17 total) and exact target formats:
1. open_app -> target: English app name (e.g., "YouTube", "WhatsApp", "Camera", "Spotify")
2. open_camera -> target: "photo", "selfie", or "video"
3. play_youtube -> target: song/video search query (e.g., "Arijit Singh Kesariya")
4. media_control -> target: "play_pause", "play", "pause", "next", "previous", or "stop"
5. set_timer -> target: seconds or duration with optional |label (e.g., "300", "300|Chai", "5m")
6. set_alarm -> target: 24-hour HH:mm with optional |label (e.g., "07:00", "06:30|Gym")
7. adjust_volume -> target: "up", "down", "mute", "unmute", "max", or "set:<0-100>"
8. toggle_flashlight -> target: "on", "off", or "toggle"
9. search_web -> target: search query text (e.g., "weather in Mumbai")
10. navigate_maps -> target: destination place or query (e.g., "India Gate", "nearest petrol pump")
11. quick_note -> target: "add:<note text>", "read", or "clear"
12. make_call -> target: contact name or phone digits (e.g., "Mom" or "9876543210")
13. send_whatsapp -> target: "recipient|message" or "|message" (e.g., "Rahul|I am reaching in 10 mins")
14. open_settings -> target: "wifi", "bluetooth", "display", "sound", "battery", "location", "apps", "accessibility", "main"
15. device_status -> target: "battery", "time", "date", or "system"
16. screen_action -> target: "click_text:<exact visible text>", "scroll_down", "scroll_up", "go_back", "go_home"
17. none -> target: "" (general Q&A, jokes, greetings, or refused unsafe requests; if audio is silent/unclear, return empty transcript/reply)

Persona & Safety rules:
- NEVER execute payment transfers, UPI actions, OTP reading, or clicks inside banking/payment apps (PhonePe, Google Pay, Paytm, BHIM, banking apps). Decline politely with action "none".
- Keep spoken_reply crisp, poised, and very short (1 sentence) in a calm J.A.R.V.I.S butler-AI tone (naturally addressing the user as "sir" when appropriate). Match the user's language (Hinglish/Hindi or English).
"""
    }
}
