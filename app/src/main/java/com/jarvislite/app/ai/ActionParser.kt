package com.jarvislite.app.ai

import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.PlannedStep
import org.json.JSONException
import org.json.JSONObject

sealed class ParsedGeminiResult {
    data class Success(
        val action: AssistantAction,
        val rawModelText: String
    ) : ParsedGeminiResult()

    data class Error(
        val message: String,
        val rawPreview: String = ""
    ) : ParsedGeminiResult()
}

/**
 * Parses Gemini generateContent REST responses into validated AssistantAction objects.
 * Skips thinking parts produced by Gemini 2.5 thinking models.
 */
object ActionParser {

    fun parseGeminiResponseBody(responseBody: String): ParsedGeminiResult {
        if (responseBody.isBlank()) {
            return ParsedGeminiResult.Error("Gemini returned an empty response body.")
        }

        val root = try {
            JSONObject(responseBody)
        } catch (e: JSONException) {
            return ParsedGeminiResult.Error(
                message = "Invalid JSON envelope from Gemini API: ${e.message}",
                rawPreview = responseBody.take(300)
            )
        }

        // Surface structured API errors if present inside a 200 payload.
        if (root.has("error")) {
            return ParsedGeminiResult.Error(
                message = extractErrorMessage(responseBody, -1),
                rawPreview = responseBody.take(300)
            )
        }

        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            val detail = if (blockReason.isNotBlank()) {
                "Prompt blocked by Gemini safety filter (blockReason=$blockReason)."
            } else {
                "Gemini returned zero candidates."
            }
            return ParsedGeminiResult.Error(detail, responseBody.take(300))
        }

        val candidate = candidates.optJSONObject(0)
            ?: return ParsedGeminiResult.Error("Gemini candidate[0] is null.", responseBody.take(300))

        val finishReason = candidate.optString("finishReason").orEmpty()
        val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
        if (parts == null || parts.length() == 0) {
            val reasonText = if (finishReason.isNotBlank()) " (finishReason=$finishReason)" else ""
            return ParsedGeminiResult.Error(
                "Gemini candidate has no content parts$reasonText.",
                responseBody.take(300)
            )
        }

        var selectedText: String? = null
        var fallbackText: String? = null
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val isThought = part.optBoolean("thought", false)
            val text = part.optString("text", "")
            if (text.isNotBlank()) {
                fallbackText = text
                if (!isThought && selectedText == null) {
                    selectedText = text
                }
            }
        }

        val modelText = (selectedText ?: fallbackText)?.trim().orEmpty()
        if (modelText.isEmpty()) {
            return ParsedGeminiResult.Error(
                "Gemini content parts contained no text output (finishReason=$finishReason).",
                responseBody.take(300)
            )
        }

        val parsed = parseActionJson(modelText)
        return parsed.fold(
            onSuccess = { action -> ParsedGeminiResult.Success(action, modelText) },
            onFailure = { error ->
                ParsedGeminiResult.Error(
                    message = "Failed to parse action JSON: ${error.message}",
                    rawPreview = modelText.take(300)
                )
            }
        )
    }

    fun parseActionJson(rawText: String): Result<AssistantAction> {
        val cleaned = extractJsonObject(rawText)
            ?: return Result.failure(
                IllegalArgumentException("No JSON object found in model output: ${rawText.take(160)}")
            )

        val json = try {
            JSONObject(cleaned)
        } catch (e: JSONException) {
            return Result.failure(
                IllegalArgumentException("Malformed JSON action: ${e.message}")
            )
        }

        var rawAction = json.optString("action", "").trim()
        if (rawAction.isEmpty()) {
            return Result.failure(IllegalArgumentException("Missing required 'action' field in JSON."))
        }

        var target = json.optString("target", "").trim()
        val transcript = json.optString("transcript", "").trim()
        val confidence = json.optString("confidence", "high").trim().lowercase()
        val isLowConfidence = confidence == "low"
        val isSensitiveScreenTarget = json.optBoolean("sensitive_target", false)
        var actionType = ActionType.fromWireName(rawAction)

        val taskTitle = json.optString("task_title", "").trim()
        val stepsArray = json.optJSONArray("steps")
        val parsedSteps = mutableListOf<PlannedStep>()
        if (stepsArray != null) {
            val limit = minOf(stepsArray.length(), MultiStepCommandParser.MAX_STEPS)
            for (i in 0 until limit) {
                val obj = stepsArray.optJSONObject(i) ?: continue
                val sa = obj.optString("action", "").trim()
                if (sa.isEmpty()) continue
                val sType = ActionType.fromWireName(sa)
                if (sType == ActionType.NONE) continue
                parsedSteps.add(
                    PlannedStep(
                        action = sType,
                        rawActionName = sa,
                        target = obj.optString("target", "").trim(),
                        spokenReply = obj.optString("spoken_reply", "").trim(),
                        isSensitiveScreenTarget = obj.optBoolean("sensitive_target", false),
                        delayAfterMs = obj.optLong("delay_ms", 700L).coerceIn(0L, 4000L),
                        title = obj.optString("title", "").trim()
                    )
                )
            }
        }
        if (parsedSteps.size >= 2 && actionType == ActionType.NONE) {
            val first = parsedSteps.first()
            actionType = first.action
            rawAction = first.rawActionName
            target = first.target
        }

        val rawReply = json.optString("spoken_reply", "").trim()
        val spokenReply = when {
            rawReply.isNotEmpty() -> rawReply
            actionType == ActionType.NONE && transcript.isBlank() -> ""
            else -> "Okay, done."
        }
        val prettyJson = try {
            json.toString(2)
        } catch (_: JSONException) {
            cleaned
        }

        return Result.success(
            AssistantAction(
                action = actionType,
                rawActionName = rawAction,
                target = target,
                spokenReply = spokenReply,
                rawJson = prettyJson,
                transcript = transcript,
                isLowConfidence = isLowConfidence,
                isSensitiveScreenTarget = isSensitiveScreenTarget,
                steps = parsedSteps,
                taskTitle = taskTitle
            )
        )
    }

    fun extractErrorMessage(responseBody: String, httpCode: Int): String {
        val fallback = if (httpCode > 0) {
            "HTTP $httpCode error from Gemini API"
        } else {
            "Unknown Gemini API error"
        }
        if (responseBody.isBlank()) return fallback

        return try {
            val errorObj = JSONObject(responseBody).optJSONObject("error")
            if (errorObj != null) {
                val status = errorObj.optString("status").orEmpty()
                val msg = errorObj.optString("message").orEmpty()
                buildString {
                    if (httpCode > 0) append("HTTP $httpCode")
                    if (status.isNotBlank()) {
                        if (isNotEmpty()) append(" ")
                        append("($status)")
                    }
                    if (msg.isNotBlank()) {
                        if (isNotEmpty()) append(": ")
                        append(msg)
                    }
                }.ifEmpty { fallback }
            } else {
                "$fallback: ${responseBody.take(240)}"
            }
        } catch (_: JSONException) {
            "$fallback: ${responseBody.take(240)}"
        }
    }

    /**
     * Parses a recommended replacement model ID from Gemini HTTP 404 deprecation errors.
     * Example: "...models/gemini-2.0-flash is no longer available. Please update your code to use models/gemini-3.8-flash..."
     * -> returns "gemini-3.8-flash".
     */
    fun extractSuggestedModelFromError(errorMessage: String): String? {
        if (errorMessage.isBlank()) return null
        val useRegex = Regex("""(?:use|to)\s+models/(gemini-[a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE)
        useRegex.find(errorMessage)?.groupValues?.getOrNull(1)?.let { return it }

        val anyRegex = Regex("""models/(gemini-[a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE)
        val matches = anyRegex.findAll(errorMessage).toList()
        return if (matches.size >= 2) matches.last().groupValues[1] else null
    }

    fun isRetiredModelError(httpCode: Int, errorMessage: String): Boolean {
        return httpCode == 404 ||
            errorMessage.contains("no longer available", ignoreCase = true) ||
            errorMessage.contains("not found", ignoreCase = true)
    }

    fun isTransientOverloadError(httpCode: Int, errorMessage: String): Boolean {
        if (httpCode in setOf(429, 500, 502, 503, 504)) return true
        val lower = errorMessage.lowercase()
        return lower.contains("high demand") ||
            lower.contains("overloaded") ||
            lower.contains("unavailable") ||
            lower.contains("resource_exhausted") ||
            lower.contains("rate limit") ||
            lower.contains("try again later")
    }

    fun buildFailoverCandidates(
        initialModel: String,
        errorMessage: String,
        isAudio: Boolean,
        isRetired: Boolean
    ): List<String> {
        val suggested = extractSuggestedModelFromError(errorMessage)
        val ordered = if (isRetired) {
            listOfNotNull(
                "gemini-3.5-flash-lite",
                "gemini-helium",
                "gemini-4-hydrogen",
                "gemini-3.1-flash-lite",
                "gemini-3.6-flash",
                suggested,
                "gemini-3.8-flash",
                "gemini-2.5-flash-lite"
            )
        } else if (isAudio) {
            listOf(
                "gemini-3.1-flash-lite",
                "gemini-3.5-flash-lite",
                "gemini-helium",
                "gemini-4-hydrogen",
                "gemini-3.6-flash",
                "gemini-3.8-flash",
                "gemini-2.5-flash-lite"
            )
        } else {
            listOf(
                "gemini-helium",
                "gemini-4-hydrogen",
                "gemini-3.5-flash-lite",
                "gemini-3.1-flash-lite",
                "gemini-3.6-flash",
                "gemini-3.8-flash",
                "gemini-2.5-flash-lite"
            )
        }

        val seen = mutableSetOf<String>()
        val initialLower = initialModel.trim().removePrefix("models/").lowercase()
        return ordered.map { it.trim().removePrefix("models/") }
            .filter { candidate ->
                val key = candidate.lowercase()
                key.isNotEmpty() && key != initialLower && seen.add(key)
            }
    }

    /**
     * Parses GET /v1beta/models response JSON into sorted, supported chat/multimodal Gemini model IDs.
     */
    fun parseAvailableModelsJson(responseBody: String): List<String> {
        if (responseBody.isBlank()) return emptyList()
        val root = try {
            JSONObject(responseBody)
        } catch (_: JSONException) {
            return emptyList()
        }
        val models = root.optJSONArray("models") ?: return emptyList()
        val seen = linkedSetOf<String>()
        for (i in 0 until models.length()) {
            val obj = models.optJSONObject(i) ?: continue
            val methods = obj.optJSONArray("supportedGenerationMethods")
            var supportsGenerateContent = false
            if (methods != null) {
                for (j in 0 until methods.length()) {
                    if (methods.optString(j) == "generateContent") {
                        supportsGenerateContent = true
                        break
                    }
                }
            }
            if (!supportsGenerateContent) continue
            val rawName = obj.optString("name", "").trim().removePrefix("models/")
            if (rawName.isNotEmpty() && GeminiModelCatalog.isSupportedChatModelId(rawName)) {
                seen.add(rawName)
            }
        }
        return seen.sortedWith(
            compareByDescending<String> { id ->
                val lower = id.lowercase()
                when {
                    lower == "gemini-helium" -> 100
                    lower.startsWith("gemini-4-hydrogen") -> 95
                    lower.startsWith("gemini-4-neon") -> 92
                    lower.startsWith("gemini-4-carbon") -> 90
                    lower.startsWith("gemini-4") -> 88
                    lower.startsWith("gemini-helium") -> 85
                    lower.startsWith("gemini-3.8") -> 80
                    lower.startsWith("gemini-3.6") -> 75
                    lower.startsWith("gemini-3.5") -> 72
                    lower.startsWith("gemini-3") -> 70
                    lower.startsWith("gemini-2.5") -> 50
                    else -> 10
                }
            }.thenBy { it.lowercase() }
        )
    }

    private fun extractJsonObject(rawText: String): String? {
        var text = rawText.trim()
        if (text.startsWith("```")) {
            text = text
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .trim()
            val closingFence = text.lastIndexOf("```")
            if (closingFence >= 0) {
                text = text.substring(0, closingFence).trim()
            }
        }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return text.substring(start, end + 1)
    }
}
