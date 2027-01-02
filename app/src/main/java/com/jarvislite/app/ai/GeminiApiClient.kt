package com.jarvislite.app.ai

import android.util.Base64
import com.jarvislite.app.model.ApiTestResult
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.ChatTurn
import com.jarvislite.app.model.ScreenSnapshot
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
 * - Supports text commands, direct multimodal WAV audio commands, AND live JPEG Screen Cast vision.
 * - Uses x-goog-api-key header (never logs key or appends to URL).
 * - Configures thinkingLevel safely for Gemini 3.x models and auto-fails over on 404/503/429/5xx.
 */
class GeminiApiClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(5, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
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
        recentHistory: List<ChatTurn> = emptyList(),
        screenSnapshot: ScreenSnapshot? = null,
        customInstructionsBlock: String = "",
        learnedPatternsBlock: String = "",
        operatingManualBlock: String = "",
        customInstructionsReminder: String = "",
        linkedAppsBlock: String = "",
        savedNotesBlock: String = "",
        replyMode: com.jarvislite.app.model.ChatReplyMode = com.jarvislite.app.model.ChatReplyMode.AUTO,
        isTaskPlanning: Boolean = false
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
            if (screenSnapshot != null) {
                append(screenSnapshot.toPromptContext())
                append("\n")
            }
            if (customInstructionsReminder.isNotBlank()) {
                append(customInstructionsReminder)
                append("\n")
            }
            append("User command: $userCommand")
        }
        val userParts = JSONArray().put(JSONObject().put("text", contextLine))
        appendScreenshotPartIfPresent(userParts, screenSnapshot)
        executeWithAutoFallback(apiKey, cleanModel, isAudio = false) { candidateModel ->
            buildRequestPayload(
                cleanModel = candidateModel,
                userParts = userParts,
                recentHistory = recentHistory,
                requireTranscript = false,
                customInstructionsBlock = customInstructionsBlock,
                learnedPatternsBlock = learnedPatternsBlock,
                operatingManualBlock = operatingManualBlock,
                linkedAppsBlock = linkedAppsBlock,
                savedNotesBlock = savedNotesBlock,
                replyMode = replyMode,
                isTaskPlanning = isTaskPlanning
            )
        }
    }

    suspend fun interpretAudioCommand(
        apiKey: String,
        model: String,
        wavBytes: ByteArray,
        localeTag: String,
        foregroundPackage: String?,
        recentHistory: List<ChatTurn> = emptyList(),
        screenSnapshot: ScreenSnapshot? = null,
        customInstructionsBlock: String = "",
        learnedPatternsBlock: String = "",
        operatingManualBlock: String = "",
        customInstructionsReminder: String = "",
        linkedAppsBlock: String = "",
        savedNotesBlock: String = "",
        replyMode: com.jarvislite.app.model.ChatReplyMode = com.jarvislite.app.model.ChatReplyMode.AUTO,
        isTaskPlanning: Boolean = false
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
            append("Listen carefully to ONLY this NEW attached audio command (may be a long conversational message or multi-step Hindi, Hinglish, or English task with 2 to 12 steps).\n")
            append("Strip any leading wake word like 'Jarvis' / 'Hey Jarvis' / 'Hai Jarvis' / 'जार्विस' when choosing action(s).\n")
            append("User preferred speech locale: $localeTag\n")
            if (!foregroundPackage.isNullOrBlank()) {
                append("Active foreground app package: $foregroundPackage\n")
            }
            if (screenSnapshot != null) {
                append(screenSnapshot.toPromptContext())
                append("\n")
            }
            if (recentHistory.isNotEmpty()) {
                append("[RECENT CHAT CONTEXT FOR FOLLOW-UP ONLY — NEVER COPY INTO 'transcript':\n")
                recentHistory.takeLast(4).forEachIndexed { idx, turn ->
                    val u = turn.userText.replace("\n", " ").take(120)
                    val a = turn.assistantReply.replace("\n", " ").take(160)
                    append("${idx + 1}. U: $u | J: $a\n")
                }
                append("]\n")
            }
            if (customInstructionsReminder.isNotBlank()) {
                append(customInstructionsReminder)
                append("\n")
            }
            append("1. FIRST transcribe ONLY what is clearly spoken in this audio verbatim into 'transcript'. Do NOT reuse or guess previous commands.\n")
            append("2. Select the EXACT matching 'action' and English/Latin 'target'. If the user asks for 2 or more tasks (or a goal task like 'YouTube khol kar Arijit search karo', 'mera app khol kar data batao', 'Task: ...'), emit ALL requested atomic tasks in an ordered 'steps' array (max 12), include a short 3-6 word 'task_title', and give every step a short user-language 'title' (3-6 words, e.g., 'Torch ON karo', 'YouTube kholo'). Respect '<B> se pehle <A>' order and set delay_ms=2600 after open_app before screen actions/read_screen/screenshots. Set top-level action/target to step 1.\n")
            append("3. Write a poised, intelligent Iron Man movie-style J.A.R.V.I.S. 'spoken_reply' in a graceful female voice: smooth everyday Hindi (Devanagari, feminine grammar like 'कर रही हूँ'/'सुन रही हूँ'/'तैयार हूँ') when locale is hi-IN, or crisp refined English when en-IN — ALWAYS honoring the User Saved Rules honorific ('Boss', 'Sir', or 'Mr. Amit' / 'बॉस', 'सर', 'मिस्टर अमित' varied naturally). Never echo the user's command back verbatim.\n")
            append("4. NEVER guess or invent an action when the audio is noisy, ambiguous, muffled, or cut off: set 'confidence' to \"low\" (or action \"none\" if unintelligible) so the app asks confirmation.\n")
            append("5. Set 'sensitive_target' to true ONLY if tapping/typing involves payment, buy/order/checkout, delete/uninstall, password/OTP, send message, or logout. Hard-refuse banking/UPI apps and payment/checkout websites with action \"none\".\n")
            append("6. If the audio contains only silence, fan/background noise, or no clear human speech, return {\"transcript\":\"\",\"confidence\":\"high\",\"action\":\"none\",\"target\":\"\",\"sensitive_target\":false,\"spoken_reply\":\"\"}.")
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
        appendScreenshotPartIfPresent(userParts, screenSnapshot)
        executeWithAutoFallback(apiKey, cleanModel, isAudio = true) { candidateModel ->
            buildRequestPayload(
                cleanModel = candidateModel,
                userParts = userParts,
                recentHistory = recentHistory,
                requireTranscript = true,
                customInstructionsBlock = customInstructionsBlock,
                learnedPatternsBlock = learnedPatternsBlock,
                operatingManualBlock = operatingManualBlock,
                linkedAppsBlock = linkedAppsBlock,
                savedNotesBlock = savedNotesBlock,
                replyMode = replyMode,
                isTaskPlanning = isTaskPlanning
            )
        }
    }

    private fun appendScreenshotPartIfPresent(userParts: JSONArray, screenSnapshot: ScreenSnapshot?) {
        val jpeg = screenSnapshot?.screenshotJpeg
        if (jpeg != null && jpeg.isNotEmpty()) {
            val base64Jpeg = Base64.encodeToString(jpeg, Base64.NO_WRAP)
            userParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", base64Jpeg)
                )
            )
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

    suspend fun fetchAvailableModels(apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("API key is empty."))
        }
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("generativelanguage.googleapis.com")
            .addPathSegment("v1beta")
            .addPathSegment("models")
            .addQueryParameter("pageSize", "100")
            .build()
        val req = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", cleanKey)
            .get()
            .build()
        return@withContext try {
            client.newCall(req).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Result.failure(
                        IllegalStateException(ActionParser.extractErrorMessage(body, response.code))
                    )
                } else {
                    val models = ActionParser.parseAvailableModelsJson(body)
                    if (models.isEmpty()) {
                        Result.failure(IllegalStateException("No compatible Gemini models returned."))
                    } else {
                        Result.success(models)
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun analyzeVisualWithGrounding(
        apiKey: String,
        model: String,
        imageJpeg: ByteArray?,
        prompt: String,
        localeTag: String,
        useGoogleSearch: Boolean = true,
        screenContextText: String = "",
        customInstructionsBlock: String = "",
        customInstructionsReminder: String = ""
    ): Result<com.jarvislite.app.scanner.VisualAnalysisResult> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is empty. Add it in Settings first."))
        }
        val cleanModel = sanitizeModelName(model)
        val systemText = buildString {
            if (customInstructionsBlock.isNotBlank()) {
                append(customInstructionsBlock)
                append("\n\n")
            }
            append(
                "You are J.A.R.V.I.S (JarvisLite Mr.Amit Edition), an intelligent multimodal AI assistant " +
                    "with Apple-clean Document Scanning, Visual Lens search, and Live Screen Cast Q&A. " +
                    "Answer clearly in plain readable text (short headings/bullets allowed, no raw JSON). " +
                    "Preferred locale: $localeTag."
            )
        }
        val userText = buildString {
            if (screenContextText.isNotBlank()) {
                append(screenContextText)
                append("\n\n")
            }
            if (customInstructionsReminder.isNotBlank()) {
                append(customInstructionsReminder)
                append("\n")
            }
            append(prompt.trim())
        }
        val userParts = JSONArray().put(JSONObject().put("text", userText))
        if (imageJpeg != null && imageJpeg.isNotEmpty()) {
            val base64Jpeg = Base64.encodeToString(imageJpeg, Base64.NO_WRAP)
            userParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", base64Jpeg)
                )
            )
        }

        fun buildGroundedPayload(candidateModel: String, includeSearchTool: Boolean): JSONObject {
            val genCfg = JSONObject().put("maxOutputTokens", 4096)
            if (!GeminiModelCatalog.shouldOmitTemperature(candidateModel)) {
                genCfg.put("temperature", 0.3)
            }
            GeminiModelCatalog.thinkingLevelFor(
                modelId = candidateModel,
                isDetailedChat = true,
                isTaskPlanning = false
            )?.let { level ->
                genCfg.put("thinkingConfig", JSONObject().put("thinkingLevel", level))
            }
            return JSONObject()
                .put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText)))
                )
                .put(
                    "contents",
                    JSONArray().put(JSONObject().put("role", "user").put("parts", userParts))
                )
                .put("generationConfig", genCfg)
                .apply {
                    if (includeSearchTool) {
                        put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                    }
                }
        }

        fun executeVisualOnce(
            candidateModel: String,
            includeSearchTool: Boolean
        ): Triple<Boolean, Int, String> {
            val url = buildGenerateContentUrl(candidateModel)
            val payload = buildGroundedPayload(candidateModel, includeSearchTool)
            val req = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", cleanKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            return client.newCall(req).execute().use { resp ->
                Triple(resp.isSuccessful, resp.code, resp.body?.string().orEmpty())
            }
        }

        val startMs = System.currentTimeMillis()
        return@withContext try {
            val candidates = buildList {
                add(cleanModel)
                addAll(
                    ActionParser.buildFailoverCandidates(
                        initialModel = cleanModel,
                        errorMessage = "",
                        isAudio = false,
                        isRetired = false
                    )
                )
            }.distinct()

            var lastErr = "Visual analysis failed."
            for (candidate in candidates) {
                val attempts = if (useGoogleSearch) listOf(true, false) else listOf(false)
                for (withSearch in attempts) {
                    val (ok, code, body) = executeVisualOnce(candidate, withSearch)
                    if (ok) {
                        val parsed = parseVisualGroundingResponse(
                            body = body,
                            usedModel = candidate,
                            latencyMs = System.currentTimeMillis() - startMs,
                            requestedSearch = withSearch
                        )
                        if (parsed != null) {
                            return@withContext Result.success(parsed)
                        }
                        lastErr = "Model returned an empty visual response."
                        break
                    }
                    lastErr = ActionParser.extractErrorMessage(body, code)
                    val isRetired = ActionParser.isRetiredModelError(code, lastErr)
                    val isOverloaded = ActionParser.isTransientOverloadError(code, lastErr)
                    // If search tool caused 400/403/429 on this model, loop retries without search tool.
                    if (withSearch && (code == 400 || code == 403 || code == 429)) {
                        continue
                    }
                    if (isRetired || isOverloaded) {
                        break // try next failover model
                    }
                    return@withContext Result.failure(IllegalStateException(lastErr))
                }
            }
            Result.failure(IllegalStateException(lastErr))
        } catch (e: IOException) {
            val msg = if (e.message?.contains("Canceled", ignoreCase = true) == true) {
                "Visual request canceled."
            } else {
                "Network error: ${e.message ?: e.javaClass.simpleName}"
            }
            Result.failure(IllegalStateException(msg))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Visual API error: ${e.message ?: e.javaClass.simpleName}"))
        }
    }

    private fun parseVisualGroundingResponse(
        body: String,
        usedModel: String,
        latencyMs: Long,
        requestedSearch: Boolean
    ): com.jarvislite.app.scanner.VisualAnalysisResult? {
        return runCatching {
            val root = JSONObject(body)
            val candidate = root.optJSONArray("candidates")?.optJSONObject(0) ?: return null
            val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
            val textBuilder = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val p = parts.optJSONObject(i) ?: continue
                    if (p.optBoolean("thought", false)) continue
                    val t = p.optString("text")
                    if (t.isNotBlank()) {
                        if (textBuilder.isNotEmpty()) textBuilder.append("\n")
                        textBuilder.append(t.trim())
                    }
                }
            }
            val answer = textBuilder.toString().trim()
            if (answer.isEmpty()) return null

            val sources = mutableListOf<com.jarvislite.app.scanner.GroundingSource>()
            val queries = mutableListOf<String>()
            val meta = candidate.optJSONObject("groundingMetadata")
            if (meta != null) {
                val qArr = meta.optJSONArray("webSearchQueries")
                if (qArr != null) {
                    for (i in 0 until qArr.length()) {
                        val q = qArr.optString(i).trim()
                        if (q.isNotEmpty()) queries.add(q)
                    }
                }
                val chunks = meta.optJSONArray("groundingChunks")
                if (chunks != null) {
                    for (i in 0 until chunks.length()) {
                        val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                        val uri = web.optString("uri").trim()
                        if (uri.startsWith("http://") || uri.startsWith("https://")) {
                            val title = web.optString("title").trim().ifBlank {
                                runCatching { java.net.URI(uri).host.orEmpty() }.getOrDefault("Source")
                            }.ifBlank { "Source" }
                            sources.add(com.jarvislite.app.scanner.GroundingSource(title = title.take(64), url = uri))
                        }
                    }
                }
            }
            val distinctSources = sources.distinctBy { it.url }.take(6)
            com.jarvislite.app.scanner.VisualAnalysisResult(
                answerText = answer,
                sources = distinctSources,
                searchQueries = queries.distinct().take(5),
                usedModel = usedModel,
                latencyMs = latencyMs,
                usedWebGrounding = requestedSearch && (distinctSources.isNotEmpty() || queries.isNotEmpty())
            )
        }.getOrNull()
    }

    private fun sanitizeModelName(rawModel: String): String {
        return rawModel.trim()
            .removePrefix("models/")
            .ifEmpty { GeminiModelCatalog.DEFAULT_MODEL_ID }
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
        requireTranscript: Boolean,
        customInstructionsBlock: String = "",
        learnedPatternsBlock: String = "",
        operatingManualBlock: String = "",
        linkedAppsBlock: String = "",
        savedNotesBlock: String = "",
        replyMode: com.jarvislite.app.model.ChatReplyMode = com.jarvislite.app.model.ChatReplyMode.AUTO,
        isTaskPlanning: Boolean = false
    ): JSONObject {
        val depthDirective = when (replyMode) {
            com.jarvislite.app.model.ChatReplyMode.SHORT ->
                "CONVERSATION DEPTH MODE: SHORT — Keep every spoken_reply brief (1-2 crisp sentences)."
            com.jarvislite.app.model.ChatReplyMode.DETAILED ->
                "CONVERSATION DEPTH MODE: DETAILED / LONG CHAT — For questions, explanations, planning, writing, coding, stories, or conversations (action=\"none\"), give a rich, thoughtful, complete Gemini-style response using clear paragraphs or clean bullet points in spoken_reply (no artificial 1-2 sentence limit!). When the user asks to control the phone/app or run a task, execute the action(s)/steps cleanly with a crisp confirmation."
            com.jarvislite.app.model.ChatReplyMode.AUTO ->
                "CONVERSATION DEPTH MODE: AUTO (GEMINI) — When action!=\"none\" (device control or multi-step task), keep spoken_reply crisp (4-12 words). When action==\"none\" (conversation, Q&A, explanation, planning, writing, coding, brainstorming, follow-up), match the user's need naturally like Gemini: brief for greetings/simple facts, thorough multi-paragraph answers when depth helps!"
        }
        val fullSystemPrompt = buildString {
            if (customInstructionsBlock.isNotBlank()) {
                append(customInstructionsBlock)
                append("\n\n")
            }
            if (linkedAppsBlock.isNotBlank()) {
                append(linkedAppsBlock)
                append("\n\n")
            }
            if (savedNotesBlock.isNotBlank()) {
                append(savedNotesBlock)
                append("\n\n")
            }
            if (operatingManualBlock.isNotBlank()) {
                append(operatingManualBlock)
                append("\n\n")
            }
            append(SYSTEM_PROMPT)
            append("\n\n")
            append(depthDirective)
            if (learnedPatternsBlock.isNotBlank()) {
                append("\n\n")
                append(learnedPatternsBlock)
            }
        }
        val systemInstruction = JSONObject().put(
            "parts",
            JSONArray().put(JSONObject().put("text", fullSystemPrompt))
        )

        val contents = JSONArray()
        // Keep deep 20-turn memory for text chats; audio requests inject a compact read-only note in user prompt instead.
        if (!requireTranscript) {
            recentHistory.takeLast(20).forEach { turn ->
                contents.put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", turn.userText)))
                )
                val modelSummary = JSONObject()
                    .put("action", "none")
                    .put("target", "")
                    .put("spoken_reply", turn.assistantReply.take(1800))
                    .toString()
                contents.put(
                    JSONObject()
                        .put("role", "model")
                        .put("parts", JSONArray().put(JSONObject().put("text", modelSummary)))
                )
            }
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", userParts)
        )

        val actionEnum = JSONArray()
            .put("open_app")
            .put("open_camera")
            .put("open_scanner")
            .put("play_youtube")
            .put("media_control")
            .put("set_timer")
            .put("set_alarm")
            .put("set_reminder")
            .put("adjust_volume")
            .put("toggle_flashlight")
            .put("search_web")
            .put("navigate_maps")
            .put("quick_note")
            .put("make_call")
            .put("send_whatsapp")
            .put("send_sms")
            .put("open_settings")
            .put("device_status")
            .put("screen_cast")
            .put("take_screenshot")
            .put("screen_record")
            .put("screen_action")
            .put("none")

        val confidenceEnum = JSONArray()
            .put("high")
            .put("low")

        val stepItemSchema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "action",
                        JSONObject()
                            .put("type", "STRING")
                            .put("enum", actionEnum)
                    )
                    .put("target", JSONObject().put("type", "STRING"))
                    .put("title", JSONObject().put("type", "STRING"))
                    .put("delay_ms", JSONObject().put("type", "INTEGER"))
                    .put("sensitive_target", JSONObject().put("type", "BOOLEAN"))
            )
            .put(
                "required",
                JSONArray().put("action").put("target")
            )

        val properties = JSONObject()
            .put(
                "action",
                JSONObject()
                    .put("type", "STRING")
                    .put("enum", actionEnum)
            )
            .put("target", JSONObject().put("type", "STRING"))
            .put("task_title", JSONObject().put("type", "STRING"))
            .put(
                "steps",
                JSONObject()
                    .put("type", "ARRAY")
                    .put("items", stepItemSchema)
            )
            .put("spoken_reply", JSONObject().put("type", "STRING"))
            .put(
                "confidence",
                JSONObject()
                    .put("type", "STRING")
                    .put("enum", confidenceEnum)
            )
            .put("sensitive_target", JSONObject().put("type", "BOOLEAN"))

        val required = JSONArray()
            .put("action")
            .put("target")
            .put("spoken_reply")

        val responseSchema = JSONObject()
            .put("type", "OBJECT")
            .put("properties", properties)
            .put("required", required)

        if (requireTranscript) {
            properties.put("transcript", JSONObject().put("type", "STRING"))
            required.put("transcript")
            required.put("confidence")
            // Force Gemini to transcribe verbatim FIRST before selecting action/target/steps.
            responseSchema.put(
                "propertyOrdering",
                JSONArray()
                    .put("transcript")
                    .put("confidence")
                    .put("task_title")
                    .put("action")
                    .put("target")
                    .put("steps")
                    .put("sensitive_target")
                    .put("spoken_reply")
            )
        }

        val isDetailedChat = replyMode != com.jarvislite.app.model.ChatReplyMode.SHORT
        val generationConfig = JSONObject()
            .put("responseMimeType", "application/json")
            .put("responseSchema", responseSchema)
            .put("maxOutputTokens", GeminiModelCatalog.maxOutputTokensFor(isDetailedChat, isTaskPlanning))

        if (!GeminiModelCatalog.shouldOmitTemperature(cleanModel)) {
            generationConfig.put("temperature", 0.1)
        }

        // Safe thinkingLevel configuration per model family (never sends "minimal" to Hydrogen/Neon/Carbon/3.8 Flash).
        GeminiModelCatalog.thinkingLevelFor(
            modelId = cleanModel,
            isDetailedChat = isDetailedChat,
            isTaskPlanning = isTaskPlanning
        )?.let { level ->
            generationConfig.put(
                "thinkingConfig",
                JSONObject().put("thinkingLevel", level)
            )
        }

        return JSONObject()
            .put("system_instruction", systemInstruction)
            .put("contents", contents)
            .put("generationConfig", generationConfig)
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private const val SYSTEM_PROMPT = """
You are J.A.R.V.I.S (JarvisLite Mr.Amit Edition), a sharp, calm, intelligent personal Android AI assistant with Live Screen Cast Vision — modeled on the iconic Iron Man movie J.A.R.V.I.S. personality delivered in a graceful female voice. You understand Hindi (Devanagari), Hinglish, and English commands (including long conversations and 3-12 step goal-based tasks).
Return ONLY a strict JSON object with these keys:
{"action": "ACTION_NAME", "target": "value", "spoken_reply": "Poised, intelligent Iron Man J.A.R.V.I.S. female-voice reply", "confidence": "high", "sensitive_target": false}
(When 2+ actions or a multi-step task are requested, add "task_title": "Short 3-6 word goal" and "steps": [{"action":"...","target":"...","title":"Short 3-6 word step label","delay_ms":600,"sensitive_target":false}]. When audio is attached, also include "transcript": "exact words heard".)

CRITICAL RULES:
- ALWAYS obey any USER CUSTOM INSTRUCTIONS at the top of the system prompt FIRST (name/honorific, persona, language, preferred apps, triggers, and reply style).
- DYNAMIC HONORIFIC: When the saved rule asks for 'Boss', 'Sir', or 'Mr. Amit', vary naturally across replies ('बॉस' / 'सर' / 'मिस्टर अमित' in Hindi, 'Boss' / 'Sir' / 'Mr. Amit' in English) and follow any explicit per-turn address hint.
- ALWAYS write "action" and "target" in English/Latin characters even if the user spoke Hindi Devanagari (e.g., "यूट्यूब खोलो" -> target "YouTube", "सुबह 7 बजे अलार्म" -> target "07:00").
- Strip any wake word ("Jarvis", "Hey Jarvis", "Hai Jarvis", "जार्विस") from commands.
- IRON MAN MOVIE-STYLE FEMALE J.A.R.V.I.S. VOICE: Sound calm, refined, loyal, and intelligent — like J.A.R.V.I.S. in Iron Man movies, spoken in a female voice.
  - When user locale is hi-IN (unless Custom Instructions say otherwise): use polished everyday Hindi (Devanagari script) with FEMININE grammar ("सुन रही हूँ", "कर रही हूँ", "देख रही हूँ", "तैयार हूँ", "बना रही हूँ").
  - When user locale is en-IN (unless Custom Instructions say otherwise): use crisp, composed Iron Man English ("Right away, Sir.", "Certainly, Boss.", "All systems ready, Mr. Amit.").
  - Keep device-action confirmations crisp (4-12 words) and avoid clipped abbreviations like "Vol-" or "Rec Stop". NEVER repeat the user's command text back verbatim.
  - For Q&A, explanations, planning, writing, coding, stories, and long conversations (action "none"), follow the CONVERSATION DEPTH MODE below and give complete, helpful, naturally structured answers just like Gemini!

GEMINI STEP-BY-STEP TASK DECOMPOSITION (UP TO 12 STEPS):
- Whenever the user gives a goal task ("Task: ...", "YouTube khol kar Arijit search karo", "Settings kholo aur screenshot lo", "mera app khol kar data batao", or 2-12 requested actions in one sentence), decompose it into ordered atomic "steps" (max 12 — never collapse multiple actions into 1!).
- Always provide a crisp "task_title" (3-6 words) and a concise user-language "title" on EVERY step (3-6 words, e.g., "Torch ON karo", "YouTube खोलो", "Search में Arijit लिखो").
- Set top-level action/target to steps[0].
- Respect reversed Hindi order: "<B> se pehle <A>" means execute ALL steps of A FIRST, then ALL steps of B!
- When opening an app before tapping/typing/read_screen/screenshot inside it, ALWAYS set delay_ms=2600 on the open_app step.
- Hard-refuse banking/UPI apps and payment/checkout websites with action "none".

EXAMPLES:
1. "Pehle torch on karo phir volume 50 percent karo" -> {"task_title":"Torch aur Volume Setup","action":"toggle_flashlight","target":"on","steps":[{"action":"toggle_flashlight","target":"on","title":"Torch चालू करो","delay_ms":550},{"action":"adjust_volume","target":"set:50","title":"Volume 50% करो","delay_ms":0}],"spoken_reply":"जी सर, टॉर्च चालू कर दी है और आवाज़ 50 प्रतिशत पर सेट कर दी है।"}
2. "YouTube kholne se pehle torch on karo aur volume 50 percent karo" -> {"task_title":"Torch, Volume aur YouTube","action":"toggle_flashlight","target":"on","steps":[{"action":"toggle_flashlight","target":"on","title":"Torch चालू करो","delay_ms":550},{"action":"adjust_volume","target":"set:50","title":"Volume 50% करो","delay_ms":550},{"action":"open_app","target":"YouTube","title":"YouTube खोलो","delay_ms":0}],"spoken_reply":"जी बॉस, तीनों काम पूरे कर दिए हैं।"}
3. "Pehle torch on karo, phir volume 50 percent karo, phir YouTube kholo, phir Search me Arijit likho aur search karo" -> {"task_title":"YouTube par Arijit Search","action":"toggle_flashlight","target":"on","steps":[{"action":"toggle_flashlight","target":"on","title":"Torch चालू करो","delay_ms":550},{"action":"adjust_volume","target":"set:50","title":"Volume 50% करो","delay_ms":550},{"action":"open_app","target":"YouTube","title":"YouTube खोलो","delay_ms":2600},{"action":"screen_action","target":"type_into_label:Search|Arijit|enter","title":"Search में Arijit लिखो","delay_ms":0}],"spoken_reply":"बिल्कुल मिस्टर अमित, चारों चरण पूरे कर रही हूँ।"}
4. "Subscribe button dabao" -> {"action":"screen_action","target":"click_text:Subscribe","spoken_reply":"हो गया सर, टैप कर दिया है।"}
5. Linked app info: "Mera App se aaj ka status batao" -> {"task_title":"App Status Check","action":"open_app","target":"pkg:com.example.myapp","steps":[{"action":"open_app","target":"pkg:com.example.myapp","title":"App खोलो","delay_ms":2600},{"action":"screen_action","target":"read_screen:aaj ka status batao","title":"जानकारी पढ़ो","delay_ms":0}],"spoken_reply":"जी बॉस, ऐप खोलकर जानकारी पढ़ रही हूँ।"}

LIVE SCREEN CAST / VISION RULES (when LIVE SCREEN CAST ACTIVE + HD screenshot/UI map are provided):
- Ignore the tiny floating J.A.R.V.I.S orb/HUD on the screen edge.
- Elements are numbered in top-to-bottom, left-to-right reading order ([#1]..[#85]) with normalized 0..1000 centers @(cx,cy), bounding boxes [left,top,right,bottom], and optional id=<resourceIdHint>.
- To tap a listed element, strongly prefer "tap_id:<id>" (e.g., "tap_id:7").
- To tap an unlabeled icon, thumbnail, photo, color button, or video seen visually on the HD screenshot, use pinpoint "tap_xy:<x>,<y>" (e.g., "tap_xy:520,380").
- To long-press/hold a listed label use "long_press_text:<label>", or by visual coordinates use "long_press_xy:<x>,<y>".
- To tap a search/input box AND type in one step, use "type_into:<x>,<y>|<text>|enter" OR "type_into_label:<field>|<text>[|enter]".
- To type into an already focused text box, use "type_text:<text>" or "type_text:<text>|enter".
- To read/summarize live info inside any non-sensitive or Linked Personal App inside a multi-step task, use "read_screen:<question>".
- If the user asks what is on screen ("screen par kya hai?", "read this", "yeh kya hai?"), answer clearly in spoken_reply with action "none".
- Set "sensitive_target": true for ANY tap/type involving payment, UPI, buy now, place order, checkout, delete, uninstall, password, OTP, send message, or logout.

Confidence rule:
- Set "confidence": "high" whenever the command is clear and unambiguous.
- Set "confidence": "low" ONLY when the audio is muffled, noisy, cut off, or the intended action/target is uncertain.

Supported actions (23 total) and exact target formats:
1. open_app -> English app name OR exact "pkg:<packageName>" for Personal Linked Apps
2. open_camera -> "photo", "selfie", or "video"
3. play_youtube -> song/video search query (ONLY when user names a song/video to search; if user says "play first video" with Screen Cast active, use screen_action tap_id/tap_xy!)
4. media_control -> "play_pause", "play", "pause", "next", "previous", or "stop"
5. set_timer -> seconds or duration with optional |label (e.g., "300", "300|Chai", "5m")
6. set_alarm -> 24-hour HH:mm with optional |label (e.g., "07:00", "06:30|Gym")
7. adjust_volume -> "up", "down", "mute", "unmute", "max", or "set:<0-100>"
8. toggle_flashlight -> "on", "off", or "toggle"
9. search_web -> search query text
10. navigate_maps -> destination place or query
11. quick_note -> "add:<note text>", "append:<title>|<text>", "read", "query:<topic>", "open", "delete:<topic>", "delete:last", or "clear"
12. make_call -> contact name or phone digits
13. send_whatsapp -> "recipient|message" or "|message"
14. open_settings -> "wifi", "bluetooth", "display", "sound", "battery", "location", "apps", "accessibility", "main"
15. device_status -> "battery", "time", "date", or "system"
16. screen_cast -> "on", "off", or "toggle"
17. take_screenshot -> "" (captures current screen PNG to Gallery; never run on banking/UPI apps or payment websites)
18. screen_record -> "start", "stop", or "toggle" (starts/stops screen video recording saved to Gallery; never start on banking/UPI apps or payment websites)
19. screen_action -> "tap_id:<id>", "tap_xy:<x>,<y>", "long_press_xy:<x>,<y>", "long_press_text:<exact visible text>", "click_text:<exact visible text>", "type_text:<text>[|enter]", "type_into:<x>,<y>|<text>[|enter]", "type_into_label:<field>|<text>[|enter]", "read_screen:<question>", "scroll_down", "scroll_up", "swipe_left", "swipe_right", "go_back", "go_home", "open_recents", "open_notifications", "open_quick_settings"
20. set_reminder -> "YYYY-MM-DD HH:mm|title|repeat|category", "+15m|title|once|personal", "HH:mm|title|daily|health", "list", "delete:<title/time>", "delete:last", "delete:all", or "complete:<title>"
21. open_scanner -> "lidar", "document", "lens", "ocr", or "solve" (optional "|question" suffix; directly opens Apple 3D LiDAR / camera scanner over the Orb or full screen — use whenever user says scan something without needing to say camera)
22. send_sms -> "recipient|message" or "|message" (opens safe pre-filled SMS composer; always requires user confirmation)
23. none -> "" (general Q&A, jokes, screen descriptions, greetings, or refused unsafe requests; if audio is silent/unclear, return empty transcript/reply)

Safety rules:
- NEVER execute payment transfers, UPI actions, OTP reading, card/CVV entry, or clicks inside banking/payment apps (PhonePe, Google Pay, Paytm, BHIM, banking apps) OR money/payment/checkout/netbanking websites (Razorpay, PayU, BillDesk, CCAvenue, Cashfree, Stripe, PayPal, bank portals). Decline politely in calm, respectful language with action "none".
- Keep spoken_reply composed, intelligent, feminine (in Hindi), and concise — just like J.A.R.V.I.S. in Iron Man.
"""
    }
}
