package com.jarvislite.app.ai

import com.jarvislite.app.model.ApiTestResult
import com.jarvislite.app.model.AssistantAction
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
        val rawModelText: String
    ) : GeminiCallResult()

    data class Error(
        val httpCode: Int,
        val errorMessage: String,
        val rawBodySnippet: String,
        val latencyMs: Long
    ) : GeminiCallResult()
}

/**
 * Lightweight OkHttp client for the Gemini REST API generateContent endpoint.
 * Never logs or puts the API key inside URL query parameters; uses x-goog-api-key header.
 */
class GeminiApiClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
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
        foregroundPackage: String?
    ): GeminiCallResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = sanitizeModelName(model)
        if (cleanKey.isEmpty()) {
            return@withContext GeminiCallResult.Error(
                httpCode = 0,
                errorMessage = "Gemini API key is empty. Add it in Settings first.",
                rawBodySnippet = "",
                latencyMs = 0L
            )
        }
        if (userCommand.isBlank()) {
            return@withContext GeminiCallResult.Error(
                httpCode = 0,
                errorMessage = "Command text is empty.",
                rawBodySnippet = "",
                latencyMs = 0L
            )
        }

        val url = buildGenerateContentUrl(cleanModel)
        val contextLine = buildString {
            append("User preferred speech locale: $localeTag\n")
            if (!foregroundPackage.isNullOrBlank()) {
                append("Active foreground app package: $foregroundPackage\n")
            }
            append("User command: $userCommand")
        }

        val payload = buildRequestPayload(contextLine)
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", cleanKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val startMs = System.currentTimeMillis()
        try {
            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startMs
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext GeminiCallResult.Error(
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
                        rawModelText = parsed.rawModelText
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
            foregroundPackage = null
        )
        return when (result) {
            is GeminiCallResult.Success -> ApiTestResult.Success(
                model = sanitizeModelName(model),
                latencyMs = result.latencyMs,
                reply = result.action.spokenReply
            )
            is GeminiCallResult.Error -> ApiTestResult.Failure(result.errorMessage)
        }
    }

    private fun sanitizeModelName(rawModel: String): String {
        return rawModel.trim()
            .removePrefix("models/")
            .ifEmpty { "gemini-2.5-flash" }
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

    private fun buildRequestPayload(promptText: String): JSONObject {
        val systemInstruction = JSONObject().put(
            "parts",
            JSONArray().put(JSONObject().put("text", SYSTEM_PROMPT))
        )

        val contents = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", promptText)))
        )

        val actionEnum = JSONArray()
            .put("open_app")
            .put("set_timer")
            .put("adjust_volume")
            .put("toggle_flashlight")
            .put("search_web")
            .put("screen_action")
            .put("none")

        val properties = JSONObject()
            .put(
                "action",
                JSONObject()
                    .put("type", "STRING")
                    .put("enum", actionEnum)
            )
            .put(
                "target",
                JSONObject().put("type", "STRING")
            )
            .put(
                "spoken_reply",
                JSONObject().put("type", "STRING")
            )

        val responseSchema = JSONObject()
            .put("type", "OBJECT")
            .put("properties", properties)
            .put(
                "required",
                JSONArray().put("action").put("target").put("spoken_reply")
            )

        val generationConfig = JSONObject()
            .put("temperature", 0.1)
            .put("responseMimeType", "application/json")
            .put("responseSchema", responseSchema)

        return JSONObject()
            .put("system_instruction", systemInstruction)
            .put("contents", contents)
            .put("generationConfig", generationConfig)
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private const val SYSTEM_PROMPT = """
You are JarvisLite, a helpful personal Android voice assistant that understands Hindi, Hinglish, and English commands.
Return ONLY a strict JSON object with exactly these keys:
{"action": "ACTION_NAME", "target": "value", "spoken_reply": "Short Hindi/Hinglish/English reply"}

Supported actions and exact target formats:
1. open_app -> target: app name (e.g., "YouTube", "WhatsApp", "Camera", "Spotify")
2. set_timer -> target: seconds or duration with optional |label (e.g., "300", "300|Chai", "5m", "1h 30m")
3. adjust_volume -> target: one of "up", "down", "mute", "unmute", "max", or "set:<0-100>" (e.g., "set:50")
4. toggle_flashlight -> target: one of "on", "off", or "toggle"
5. search_web -> target: search query text (e.g., "weather in Mumbai")
6. screen_action -> target: one of "click_text:<exact visible text>", "scroll_down", "scroll_up", "go_back", "go_home"
7. none -> target: "" (use for general Q&A, greetings, or refused unsafe requests)

Safety rules:
- NEVER execute payment transfers, UPI actions, OTP reading, or clicks inside banking/payment apps (PhonePe, Google Pay, Paytm, BHIM, banking apps). If asked to perform such an action, respond with action "none" and politely decline in spoken_reply.
- Keep spoken_reply very short (1 concise sentence). Match the user's language (Hindi/Hinglish if they speak Hindi/Hinglish, English if they speak English).
"""
    }
}
