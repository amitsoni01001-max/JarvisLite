package com.jarvislite.app.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.accessibility.ScreenActionTargetParser
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.ai.GeminiApiClient
import com.jarvislite.app.ai.GeminiCallResult
import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.data.SecurePrefsManager
import com.jarvislite.app.executor.ActionExecutor
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.ApiTestResult
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.ChatTurn
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.model.DebugLogEntry
import com.jarvislite.app.model.ExecutionResult
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.model.PendingConfirmation
import com.jarvislite.app.model.PipelineStageStatus
import com.jarvislite.app.model.PipelineStatus
import com.jarvislite.app.model.ScreenSnapshot
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.model.VoiceCaptureMode
import com.jarvislite.app.safety.SafetyDecision
import com.jarvislite.app.safety.SafetyPolicy
import com.jarvislite.app.safety.SensitiveAppBlocklist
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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume

data class AssistantUiState(
    val isListening: Boolean = false,
    val isHearingSpeech: Boolean = false,
    val isProcessing: Boolean = false,
    val isSpeaking: Boolean = false,
    val voiceRmsLevel: Float = 0f,
    val partialTranscript: String = "",
    val textInput: String = "",
    val selectedLocale: SpeechLocaleOption = SpeechLocaleOption.HINGLISH,
    val voiceCaptureMode: VoiceCaptureMode = VoiceCaptureMode.AUTO,
    val activeVoiceEngineLabel: String = "Direct Audio",
    val micPermissionGranted: Boolean = false,
    val contactsPermissionGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val notificationsPermissionGranted: Boolean = true,
    val batteryOptimizationIgnored: Boolean = false,
    val isOverlayRunning: Boolean = false,
    val overlayMicFgsActive: Boolean = false,
    val accessibilityEnabledInSettings: Boolean = false,
    val accessibilityServiceConnected: Boolean = false,
    val screenCastEnabled: Boolean = false,
    val screenCastVisionReady: Boolean = false,
    val lastScreenElementCount: Int = 0,
    val foregroundPackage: String? = null,
    val sensitiveAppActive: Boolean = false,
    val apiKeyConfigured: Boolean = false,
    val savedApiKey: String = "",
    val modelName: String = SecurePrefsManager.DEFAULT_MODEL,
    val confirmAllActions: Boolean = false,
    val fastLocalMode: Boolean = true,
    val handsFreeMode: Boolean = false,
    val isMuted: Boolean = false,
    val starkHudTheme: Boolean = true,
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val savedNotesCount: Int = 0,
    val customInstructions: List<CustomInstructionItem> = emptyList(),
    val customInstructionsEnabled: Boolean = true,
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
 * JarvisOverlayService (floating Jarvis HUD over other apps).
 *
 * v6.0 (Mark-85 Live Screen Cast):
 * - Captures live Accessibility UI maps + API 30+ downscaled JPEG screenshots for Gemini Vision.
 * - Executes tap_id, tap_xy, long_press_xy, click_text, type_text, type_into, swipes, and global actions.
 * - Keeps banking/UPI apps hard-blocked and sensitive taps confirmed.
 */
class JarvisEngine private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = SecurePrefsManager(appContext)
    private val geminiClient = GeminiApiClient()
    private val actionExecutor = ActionExecutor(
        context = appContext,
        onAddNote = { note ->
            prefs.addNote(note).also { list ->
                _state.update { it.copy(savedNotesCount = list.size) }
            }
        },
        onReadNotes = { prefs.getSavedNotes() },
        onClearNotes = {
            prefs.clearNotes()
            _state.update { it.copy(savedNotesCount = 0) }
        },
        onToggleScreenCast = { rawTarget ->
            val target = rawTarget.trim().lowercase()
            val desired = when (target) {
                "on", "enable", "start" -> true
                "off", "disable", "stop" -> false
                else -> !_state.value.screenCastEnabled
            }
            val ok = setScreenCastEnabled(desired)
            if (ok) {
                ExecutionResult.Success(
                    message = "Live Screen Cast turned ${if (desired) "ON" else "OFF"}.",
                    spokenOverride = if (desired) {
                        "Live Screen Cast active, sir. Ab aap kisi bhi app par tap karke command dein."
                    } else {
                        "Live Screen Cast band kar diya, sir."
                    }
                )
            } else {
                ExecutionResult.Error(
                    "Enable JarvisLite Accessibility Service first to start Live Screen Cast."
                )
            }
        }
    )
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val logIdGen = AtomicLong(1L)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val shortTimeFormatter = SimpleDateFormat("hh:mm a", Locale.US)

    private var activeCommandJob: Job? = null
    private var activeTestJob: Job? = null
    private var handsFreeJob: Job? = null
    private var ttsFallbackJob: Job? = null
    private var speakingIndicatorJob: Job? = null
    private var listenStartJob: Job? = null
    private var activeAudioFocusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var consecutiveEmptyAutoListenCount: Int = 0

    @Volatile
    private var pendingAutoListenUtteranceId: String? = null

    @Volatile
    private var isUiInForeground: Boolean = false

    @Volatile
    private var usingDirectRecorderForCurrentSession: Boolean = false

    @Volatile
    private var triedAndroidFallbackForCurrentTap: Boolean = false

    @Volatile
    private var sessionHealthyModel: String? = null

    @Volatile
    private var latestScreenSnapshot: ScreenSnapshot? = null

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
            starkHudTheme = prefs.isStarkHudThemeEnabled(),
            screenCastEnabled = prefs.isScreenCastEnabled(),
            savedNotesCount = prefs.getSavedNotes().size,
            customInstructions = prefs.getCustomInstructions(),
            customInstructionsEnabled = prefs.isCustomInstructionsEnabled(),
            storageModeLabel = prefs.storageModeLabel,
            storageEncrypted = prefs.isEncrypted
        )
    )
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    private val ttsManager = TextToSpeechManager(appContext) { statusMessage ->
        appendLog(LogLevel.TTS, statusMessage)
    }.apply {
        isMuted = prefs.isMuted()
        onUtteranceStart = { _ ->
            _state.update { it.copy(isSpeaking = true) }
        }
        onUtteranceDone = { utteranceId ->
            speakingIndicatorJob?.cancel()
            speakingIndicatorJob = null
            _state.update { it.copy(isSpeaking = false) }
            if (utteranceId.isNotEmpty() && utteranceId == pendingAutoListenUtteranceId) {
                pendingAutoListenUtteranceId = null
                ttsFallbackJob?.cancel()
                ttsFallbackJob = null
                scheduleHandsFreeListen(550L)
            } else {
                abandonAudioFocus()
                releaseWakeLock()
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
            abandonAudioFocus()
            playFeedbackTone(ToneGenerator.TONE_PROP_ACK, 70, 45)
            processCapturedAudio(wavBytes, durationMs)
        },
        onError = { errorMsg ->
            abandonAudioFocus()
            releaseWakeLock()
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
        },
        onMicSilencedByOs = { reason ->
            handleOsSilencedMic(reason)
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
            abandonAudioFocus()
            handleTranscript(transcript, _state.value.selectedLocale.tag)
        },
        onError = { errorMsg, offerPopup ->
            abandonAudioFocus()
            releaseWakeLock()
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
            "JarvisLite v8.0 (Apple-Clean J.A.R.V.I.S. HUD + Custom Instructions + 5-Color Orb) ready | Model=${prefs.getModelName()} | VoiceMode=${prefs.getVoiceCaptureMode()} | ${prefs.storageModeLabel}"
        )
        observeAccessibilityState()
        refreshSystemStatuses()
    }

    private fun observeAccessibilityState() {
        scope.launch {
            MyControlAccessibilityService.isConnected.collect { connected ->
                _state.update { s ->
                    s.copy(
                        accessibilityServiceConnected = connected,
                        screenCastVisionReady = s.screenCastEnabled && connected && !s.sensitiveAppActive
                    )
                }
            }
        }
        scope.launch {
            MyControlAccessibilityService.foregroundPackage.collect { pkg ->
                _state.update { it.copy(foregroundPackage = pkg) }
            }
        }
        scope.launch {
            MyControlAccessibilityService.isSensitiveAppActive.collect { active ->
                _state.update { s ->
                    s.copy(
                        sensitiveAppActive = active,
                        screenCastVisionReady = s.screenCastEnabled && s.accessibilityServiceConnected && !active
                    )
                }
            }
        }
    }

    fun setScreenCastEnabled(enabled: Boolean): Boolean {
        if (enabled && !MyControlAccessibilityService.isConnected.value) {
            val msg = "Enable JarvisLite Accessibility Service first to use Live Screen Cast."
            appendLog(LogLevel.ERROR, msg)
            _state.update {
                it.copy(
                    screenCastEnabled = false,
                    screenCastVisionReady = false,
                    lastOverlayError = msg
                )
            }
            return false
        }
        prefs.setScreenCastEnabled(enabled)
        if (!enabled) {
            latestScreenSnapshot = null
        }
        val a11yConnected = MyControlAccessibilityService.isConnected.value
        val sensitive = MyControlAccessibilityService.isSensitiveAppActive.value
        _state.update {
            it.copy(
                screenCastEnabled = enabled,
                screenCastVisionReady = enabled && a11yConnected && !sensitive,
                lastScreenElementCount = if (!enabled) 0 else it.lastScreenElementCount,
                lastOverlayError = if (enabled) "" else it.lastOverlayError
            )
        }
        appendLog(
            LogLevel.INFO,
            "Live Screen Cast: ${if (enabled) "ON (Vision + Direct Tap)" else "OFF"}."
        )
        return true
    }

    private suspend fun captureLiveScreenSnapshotIfActive(
        includeScreenshot: Boolean = true
    ): ScreenSnapshot? {
        if (!_state.value.screenCastEnabled) return null
        if (!MyControlAccessibilityService.isConnected.value) return null
        if (isUiInForeground) return null
        if (SensitiveAppBlocklist.isBlockedPackage(MyControlAccessibilityService.foregroundPackage.value)) {
            latestScreenSnapshot = null
            return null
        }
        val snapshot = withTimeoutOrNull(1800L) {
            suspendCancellableCoroutine<ScreenSnapshot?> { cont ->
                MyControlAccessibilityService.captureLiveSnapshot(includeScreenshot) { result ->
                    if (cont.isActive) {
                        cont.resume(result)
                    }
                }
            }
        }
        latestScreenSnapshot = snapshot
        _state.update { it.copy(lastScreenElementCount = snapshot?.elements?.size ?: 0) }
        if (snapshot != null) {
            val imgInfo = snapshot.screenshotJpeg?.let { " + ${it.size / 1024}KB screenshot" } ?: " (UI map only)"
            appendLog(
                LogLevel.INFO,
                "Screen Cast captured ${snapshot.elements.size} UI elements on ${snapshot.packageName}$imgInfo"
            )
        }
        return snapshot
    }

    fun setUiInForeground(inForeground: Boolean) {
        isUiInForeground = inForeground
    }

    fun isUiVisible(): Boolean = isUiInForeground

    fun setOverlayRunning(running: Boolean, micFgsActive: Boolean = false) {
        _state.update {
            it.copy(
                isOverlayRunning = running,
                overlayMicFgsActive = running && micFgsActive
            )
        }
    }

    fun getOverlayYRatio(): Float = prefs.getOverlayYRatio()

    fun setOverlayYRatio(ratio: Float) = prefs.setOverlayYRatio(ratio)

    fun isOverlayDockedRight(): Boolean = prefs.isOverlayDockedRight()

    fun setOverlayDockedRight(right: Boolean) = prefs.setOverlayDockedRight(right)

    fun refreshSystemStatuses() {
        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val contactsGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val overlayGranted = Settings.canDrawOverlays(appContext)
        val batteryIgnored = powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) == true
        val rawBattery = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val batteryPct = if (rawBattery in 0..100) rawBattery else -1
        val charging = batteryManager?.isCharging == true
        val a11yEnabled = runCatching {
            MyControlAccessibilityService.isServiceEnabledInSettings(appContext)
        }.getOrDefault(false)
        val a11yConnected = MyControlAccessibilityService.isConnected.value
        val castEnabled = prefs.isScreenCastEnabled()
        val sensitive = MyControlAccessibilityService.isSensitiveAppActive.value
        val mode = VoiceCaptureMode.fromId(prefs.getVoiceCaptureMode())
        val hasKey = prefs.getApiKey().isNotEmpty()

        _state.update { s ->
            s.copy(
                micPermissionGranted = micGranted,
                contactsPermissionGranted = contactsGranted,
                notificationsPermissionGranted = notificationsGranted,
                overlayPermissionGranted = overlayGranted,
                batteryOptimizationIgnored = batteryIgnored,
                batteryPercent = batteryPct,
                isCharging = charging,
                starkHudTheme = prefs.isStarkHudThemeEnabled(),
                savedNotesCount = prefs.getSavedNotes().size,
                accessibilityEnabledInSettings = a11yEnabled,
                accessibilityServiceConnected = a11yConnected,
                screenCastEnabled = castEnabled,
                screenCastVisionReady = castEnabled && a11yConnected && !sensitive,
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
            listenStartJob?.cancel()
            listenStartJob = null
            pendingAutoListenUtteranceId = null
            appendLog(LogLevel.INFO, "Hands-Free Auto-Listen: OFF")
        } else {
            appendLog(LogLevel.INFO, "Hands-Free Auto-Listen: ON")
            if (_state.value.micPermissionGranted &&
                !_state.value.isListening &&
                !_state.value.isProcessing &&
                !MyControlAccessibilityService.emergencyStopped.get()
            ) {
                startVoiceListening(isAutoRetry = false)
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
            abandonAudioFocus()
        }
        _state.update { it.copy(isMuted = next) }
        appendLog(LogLevel.TTS, "Voice replies ${if (next) "MUTED" else "UNMUTED"}.")
    }

    fun toggleStarkHudTheme(enabled: Boolean) {
        prefs.setStarkHudThemeEnabled(enabled)
        _state.update { it.copy(starkHudTheme = enabled) }
        appendLog(
            LogLevel.INFO,
            "HUD theme switched to ${if (enabled) "Iron Man Mark-85 Stark HUD" else "Clean Light"}."
        )
    }

    fun replayLatestReply() {
        val reply = _state.value.latestAssistantReply
        if (reply.isNotBlank()) {
            ttsManager.isMuted = false
            prefs.setMuted(false)
            _state.update { it.copy(isMuted = false) }
            speakReply(reply, autoFollowUp = false)
        }
    }

    fun toggleVoiceListening() {
        if (_state.value.isListening) {
            stopVoiceListening()
        } else {
            consecutiveEmptyAutoListenCount = 0
            startVoiceListening(isAutoRetry = false)
        }
    }

    fun startVoiceListening(isAutoRetry: Boolean = false) {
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
        speakingIndicatorJob?.cancel()
        speakingIndicatorJob = null
        listenStartJob?.cancel()
        listenStartJob = null
        pendingAutoListenUtteranceId = null
        if (!isAutoRetry) {
            triedAndroidFallbackForCurrentTap = false
        }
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

        requestRecordingAudioFocus()
        acquireShortWakeLock(20_000L)

        _state.update {
            it.copy(
                isListening = true,
                isSpeaking = false,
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

        val timeoutMs = if (_state.value.handsFreeMode) {
            AUTO_LISTEN_TIMEOUT_MS
        } else {
            DirectAudioRecorder.DEFAULT_NO_SPEECH_TIMEOUT_MS
        }

        // Play start beep cleanly BEFORE opening AudioRecord so the beep never poisons noise calibration.
        // Skip beep entirely on Auto-Listen retries.
        if (!isAutoRetry && !_state.value.isMuted) {
            listenStartJob = scope.launch {
                playFeedbackTone(ToneGenerator.TONE_PROP_BEEP, 55, 45)
                delay(180L)
                if (!MyControlAccessibilityService.emergencyStopped.get() && _state.value.isListening) {
                    launchActiveVoiceCapture(actuallyDirect, timeoutMs)
                }
            }
        } else {
            launchActiveVoiceCapture(actuallyDirect, timeoutMs)
        }
    }

    private fun launchActiveVoiceCapture(useDirectAudio: Boolean, noSpeechTimeoutMs: Long) {
        if (useDirectAudio) {
            speechManager.cancel()
            appendLog(LogLevel.SPEECH, "Started Direct AudioRecorder (MIC 16kHz WAV -> Gemini).")
            directAudioRecorder.startRecording(noSpeechTimeoutMs = noSpeechTimeoutMs)
        } else {
            directAudioRecorder.cancel()
            appendLog(LogLevel.SPEECH, "Started Android SpeechRecognizer (${_state.value.selectedLocale.tag}).")
            speechManager.startListening(_state.value.selectedLocale.tag)
        }
    }

    fun stopVoiceListening() {
        listenStartJob?.cancel()
        listenStartJob = null
        if (usingDirectRecorderForCurrentSession && directAudioRecorder.isRecording()) {
            directAudioRecorder.stopAndSubmit()
        } else if (usingDirectRecorderForCurrentSession) {
            abandonAudioFocus()
            releaseWakeLock()
            _state.update {
                it.copy(
                    isListening = false,
                    isHearingSpeech = false,
                    voiceRmsLevel = 0f,
                    partialTranscript = ""
                )
            }
        } else {
            speechManager.stopListening()
        }
    }

    private fun handleOsSilencedMic(reason: String) {
        appendLog(LogLevel.ERROR, "BG Mic blocked: $reason")
        if (_state.value.voiceCaptureMode == VoiceCaptureMode.AUTO && !triedAndroidFallbackForCurrentTap) {
            triedAndroidFallbackForCurrentTap = true
            usingDirectRecorderForCurrentSession = false
            val msg = "Direct mic blocked in BG — trying Android Speech..."
            appendLog(LogLevel.INFO, msg)
            _state.update { s ->
                s.copy(
                    isHearingSpeech = false,
                    partialTranscript = msg,
                    voiceRmsLevel = 0f,
                    activeVoiceEngineLabel = "Android Speech",
                    pipeline = s.pipeline.copy(
                        recognizedSpeech = msg,
                        speechStatus = PipelineStageStatus.WARNING
                    )
                )
            }
            speechManager.startListening(_state.value.selectedLocale.tag)
        } else {
            abandonAudioFocus()
            releaseWakeLock()
            val guidance = "Background mic muted by Android/OEM. Re-open JarvisLite and restart Floating Orb."
            _state.update { s ->
                s.copy(
                    isListening = false,
                    isHearingSpeech = false,
                    partialTranscript = "",
                    voiceRmsLevel = 0f,
                    lastOverlayError = guidance,
                    suggestSystemVoicePopup = true,
                    pipeline = s.pipeline.copy(
                        recognizedSpeech = guidance,
                        speechStatus = PipelineStageStatus.ERROR
                    )
                )
            }
        }
    }

    fun handleExternalTranscript(transcript: String, source: String) {
        val clean = transcript.trim()
        if (clean.isEmpty()) return
        speakingIndicatorJob?.cancel()
        speakingIndicatorJob = null
        MyControlAccessibilityService.emergencyStopped.set(false)
        _state.update {
            it.copy(
                isSpeaking = false,
                suggestSystemVoicePopup = false,
                killSwitchBanner = null,
                lastOverlayError = ""
            )
        }
        handleTranscript(clean, source)
    }

    private fun activeCustomInstructionsBlock(): String {
        return CustomInstructionFormatter.formatForPrompt(
            instructions = _state.value.customInstructions,
            enabled = _state.value.customInstructionsEnabled
        )
    }

    private fun processCapturedAudio(wavBytes: ByteArray, durationMs: Long) {
        activeCommandJob?.cancel()
        val apiKey = prefs.getApiKey()
        val model = resolveActiveModelForRequest()
        val localeTag = _state.value.selectedLocale.tag
        val fgPkg = MyControlAccessibilityService.foregroundPackage.value
        val history = _state.value.chatHistory
        val customRulesBlock = activeCustomInstructionsBlock()

        if (apiKey.isEmpty()) {
            releaseWakeLock()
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

        acquireShortWakeLock(25_000L)
        val kb = (wavBytes.size / 1024).coerceAtLeast(1)
        val rulesTag = if (customRulesBlock.isNotBlank()) " [Custom Rules]" else ""
        appendLog(LogLevel.API, "POST audio/wav (${kb}KB, ${durationMs}ms) -> $model$rulesTag")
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
            val screenSnapshot = captureLiveScreenSnapshotIfActive(includeScreenshot = true)
            when (
                val result = geminiClient.interpretAudioCommand(
                    apiKey = apiKey,
                    model = model,
                    wavBytes = wavBytes,
                    localeTag = localeTag,
                    foregroundPackage = fgPkg,
                    recentHistory = history,
                    screenSnapshot = screenSnapshot,
                    customInstructionsBlock = customRulesBlock
                )
            ) {
                is GeminiCallResult.Error -> {
                    releaseWakeLock()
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
                    val spokenError = if (result.httpCode == 503 || result.httpCode == 429) {
                        "Gemini server abhi busy hai. 2 second baad dobara bolein."
                    } else {
                        "Audio command process nahi ho paya. Debug console check kijiye."
                    }
                    speakReply(spokenError, autoFollowUp = false)
                }

                is GeminiCallResult.Success -> {
                    applyModelOutcome(result.usedModel, result.autoMigratedFrom, result.fallbackReason)
                    var action = result.action

                    // Filter silence / fan-noise-only audio without polluting chat with "(Voice command)".
                    if (action.transcript.isBlank() &&
                        action.action == ActionType.NONE &&
                        action.spokenReply.isBlank()
                    ) {
                        releaseWakeLock()
                        appendLog(LogLevel.SPEECH, "Audio had only background noise / no clear speech.")
                        _state.update { s -> s.copy(isProcessing = false, partialTranscript = "") }
                        if (!handleQuietAutoListenRetry("No voice detected", sourceLabel = "Gemini Audio")) {
                            _state.update { s ->
                                s.copy(
                                    lastOverlayError = "Aawaz saaf nahi aayi — mic ke paas bolein.",
                                    pipeline = s.pipeline.copy(
                                        recognizedSpeech = "No clear speech heard",
                                        speechStatus = PipelineStageStatus.WARNING,
                                        apiStatus = "HTTP ${result.httpCode} OK (${result.usedModel.ifBlank { model }})",
                                        apiStageStatus = PipelineStageStatus.SUCCESS,
                                        parsedJson = action.rawJson,
                                        jsonStatus = PipelineStageStatus.WARNING,
                                        executionResult = "Ignored silence / noise",
                                        executionStatus = PipelineStageStatus.IDLE
                                    )
                                )
                            }
                        }
                        return@launch
                    }

                    val heardText = action.transcript.ifBlank { "(Voice command)" }

                    // Smart local backup if Gemini returned NONE for a clear on-device command
                    // (skipped when Screen Cast or Custom Instructions are active so Gemini rules/replies stay intact).
                    if (screenSnapshot == null &&
                        customRulesBlock.isBlank() &&
                        action.action == ActionType.NONE &&
                        _state.value.fastLocalMode &&
                        action.transcript.isNotBlank()
                    ) {
                        val localMatch = LocalCommandParser.parse(action.transcript)
                        if (localMatch != null && localMatch.action != ActionType.NONE) {
                            appendLog(
                                LogLevel.LOCAL,
                                "Audio transcript matched local command '${localMatch.rawActionName}'."
                            )
                            action = localMatch.copy(
                                transcript = action.transcript,
                                spokenReply = action.spokenReply.ifBlank { localMatch.spokenReply },
                                isLowConfidence = action.isLowConfidence
                            )
                        }
                    }

                    val activeModelLabel = result.usedModel.ifBlank { model }
                    appendLog(LogLevel.SPEECH, "Transcribed: \"$heardText\"")
                    appendLog(LogLevel.API, "HTTP ${result.httpCode} OK ($activeModelLabel) in ${result.latencyMs} ms")
                    appendLog(LogLevel.JSON, action.rawJson)
                    _state.update { s ->
                        s.copy(
                            isProcessing = false,
                            lastOverlayError = "",
                            latestUserText = heardText,
                            pipeline = s.pipeline.copy(
                                recognizedSpeech = heardText,
                                speechStatus = PipelineStageStatus.SUCCESS,
                                apiStatus = "HTTP ${result.httpCode} OK ($activeModelLabel, ${result.latencyMs} ms)",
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
        speakingIndicatorJob?.cancel()
        speakingIndicatorJob = null
        listenStartJob?.cancel()
        listenStartJob = null
        pendingAutoListenUtteranceId = null
        consecutiveEmptyAutoListenCount = 0
        MyControlAccessibilityService.emergencyStopped.set(false)
        appendLog(LogLevel.SPEECH, "Text command: \"$command\"")
        _state.update { state ->
            state.copy(
                textInput = "",
                isSpeaking = false,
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
        speakingIndicatorJob?.cancel()
        speakingIndicatorJob = null
        listenStartJob?.cancel()
        listenStartJob = null
        pendingAutoListenUtteranceId = null
        consecutiveEmptyAutoListenCount = 0
        MyControlAccessibilityService.emergencyStopped.set(false)
        appendLog(LogLevel.SPEECH, "Quick command: \"$command\"")
        _state.update { state ->
            state.copy(
                isSpeaking = false,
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

    private fun processUserCommand(command: String, allowLocalFastPath: Boolean = true) {
        activeCommandJob?.cancel()

        val apiKey = prefs.getApiKey()
        val customRulesBlock = activeCustomInstructionsBlock()

        // 1. Instant on-device fast-path (<20ms).
        // When Custom Instructions are active with an API key, let Gemini obey them (except instant screen_cast toggle).
        if (allowLocalFastPath && _state.value.fastLocalMode) {
            val localAction = LocalCommandParser.parse(command)
            val allowFastPathForRules = customRulesBlock.isBlank() ||
                apiKey.isEmpty() ||
                localAction?.action == ActionType.SCREEN_CAST
            if (localAction != null && allowFastPathForRules) {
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
                evaluateAndDispatch(command, localAction, allowVisionRetry = true)
                return
            }
        }

        // 2. Online Gemini REST API (with 404/503/429 multi-model failover + Live Screen Cast Vision + Custom Rules + history)
        val model = resolveActiveModelForRequest()
        val localeTag = _state.value.selectedLocale.tag
        val fgPkg = MyControlAccessibilityService.foregroundPackage.value
        val history = _state.value.chatHistory

        if (apiKey.isEmpty()) {
            releaseWakeLock()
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

            val msg = "No Gemini API key saved. Add it in Settings for general AI chat & Live Screen Cast."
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

        acquireShortWakeLock(20_000L)
        _state.update { s ->
            s.copy(
                isProcessing = true,
                pipeline = s.pipeline.copy(
                    apiStatus = "Calling $model...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        val rulesTag = if (customRulesBlock.isNotBlank()) " [Custom Rules]" else ""
        appendLog(LogLevel.API, "POST generateContent -> model=$model (locale=$localeTag)$rulesTag")

        activeCommandJob = scope.launch {
            val screenSnapshot = captureLiveScreenSnapshotIfActive(includeScreenshot = true)
            when (
                val result = geminiClient.interpretCommand(
                    apiKey = apiKey,
                    model = model,
                    userCommand = command,
                    localeTag = localeTag,
                    foregroundPackage = fgPkg,
                    recentHistory = history,
                    screenSnapshot = screenSnapshot,
                    customInstructionsBlock = customRulesBlock
                )
            ) {
                is GeminiCallResult.Error -> {
                    releaseWakeLock()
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
                    val spokenError = if (result.httpCode == 503 || result.httpCode == 429) {
                        "Gemini server abhi busy hai. 2 second baad dobara bolein."
                    } else {
                        "API error aaya hai. Debug console check kijiye."
                    }
                    speakReply(spokenError, autoFollowUp = false)
                }

                is GeminiCallResult.Success -> {
                    applyModelOutcome(result.usedModel, result.autoMigratedFrom, result.fallbackReason)
                    val action = result.action
                    val activeModelLabel = result.usedModel.ifBlank { model }
                    appendLog(LogLevel.API, "HTTP ${result.httpCode} OK ($activeModelLabel) in ${result.latencyMs} ms")
                    appendLog(LogLevel.JSON, action.rawJson)
                    _state.update { s ->
                        s.copy(
                            isProcessing = false,
                            lastOverlayError = "",
                            pipeline = s.pipeline.copy(
                                apiStatus = "HTTP ${result.httpCode} OK ($activeModelLabel, ${result.latencyMs} ms)",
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

    private fun resolveActiveModelForRequest(): String {
        return sessionHealthyModel ?: prefs.getModelName()
    }

    private fun applyModelOutcome(
        usedModel: String,
        migratedFrom: String?,
        fallbackReason: String?
    ) {
        if (usedModel.isNotBlank() && migratedFrom != null) {
            sessionHealthyModel = usedModel
            prefs.setModelName(usedModel)
            _state.update { it.copy(modelName = usedModel) }
            appendLog(LogLevel.INFO, "Auto-switched retired model '$migratedFrom' -> '$usedModel'")
        } else if (fallbackReason != null && usedModel.isNotBlank()) {
            sessionHealthyModel = usedModel
            appendLog(LogLevel.INFO, "Failover ($fallbackReason) -> using $usedModel for fast responses.")
        }
    }

    private fun evaluateAndDispatch(
        userCommand: String,
        action: AssistantAction,
        allowVisionRetry: Boolean = false
    ) {
        if (MyControlAccessibilityService.emergencyStopped.get()) {
            releaseWakeLock()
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
        val targetElementLabel = if (action.action == ActionType.SCREEN_ACTION) {
            val elements = latestScreenSnapshot?.elements
                ?: MyControlAccessibilityService.getLastCapturedElements()
            ScreenActionTargetParser.findNearestElementLabel(
                elements = elements,
                parsed = ScreenActionTargetParser.parse(action.target)
            )
        } else {
            null
        }
        when (
            val decision = SafetyPolicy.evaluate(
                action = action,
                foregroundPackage = currentFg,
                confirmAllActions = prefs.isConfirmAllActionsEnabled(),
                screenCastEnabled = _state.value.screenCastEnabled,
                targetElementLabel = targetElementLabel
            )
        ) {
            is SafetyDecision.HardBlock -> {
                releaseWakeLock()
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
                releaseWakeLock()
                val isStrictPrompt = decision.reason.contains("Confirm-all-actions", ignoreCase = true)
                appendLog(LogLevel.SAFETY, "Awaiting user confirmation: ${decision.reason}")
                _state.update {
                    it.copy(
                        pendingConfirmation = PendingConfirmation(
                            action = action,
                            reason = decision.reason,
                            isStrictModePrompt = isStrictPrompt
                        ),
                        latestAssistantReply = "Confirm: ${action.rawActionName} (${action.target})",
                        latestActionSummary = "Needs confirmation",
                        pipeline = it.pipeline.copy(
                            executionResult = "Awaiting confirmation: ${decision.reason}",
                            executionStatus = PipelineStageStatus.WARNING
                        )
                    )
                }
                if (!_state.value.isMuted) {
                    val cue = if (action.isLowConfidence) {
                        "Aawaz thodi unclear thi sir, screen par confirm karein."
                    } else {
                        "Confirmation required sir, screen par confirm karein."
                    }
                    speakReply(cue, autoFollowUp = false)
                }
            }

            is SafetyDecision.Allow -> executeActionNow(userCommand, action, allowVisionRetry = allowVisionRetry)
        }
    }

    fun confirmPendingAction() {
        val pending = _state.value.pendingConfirmation ?: return
        _state.update { it.copy(pendingConfirmation = null) }
        appendLog(LogLevel.SAFETY, "User confirmed '${pending.action.rawActionName}' -> '${pending.action.target}'")
        executeActionNow(_state.value.latestUserText, pending.action, allowVisionRetry = false)
    }

    fun disableConfirmAllAndExecutePending() {
        val pending = _state.value.pendingConfirmation ?: return
        prefs.setConfirmAllActionsEnabled(false)
        _state.update {
            it.copy(
                confirmAllActions = false,
                pendingConfirmation = null
            )
        }
        appendLog(
            LogLevel.SAFETY,
            "Disabled strict Confirm-All mode; executing '${pending.action.rawActionName}'."
        )
        executeActionNow(_state.value.latestUserText, pending.action, allowVisionRetry = false)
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

    private fun executeActionNow(
        userCommand: String,
        action: AssistantAction,
        allowVisionRetry: Boolean = false
    ) {
        if (MyControlAccessibilityService.emergencyStopped.get()) {
            releaseWakeLock()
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
                releaseWakeLock()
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
                if (allowVisionRetry &&
                    action.action == ActionType.SCREEN_ACTION &&
                    action.target.startsWith("click_text:", ignoreCase = true) &&
                    _state.value.screenCastEnabled &&
                    prefs.getApiKey().isNotEmpty()
                ) {
                    appendLog(
                        LogLevel.INFO,
                        "Local click_text missed — escalating to Gemini Live Screen Vision..."
                    )
                    processUserCommand(userCommand, allowLocalFastPath = false)
                    return
                }
                releaseWakeLock()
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
            ActionType.MEDIA_CONTROL,
            ActionType.QUICK_NOTE,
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
            scheduleHandsFreeListen(900L)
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
        speakingIndicatorJob?.cancel()
        speakingIndicatorJob = null
        if (text.isBlank()) {
            _state.update { it.copy(isSpeaking = false) }
            pendingAutoListenUtteranceId = null
            releaseWakeLock()
            if (autoFollowUp) {
                scheduleHandsFreeListen(600L)
            }
            return
        }
        appendLog(LogLevel.TTS, "Speaking: \"$text\"")
        if (!_state.value.isMuted) {
            requestTtsAudioFocus()
        }
        val id = ttsManager.speak(text)
        if (id != null) {
            _state.update { it.copy(isSpeaking = true) }
            val maxSpeakMs = maxOf(4500L, text.length * 95L)
            speakingIndicatorJob = scope.launch {
                delay(maxSpeakMs)
                _state.update { it.copy(isSpeaking = false) }
            }
        } else {
            // Brief Purple OUTPUT indicator even when muted so user always sees the reply phase.
            _state.update { it.copy(isSpeaking = true) }
            speakingIndicatorJob = scope.launch {
                delay(1400L)
                _state.update { it.copy(isSpeaking = false) }
            }
        }
        if (autoFollowUp) {
            if (id != null) {
                pendingAutoListenUtteranceId = id
                val fallbackDelayMs = maxOf(3200L, text.length * 80L)
                ttsFallbackJob = scope.launch {
                    delay(fallbackDelayMs)
                    if (pendingAutoListenUtteranceId == id) {
                        pendingAutoListenUtteranceId = null
                        _state.update { it.copy(isSpeaking = false) }
                        abandonAudioFocus()
                        scheduleHandsFreeListen(600L)
                    }
                }
            } else {
                pendingAutoListenUtteranceId = null
                abandonAudioFocus()
                releaseWakeLock()
                scheduleHandsFreeListen(900L)
            }
        } else {
            pendingAutoListenUtteranceId = null
            if (id == null) {
                abandonAudioFocus()
                releaseWakeLock()
            }
        }
    }

    private fun scheduleHandsFreeListen(delayMs: Long = 550L) {
        if (!_state.value.handsFreeMode ||
            MyControlAccessibilityService.emergencyStopped.get() ||
            !(isUiInForeground || _state.value.isOverlayRunning)
        ) {
            abandonAudioFocus()
            releaseWakeLock()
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
                startVoiceListening(isAutoRetry = true)
            }
        }
    }

    private fun requestRecordingAudioFocus() {
        requestFocusInternal(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
    }

    private fun requestTtsAudioFocus() {
        requestFocusInternal(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
    }

    private fun requestFocusInternal(focusGain: Int) {
        runCatching {
            abandonAudioFocus()
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(focusGain)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .build()
            audioManager.requestAudioFocus(req)
            activeAudioFocusRequest = req
        }
    }

    private fun abandonAudioFocus() {
        runCatching {
            activeAudioFocusRequest?.let { req ->
                audioManager.abandonAudioFocusRequest(req)
            }
            activeAudioFocusRequest = null
        }
    }

    private fun acquireShortWakeLock(timeoutMs: Long = 20_000L) {
        runCatching {
            val pm = powerManager ?: return
            val wl = wakeLock ?: pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "JarvisLite:VoicePipeline"
            ).apply {
                setReferenceCounted(false)
            }.also { wakeLock = it }
            wl.acquire(timeoutMs)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { wl ->
                if (wl.isHeld) {
                    wl.release()
                }
            }
        }
    }

    private fun playFeedbackTone(toneType: Int, durationMs: Int, volume: Int = 45) {
        if (_state.value.isMuted) return
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, volume.coerceIn(0, 100))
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
        speakingIndicatorJob?.cancel()
        speakingIndicatorJob = null
        listenStartJob?.cancel()
        listenStartJob = null
        pendingAutoListenUtteranceId = null
        consecutiveEmptyAutoListenCount = 0
        prefs.setHandsFreeModeEnabled(false)
        prefs.setScreenCastEnabled(false)
        latestScreenSnapshot = null
        activeCommandJob?.cancel()
        activeCommandJob = null
        activeTestJob?.cancel()
        activeTestJob = null
        geminiClient.cancelAll()
        directAudioRecorder.cancel()
        speechManager.cancel()
        ttsManager.stop()
        abandonAudioFocus()
        releaseWakeLock()
        val torchOff = actionExecutor.turnFlashlightOffIfActive()

        val summary = buildString {
            append("EMERGENCY STOP triggered: canceled voice, Screen Cast, Auto-Listen, AI requests, TTS, pending actions")
            if (torchOff) append(", and turned flashlight OFF")
            append(".")
        }

        appendLog(LogLevel.KILL, summary)
        _state.update { state ->
            state.copy(
                isListening = false,
                isHearingSpeech = false,
                isProcessing = false,
                isSpeaking = false,
                handsFreeMode = false,
                screenCastEnabled = false,
                screenCastVisionReady = false,
                lastScreenElementCount = 0,
                voiceRmsLevel = 0f,
                partialTranscript = "",
                pendingConfirmation = null,
                killSwitchBanner = "Stopped. Tap Reactor or Orb to resume.",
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

    fun clearSavedNotes() {
        prefs.clearNotes()
        _state.update { it.copy(savedNotesCount = 0) }
        appendLog(LogLevel.INFO, "Saved notes cleared.")
    }

    fun setCustomInstructionsEnabled(enabled: Boolean) {
        prefs.setCustomInstructionsEnabled(enabled)
        _state.update { it.copy(customInstructionsEnabled = enabled) }
        appendLog(LogLevel.INFO, "Custom Instructions: ${if (enabled) "ON" else "PAUSED"}.")
    }

    fun addCustomInstruction(text: String) {
        val updated = prefs.addCustomInstruction(text)
        _state.update { it.copy(customInstructions = updated) }
        appendLog(LogLevel.INFO, "Saved custom instruction (${updated.size} total).")
    }

    fun updateCustomInstruction(id: String, newText: String) {
        val updated = prefs.updateCustomInstruction(id, newText)
        _state.update { it.copy(customInstructions = updated) }
        appendLog(LogLevel.INFO, "Updated custom instruction.")
    }

    fun toggleCustomInstruction(id: String) {
        val updated = prefs.toggleCustomInstruction(id)
        _state.update { it.copy(customInstructions = updated) }
    }

    fun deleteCustomInstruction(id: String) {
        val updated = prefs.deleteCustomInstruction(id)
        _state.update { it.copy(customInstructions = updated) }
        appendLog(LogLevel.INFO, "Deleted custom instruction (${updated.size} left).")
    }

    fun clearCustomInstructions() {
        val updated = prefs.clearCustomInstructions()
        _state.update { it.copy(customInstructions = updated) }
        appendLog(LogLevel.INFO, "Cleared all custom instructions.")
    }

    fun saveSettings(apiKey: String, modelName: String, confirmAll: Boolean) {
        sessionHealthyModel = null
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
                is ApiTestResult.Success -> {
                    if (result.model.isNotBlank() && result.model != cleanModel) {
                        prefs.setModelName(result.model)
                        _state.update { it.copy(modelName = result.model) }
                        appendLog(LogLevel.INFO, "Auto-switched retired model '$cleanModel' -> '${result.model}'")
                    }
                    appendLog(
                        LogLevel.API,
                        "Connection test PASSED (${result.model}, ${result.latencyMs} ms): ${result.reply}"
                    )
                }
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
        private const val AUTO_LISTEN_TIMEOUT_MS = 9500L

        @Volatile
        private var INSTANCE: JarvisEngine? = null

        fun getInstance(context: Context): JarvisEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: JarvisEngine(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
