package com.jarvislite.app.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.ai.GeminiApiClient
import com.jarvislite.app.ai.GeminiCallResult
import com.jarvislite.app.data.SecurePrefsManager
import com.jarvislite.app.executor.ActionExecutor
import com.jarvislite.app.model.ApiTestResult
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.DebugLogEntry
import com.jarvislite.app.model.ExecutionResult
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.model.PendingConfirmation
import com.jarvislite.app.model.PipelineStageStatus
import com.jarvislite.app.model.PipelineStatus
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.safety.SafetyDecision
import com.jarvislite.app.safety.SafetyPolicy
import com.jarvislite.app.voice.SpeechRecognizerManager
import com.jarvislite.app.voice.TextToSpeechManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class AssistantUiState(
    val isListening: Boolean = false,
    val isProcessing: Boolean = false,
    val partialTranscript: String = "",
    val textInput: String = "",
    val selectedLocale: SpeechLocaleOption = SpeechLocaleOption.HINGLISH,
    val micPermissionGranted: Boolean = false,
    val accessibilityEnabledInSettings: Boolean = false,
    val accessibilityServiceConnected: Boolean = false,
    val foregroundPackage: String? = null,
    val sensitiveAppActive: Boolean = false,
    val apiKeyConfigured: Boolean = false,
    val savedApiKey: String = "",
    val modelName: String = SecurePrefsManager.DEFAULT_MODEL,
    val confirmAllActions: Boolean = false,
    val storageModeLabel: String = "",
    val storageEncrypted: Boolean = true,
    val apiTestResult: ApiTestResult = ApiTestResult.Idle,
    val pipeline: PipelineStatus = PipelineStatus(),
    val logs: List<DebugLogEntry> = emptyList(),
    val pendingConfirmation: PendingConfirmation? = null,
    val killSwitchBanner: String? = null
)

class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = SecurePrefsManager(appContext)
    private val geminiClient = GeminiApiClient()
    private val actionExecutor = ActionExecutor(appContext)
    private val logIdGen = AtomicLong(1L)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private var activeCommandJob: Job? = null
    private var activeTestJob: Job? = null

    private val _uiState = MutableStateFlow(
        AssistantUiState(
            selectedLocale = SpeechLocaleOption.fromTag(prefs.getSpeechLocale()),
            apiKeyConfigured = prefs.getApiKey().isNotEmpty(),
            savedApiKey = prefs.getApiKey(),
            modelName = prefs.getModelName(),
            confirmAllActions = prefs.isConfirmAllActionsEnabled(),
            storageModeLabel = prefs.storageModeLabel,
            storageEncrypted = prefs.isEncrypted
        )
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private val ttsManager = TextToSpeechManager(appContext) { statusMessage ->
        appendLog(LogLevel.TTS, statusMessage)
    }

    private val speechManager = SpeechRecognizerManager(
        context = appContext,
        onListeningChanged = { listening ->
            _uiState.update { state ->
                state.copy(
                    isListening = listening,
                    partialTranscript = if (!listening) "" else state.partialTranscript
                )
            }
        },
        onPartialResult = { partial ->
            _uiState.update { state ->
                state.copy(
                    partialTranscript = partial,
                    pipeline = state.pipeline.copy(
                        recognizedSpeech = "Listening: \"$partial\"",
                        speechStatus = PipelineStageStatus.RUNNING
                    )
                )
            }
        },
        onFinalResult = { transcript ->
            appendLog(LogLevel.SPEECH, "Recognized (${_uiState.value.selectedLocale.tag}): \"$transcript\"")
            _uiState.update { state ->
                state.copy(
                    partialTranscript = "",
                    pipeline = PipelineStatus(
                        recognizedSpeech = transcript,
                        speechStatus = PipelineStageStatus.SUCCESS,
                        apiStatus = "Preparing Gemini request...",
                        apiStageStatus = PipelineStageStatus.RUNNING
                    )
                )
            }
            processUserCommand(transcript)
        },
        onError = { errorMsg ->
            appendLog(LogLevel.ERROR, "Speech error: $errorMsg")
            _uiState.update { state ->
                state.copy(
                    partialTranscript = "",
                    pipeline = state.pipeline.copy(
                        recognizedSpeech = errorMsg,
                        speechStatus = PipelineStageStatus.ERROR
                    )
                )
            }
        }
    )

    init {
        appendLog(LogLevel.INFO, "JarvisLite ready. Model: ${prefs.getModelName()} | Storage: ${prefs.storageModeLabel}")
        observeAccessibilityState()
        refreshSystemStatuses()
    }

    private fun observeAccessibilityState() {
        viewModelScope.launch {
            MyControlAccessibilityService.isConnected.collect { connected ->
                _uiState.update { it.copy(accessibilityServiceConnected = connected) }
            }
        }
        viewModelScope.launch {
            MyControlAccessibilityService.foregroundPackage.collect { pkg ->
                _uiState.update { it.copy(foregroundPackage = pkg) }
            }
        }
        viewModelScope.launch {
            MyControlAccessibilityService.isSensitiveAppActive.collect { active ->
                _uiState.update { it.copy(sensitiveAppActive = active) }
            }
        }
    }

    fun refreshSystemStatuses() {
        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val a11yEnabled = runCatching {
            MyControlAccessibilityService.isServiceEnabledInSettings(appContext)
        }.getOrDefault(false)

        _uiState.update { state ->
            state.copy(
                micPermissionGranted = micGranted,
                accessibilityEnabledInSettings = a11yEnabled,
                accessibilityServiceConnected = MyControlAccessibilityService.isConnected.value,
                apiKeyConfigured = prefs.getApiKey().isNotEmpty(),
                savedApiKey = prefs.getApiKey(),
                modelName = prefs.getModelName(),
                confirmAllActions = prefs.isConfirmAllActionsEnabled()
            )
        }
    }

    fun onTextInputChange(value: String) {
        _uiState.update { it.copy(textInput = value) }
    }

    fun onLocaleChange(locale: SpeechLocaleOption) {
        prefs.setSpeechLocale(locale.tag)
        _uiState.update { it.copy(selectedLocale = locale) }
        appendLog(LogLevel.INFO, "Speech locale switched to ${locale.label}")
    }

    fun startVoiceListening() {
        refreshSystemStatuses()
        if (!_uiState.value.micPermissionGranted) {
            val msg = "Microphone permission is inactive. Grant RECORD_AUDIO first."
            appendLog(LogLevel.ERROR, msg)
            _uiState.update {
                it.copy(
                    pipeline = it.pipeline.copy(
                        recognizedSpeech = msg,
                        speechStatus = PipelineStageStatus.ERROR
                    )
                )
            }
            return
        }

        // Re-arm execution when user intentionally starts a new command.
        MyControlAccessibilityService.emergencyStopped.set(false)
        _uiState.update {
            it.copy(
                killSwitchBanner = null,
                partialTranscript = "",
                pipeline = PipelineStatus(
                    recognizedSpeech = "Listening (${it.selectedLocale.tag})...",
                    speechStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        appendLog(LogLevel.SPEECH, "Listening started (${_uiState.value.selectedLocale.tag})...")
        speechManager.startListening(_uiState.value.selectedLocale.tag)
    }

    fun stopVoiceListening() {
        speechManager.stopListening()
    }

    fun submitTextCommand() {
        val command = _uiState.value.textInput.trim()
        if (command.isEmpty()) return

        MyControlAccessibilityService.emergencyStopped.set(false)
        appendLog(LogLevel.SPEECH, "Text command: \"$command\"")
        _uiState.update { state ->
            state.copy(
                textInput = "",
                killSwitchBanner = null,
                pipeline = PipelineStatus(
                    recognizedSpeech = command,
                    speechStatus = PipelineStageStatus.SUCCESS,
                    apiStatus = "Preparing Gemini request...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        processUserCommand(command)
    }

    private fun processUserCommand(command: String) {
        activeCommandJob?.cancel()
        val apiKey = prefs.getApiKey()
        val model = prefs.getModelName()
        val localeTag = _uiState.value.selectedLocale.tag
        val fgPkg = MyControlAccessibilityService.foregroundPackage.value

        if (apiKey.isEmpty()) {
            val msg = "Missing Gemini API Key. Open Settings to save your key."
            appendLog(LogLevel.ERROR, msg)
            _uiState.update { state ->
                state.copy(
                    isProcessing = false,
                    pipeline = state.pipeline.copy(
                        apiStatus = msg,
                        apiStageStatus = PipelineStageStatus.ERROR
                    )
                )
            }
            return
        }

        _uiState.update { state ->
            state.copy(
                isProcessing = true,
                pipeline = state.pipeline.copy(
                    apiStatus = "Calling $model...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        appendLog(LogLevel.API, "POST generateContent -> model=$model (locale=$localeTag)")

        activeCommandJob = viewModelScope.launch {
            when (val result = geminiClient.interpretCommand(
                apiKey = apiKey,
                model = model,
                userCommand = command,
                localeTag = localeTag,
                foregroundPackage = fgPkg
            )) {
                is GeminiCallResult.Error -> {
                    appendLog(LogLevel.ERROR, "Gemini API error (${result.latencyMs} ms): ${result.errorMessage}")
                    if (result.rawBodySnippet.isNotBlank()) {
                        appendLog(LogLevel.ERROR, "Response snippet: ${result.rawBodySnippet}")
                    }
                    _uiState.update { state ->
                        state.copy(
                            isProcessing = false,
                            pipeline = state.pipeline.copy(
                                apiStatus = "Failed (${result.latencyMs} ms): ${result.errorMessage}",
                                apiStageStatus = PipelineStageStatus.ERROR,
                                parsedJson = "—",
                                jsonStatus = PipelineStageStatus.ERROR,
                                executionResult = "Skipped due to API error",
                                executionStatus = PipelineStageStatus.IDLE
                            )
                        )
                    }
                }

                is GeminiCallResult.Success -> {
                    val action = result.action
                    appendLog(
                        LogLevel.API,
                        "HTTP ${result.httpCode} OK in ${result.latencyMs} ms"
                    )
                    appendLog(LogLevel.JSON, action.rawJson)
                    _uiState.update { state ->
                        state.copy(
                            isProcessing = false,
                            pipeline = state.pipeline.copy(
                                apiStatus = "HTTP ${result.httpCode} OK (${result.latencyMs} ms)",
                                apiStageStatus = PipelineStageStatus.SUCCESS,
                                parsedJson = action.rawJson,
                                jsonStatus = PipelineStageStatus.SUCCESS
                            )
                        )
                    }
                    evaluateAndDispatch(action)
                }
            }
        }
    }

    private fun evaluateAndDispatch(action: AssistantAction) {
        if (MyControlAccessibilityService.emergencyStopped.get()) {
            val msg = "Aborted: Emergency Stop / Kill Switch is active."
            appendLog(LogLevel.KILL, msg)
            _uiState.update {
                it.copy(
                    pipeline = it.pipeline.copy(
                        executionResult = msg,
                        executionStatus = PipelineStageStatus.WARNING
                    )
                )
            }
            return
        }

        val currentFg = MyControlAccessibilityService.foregroundPackage.value
        when (val decision = SafetyPolicy.evaluate(
            action = action,
            foregroundPackage = currentFg,
            confirmAllActions = prefs.isConfirmAllActionsEnabled()
        )) {
            is SafetyDecision.HardBlock -> {
                appendLog(LogLevel.SAFETY, "HARD BLOCK: ${decision.reason}")
                _uiState.update {
                    it.copy(
                        pipeline = it.pipeline.copy(
                            executionResult = decision.reason,
                            executionStatus = PipelineStageStatus.ERROR
                        )
                    )
                }
                ttsManager.speak("Safety block enabled for banking and payment apps.")
            }

            is SafetyDecision.RequireConfirmation -> {
                appendLog(LogLevel.SAFETY, "Awaiting user confirmation: ${decision.reason}")
                _uiState.update {
                    it.copy(
                        pendingConfirmation = PendingConfirmation(action, decision.reason),
                        pipeline = it.pipeline.copy(
                            executionResult = "Awaiting confirmation: ${decision.reason}",
                            executionStatus = PipelineStageStatus.WARNING
                        )
                    )
                }
            }

            is SafetyDecision.Allow -> executeActionNow(action)
        }
    }

    fun confirmPendingAction() {
        val pending = _uiState.value.pendingConfirmation ?: return
        _uiState.update { it.copy(pendingConfirmation = null) }
        appendLog(LogLevel.SAFETY, "User confirmed '${pending.action.rawActionName}' -> '${pending.action.target}'")
        executeActionNow(pending.action)
    }

    fun dismissPendingAction() {
        val pending = _uiState.value.pendingConfirmation ?: return
        _uiState.update {
            it.copy(
                pendingConfirmation = null,
                pipeline = it.pipeline.copy(
                    executionResult = "Canceled by user.",
                    executionStatus = PipelineStageStatus.WARNING
                )
            )
        }
        appendLog(LogLevel.SAFETY, "User canceled '${pending.action.rawActionName}'.")
    }

    private fun executeActionNow(action: AssistantAction) {
        if (MyControlAccessibilityService.emergencyStopped.get()) {
            val msg = "Aborted: Emergency Stop / Kill Switch is active."
            appendLog(LogLevel.KILL, msg)
            _uiState.update {
                it.copy(
                    pipeline = it.pipeline.copy(
                        executionResult = msg,
                        executionStatus = PipelineStageStatus.WARNING
                    )
                )
            }
            return
        }

        val outcome = actionExecutor.execute(action)
        when (outcome) {
            is ExecutionResult.Success -> {
                appendLog(LogLevel.EXEC, outcome.message)
                _uiState.update {
                    it.copy(
                        pipeline = it.pipeline.copy(
                            executionResult = outcome.message,
                            executionStatus = PipelineStageStatus.SUCCESS
                        )
                    )
                }
                if (action.spokenReply.isNotBlank()) {
                    appendLog(LogLevel.TTS, "Speaking: \"${action.spokenReply}\"")
                    ttsManager.speak(action.spokenReply)
                }
            }

            is ExecutionResult.Blocked -> {
                appendLog(LogLevel.SAFETY, "BLOCKED: ${outcome.reason}")
                _uiState.update {
                    it.copy(
                        pipeline = it.pipeline.copy(
                            executionResult = outcome.reason,
                            executionStatus = PipelineStageStatus.WARNING
                        )
                    )
                }
                ttsManager.speak("This action was blocked for safety.")
            }

            is ExecutionResult.Error -> {
                appendLog(LogLevel.ERROR, "Execution failed: ${outcome.message}")
                _uiState.update {
                    it.copy(
                        pipeline = it.pipeline.copy(
                            executionResult = outcome.message,
                            executionStatus = PipelineStageStatus.ERROR
                        )
                    )
                }
                ttsManager.speak("Sorry, I could not complete that action.")
            }
        }
    }

    fun triggerEmergencyKillSwitch() {
        MyControlAccessibilityService.emergencyStopped.set(true)
        activeCommandJob?.cancel()
        activeCommandJob = null
        activeTestJob?.cancel()
        activeTestJob = null
        geminiClient.cancelAll()
        speechManager.cancel()
        ttsManager.stop()
        val torchOff = actionExecutor.turnFlashlightOffIfActive()

        val summary = buildString {
            append("EMERGENCY STOP triggered: canceled voice, AI requests, TTS, pending actions")
            if (torchOff) append(", and turned flashlight OFF")
            append(".")
        }

        appendLog(LogLevel.KILL, summary)
        _uiState.update { state ->
            state.copy(
                isListening = false,
                isProcessing = false,
                partialTranscript = "",
                pendingConfirmation = null,
                killSwitchBanner = "Stopped. Tap Mic or Send to resume.",
                pipeline = state.pipeline.copy(
                    apiStatus = "Canceled by Kill Switch",
                    apiStageStatus = PipelineStageStatus.WARNING,
                    executionResult = summary,
                    executionStatus = PipelineStageStatus.WARNING
                )
            )
        }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
        appendLog(LogLevel.INFO, "Console cleared.")
    }

    fun saveSettings(apiKey: String, modelName: String, confirmAll: Boolean) {
        prefs.setApiKey(apiKey)
        prefs.setModelName(modelName)
        prefs.setConfirmAllActionsEnabled(confirmAll)

        val savedModel = prefs.getModelName()
        val savedKey = prefs.getApiKey()
        _uiState.update {
            it.copy(
                savedApiKey = savedKey,
                apiKeyConfigured = savedKey.isNotEmpty(),
                modelName = savedModel,
                confirmAllActions = confirmAll
            )
        }
        appendLog(
            LogLevel.INFO,
            "Settings saved. Model=$savedModel | API Key=${if (savedKey.isNotEmpty()) "Configured" else "Empty"} | ConfirmAll=$confirmAll"
        )
    }

    fun clearApiKey() {
        prefs.clearApiKey()
        _uiState.update {
            it.copy(
                savedApiKey = "",
                apiKeyConfigured = false,
                apiTestResult = ApiTestResult.Idle
            )
        }
        appendLog(LogLevel.INFO, "Gemini API key cleared from secure storage.")
    }

    fun testApiConnection(apiKey: String, modelName: String) {
        activeTestJob?.cancel()
        val cleanModel = modelName.trim().removePrefix("models/").ifEmpty { SecurePrefsManager.DEFAULT_MODEL }
        _uiState.update { it.copy(apiTestResult = ApiTestResult.Testing) }
        appendLog(LogLevel.API, "Testing connection to model=$cleanModel...")

        activeTestJob = viewModelScope.launch {
            val result = geminiClient.testConnection(apiKey, cleanModel)
            _uiState.update { it.copy(apiTestResult = result) }
            when (result) {
                is ApiTestResult.Success -> appendLog(
                    LogLevel.API,
                    "Connection test PASSED (${result.model}, ${result.latencyMs} ms): ${result.reply}"
                )
                is ApiTestResult.Failure -> appendLog(
                    LogLevel.ERROR,
                    "Connection test FAILED: ${result.errorMessage}"
                )
                else -> Unit
            }
        }
    }

    fun resetApiTestResult() {
        _uiState.update { it.copy(apiTestResult = ApiTestResult.Idle) }
    }

    fun logUiMessage(level: LogLevel, message: String) {
        appendLog(level, message)
    }

    private fun appendLog(level: LogLevel, message: String) {
        val entry = DebugLogEntry(
            id = logIdGen.getAndIncrement(),
            timestamp = timeFormatter.format(Date()),
            level = level,
            message = message
        )
        _uiState.update { state ->
            val updated = (state.logs + entry).takeLast(MAX_LOG_ENTRIES)
            state.copy(logs = updated)
        }
    }

    override fun onCleared() {
        activeCommandJob?.cancel()
        activeTestJob?.cancel()
        geminiClient.cancelAll()
        speechManager.destroy()
        ttsManager.shutdown()
        actionExecutor.release()
        super.onCleared()
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 120
    }
}
