package com.jarvislite.app.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.ai.GeminiApiClient
import com.jarvislite.app.ai.GeminiCallResult
import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.data.SecurePrefsManager
import com.jarvislite.app.executor.ActionExecutor
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.ApiTestResult
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.ChatTurn
import com.jarvislite.app.model.DebugLogEntry
import com.jarvislite.app.model.ExecutionResult
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.model.PendingConfirmation
import com.jarvislite.app.model.PipelineStageStatus
import com.jarvislite.app.model.PipelineStatus
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.model.VoiceCaptureMode
import com.jarvislite.app.safety.SafetyDecision
import com.jarvislite.app.safety.SafetyPolicy
import com.jarvislite.app.voice.DirectAudioRecorder
import com.jarvislite.app.voice.SpeechRecognizerManager
import com.jarvislite.app.voice.TextToSpeechManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
    val isHearingSpeech: Boolean = false,
    val isProcessing: Boolean = false,
    val voiceRmsLevel: Float = 0f,
    val partialTranscript: String = "",
    val textInput: String = "",
    val selectedLocale: SpeechLocaleOption = SpeechLocaleOption.HINGLISH,
    val voiceCaptureMode: VoiceCaptureMode = VoiceCaptureMode.AUTO,
    val activeVoiceEngineLabel: String = "Direct Audio",
    val micPermissionGranted: Boolean = false,
    val contactsPermissionGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val isOverlayRunning: Boolean = false,
    val accessibilityEnabledInSettings: Boolean = false,
    val accessibilityServiceConnected: Boolean = false,
    val foregroundPackage: String? = null,
    val sensitiveAppActive: Boolean = false,
    val apiKeyConfigured: Boolean = false,
    val savedApiKey: String = "",
    val modelName: String = SecurePrefsManager.DEFAULT_MODEL,
    val confirmAllActions: Boolean = false,
    val fastLocalMode: Boolean = true,
    val handsFreeMode: Boolean = false,
    val isMuted: Boolean = false,
    val storageModeLabel: String = "",
    val storageEncrypted: Boolean = true,
    val apiTestResult: ApiTestResult = ApiTestResult.Idle,
    val suggestSystemVoicePopup: Boolean = false,
    val lastOverlayError: String = "",
    val latestUserText: String = "",
    val latestAssistantReply: String = "",
    val latestActionSummary: String = "",
    val chatHistory: List<ChatTurn> = emptyList(),
    val pipeline: PipelineStatus = PipelineStatus(),
    val logs: List<DebugLogEntry> = emptyList(),
    val pendingConfirmation: PendingConfirmation? = null,
    val killSwitchBanner: String? = null
)

/**
 * App-scoped singleton engine shared by AssistantViewModel (in-app UI) and
 * JarvisOverlayService (floating Jarvis orb over other apps).
 *
 * v3.0: Combines DirectAudioRecorder (AudioRecord + VAD -> Gemini multimodal audio)
 * with fixed SpeechRecognizerManager so voice works reliably in BOTH foreground and background.
 */
class JarvisEngine private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = SecurePrefsManager(appContext)
    private val geminiClient = GeminiApiClient()
    private val actionExecutor = ActionExecutor(appContext)
    private val logIdGen = AtomicLong(1L)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val shortTimeFormatter = SimpleDateFormat("hh:mm a", Locale.US)

    private var activeCommandJob: Job? = null
    private var activeTestJob: Job? = null
    private var handsFreeJob: Job? = null
    private var ttsFallbackJob: Job? = null
    private var consecutiveEmptyAutoListenCount: Int = 0

    @Volatile
    private var pendingAutoListenUtteranceId: String? = null

    @Volatile
    private var isUiInForeground: Boolean = false

    @Volatile
    private var usingDirectRecorderForCurrentSession: Boolean = false

    private val _state = MutableStateFlow(
        AssistantUiState(
            selectedLocale = SpeechLocaleOption.fromTag(prefs.getSpeechLocale()),
            voiceCaptureMode = VoiceCaptureMode.fromId(prefs.getVoiceCaptureMode()),
            apiKeyConfigured = prefs.getApiKey().isNotEmpty(),
            savedApiKey = prefs.getApiKey(),
            modelName = prefs.getModelName(),
            confirmAllActions = prefs.isConfirmAllActionsEnabled(),
            fastLocalMode = prefs.isFastLocalModeEnabled(),
            handsFreeMode = prefs.isHandsFreeModeEnabled(),
            isMuted = prefs.isMuted(),
            storageModeLabel = prefs.storageModeLabel,
            storageEncrypted = prefs.isEncrypted
        )
    )
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    private val ttsManager = TextToSpeechManager(appContext) { statusMessage ->
        appendLog(LogLevel.TTS, statusMessage)
    }.apply {
        isMuted = prefs.isMuted()
        onUtteranceDone = { utteranceId ->
            if (utteranceId.isNotEmpty() && utteranceId == pendingAutoListenUtteranceId) {
                pendingAutoListenUtteranceId = null
                ttsFallbackJob?.cancel()
                ttsFallbackJob = null
                scheduleHandsFreeListen(550L)
            }
        }
    }

    private val directAudioRecorder = DirectAudioRecorder(
        onListeningChanged = { listening ->
            _state.update { s ->
                s.copy(
                    isListening = listening,
                    isHearingSpeech = if (!listening) false else s.isHearingSpeech,
                    voiceRmsLevel = if (!listening) 0f else s.voiceRmsLevel
                )
            }
        },
        onRmsChanged = { rms ->
            _state.update { it.copy(voiceRmsLevel = rms) }
        },
        onSpeechDetectedChanged = { hearing ->
            _state.update { it.copy(isHearingSpeech = hearing) }
        },
        onStatusUpdate = { status ->
            _state.update { s ->
                s.copy(
                    partialTranscript = status,
                    pipeline = s.pipeline.copy(
                        recognizedSpeech = status,
                        speechStatus = PipelineStageStatus.RUNNING
                    )
                )
            }
        },
        onAudioCaptured = { wavBytes, durationMs ->
            consecutiveEmptyAutoListenCount = 0
            playFeedbackTone(ToneGenerator.TONE_PROP_ACK, 80)
            processCapturedAudio(wavBytes, durationMs)
        },
        onError = { errorMsg ->
            if (!handleQuietAutoListenRetry(errorMsg, sourceLabel = "Direct Audio")) {
                appendLog(LogLevel.ERROR, "Direct Audio error: $errorMsg")
                _state.update { s ->
                    s.copy(
                        isHearingSpeech = false,
                        partialTranscript = "",
                        voiceRmsLevel = 0f,
                        lastOverlayError = errorMsg,
                        suggestSystemVoicePopup = true,
                        pipeline = s.pipeline.copy(
                            recognizedSpeech = errorMsg,
                            speechStatus = PipelineStageStatus.ERROR
                        )
                    )
                }
            }
        }
    )

    private val speechManager = SpeechRecognizerManager(
        context = appContext,
        onListeningChanged = { listening ->
            _state.update { s ->
                s.copy(
                    isListening = listening,
                    isHearingSpeech = if (!listening) false else s.isHearingSpeech,
                    partialTranscript = if (!listening) "" else s.partialTranscript,
                    voiceRmsLevel = if (!listening) 0f else s.voiceRmsLevel
                )
            }
        },
        onRmsChanged = { rms ->
            _state.update { s ->
                s.copy(
                    voiceRmsLevel = rms,
                    isHearingSpeech = s.isListening && rms > 0.35f
                )
            }
        },
        onPartialResult = { partial ->
            _state.update { s ->
                s.copy(
                    isHearingSpeech = true,
                    partialTranscript = partial,
                    pipeline = s.pipeline.copy(
                        recognizedSpeech = "Listening: \"$partial\"",
                        speechStatus = PipelineStageStatus.RUNNING
                    )
                )
            }
        },
        onFinalResult = { transcript ->
            handleTranscript(transcript, _state.value.selectedLocale.tag)
        },
        onError = { errorMsg, offerPopup ->
            if (!handleQuietAutoListenRetry(errorMsg, sourceLabel = "Speech")) {
                appendLog(LogLevel.ERROR, "Speech error: $errorMsg")
                _state.update { s ->
                    s.copy(
                        isHearingSpeech = false,
                        partialTranscript = "",
                        voiceRmsLevel = 0f,
                        lastOverlayError = errorMsg,
                        suggestSystemVoicePopup = offerPopup,
                        pipeline = s.pipeline.copy(
                            recognizedSpeech = errorMsg,
                            speechStatus = PipelineStageStatus.ERROR
                        )
                    )
                }
            }
        },
        onDiagnostic = { info ->
            appendLog(LogLevel.INFO, info)
        }
    )

    init {
        appendLog(
            LogLevel.INFO,
            "JarvisLite v3.0 ready | Model=${prefs.getModelName()} | VoiceMode=${prefs.getVoiceCaptureMode()} | ${prefs.storageModeLabel}"
        )
        observeAccessibilityState()
        refreshSystemStatuses()
    }

    private fun observeAccessibilityState() {
        scope.launch {
            MyControlAccessibilityService.isConnected.collect { connected ->
                _state.update { it.copy(accessibilityServiceConnected = connected) }
            }
        }
        scope.launch {
            MyControlAccessibilityService.foregroundPackage.collect { pkg ->
                _state.update { it.copy(foregroundPackage = pkg) }
            }
        }
        scope.launch {
            MyControlAccessibilityService.isSensitiveAppActive.collect { active ->
                _state.update { it.copy(sensitiveAppActive = active) }
            }
        }
    }

    fun setUiInForeground(inForeground: Boolean) {
        isUiInForeground = inForeground
    }

    fun isUiVisible(): Boolean = isUiInForeground

    fun setOverlayRunning(running: Boolean) {
        _state.update { it.copy(isOverlayRunning = running) }
    }

    fun refreshSystemStatuses() {
        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val contactsGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val overlayGranted = Settings.canDrawOverlays(appContext)
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryIgnored = powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) == true
        val a11yEnabled = runCatching {
            MyControlAccessibilityService.isServiceEnabledInSettings(appContext)
        }.getOrDefault(false)
        val mode = VoiceCaptureMode.fromId(prefs.getVoiceCaptureMode())
        val hasKey = prefs.getApiKey().isNotEmpty()

        _state.update { s ->
            s.copy(
                micPermissionGranted = micGranted,
                contactsPermissionGranted = contactsGranted,
                overlayPermissionGranted = overlayGranted,
                batteryOptimizationIgnored = batteryIgnored,
                accessibilityEnabledInSettings = a11yEnabled,
                accessibilityServiceConnected = MyControlAccessibilityService.isConnected.value,
                apiKeyConfigured = hasKey,
                savedApiKey = prefs.getApiKey(),
                modelName = prefs.getModelName(),
                confirmAllActions = prefs.isConfirmAllActionsEnabled(),
                fastLocalMode = prefs.isFastLocalModeEnabled(),
                handsFreeMode = prefs.isHandsFreeModeEnabled(),
                isMuted = prefs.isMuted(),
                voiceCaptureMode = mode,
                activeVoiceEngineLabel = computeEngineLabel(mode, hasKey)
            )
        }
    }

    private fun computeEngineLabel(mode: VoiceCaptureMode, hasKey: Boolean): String {
        return when {
            mode == VoiceCaptureMode.GEMINI_AUDIO -> "Gemini Direct Audio"
            mode == VoiceCaptureMode.AUTO && hasKey -> "Gemini Direct Audio"
            else -> "Android Speech"
        }
    }

    fun onTextInputChange(value: String) {
        _state.update { it.copy(textInput = value) }
    }

    fun onLocaleChange(locale: SpeechLocaleOption) {
        prefs.setSpeechLocale(locale.tag)
        _state.update { it.copy(selectedLocale = locale) }
        appendLog(LogLevel.INFO, "Speech locale switched to ${locale.label}")
    }

    fun setVoiceCaptureMode(mode: VoiceCaptureMode) {
        prefs.setVoiceCaptureMode(mode.id)
        val hasKey = prefs.getApiKey().isNotEmpty()
        _state.update {
            it.copy(
                voiceCaptureMode = mode,
                activeVoiceEngineLabel = computeEngineLabel(mode, hasKey)
            )
        }
        appendLog(LogLevel.INFO, "Voice engine mode set to ${mode.label}")
    }

    fun toggleFastLocalMode(enabled: Boolean) {
        prefs.setFastLocalModeEnabled(enabled)
        _state.update { it.copy(fastLocalMode = enabled) }
        appendLog(LogLevel.INFO, "Instant Local Fast-Path: ${if (enabled) "ON" else "OFF"}")
    }

    fun toggleHandsFreeMode(enabled: Boolean) {
        prefs.setHandsFreeModeEnabled(enabled)
        _state.update { it.copy(handsFreeMode = enabled) }
        consecutiveEmptyAutoListenCount = 0
        if (!enabled) {
            handsFreeJob?.cancel()
            handsFreeJob = null
            ttsFallbackJob?.cancel()
            ttsFallbackJob = null
            pendingAutoListenUtteranceId = null
            appendLog(LogLevel.INFO, "Hands-Free Auto-Listen: OFF")
        } else {
            appendLog(LogLevel.INFO, "Hands-Free Auto-Listen: ON")
            if (_state.value.micPermissionGranted &&
                !_state.value.isListening &&
                !_state.value.isProcessing &&
                !MyControlAccessibilityService.emergencyStopped.get()
            ) {
                startVoiceListening()
            }
        }
    }

    fun toggleMute() {
        val next = !_state.value.isMuted
        prefs.setMuted(next)
        ttsManager.isMuted = next
        if (next) {
            ttsManager.stop()
            ttsFallbackJob?.cancel()
            ttsFallbackJob = null
            pendingAutoListenUtteranceId = null
        }
        _state.update { it.copy(isMuted = next) }
        appendLog(LogLevel.TTS, "Voice replies ${if (next) "MUTED" else "UNMUTED"}.")
    }

    fun replayLatestReply() {
        val reply = _state.value.latestAssistantReply
        if (reply.isNotBlank()) {
            ttsManager.isMuted = false
            prefs.setMuted(false)
            _state.update { it.copy(isMuted = false) }
            ttsManager.speak(reply)
        }
    }

    fun toggleVoiceListening() {
        if (_state.value.isListening) {
            stopVoiceListening()
        } else {
            consecutiveEmptyAutoListenCount = 0
            startVoiceListening()
        }
    }

    fun startVoiceListening() {
        refreshSystemStatuses()
        if (!_state.value.micPermissionGranted) {
            val msg = "Microphone permission is inactive. Grant RECORD_AUDIO in the app first."
            appendLog(LogLevel.ERROR, msg)
            _state.update {
                it.copy(
                    lastOverlayError = msg,
                    pipeline = it.pipeline.copy(
                        recognizedSpeech = msg,
                        speechStatus = PipelineStageStatus.ERROR
                    )
                )
            }
            return
        }

        handsFreeJob?.cancel()
        handsFreeJob = null
        ttsFallbackJob?.cancel()
        ttsFallbackJob = null
        pendingAutoListenUtteranceId = null
        ttsManager.stop()
        MyControlAccessibilityService.emergencyStopped.set(false)

        val mode = _state.value.voiceCaptureMode
        val hasKey = prefs.getApiKey().isNotEmpty()
        val useDirectAudio = mode == VoiceCaptureMode.GEMINI_AUDIO ||
            (mode == VoiceCaptureMode.AUTO && hasKey)

        if (useDirectAudio && !hasKey) {
            val msg = "Gemini Direct Audio needs your API key in Settings. Switching to Android Speech..."
            appendLog(LogLevel.SAFETY, msg)
            _state.update { it.copy(lastOverlayError = msg) }
        }

        val actuallyDirect = useDirectAudio && hasKey
        usingDirectRecorderForCurrentSession = actuallyDirect
        playFeedbackTone(ToneGenerator.TONE_PROP_BEEP, 90)

        _state.update {
            it.copy(
                killSwitchBanner = null,
                suggestSystemVoicePopup = false,
                lastOverlayError = "",
                isHearingSpeech = false,
                partialTranscript = "",
                activeVoiceEngineLabel = if (actuallyDirect) "Gemini Direct Audio" else "Android Speech",
                pipeline = PipelineStatus(
                    recognizedSpeech = if (actuallyDirect) {
                        "Direct Audio listening... Speak now"
                    } else {
                        "Listening (${it.selectedLocale.tag})..."
                    },
                    speechStatus = PipelineStageStatus.RUNNING
                )
            )
        }

        if (actuallyDirect) {
            speechManager.cancel()
            appendLog(LogLevel.SPEECH, "Started Direct AudioRecorder (16kHz WAV -> Gemini).")
            directAudioRecorder.startRecording()
        } else {
            directAudioRecorder.cancel()
            appendLog(LogLevel.SPEECH, "Started Android SpeechRecognizer (${_state.value.selectedLocale.tag}).")
            speechManager.startListening(_state.value.selectedLocale.tag)
        }
    }

    fun stopVoiceListening() {
        if (usingDirectRecorderForCurrentSession && directAudioRecorder.isRecording()) {
            directAudioRecorder.stopAndSubmit()
        } else {
            speechManager.stopListening()
        }
    }

    fun handleExternalTranscript(transcript: String, source: String) {
        val clean = transcript.trim()
        if (clean.isEmpty()) return
        MyControlAccessibilityService.emergencyStopped.set(false)
        _state.update {
            it.copy(
                suggestSystemVoicePopup = false,
                killSwitchBanner = null,
                lastOverlayError = ""
            )
        }
        handleTranscript(clean, source)
    }

    private fun processCapturedAudio(wavBytes: ByteArray, durationMs: Long) {
        activeCommandJob?.cancel()
        val apiKey = prefs.getApiKey()
        val model = prefs.getModelName()
        val localeTag = _state.value.selectedLocale.tag
        val fgPkg = MyControlAccessibilityService.foregroundPackage.value
        val history = _state.value.chatHistory

        if (apiKey.isEmpty()) {
            val msg = "Gemini API key missing for Direct Audio. Add key in Settings."
            appendLog(LogLevel.ERROR, msg)
            _state.update {
                it.copy(
                    isProcessing = false,
                    lastOverlayError = msg,
                    pipeline = it.pipeline.copy(
                        apiStatus = msg,
                        apiStageStatus = PipelineStageStatus.ERROR
                    )
                )
            }
            return
        }

        val kb = (wavBytes.size / 1024).coerceAtLeast(1)
        appendLog(LogLevel.API, "POST audio/wav (${kb}KB, ${durationMs}ms) -> $model")
        _state.update { s ->
            s.copy(
                isProcessing = true,
                partialTranscript = "Sending audio to Gemini...",
                pipeline = s.pipeline.copy(
                    recognizedSpeech = "Captured ${durationMs / 1000.0}s audio (${kb}KB)",
                    speechStatus = PipelineStageStatus.SUCCESS,
                    apiStatus = "Sending audio to $model...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }

        activeCommandJob = scope.launch {
            when (
                val result = geminiClient.interpretAudioCommand(
                    apiKey = apiKey,
                    model = model,
                    wavBytes = wavBytes,
                    localeTag = localeTag,
                    foregroundPackage = fgPkg,
                    recentHistory = history
                )
            ) {
                is GeminiCallResult.Error -> {
                    appendLog(
                        LogLevel.ERROR,
                        "Gemini Audio error (${result.latencyMs} ms): ${result.errorMessage}"
                    )
                    if (result.rawBodySnippet.isNotBlank()) {
                        appendLog(LogLevel.ERROR, "Response snippet: ${result.rawBodySnippet}")
                    }
                    _state.update { s ->
                        s.copy(
                            isProcessing = false,
                            lastOverlayError = result.errorMessage,
                            latestAssistantReply = result.errorMessage,
                            pipeline = s.pipeline.copy(
                                apiStatus = "Audio API failed (${result.latencyMs} ms): ${result.errorMessage}",
                                apiStageStatus = PipelineStageStatus.ERROR,
                                parsedJson = "—",
                                jsonStatus = PipelineStageStatus.ERROR,
                                executionResult = "Skipped due to API error",
                                executionStatus = PipelineStageStatus.IDLE
                            )
                        )
                    }
                    speakReply("Audio command process nahi ho paya. Debug console check kijiye.", autoFollowUp = false)
                }

                is GeminiCallResult.Success -> {
                    val action = result.action
                    val heardText = action.transcript.ifBlank { "(Voice command)" }
                    appendLog(LogLevel.SPEECH, "Transcribed: \"$heardText\"")
                    appendLog(LogLevel.API, "HTTP ${result.httpCode} OK in ${result.latencyMs} ms")
                    appendLog(LogLevel.JSON, action.rawJson)
                    _state.update { s ->
                        s.copy(
                            isProcessing = false,
                            lastOverlayError = "",
                            latestUserText = heardText,
                            pipeline = s.pipeline.copy(
                                recognizedSpeech = heardText,
                                speechStatus = PipelineStageStatus.SUCCESS,
                                apiStatus = "HTTP ${result.httpCode} OK (${result.latencyMs} ms)",
                                apiStageStatus = PipelineStageStatus.SUCCESS,
                                parsedJson = action.rawJson,
                                jsonStatus = PipelineStageStatus.SUCCESS
                            )
                        )
                    }
                    evaluateAndDispatch(heardText, action)
                }
            }
        }
    }

    fun submitTextCommand() {
        val command = _state.value.textInput.trim()
        if (command.isEmpty()) return

        handsFreeJob?.cancel()
        handsFreeJob = null
        ttsFallbackJob?.cancel()
        ttsFallbackJob = null
        pendingAutoListenUtteranceId = null
        consecutiveEmptyAutoListenCount = 0
        MyControlAccessibilityService.emergencyStopped.set(false)
        appendLog(LogLevel.SPEECH, "Text command: \"$command\"")
        _state.update { state ->
            state.copy(
                textInput = "",
                killSwitchBanner = null,
                suggestSystemVoicePopup = false,
                lastOverlayError = "",
                latestUserText = command,
                pipeline = PipelineStatus(
                    recognizedSpeech = command,
                    speechStatus = PipelineStageStatus.SUCCESS,
                    apiStatus = "Analyzing command...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        processUserCommand(command)
    }

    fun runQuickCommand(command: String) {
        handsFreeJob?.cancel()
        handsFreeJob = null
        ttsFallbackJob?.cancel()
        ttsFallbackJob = null
        pendingAutoListenUtteranceId = null
        consecutiveEmptyAutoListenCount = 0
        MyControlAccessibilityService.emergencyStopped.set(false)
        appendLog(LogLevel.SPEECH, "Quick command: \"$command\"")
        _state.update { state ->
            state.copy(
                killSwitchBanner = null,
                suggestSystemVoicePopup = false,
                lastOverlayError = "",
                latestUserText = command,
                pipeline = PipelineStatus(
                    recognizedSpeech = command,
                    speechStatus = PipelineStageStatus.SUCCESS,
                    apiStatus = "Analyzing command...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        processUserCommand(command)
    }

    private fun handleTranscript(transcript: String, sourceTag: String) {
        consecutiveEmptyAutoListenCount = 0
        appendLog(LogLevel.SPEECH, "Recognized ($sourceTag): \"$transcript\"")
        _state.update { state ->
            state.copy(
                partialTranscript = "",
                isHearingSpeech = false,
                voiceRmsLevel = 0f,
                lastOverlayError = "",
                latestUserText = transcript,
                pipeline = PipelineStatus(
                    recognizedSpeech = transcript,
                    speechStatus = PipelineStageStatus.SUCCESS,
                    apiStatus = "Analyzing command...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        processUserCommand(transcript)
    }

    private fun processUserCommand(command: String) {
        activeCommandJob?.cancel()

        // 1. Instant on-device fast-path (<20ms, works with or without API key!)
        if (_state.value.fastLocalMode) {
            val localAction = LocalCommandParser.parse(command)
            if (localAction != null) {
                appendLog(LogLevel.LOCAL, "Instant local match -> ${localAction.rawActionName} ('${localAction.target}')")
                appendLog(LogLevel.JSON, localAction.rawJson)
                _state.update { s ->
                    s.copy(
                        isProcessing = false,
                        pipeline = s.pipeline.copy(
                            apiStatus = "LOCAL FAST-PATH (<20 ms)",
                            apiStageStatus = PipelineStageStatus.SUCCESS,
                            parsedJson = localAction.rawJson,
                            jsonStatus = PipelineStageStatus.SUCCESS
                        )
                    )
                }
                evaluateAndDispatch(command, localAction)
                return
            }
        }

        // 2. Online Gemini REST API (thinkingBudget=0 on 2.5-flash + recent chat history)
        val apiKey = prefs.getApiKey()
        val model = prefs.getModelName()
        val localeTag = _state.value.selectedLocale.tag
        val fgPkg = MyControlAccessibilityService.foregroundPackage.value
        val history = _state.value.chatHistory

        if (apiKey.isEmpty()) {
            val fallback = LocalCommandParser.parse(command)
            if (fallback != null) {
                appendLog(LogLevel.LOCAL, "No API key — executed via local offline parser.")
                _state.update { s ->
                    s.copy(
                        isProcessing = false,
                        pipeline = s.pipeline.copy(
                            apiStatus = "Offline local parser (no API key)",
                            apiStageStatus = PipelineStageStatus.WARNING,
                            parsedJson = fallback.rawJson,
                            jsonStatus = PipelineStageStatus.SUCCESS
                        )
                    )
                }
                evaluateAndDispatch(command, fallback)
                return
            }

            val msg = "No Gemini API key saved. Add it in Settings for general AI chat & Direct Audio."
            appendLog(LogLevel.ERROR, msg)
            _state.update { s ->
                s.copy(
                    isProcessing = false,
                    lastOverlayError = msg,
                    latestAssistantReply = msg,
                    pipeline = s.pipeline.copy(
                        apiStatus = msg,
                        apiStageStatus = PipelineStageStatus.ERROR
                    )
                )
            }
            speakReply(msg, autoFollowUp = false)
            return
        }

        _state.update { s ->
            s.copy(
                isProcessing = true,
                pipeline = s.pipeline.copy(
                    apiStatus = "Calling $model...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        appendLog(LogLevel.API, "POST generateContent -> model=$model (locale=$localeTag)")

        activeCommandJob = scope.launch {
            when (
                val result = geminiClient.interpretCommand(
                    apiKey = apiKey,
                    model = model,
                    userCommand = command,
                    localeTag = localeTag,
                    foregroundPackage = fgPkg,
                    recentHistory = history
                )
            ) {
                is GeminiCallResult.Error -> {
                    val offlineFallback = LocalCommandParser.parse(command)
                    if (offlineFallback != null) {
                        appendLog(
                            LogLevel.LOCAL,
                            "Gemini failed (${result.errorMessage}); ran offline fallback '${offlineFallback.rawActionName}'."
                        )
                        _state.update { s ->
                            s.copy(
                                isProcessing = false,
                                pipeline = s.pipeline.copy(
                                    apiStatus = "API error -> local fallback used",
                                    apiStageStatus = PipelineStageStatus.WARNING,
                                    parsedJson = offlineFallback.rawJson,
                                    jsonStatus = PipelineStageStatus.SUCCESS
                                )
                            )
                        }
                        evaluateAndDispatch(command, offlineFallback)
                        return@launch
                    }

                    appendLog(
                        LogLevel.ERROR,
                        "Gemini API error (${result.latencyMs} ms): ${result.errorMessage}"
                    )
                    if (result.rawBodySnippet.isNotBlank()) {
                        appendLog(LogLevel.ERROR, "Response snippet: ${result.rawBodySnippet}")
                    }
                    _state.update { s ->
                        s.copy(
                            isProcessing = false,
                            lastOverlayError = result.errorMessage,
                            latestAssistantReply = result.errorMessage,
                            pipeline = s.pipeline.copy(
                                apiStatus = "Failed (${result.latencyMs} ms): ${result.errorMessage}",
                                apiStageStatus = PipelineStageStatus.ERROR,
                                parsedJson = "—",
                                jsonStatus = PipelineStageStatus.ERROR,
                                executionResult = "Skipped due to API error",
                                executionStatus = PipelineStageStatus.IDLE
                            )
                        )
                    }
                    speakReply("API error aaya hai. Debug console check kijiye.", autoFollowUp = false)
                }

                is GeminiCallResult.Success -> {
                    val action = result.action
                    appendLog(LogLevel.API, "HTTP ${result.httpCode} OK in ${result.latencyMs} ms")
                    appendLog(LogLevel.JSON, action.rawJson)
                    _state.update { s ->
                        s.copy(
                            isProcessing = false,
                            lastOverlayError = "",
                            pipeline = s.pipeline.copy(
                                apiStatus = "HTTP ${result.httpCode} OK (${result.latencyMs} ms)",
                                apiStageStatus = PipelineStageStatus.SUCCESS,
                                parsedJson = action.rawJson,
                                jsonStatus = PipelineStageStatus.SUCCESS
                            )
                        )
                    }
                    evaluateAndDispatch(command, action)
                }
            }
        }
    }

    private fun evaluateAndDispatch(userCommand: String, action: AssistantAction) {
        if (MyControlAccessibilityService.emergencyStopped.get()) {
            val msg = "Aborted: Emergency Stop / Kill Switch is active."
            appendLog(LogLevel.KILL, msg)
            _state.update {
                it.copy(
                    lastOverlayError = msg,
                    pipeline = it.pipeline.copy(
                        executionResult = msg,
                        executionStatus = PipelineStageStatus.WARNING
                    )
                )
            }
            return
        }

        val currentFg = MyControlAccessibilityService.foregroundPackage.value
        when (
            val decision = SafetyPolicy.evaluate(
                action = action,
                foregroundPackage = currentFg,
                confirmAllActions = prefs.isConfirmAllActionsEnabled()
            )
        ) {
            is SafetyDecision.HardBlock -> {
                appendLog(LogLevel.SAFETY, "HARD BLOCK: ${decision.reason}")
                _state.update {
                    it.copy(
                        lastOverlayError = decision.reason,
                        latestAssistantReply = decision.reason,
                        latestActionSummary = "Blocked",
                        pipeline = it.pipeline.copy(
                            executionResult = decision.reason,
                            executionStatus = PipelineStageStatus.ERROR
                        )
                    )
                }
                speakReply("Safety block enabled for banking and payment apps.", autoFollowUp = false)
            }

            is SafetyDecision.RequireConfirmation -> {
                appendLog(LogLevel.SAFETY, "Awaiting user confirmation: ${decision.reason}")
                _state.update {
                    it.copy(
                        pendingConfirmation = PendingConfirmation(action, decision.reason),
                        latestAssistantReply = "Confirm: ${action.rawActionName} (${action.target})",
                        latestActionSummary = "Needs confirmation",
                        pipeline = it.pipeline.copy(
                            executionResult = "Awaiting confirmation: ${decision.reason}",
                            executionStatus = PipelineStageStatus.WARNING
                        )
                    )
                }
            }

            is SafetyDecision.Allow -> executeActionNow(userCommand, action)
        }
    }

    fun confirmPendingAction() {
        val pending = _state.value.pendingConfirmation ?: return
        _state.update { it.copy(pendingConfirmation = null) }
        appendLog(LogLevel.SAFETY, "User confirmed '${pending.action.rawActionName}' -> '${pending.action.target}'")
        executeActionNow(_state.value.latestUserText, pending.action)
    }

    fun dismissPendingAction() {
        val pending = _state.value.pendingConfirmation ?: return
        _state.update {
            it.copy(
                pendingConfirmation = null,
                latestActionSummary = "Canceled",
                pipeline = it.pipeline.copy(
                    executionResult = "Canceled by user.",
                    executionStatus = PipelineStageStatus.WARNING
                )
            )
        }
        appendLog(LogLevel.SAFETY, "User canceled '${pending.action.rawActionName}'.")
    }

    private fun executeActionNow(userCommand: String, action: AssistantAction) {
        if (MyControlAccessibilityService.emergencyStopped.get()) {
            val msg = "Aborted: Emergency Stop / Kill Switch is active."
            appendLog(LogLevel.KILL, msg)
            _state.update {
                it.copy(
                    lastOverlayError = msg,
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
                val spoken = outcome.spokenOverride?.takeIf { it.isNotBlank() } ?: action.spokenReply
                appendLog(LogLevel.EXEC, outcome.message)
                val summary = if (action.action == ActionType.NONE) "Reply" else "${action.rawActionName}: ${action.target}"
                val turn = ChatTurn(
                    userText = userCommand,
                    assistantReply = spoken,
                    actionSummary = summary,
                    timestamp = shortTimeFormatter.format(Date())
                )
                _state.update { s ->
                    s.copy(
                        lastOverlayError = "",
                        latestAssistantReply = spoken,
                        latestActionSummary = outcome.message,
                        chatHistory = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY),
                        pipeline = s.pipeline.copy(
                            executionResult = outcome.message,
                            executionStatus = PipelineStageStatus.SUCCESS
                        )
                    )
                }
                speakReply(spoken, autoFollowUp = shouldAutoContinue(action.action))
            }

            is ExecutionResult.Blocked -> {
                appendLog(LogLevel.SAFETY, "BLOCKED: ${outcome.reason}")
                _state.update {
                    it.copy(
                        lastOverlayError = outcome.reason,
                        latestAssistantReply = outcome.reason,
                        latestActionSummary = "Blocked",
                        pipeline = it.pipeline.copy(
                            executionResult = outcome.reason,
                            executionStatus = PipelineStageStatus.WARNING
                        )
                    )
                }
                speakReply("This action was blocked for safety.", autoFollowUp = false)
            }

            is ExecutionResult.Error -> {
                appendLog(LogLevel.ERROR, "Execution failed: ${outcome.message}")
                _state.update {
                    it.copy(
                        lastOverlayError = outcome.message,
                        latestAssistantReply = outcome.message,
                        latestActionSummary = "Error",
                        pipeline = it.pipeline.copy(
                            executionResult = outcome.message,
                            executionStatus = PipelineStageStatus.ERROR
                        )
                    )
                }
                speakReply("Sorry, yeh action complete nahi ho paya. ${outcome.message.take(70)}", autoFollowUp = false)
            }
        }
    }

    private fun shouldAutoContinue(actionType: ActionType): Boolean {
        val current = _state.value
        if (!current.handsFreeMode) return false
        return current.isOverlayRunning || actionType in setOf(
            ActionType.NONE,
            ActionType.TOGGLE_FLASHLIGHT,
            ActionType.ADJUST_VOLUME,
            ActionType.DEVICE_STATUS,
            ActionType.SCREEN_ACTION
        )
    }

    private fun isQuietNoSpeechError(errorMsg: String): Boolean {
        return errorMsg.contains("No voice detected", ignoreCase = true) ||
            errorMsg.contains("Audio too short", ignoreCase = true) ||
            errorMsg.contains("No speech text returned", ignoreCase = true) ||
            errorMsg.contains("ERROR_NO_MATCH", ignoreCase = true) ||
            errorMsg.contains("ERROR_SPEECH_TIMEOUT", ignoreCase = true)
    }

    private fun handleQuietAutoListenRetry(errorMsg: String, sourceLabel: String): Boolean {
        val current = _state.value
        if (!current.handsFreeMode ||
            !(isUiInForeground || current.isOverlayRunning) ||
            MyControlAccessibilityService.emergencyStopped.get() ||
            !isQuietNoSpeechError(errorMsg)
        ) {
            return false
        }

        consecutiveEmptyAutoListenCount += 1
        return if (consecutiveEmptyAutoListenCount <= MAX_EMPTY_AUTO_LISTEN_RETRIES) {
            val attempt = consecutiveEmptyAutoListenCount
            val waitMsg = "Auto-Listen: waiting for voice... ($attempt/$MAX_EMPTY_AUTO_LISTEN_RETRIES)"
            appendLog(LogLevel.INFO, "$sourceLabel quiet ($attempt/$MAX_EMPTY_AUTO_LISTEN_RETRIES) — retrying Auto-Listen.")
            _state.update { s ->
                s.copy(
                    isHearingSpeech = false,
                    partialTranscript = waitMsg,
                    voiceRmsLevel = 0f,
                    lastOverlayError = "",
                    suggestSystemVoicePopup = false,
                    pipeline = s.pipeline.copy(
                        recognizedSpeech = waitMsg,
                        speechStatus = PipelineStageStatus.WARNING
                    )
                )
            }
            scheduleHandsFreeListen(1200L)
            true
        } else {
            val pauseMsg = "Auto-Listen paused after $MAX_EMPTY_AUTO_LISTEN_RETRIES silent tries. Tap orb to talk."
            appendLog(LogLevel.INFO, pauseMsg)
            toggleHandsFreeMode(false)
            _state.update { s ->
                s.copy(
                    isHearingSpeech = false,
                    partialTranscript = "",
                    voiceRmsLevel = 0f,
                    lastOverlayError = "",
                    suggestSystemVoicePopup = false,
                    pipeline = s.pipeline.copy(
                        recognizedSpeech = pauseMsg,
                        speechStatus = PipelineStageStatus.WARNING
                    )
                )
            }
            true
        }
    }

    private fun speakReply(text: String, autoFollowUp: Boolean) {
        ttsFallbackJob?.cancel()
        ttsFallbackJob = null
        if (text.isBlank()) {
            pendingAutoListenUtteranceId = null
            if (autoFollowUp) {
                scheduleHandsFreeListen(600L)
            }
            return
        }
        appendLog(LogLevel.TTS, "Speaking: \"$text\"")
        val id = ttsManager.speak(text)
        if (autoFollowUp) {
            if (id != null) {
                pendingAutoListenUtteranceId = id
                val fallbackDelayMs = maxOf(3200L, text.length * 80L)
                ttsFallbackJob = scope.launch {
                    delay(fallbackDelayMs)
                    if (pendingAutoListenUtteranceId == id) {
                        pendingAutoListenUtteranceId = null
                        scheduleHandsFreeListen(600L)
                    }
                }
            } else {
                pendingAutoListenUtteranceId = null
                scheduleHandsFreeListen(900L)
            }
        } else {
            pendingAutoListenUtteranceId = null
        }
    }

    private fun scheduleHandsFreeListen(delayMs: Long = 550L) {
        if (!_state.value.handsFreeMode ||
            MyControlAccessibilityService.emergencyStopped.get() ||
            !(isUiInForeground || _state.value.isOverlayRunning)
        ) {
            return
        }
        handsFreeJob?.cancel()
        handsFreeJob = scope.launch {
            delay(delayMs)
            if (_state.value.handsFreeMode &&
                (isUiInForeground || _state.value.isOverlayRunning) &&
                !_state.value.isListening &&
                !_state.value.isProcessing &&
                !MyControlAccessibilityService.emergencyStopped.get()
            ) {
                startVoiceListening()
            }
        }
    }

    private fun playFeedbackTone(toneType: Int, durationMs: Int) {
        if (_state.value.isMuted) return
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
            tg.startTone(toneType, durationMs)
            scope.launch {
                delay(durationMs + 150L)
                runCatching { tg.release() }
            }
        }
    }

    fun triggerEmergencyKillSwitch() {
        MyControlAccessibilityService.emergencyStopped.set(true)
        handsFreeJob?.cancel()
        handsFreeJob = null
        ttsFallbackJob?.cancel()
        ttsFallbackJob = null
        pendingAutoListenUtteranceId = null
        consecutiveEmptyAutoListenCount = 0
        prefs.setHandsFreeModeEnabled(false)
        activeCommandJob?.cancel()
        activeCommandJob = null
        activeTestJob?.cancel()
        activeTestJob = null
        geminiClient.cancelAll()
        directAudioRecorder.cancel()
        speechManager.cancel()
        ttsManager.stop()
        val torchOff = actionExecutor.turnFlashlightOffIfActive()

        val summary = buildString {
            append("EMERGENCY STOP triggered: canceled voice, Auto-Listen, AI requests, TTS, pending actions")
            if (torchOff) append(", and turned flashlight OFF")
            append(".")
        }

        appendLog(LogLevel.KILL, summary)
        _state.update { state ->
            state.copy(
                isListening = false,
                isHearingSpeech = false,
                isProcessing = false,
                handsFreeMode = false,
                voiceRmsLevel = 0f,
                partialTranscript = "",
                pendingConfirmation = null,
                killSwitchBanner = "Stopped. Tap Orb or Send to resume.",
                lastOverlayError = "Stopped by Kill Switch",
                latestActionSummary = "Stopped",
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
        _state.update { it.copy(logs = emptyList()) }
        appendLog(LogLevel.INFO, "Console cleared.")
    }

    fun clearConversationHistory() {
        _state.update {
            it.copy(
                chatHistory = emptyList(),
                latestUserText = "",
                latestAssistantReply = "",
                latestActionSummary = "",
                lastOverlayError = ""
            )
        }
        appendLog(LogLevel.INFO, "Conversation memory cleared.")
    }

    fun saveSettings(apiKey: String, modelName: String, confirmAll: Boolean) {
        prefs.setApiKey(apiKey)
        prefs.setModelName(modelName)
        prefs.setConfirmAllActionsEnabled(confirmAll)

        val savedModel = prefs.getModelName()
        val savedKey = prefs.getApiKey()
        val hasKey = savedKey.isNotEmpty()
        val mode = VoiceCaptureMode.fromId(prefs.getVoiceCaptureMode())
        _state.update {
            it.copy(
                savedApiKey = savedKey,
                apiKeyConfigured = hasKey,
                modelName = savedModel,
                confirmAllActions = confirmAll,
                activeVoiceEngineLabel = computeEngineLabel(mode, hasKey)
            )
        }
        appendLog(
            LogLevel.INFO,
            "Settings saved. Model=$savedModel | API Key=${if (hasKey) "Configured" else "Empty"} | ConfirmAll=$confirmAll"
        )
    }

    fun clearApiKey() {
        prefs.clearApiKey()
        val mode = VoiceCaptureMode.fromId(prefs.getVoiceCaptureMode())
        _state.update {
            it.copy(
                savedApiKey = "",
                apiKeyConfigured = false,
                apiTestResult = ApiTestResult.Idle,
                activeVoiceEngineLabel = computeEngineLabel(mode, false)
            )
        }
        appendLog(LogLevel.INFO, "Gemini API key cleared from secure storage.")
    }

    fun testApiConnection(apiKey: String, modelName: String) {
        activeTestJob?.cancel()
        val cleanModel = modelName.trim().removePrefix("models/").ifEmpty { SecurePrefsManager.DEFAULT_MODEL }
        _state.update { it.copy(apiTestResult = ApiTestResult.Testing) }
        appendLog(LogLevel.API, "Testing connection to model=$cleanModel...")

        activeTestJob = scope.launch {
            val result = geminiClient.testConnection(apiKey, cleanModel)
            _state.update { it.copy(apiTestResult = result) }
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
        _state.update { it.copy(apiTestResult = ApiTestResult.Idle) }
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
        _state.update { state ->
            val updated = (state.logs + entry).takeLast(MAX_LOG_ENTRIES)
            state.copy(logs = updated)
        }
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 120
        private const val MAX_CHAT_HISTORY = 12
        private const val MAX_EMPTY_AUTO_LISTEN_RETRIES = 5

        @Volatile
        private var INSTANCE: JarvisEngine? = null

        fun getInstance(context: Context): JarvisEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: JarvisEngine(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
