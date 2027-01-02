package com.jarvislite.app.core

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.jarvislite.app.JarvisApplication
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.accessibility.ScreenActionTargetParser
import com.jarvislite.app.ai.CommandPatternLearner
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.ai.GeminiApiClient
import com.jarvislite.app.ai.GeminiCallResult
import com.jarvislite.app.ai.JarvisOperatingManual
import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.ai.MultiStepCommandParser
import com.jarvislite.app.ai.ShortReplyFormatter
import com.jarvislite.app.capture.ScreenRecordConsentActivity
import com.jarvislite.app.capture.ScreenRecordEvent
import com.jarvislite.app.capture.ScreenRecordService
import com.jarvislite.app.data.SecurePrefsManager
import com.jarvislite.app.executor.ActionExecutor
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AllowedPasscodeUser
import com.jarvislite.app.model.ApiTestResult
import com.jarvislite.app.model.AppLockTimeout
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.ChatTurn
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.model.DebugLogEntry
import com.jarvislite.app.model.ExecutionResult
import com.jarvislite.app.model.InstalledAppCandidate
import com.jarvislite.app.model.JarvisProcessingStage
import com.jarvislite.app.model.LearnedCommandPattern
import com.jarvislite.app.model.LinkedAppItem
import com.jarvislite.app.model.LinkedAppMatcher
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.model.NoiseCancellationLevel
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.model.PendingConfirmation
import com.jarvislite.app.model.PipelineStageStatus
import com.jarvislite.app.model.PipelineStatus
import com.jarvislite.app.model.PlannedStep
import com.jarvislite.app.model.ScreenSnapshot
import com.jarvislite.app.model.ActiveTaskPlan
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.model.SpeechPauseMode
import com.jarvislite.app.model.TaskPlanFormatter
import com.jarvislite.app.model.TaskRunStatus
import com.jarvislite.app.model.VoiceCaptureMode
import com.jarvislite.app.model.VoiceLockSensitivity
import com.jarvislite.app.model.VoiceProfile
import com.jarvislite.app.safety.SafetyDecision
import com.jarvislite.app.safety.SafetyPolicy
import com.jarvislite.app.safety.SensitiveAppBlocklist
import com.jarvislite.app.security.AppLockManager
import com.jarvislite.app.security.BiometricAuthHelper
import com.jarvislite.app.security.BiometricHardwareStatus
import com.jarvislite.app.voice.DirectAudioRecorder
import com.jarvislite.app.voice.JarvisWakeWordManager
import com.jarvislite.app.voice.MicStabilityPolicy
import com.jarvislite.app.voice.SpeechRecognizerManager
import com.jarvislite.app.voice.TextToSpeechManager
import com.jarvislite.app.voice.VoiceprintEngine
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume

data class AssistantUiState(
    val isListening: Boolean = false,
    val isHearingSpeech: Boolean = false,
    val isProcessing: Boolean = false,
    val processingStage: JarvisProcessingStage = JarvisProcessingStage.NONE,
    val isSpeaking: Boolean = false,
    val voiceRmsLevel: Float = 0f,
    val partialTranscript: String = "",
    val textInput: String = "",
    val selectedLocale: SpeechLocaleOption = SpeechLocaleOption.HINGLISH,
    val voiceCaptureMode: VoiceCaptureMode = VoiceCaptureMode.AUTO,
    val activeVoiceEngineLabel: String = "Direct Audio",
    val activeTtsVoiceLabel: String = "Auto Female",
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
    val isScreenRecording: Boolean = false,
    val screenRecordingDurationSec: Int = 0,
    val lastScreenElementCount: Int = 0,
    val foregroundPackage: String? = null,
    val sensitiveAppActive: Boolean = false,
    val activePaymentSiteLabel: String? = null,
    val apiKeyConfigured: Boolean = false,
    val savedApiKey: String = "",
    val modelName: String = SecurePrefsManager.DEFAULT_MODEL,
    val confirmAllActions: Boolean = false,
    val fastLocalMode: Boolean = true,
    val handsFreeMode: Boolean = false,
    val isAutoListenQuietCycle: Boolean = false,
    val isMuted: Boolean = false,
    val starkHudTheme: Boolean = true,
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val savedNotesCount: Int = 0,
    val customInstructions: List<CustomInstructionItem> = emptyList(),
    val customInstructionsEnabled: Boolean = true,
    val operatingManualEnabled: Boolean = true,
    val operatingManualCustomText: String = "",
    val linkedApps: List<LinkedAppItem> = emptyList(),
    val notificationListenerEnabled: Boolean = false,
    val linkedAppVaultSummaries: Map<String, com.jarvislite.app.model.LinkedAppVaultSummary> = emptyMap(),
    val installedAppCandidates: List<InstalledAppCandidate> = emptyList(),
    val isLoadingInstalledApps: Boolean = false,
    val orbHudConfig: OrbHudConfig = OrbHudConfig(),
    val voiceLockEnabled: Boolean = false,
    val voiceLockSensitivity: VoiceLockSensitivity = VoiceLockSensitivity.BALANCED,
    val voiceProfiles: List<VoiceProfile> = emptyList(),
    val lastMatchedSpeakerName: String? = null,
    val noiseCancellationLevel: NoiseCancellationLevel = NoiseCancellationLevel.STANDARD,
    val wakeWordAutoListenOnly: Boolean = false,
    val showCancelCommandButton: Boolean = true,
    val speechPauseMode: SpeechPauseMode = SpeechPauseMode.PATIENT,
    val wakeWordAlwaysOn: Boolean = false,
    val isWakeWordStandbyActive: Boolean = false,
    val activeStepIndex: Int = 0,
    val totalStepsCount: Int = 0,
    val activeStepSummary: String = "",
    val activeTaskPlan: ActiveTaskPlan? = null,
    val recentTasks: List<ActiveTaskPlan> = emptyList(),
    val canRetryFailedTask: Boolean = false,
    val canSkipFailedTask: Boolean = false,
    val isEnrollingVoice: Boolean = false,
    val enrollmentSpeakerName: String = "",
    val enrollmentSamplesCollected: Int = 0,
    val enrollmentStatusMessage: String = "",
    val patternLearningEnabled: Boolean = true,
    val turboSpeedMode: Boolean = true,
    val learnedPatterns: List<LearnedCommandPattern> = emptyList(),
    val appLockEnabled: Boolean = false,
    val fingerprintUnlockEnabled: Boolean = true,
    val appLockTimeout: AppLockTimeout = AppLockTimeout.IMMEDIATE,
    val allowedPasscodeUsers: List<AllowedPasscodeUser> = emptyList(),
    val isAppLocked: Boolean = false,
    val activeUnlockedUserName: String? = null,
    val activeUnlockedIsOwner: Boolean = true,
    val appLockFailedAttempts: Int = 0,
    val appLockLockoutUntilMs: Long = 0L,
    val biometricStatus: BiometricHardwareStatus = BiometricHardwareStatus.UNAVAILABLE,
    val storageModeLabel: String = "",
    val storageEncrypted: Boolean = true,
    val apiTestResult: ApiTestResult = ApiTestResult.Idle,
    val suggestSystemVoicePopup: Boolean = false,
    val lastOverlayError: String = "",
    val latestUserText: String = "",
    val latestAssistantReply: String = "",
    val latestReplyId: Long = 0L,
    val latestActionSummary: String = "",
    val chatHistory: List<ChatTurn> = emptyList(),
    val chatReplyMode: com.jarvislite.app.model.ChatReplyMode = com.jarvislite.app.model.ChatReplyMode.AUTO,
    val availableModels: List<String> = emptyList(),
    val isFetchingModels: Boolean = false,
    val fetchModelsStatus: String = "",
    val pipeline: PipelineStatus = PipelineStatus(),
    val logs: List<DebugLogEntry> = emptyList(),
    val cameraPermissionGranted: Boolean = false,
    val exactAlarmPermissionGranted: Boolean = true,
    val reminders: List<com.jarvislite.app.model.ReminderItem> = emptyList(),
    val reminderDefaults: com.jarvislite.app.model.ReminderDefaults = com.jarvislite.app.model.ReminderDefaults(),
    val permanentHumorEnabled: Boolean = true,
    val isAnalyzingVisual: Boolean = false,
    val lastVisualResult: com.jarvislite.app.scanner.VisualAnalysisResult? = null,
    val visualAnalysisError: String = "",
    val activeScreenInsight: com.jarvislite.app.scanner.ScreenInsightResult? = null,
    val isAnalyzingScreenInsight: Boolean = false,
    val appleNotes: List<com.jarvislite.app.model.AppleNoteItem> = emptyList(),
    val activeNoteDictationId: String? = null,
    val pendingConfirmation: PendingConfirmation? = null,
    val killSwitchBanner: String? = null,
    val trainedTapMacros: List<com.jarvislite.app.model.TrainedTapMacro> = emptyList(),
    val tapTrainingSession: com.jarvislite.app.model.TapTrainingSessionState = com.jarvislite.app.model.TapTrainingSessionState(),
    val lastTriggeredRuleBanner: String = "",
    val orbChatExpanded: Boolean = false
)

/**
 * App-scoped singleton engine shared by AssistantViewModel (in-app UI) and
 * JarvisOverlayService (floating Jarvis HUD over other apps).
 *
 * v10.0 (Crash-Proof Audio/Launch + Jarvis Brand + Apple Design + Apple Notes + 3D LiDAR Orb Scan + Voice Reminders)
 */
class JarvisEngine private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val engineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        runCatching {
            appendLog(LogLevel.ERROR, "Async error: ${throwable.message ?: throwable.javaClass.simpleName}")
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + engineExceptionHandler)
    private val prefs = SecurePrefsManager(appContext)
    private val geminiClient = GeminiApiClient()
    private val actionExecutor = ActionExecutor(
        context = appContext,
        onAddNote = { note ->
            prefs.addNote(note).also { list ->
                val apple = prefs.getAppleNotes()
                _state.update { it.copy(savedNotesCount = apple.size, appleNotes = apple) }
            }
        },
        onReadNotes = { prefs.getSavedNotes() },
        onClearNotes = {
            prefs.clearNotes()
            _state.update { it.copy(savedNotesCount = 0, appleNotes = emptyList()) }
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
                val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
                ExecutionResult.Success(
                    message = "Live Screen Cast turned ${if (desired) "ON" else "OFF"}.",
                    spokenOverride = when {
                        desired && isHi -> "जी सर, स्क्रीन कास्ट सक्रिय है। अब आप किसी भी ऐप पर बोलकर काम करा सकते हैं।"
                        desired -> "Screen cast is now online, Sir. You may command me across any app."
                        isHi -> "जी सर, स्क्रीन कास्ट बंद कर दिया है।"
                        else -> "Screen cast offline, Sir."
                    }
                )
            } else {
                ExecutionResult.Error(
                    "Enable Jarvis Screen Control in Accessibility Settings first to start Live Screen Cast."
                )
            }
        },
        onTakeScreenshot = {
            ExecutionResult.Error("Use async voice screenshot dispatch via JarvisEngine.")
        },
        onScreenRecord = { rawTarget ->
            handleScreenRecordCommand(rawTarget)
        },
        onSetReminder = { rawTarget ->
            handleVoiceReminderTarget(rawTarget)
        },
        onOpenScanner = { modeId ->
            openScannerScreen(modeId)
        },
        onQuickNote = { rawTarget ->
            handleQuickNoteTarget(rawTarget)
        },
        getLocaleTag = { _state.value.selectedLocale.tag },
        linkedAppsProvider = { _state.value.linkedApps }
    )
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val logIdGen = AtomicLong(1L)
    private val replyIdGen = AtomicLong(0L)
    private val replyHonorificTurn = AtomicInteger(0)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val shortTimeFormatter = SimpleDateFormat("hh:mm a", Locale.US)

    private var activeCommandJob: Job? = null
    private var activeTestJob: Job? = null
    private var handsFreeJob: Job? = null
    private var ttsFallbackJob: Job? = null
    private var speakingIndicatorJob: Job? = null
    private var listenStartJob: Job? = null
    private var stepQueueJob: Job? = null
    private var statusRefreshJob: Job? = null
    private var activeAudioFocusRequest: AudioFocusRequest? = null
    private val audioFocusExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "JarvisAudioFocus").apply { isDaemon = true }
    }
    @Volatile private var lastVoiceToggleMs: Long = 0L
    private val _voiceRms = MutableStateFlow(0f)
    val voiceRmsFlow: StateFlow<Float> = _voiceRms.asStateFlow()
    private var wakeLock: PowerManager.WakeLock? = null
    private var consecutiveEmptyAutoListenCount: Int = 0
    private var consecutiveAutoErrorCount: Int = 0

    // Multi-step sequential command queue
    private val pendingStepQueue = ArrayDeque<PlannedStep>()
    private val completedStepsInQueue = mutableListOf<PlannedStep>()
    private var totalStepsInCurrentPlan: Int = 0
    private var activeQueueUserCommand: String = ""
    private var pendingConfirmationFromQueue: Boolean = false
    private var pendingConfirmedStepTitle: String = ""
    private var previousQueuedStepAction: ActionType? = null
    private var activeQueueFromGemini: Boolean = false
    private var activeQueueGeminiReply: String = ""
    private var lastQueuedReadInfoSummary: String = ""
    private val taskIdCounter = AtomicLong(1L)
    private var activeQueueTaskId: Long = 0L
    private var currentTaskForceTracked: Boolean = false
    private var failedTaskStepForRetry: PlannedStep? = null
    private var failedTaskStepNumber: Int = 0
    private var remainingStepsAfterFailure: List<PlannedStep> = emptyList()

    @Volatile
    private var nextVoiceIsGuidedTask: Boolean = false

    @Volatile
    private var wakeWordFallbackToDirectAudio: Boolean = false

    @Volatile
    private var postActionAutoDelayMs: Long = 550L

    @Volatile
    private var pendingAutoListenUtteranceId: String? = null

    @Volatile
    private var lastExecutedVoiceCommand: String = ""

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
    private val liveCastHistory = mutableListOf<Pair<String, String>>()
    private var liveCastHistoryPkg: String = ""

    @Volatile
    private var currentListenWasAutoRetry: Boolean = false

    @Volatile
    private var lastBackgroundedAtMs: Long = 0L

    @Volatile
    private var suppressNextAutoLockOnce: Boolean = false

    @Volatile
    private var lastHandledRecordEventTs: Long = 0L

    private val enrollmentSamples = mutableListOf<FloatArray>()
    private var enrollmentIsOwner: Boolean = false

    private fun nextReplyId(): Long = replyIdGen.incrementAndGet()

    private val _state = MutableStateFlow(
        run {
            val savedUsers = prefs.getAllowedPasscodeUsers()
            val fpEnabled = prefs.isFingerprintUnlockEnabled()
            val lockOn = prefs.isAppLockEnabled()
            val lockedAtStart = lockOn && AppLockManager.hasAnyActiveCredentials(savedUsers, fpEnabled)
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
                savedNotesCount = prefs.getAppleNotes().size,
                appleNotes = prefs.getAppleNotes(),
                customInstructions = prefs.getCustomInstructions(),
                customInstructionsEnabled = prefs.isCustomInstructionsEnabled(),
                operatingManualEnabled = prefs.isOperatingManualEnabled(),
                operatingManualCustomText = prefs.getOperatingManualCustomText(),
                linkedApps = prefs.getLinkedApps(),
                trainedTapMacros = prefs.getTrainedTapMacros(),
                orbHudConfig = prefs.getOrbHudConfig(),
                reminders = prefs.getReminders(),
                reminderDefaults = prefs.getReminderDefaults(),
                permanentHumorEnabled = prefs.isPermanentHumorEnabled(),
                chatHistory = prefs.getChatHistory(),
                chatReplyMode = prefs.getChatReplyMode(),
                voiceLockEnabled = prefs.isVoiceLockEnabled(),
                voiceLockSensitivity = VoiceLockSensitivity.fromId(prefs.getVoiceLockSensitivity()),
                voiceProfiles = prefs.getVoiceProfiles(),
                noiseCancellationLevel = NoiseCancellationLevel.fromId(prefs.getNoiseCancellationLevel()),
                wakeWordAutoListenOnly = prefs.isWakeWordAutoListenOnly(),
                showCancelCommandButton = prefs.isShowCancelCommandButton(),
                speechPauseMode = SpeechPauseMode.fromId(prefs.getSpeechPauseMode()),
                wakeWordAlwaysOn = prefs.isWakeWordAlwaysOn(),
                patternLearningEnabled = prefs.isPatternLearningEnabled(),
                turboSpeedMode = prefs.isTurboSpeedModeEnabled(),
                learnedPatterns = prefs.getLearnedPatterns(),
                appLockEnabled = lockOn,
                fingerprintUnlockEnabled = fpEnabled,
                appLockTimeout = AppLockTimeout.fromId(prefs.getAppLockTimeout()),
                allowedPasscodeUsers = savedUsers,
                isAppLocked = lockedAtStart,
                biometricStatus = BiometricAuthHelper.checkStatus(appContext),
                storageModeLabel = prefs.storageModeLabel,
                storageEncrypted = prefs.isEncrypted
            )
        }
    )
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    private val wakeWordManager = JarvisWakeWordManager(
        context = appContext,
        onStandbyStateChanged = { active ->
            _state.update { it.copy(isWakeWordStandbyActive = active) }
        },
        onWakeWordDetected = { fullTranscript, commandAfterWake, isPartial ->
            handleWakeWordTriggered(fullTranscript, commandAfterWake, isPartial)
        },
        onFallbackToDirectAudioStandby = { reason ->
            appendLog(LogLevel.INFO, reason)
            wakeWordFallbackToDirectAudio = true
            resumeStandbyOrAutoListen(500L)
        }
    )

    private val ttsManager = TextToSpeechManager(appContext) { statusMessage ->
        appendLog(LogLevel.TTS, statusMessage)
    }.apply {
        isMuted = prefs.isMuted()
        preferredLocaleTag = prefs.getSpeechLocale()
        savedHindiVoiceName = prefs.getPreferredTtsVoice(isHindi = true)
        savedEnglishVoiceName = prefs.getPreferredTtsVoice(isHindi = false)
        onActiveVoiceChanged = { label ->
            _state.update { it.copy(activeTtsVoiceLabel = label) }
        }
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
                resumeStandbyOrAutoListen(postActionAutoDelayMs)
            } else {
                abandonAudioFocus()
                releaseWakeLock()
            }
        }
    }

    private val directAudioRecorder = DirectAudioRecorder(
        onListeningChanged = { listening ->
            if (!listening) {
                _voiceRms.value = 0f
            }
            _state.update { s ->
                s.copy(
                    isListening = listening,
                    isHearingSpeech = if (!listening) false else s.isHearingSpeech,
                    isAutoListenQuietCycle = if (!listening) false else s.isAutoListenQuietCycle
                )
            }
        },
        onRmsChanged = { rms ->
            _voiceRms.value = rms
        },
        onSpeechDetectedChanged = { hearing ->
            _state.update { s ->
                s.copy(
                    isHearingSpeech = hearing,
                    isAutoListenQuietCycle = if (hearing) false else s.isAutoListenQuietCycle
                )
            }
        },
        onStatusUpdate = { status ->
            _state.update { s ->
                s.copy(
                    partialTranscript = if (s.isAutoListenQuietCycle && !s.isHearingSpeech) "" else status,
                    pipeline = s.pipeline.copy(
                        recognizedSpeech = status,
                        speechStatus = PipelineStageStatus.RUNNING
                    )
                )
            }
        },
        onAudioCaptured = { wavBytes, cleanPcm, durationMs ->
            _voiceRms.value = 0f
            abandonAudioFocus()
            if (_state.value.isEnrollingVoice) {
                handleVoiceEnrollmentSample(cleanPcm)
            } else {
                consecutiveEmptyAutoListenCount = 0
                consecutiveAutoErrorCount = 0
                val current = _state.value
                val hasActiveVoiceProfiles = current.voiceProfiles.any { it.enabled }
                if (current.voiceLockEnabled && hasActiveVoiceProfiles) {
                    val profilesSnapshot = current.voiceProfiles
                    val sensitivitySnapshot = current.voiceLockSensitivity
                    scope.launch {
                        val match = withContext(Dispatchers.Default) {
                            VoiceprintEngine.verify(
                                pcm = cleanPcm,
                                profiles = profilesSnapshot,
                                sensitivity = sensitivitySnapshot
                            )
                        }
                        if (!match.matched) {
                            val pct = (match.bestScore * 100).toInt()
                            val thrPct = (match.threshold * 100).toInt()
                            appendLog(LogLevel.SAFETY, "Voice Lock REJECTED ($pct% < $thrPct%): ${match.reason}")
                            releaseWakeLock()
                            if (!handleQuietAutoListenRetry("No voice detected", sourceLabel = "Voice Lock")) {
                                _state.update { s ->
                                    s.copy(
                                        isProcessing = false,
                                        processingStage = JarvisProcessingStage.NONE,
                                        isHearingSpeech = false,
                                        partialTranscript = "",
                                        lastMatchedSpeakerName = null,
                                        lastOverlayError = "Unknown voice ignored",
                                        pipeline = s.pipeline.copy(
                                            recognizedSpeech = "Voice Lock: Unrecognized speaker ignored",
                                            speechStatus = PipelineStageStatus.WARNING,
                                            executionResult = "Blocked unknown voice ($pct% < $thrPct%)",
                                            executionStatus = PipelineStageStatus.WARNING
                                        )
                                    )
                                }
                                scheduleAutoRecoveryAfterError()
                            }
                            return@launch
                        } else {
                            val pct = (match.bestScore * 100).toInt()
                            appendLog(LogLevel.SAFETY, "Voice Lock PASSED: ${match.speakerName} ($pct%)")
                            _state.update { it.copy(lastMatchedSpeakerName = match.speakerName) }
                            processCapturedAudio(wavBytes, durationMs)
                        }
                    }
                    return@DirectAudioRecorder
                }
                processCapturedAudio(wavBytes, durationMs)
            }
        },
        onError = { errorMsg ->
            _voiceRms.value = 0f
            abandonAudioFocus()
            releaseWakeLock()
            if (_state.value.isEnrollingVoice) {
                appendLog(LogLevel.ERROR, "Voice Enrollment sample failed: $errorMsg")
                _state.update { s ->
                    s.copy(
                        isHearingSpeech = false,
                        voiceRmsLevel = 0f,
                        enrollmentStatusMessage = "Clear voice nahi aayi — phir se 'Record Sample' dabakar bolein."
                    )
                }
            } else if (_state.value.voiceCaptureMode == VoiceCaptureMode.AUTO &&
                !triedAndroidFallbackForCurrentTap &&
                (errorMsg.contains("AudioRecord", ignoreCase = true) ||
                    errorMsg.contains("Microphone failed", ignoreCase = true) ||
                    errorMsg.contains("Mic capture error", ignoreCase = true))
            ) {
                triedAndroidFallbackForCurrentTap = true
                usingDirectRecorderForCurrentSession = false
                appendLog(LogLevel.INFO, "Direct Audio unavailable ($errorMsg) — switching smoothly to Android SpeechRecognizer.")
                launchActiveVoiceCapture(useDirectAudio = false, noSpeechTimeoutMs = DirectAudioRecorder.DEFAULT_NO_SPEECH_TIMEOUT_MS)
            } else if (!handleQuietAutoListenRetry(errorMsg, sourceLabel = "Direct Audio")) {
                appendLog(LogLevel.ERROR, "Direct Audio error: $errorMsg")
                _state.update { s ->
                    s.copy(
                        isHearingSpeech = false,
                        isAutoListenQuietCycle = false,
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
                scheduleAutoRecoveryAfterError()
            }
        },
        onMicSilencedByOs = { reason ->
            _voiceRms.value = 0f
            if (_state.value.isEnrollingVoice) {
                abandonAudioFocus()
                releaseWakeLock()
                _state.update {
                    it.copy(enrollmentStatusMessage = "Mic silent zeros returned — check mic permission or other mic apps.")
                }
            } else {
                handleOsSilencedMic(reason)
            }
        },
        onNativeAttemptStart = { stage ->
            JarvisApplication.markMicNativeAttempt(appContext, stage)
        },
        onNativeAttemptClear = {
            JarvisApplication.clearMicNativeAttempt(appContext)
        }
    )

    private val speechManager = SpeechRecognizerManager(
        context = appContext,
        onListeningChanged = { listening ->
            if (!listening) {
                _voiceRms.value = 0f
            }
            _state.update { s ->
                s.copy(
                    isListening = listening,
                    isHearingSpeech = if (!listening) false else s.isHearingSpeech,
                    isAutoListenQuietCycle = if (!listening) false else s.isAutoListenQuietCycle,
                    partialTranscript = if (!listening) "" else s.partialTranscript
                )
            }
        },
        onRmsChanged = { rms ->
            _voiceRms.value = rms
        },
        onPartialResult = { partial ->
            _state.update { s ->
                s.copy(
                    isHearingSpeech = true,
                    isAutoListenQuietCycle = false,
                    partialTranscript = partial,
                    pipeline = s.pipeline.copy(
                        recognizedSpeech = "Listening: \"$partial\"",
                        speechStatus = PipelineStageStatus.RUNNING
                    )
                )
            }
        },
        onFinalResult = { transcript ->
            _voiceRms.value = 0f
            abandonAudioFocus()
            consecutiveAutoErrorCount = 0
            if (shouldRejectForMissingWakeWord(transcript)) {
                releaseWakeLock()
                return@SpeechRecognizerManager
            }
            handleTranscript(transcript, _state.value.selectedLocale.tag)
        },
        onError = { errorMsg, offerPopup ->
            _voiceRms.value = 0f
            abandonAudioFocus()
            releaseWakeLock()
            if (!handleQuietAutoListenRetry(errorMsg, sourceLabel = "Speech")) {
                appendLog(LogLevel.ERROR, "Speech error: $errorMsg")
                _state.update { s ->
                    s.copy(
                        isHearingSpeech = false,
                        isAutoListenQuietCycle = false,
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
                scheduleAutoRecoveryAfterError()
            }
        },
        onDiagnostic = { info ->
            appendLog(LogLevel.INFO, info)
        },
        onNativeAttemptStart = { stage ->
            JarvisApplication.markMicNativeAttempt(appContext, stage)
        },
        onNativeAttemptClear = {
            JarvisApplication.clearMicNativeAttempt(appContext)
        },
        onBeginningOfSpeech = {
            _state.update { s ->
                if (s.isListening && (!s.isHearingSpeech || s.isAutoListenQuietCycle)) {
                    s.copy(isHearingSpeech = true, isAutoListenQuietCycle = false)
                } else {
                    s
                }
            }
        }
    )

    init {
        appendLog(
            LogLevel.INFO,
            "Jarvis v10.0.6 (In-App Ask Screen, Gemini Orb Chat, Tap Training Studio & Advanced Rules/Voice) ready | Model=${prefs.getModelName()} | ${prefs.storageModeLabel}"
        )
        MyControlAccessibilityService.tapRecordCallback = { step ->
            onRecordedTapCaptured(step)
        }
        com.jarvislite.app.linked.LinkedAppDataVault.init(appContext)
        syncPassiveCachePackages(_state.value.linkedApps)
        scope.launch {
            com.jarvislite.app.linked.LinkedAppDataVault.vaultVersion.collect {
                val apps = _state.value.linkedApps
                if (apps.isNotEmpty()) {
                    val summaries = com.jarvislite.app.linked.LinkedAppDataVault.buildVaultSummaries(apps)
                    _state.update { it.copy(linkedAppVaultSummaries = summaries) }
                }
            }
        }
        val crashedStage = JarvisApplication.consumePreviousMicNativeCrash(appContext)
        val recoveryDecision = crashedStage?.let { stage ->
            val currentMode = VoiceCaptureMode.fromId(prefs.getVoiceCaptureMode())
            val decision = MicStabilityPolicy.decideRecoveryAfterNativeCrash(currentMode, stage)
            decision.fallbackMode?.let { fallback ->
                prefs.setVoiceCaptureMode(fallback.id)
            }
            appendLog(LogLevel.SAFETY, decision.userNotice)
            decision
        }
        observeAccessibilityState()
        observeScreenRecordState()
        refreshSystemStatuses(synchronous = true)
        if (recoveryDecision != null) {
            _state.update {
                it.copy(
                    lastOverlayError = recoveryDecision.userNotice,
                    suggestSystemVoicePopup = recoveryDecision.suggestGoogleMicPopup
                )
            }
        }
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
            MyControlAccessibilityService.activePaymentSiteLabel.collect { siteLabel ->
                _state.update { it.copy(activePaymentSiteLabel = siteLabel) }
            }
        }
        scope.launch {
            MyControlAccessibilityService.isSensitiveAppActive.collect { active ->
                val wasActive = _state.value.sensitiveAppActive
                _state.update { s ->
                    s.copy(
                        sensitiveAppActive = active,
                        screenCastVisionReady = s.screenCastEnabled && s.accessibilityServiceConnected && !active
                    )
                }
                if (active && !wasActive) {
                    wakeWordManager.pause()
                    handsFreeJob?.cancel()
                    handsFreeJob = null
                    if (currentListenWasAutoRetry && _state.value.isListening) {
                        directAudioRecorder.cancel()
                        speechManager.cancel()
                    }
                    val shieldName = MyControlAccessibilityService.activePaymentSiteLabel.value ?: "banking/UPI app"
                    appendLog(LogLevel.SAFETY, "Money Shield active ($shieldName) — paused Auto-Listen / Wake-Word temporarily.")
                } else if (!active && wasActive) {
                    val cur = _state.value
                    if (cur.handsFreeMode || cur.wakeWordAlwaysOn) {
                        appendLog(LogLevel.INFO, "Left banking/payment screen — resuming Auto-Listen / Wake-Word.")
                        resumeStandbyOrAutoListen(800L)
                    }
                }
            }
        }
    }

    private fun observeScreenRecordState() {
        scope.launch {
            ScreenRecordService.isRecording.collect { recording ->
                _state.update { it.copy(isScreenRecording = recording) }
            }
        }
        scope.launch {
            ScreenRecordService.recordingDurationSec.collect { sec ->
                _state.update { it.copy(screenRecordingDurationSec = sec) }
            }
        }
        scope.launch {
            ScreenRecordService.lastEvent.collect { event ->
                if (event == null || event.timestampMs <= lastHandledRecordEventTs) return@collect
                lastHandledRecordEventTs = event.timestampMs
                when (event) {
                    is ScreenRecordEvent.Started -> {
                        appendLog(LogLevel.EXEC, "Screen recording started (video-only HD MP4).")
                        _state.update { s ->
                            s.copy(
                                lastOverlayError = "",
                                latestActionSummary = "Recording...",
                                pipeline = s.pipeline.copy(
                                    executionResult = "Screen recording LIVE (say 'stop recording' to save)",
                                    executionStatus = PipelineStageStatus.SUCCESS
                                )
                            )
                        }
                        speakReply(if (_state.value.selectedLocale.tag.startsWith("hi", true)) "जी सर, स्क्रीन रिकॉर्डिंग शुरू हो गई है।" else "Recording started, Sir.", autoFollowUp = false)
                    }
                    is ScreenRecordEvent.Saved -> {
                        val msg = "Screen recording saved to ${event.fileName} (${event.durationSec}s)"
                        appendLog(LogLevel.EXEC, msg)
                        _state.update { s ->
                            s.copy(
                                lastOverlayError = "",
                                latestAssistantReply = "Recording saved.",
                                latestReplyId = nextReplyId(),
                                latestActionSummary = msg,
                                pipeline = s.pipeline.copy(
                                    executionResult = msg,
                                    executionStatus = PipelineStageStatus.SUCCESS
                                )
                            )
                        }
                        val auto = _state.value.handsFreeMode || _state.value.wakeWordAlwaysOn
                        postActionAutoDelayMs = 600L
                        speakReply(if (_state.value.selectedLocale.tag.startsWith("hi", true)) "जी सर, स्क्रीन रिकॉर्डिंग सेव हो गई है।" else "Recording saved, Sir.", autoFollowUp = auto)
                    }
                    is ScreenRecordEvent.StoppedForSafety -> {
                        val savedNote = if (event.savedFileName != null) " (saved clip before switch)" else ""
                        val msg = "Safety auto-stop: ${event.appLabel} opened during screen recording$savedNote."
                        appendLog(LogLevel.SAFETY, msg)
                        _state.update { s ->
                            s.copy(
                                lastOverlayError = msg,
                                latestAssistantReply = "Banking app: recording stopped.",
                                latestReplyId = nextReplyId(),
                                latestActionSummary = "Safety Stop",
                                pipeline = s.pipeline.copy(
                                    executionResult = msg,
                                    executionStatus = PipelineStageStatus.WARNING
                                )
                            )
                        }
                        speakReply(if (_state.value.selectedLocale.tag.startsWith("hi", true)) "सुरक्षा कारणों से रिकॉर्डिंग रोक दी गई है, सर।" else "Recording stopped for security, Sir.", autoFollowUp = false)
                    }
                    is ScreenRecordEvent.Error -> {
                        appendLog(LogLevel.ERROR, "Screen recording error: ${event.message}")
                        _state.update { s ->
                            s.copy(
                                lastOverlayError = event.message,
                                latestAssistantReply = "Recording failed.",
                                latestReplyId = nextReplyId(),
                                latestActionSummary = "Record Error",
                                pipeline = s.pipeline.copy(
                                    executionResult = event.message,
                                    executionStatus = PipelineStageStatus.ERROR
                                )
                            )
                        }
                        val auto = _state.value.handsFreeMode || _state.value.wakeWordAlwaysOn
                        postActionAutoDelayMs = 900L
                        speakReply(if (_state.value.selectedLocale.tag.startsWith("hi", true)) "माफ़ कीजिए सर, रिकॉर्डिंग पूरी नहीं हो सकी।" else "Recording failed, Sir.", autoFollowUp = auto)
                    }
                }
            }
        }
    }

    fun markSuppressNextAutoLock() {
        suppressNextAutoLockOnce = true
    }

    fun triggerVoiceScreenshot() {
        runQuickCommand("screenshot lo")
    }

    fun toggleScreenRecording() {
        val cmd = if (_state.value.isScreenRecording) {
            "screen recording band karo"
        } else {
            "screen recording start karo"
        }
        runQuickCommand(cmd)
    }

    fun onScreenRecordConsentDenied() {
        val msg = "Screen recording permission canceled by user."
        appendLog(LogLevel.INFO, msg)
        _state.update { s ->
            s.copy(
                latestActionSummary = "Canceled",
                pipeline = s.pipeline.copy(
                    executionResult = msg,
                    executionStatus = PipelineStageStatus.WARNING
                )
            )
        }
        speakReply(if (_state.value.selectedLocale.tag.startsWith("hi", true)) "जी सर, स्क्रीन रिकॉर्डिंग रद्द कर दी है।" else "Screen recording canceled, Sir.", autoFollowUp = false)
    }

    fun onScreenRecordSafetyBlocked() {
        val msg = "Blocked: Banking/UPI app is active. Screen recording disabled for safety."
        appendLog(LogLevel.SAFETY, msg)
        _state.update { s ->
            s.copy(
                lastOverlayError = msg,
                latestAssistantReply = msg,
                latestActionSummary = "Blocked",
                pipeline = s.pipeline.copy(
                    executionResult = msg,
                    executionStatus = PipelineStageStatus.ERROR
                )
            )
        }
        speakReply(if (_state.value.selectedLocale.tag.startsWith("hi", true)) "माफ़ कीजिए सर, बैंकिंग ऐप पर सुरक्षा के लिए रिकॉर्डिंग बंद है।" else "Screen recording is blocked on banking apps for security, Sir.", autoFollowUp = false)
    }

    fun onScreenRecordStartError(message: String) {
        appendLog(LogLevel.ERROR, "Screen recording start error: $message")
        _state.update { s ->
            s.copy(
                lastOverlayError = message,
                latestAssistantReply = message,
                latestActionSummary = "Error",
                pipeline = s.pipeline.copy(
                    executionResult = message,
                    executionStatus = PipelineStageStatus.ERROR
                )
            )
        }
        speakReply(if (_state.value.selectedLocale.tag.startsWith("hi", true)) "माफ़ कीजिए सर, स्क्रीन रिकॉर्डिंग शुरू नहीं हो पाई।" else "Unable to start screen recording, Sir.", autoFollowUp = false)
    }

    private fun handleScreenRecordCommand(rawTarget: String): ExecutionResult {
        val target = rawTarget.trim().lowercase()
        val isRec = ScreenRecordService.isRecording.value
        val desiredStart = when (target) {
            "stop", "off", "end" -> false
            "toggle" -> !isRec
            else -> true
        }

        if (!desiredStart) {
            return if (!isRec) {
                ExecutionResult.Success(
                    message = "No active screen recording running.",
                    spokenOverride = if (_state.value.selectedLocale.tag.startsWith("hi", true)) "जी सर, अभी कोई स्क्रीन रिकॉर्डिंग नहीं चल रही है।" else "No screen recording is currently active, Sir."
                )
            } else {
                ScreenRecordService.requestStop(appContext)
                ExecutionResult.Success(
                    message = "Stopping and saving screen recording...",
                    spokenOverride = if (_state.value.selectedLocale.tag.startsWith("hi", true)) "जी सर, स्क्रीन रिकॉर्डिंग रोककर गैलरी में सेव कर रही हूँ।" else "Stopping and saving your screen recording, Sir."
                )
            }
        }

        if (isRec) {
            return ExecutionResult.Success(
                message = "Screen recording is already running.",
                spokenOverride = if (_state.value.selectedLocale.tag.startsWith("hi", true)) "जी सर, स्क्रीन रिकॉर्डिंग पहले से चल रही है।" else "Screen recording is already active, Sir."
            )
        }

        val fgPkg = MyControlAccessibilityService.foregroundPackage.value
        val activeSiteLabel = MyControlAccessibilityService.activePaymentSiteLabel.value
        if (SensitiveAppBlocklist.isBlockedPackage(fgPkg) || !activeSiteLabel.isNullOrBlank()) {
            val label = activeSiteLabel ?: SensitiveAppBlocklist.describeBlockedPackage(fgPkg)
            return ExecutionResult.Blocked(
                "Blocked for your safety: $label is protected. Screen recording is disabled on banking apps and payment sites."
            )
        }

        return try {
            markSuppressNextAutoLock()
            val consentIntent = Intent(appContext, ScreenRecordConsentActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
            }
            appContext.startActivity(consentIntent)
            ExecutionResult.Success(
                message = "Requesting Android screen recording permission...",
                spokenOverride = if (_state.value.selectedLocale.tag.startsWith("hi", true)) "जी सर, रिकॉर्डिंग शुरू करने के लिए स्टार्ट नाउ पर टैप करें।" else "Please tap Start Now to begin recording, Sir."
            )
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked opening permission dialog: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error(
                "Failed to request screen recording: ${e.message ?: e.javaClass.simpleName}"
            )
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
            synchronized(liveCastHistory) {
                liveCastHistory.clear()
                liveCastHistoryPkg = ""
            }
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
            "Live Screen Cast: ${if (enabled) "ON (HD Vision + Direct Tap)" else "OFF"}."
        )
        return true
    }

    private suspend fun captureLiveScreenSnapshotIfActive(
        includeScreenshot: Boolean = true,
        forceCapture: Boolean = false
    ): ScreenSnapshot? {
        if (!forceCapture && !_state.value.screenCastEnabled) return null
        if (!MyControlAccessibilityService.isConnected.value) return null
        if (isUiInForeground) return null
        if (SensitiveAppBlocklist.isBlockedPackage(MyControlAccessibilityService.foregroundPackage.value)) {
            latestScreenSnapshot = null
            return null
        }
        val priorStage = _state.value.processingStage
        val markScanning = _state.value.isProcessing || priorStage != JarvisProcessingStage.NONE
        if (markScanning) {
            _state.update { it.copy(processingStage = JarvisProcessingStage.SCREEN_SCANNING) }
        }
        val snapTimeoutMs = 2400L
        val snapshot = try {
            withTimeoutOrNull(snapTimeoutMs) {
                suspendCancellableCoroutine<ScreenSnapshot?> { cont ->
                    MyControlAccessibilityService.captureLiveSnapshot(includeScreenshot) { result ->
                        if (cont.isActive) {
                            cont.resume(result)
                        }
                    }
                }
            }
        } finally {
            if (markScanning && _state.value.isProcessing) {
                val restored = if (priorStage == JarvisProcessingStage.NONE) {
                    JarvisProcessingStage.AI_THINKING
                } else {
                    priorStage
                }
                _state.update { it.copy(processingStage = restored) }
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
        val wasForeground = isUiInForeground
        isUiInForeground = inForeground
        if (inForeground && !wasForeground) {
            consecutiveAutoErrorCount = 0
            val cur = _state.value
            if ((cur.handsFreeMode || cur.wakeWordAlwaysOn) &&
                !cur.isAppLocked &&
                !cur.isListening &&
                !cur.isProcessing &&
                !cur.isSpeaking &&
                !cur.sensitiveAppActive &&
                !MyControlAccessibilityService.emergencyStopped.get()
            ) {
                resumeStandbyOrAutoListen(350L)
            }
        } else if (!inForeground && !_state.value.isOverlayRunning) {
            wakeWordManager.pause()
            handsFreeJob?.cancel()
            handsFreeJob = null
        }
    }

    fun ensureAutoListenActiveIfIdle() {
        val cur = _state.value
        if ((cur.handsFreeMode || cur.wakeWordAlwaysOn) &&
            cur.micPermissionGranted &&
            !cur.isAppLocked &&
            !cur.isListening &&
            !cur.isProcessing &&
            !cur.isSpeaking &&
            !cur.sensitiveAppActive &&
            !MyControlAccessibilityService.emergencyStopped.get()
        ) {
            consecutiveAutoErrorCount = 0
            resumeStandbyOrAutoListen(250L)
        }
    }

    private fun checkMicPermissionFast(): Boolean {
        val micGranted = runCatching {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (_state.value.micPermissionGranted != micGranted) {
            _state.update { it.copy(micPermissionGranted = micGranted) }
        }
        return micGranted
    }

    fun isUiVisible(): Boolean = isUiInForeground

    fun setOverlayRunning(running: Boolean, micFgsActive: Boolean = false) {
        val wasRunning = _state.value.isOverlayRunning
        _state.update {
            it.copy(
                isOverlayRunning = running,
                overlayMicFgsActive = running && micFgsActive
            )
        }
        if (running && !wasRunning) {
            val cur = _state.value
            if ((cur.handsFreeMode || cur.wakeWordAlwaysOn) &&
                !cur.isListening &&
                !cur.isProcessing &&
                !cur.isSpeaking &&
                !cur.sensitiveAppActive &&
                !MyControlAccessibilityService.emergencyStopped.get()
            ) {
                resumeStandbyOrAutoListen(600L)
            }
        } else if (!running && !isUiInForeground) {
            wakeWordManager.pause()
            handsFreeJob?.cancel()
            handsFreeJob = null
        }
    }

    fun getOverlayYRatio(): Float = prefs.getOverlayYRatio()

    fun setOverlayYRatio(ratio: Float) = prefs.setOverlayYRatio(ratio)

    fun isOverlayDockedRight(): Boolean = prefs.isOverlayDockedRight()

    fun setOverlayDockedRight(right: Boolean) = prefs.setOverlayDockedRight(right)

    fun refreshSystemStatuses(synchronous: Boolean = false) {
        val micGranted = checkMicPermissionFast()
        val a11yConnected = MyControlAccessibilityService.isConnected.value
        val sensitive = MyControlAccessibilityService.isSensitiveAppActive.value
        _state.update { s ->
            s.copy(
                micPermissionGranted = micGranted,
                accessibilityServiceConnected = a11yConnected,
                screenCastVisionReady = s.screenCastEnabled && a11yConnected && !sensitive
            )
        }

        fun loadAndApplyFull() {
            val contactsGranted = runCatching {
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching {
                    ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                }.getOrDefault(false)
            } else {
                true
            }
            val cameraGranted = runCatching {
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            val exactAlarmGranted = runCatching {
                com.jarvislite.app.reminder.ReminderScheduler.canScheduleExactAlarms(appContext)
            }.getOrDefault(false)
            val overlayGranted = runCatching { Settings.canDrawOverlays(appContext) }.getOrDefault(false)
            val batteryIgnored = runCatching { powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) == true }.getOrDefault(false)
            val rawBattery = runCatching { batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1 }.getOrDefault(-1)
            val batteryPct = if (rawBattery in 0..100) rawBattery else -1
            val charging = runCatching { batteryManager?.isCharging == true }.getOrDefault(false)
            val a11yEnabled = runCatching {
                MyControlAccessibilityService.isServiceEnabledInSettings(appContext)
            }.getOrDefault(false)
            val liveA11yConnected = MyControlAccessibilityService.isConnected.value
            val castEnabled = prefs.isScreenCastEnabled()
            val liveSensitive = MyControlAccessibilityService.isSensitiveAppActive.value
            val mode = VoiceCaptureMode.fromId(prefs.getVoiceCaptureMode())
            val apiKey = prefs.getApiKey()
            val hasKey = apiKey.isNotEmpty()
            val bioStatus = BiometricAuthHelper.checkStatus(appContext)
            val appleNotesList = prefs.getAppleNotes()
            val remindersList = prefs.getReminders()
            val reminderDefs = prefs.getReminderDefaults()
            val customRules = prefs.getCustomInstructions()
            val linkedList = prefs.getLinkedApps()
            val trainedMacros = prefs.getTrainedTapMacros()
            syncPassiveCachePackages(linkedList)
            val notifListenerOn = com.jarvislite.app.linked.JarvisNotificationListenerService.isNotificationListenerEnabled(appContext)
            val vaultSummaries = com.jarvislite.app.linked.LinkedAppDataVault.buildVaultSummaries(linkedList)
            val orbCfg = prefs.getOrbHudConfig()
            val starkHud = prefs.isStarkHudThemeEnabled()
            val humor = prefs.isPermanentHumorEnabled()
            val model = prefs.getModelName()
            val confirmAll = prefs.isConfirmAllActionsEnabled()
            val fastLocal = prefs.isFastLocalModeEnabled()
            val handsFree = prefs.isHandsFreeModeEnabled()
            val showCancel = prefs.isShowCancelCommandButton()
            val pauseMode = SpeechPauseMode.fromId(prefs.getSpeechPauseMode())
            val wakeAlways = prefs.isWakeWordAlwaysOn()
            val customEnabled = prefs.isCustomInstructionsEnabled()
            val manualEnabled = prefs.isOperatingManualEnabled()
            val manualText = prefs.getOperatingManualCustomText()
            val muted = prefs.isMuted()

            _state.update { s ->
                s.copy(
                    micPermissionGranted = micGranted,
                    contactsPermissionGranted = contactsGranted,
                    notificationsPermissionGranted = notificationsGranted,
                    cameraPermissionGranted = cameraGranted,
                    exactAlarmPermissionGranted = exactAlarmGranted,
                    overlayPermissionGranted = overlayGranted,
                    batteryOptimizationIgnored = batteryIgnored,
                    batteryPercent = batteryPct,
                    isCharging = charging,
                    starkHudTheme = starkHud,
                    savedNotesCount = appleNotesList.size,
                    appleNotes = appleNotesList,
                    reminders = remindersList,
                    reminderDefaults = reminderDefs,
                    permanentHumorEnabled = humor,
                    accessibilityEnabledInSettings = a11yEnabled,
                    accessibilityServiceConnected = liveA11yConnected,
                    screenCastEnabled = castEnabled,
                    screenCastVisionReady = castEnabled && liveA11yConnected && !liveSensitive,
                    apiKeyConfigured = hasKey,
                    savedApiKey = apiKey,
                    modelName = model,
                    confirmAllActions = confirmAll,
                    fastLocalMode = fastLocal,
                    handsFreeMode = handsFree,
                    showCancelCommandButton = showCancel,
                    speechPauseMode = pauseMode,
                    wakeWordAlwaysOn = wakeAlways,
                    customInstructions = customRules,
                    customInstructionsEnabled = customEnabled,
                    operatingManualEnabled = manualEnabled,
                    operatingManualCustomText = manualText,
                    linkedApps = linkedList,
                    trainedTapMacros = trainedMacros,
                    notificationListenerEnabled = notifListenerOn,
                    linkedAppVaultSummaries = vaultSummaries,
                    orbHudConfig = orbCfg,
                    isMuted = muted,
                    voiceCaptureMode = mode,
                    activeVoiceEngineLabel = computeEngineLabel(mode, hasKey),
                    biometricStatus = bioStatus
                )
            }
        }

        if (synchronous) {
            loadAndApplyFull()
            return
        }
        statusRefreshJob?.cancel()
        statusRefreshJob = scope.launch(Dispatchers.IO) {
            runCatching { loadAndApplyFull() }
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
        ttsManager.preferredLocaleTag = locale.tag
        val activeLabel = ttsManager.getActiveVoiceLabel(locale.tag.startsWith("hi", ignoreCase = true))
        _state.update { it.copy(selectedLocale = locale, activeTtsVoiceLabel = activeLabel) }
        appendLog(LogLevel.INFO, "Speech locale switched to ${locale.label} (voice=$activeLabel)")
    }

    fun testJarvisVoice() {
        val isHindi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        val raw = if (isHindi) {
            "जी सर, जार्विस ऑनलाइन हूँ। सभी सिस्टम पूरी तरह तैयार हैं, बताइए क्या आदेश है?"
        } else {
            "Good day, Sir. J.A.R.V.I.S. is online. All systems are operational and standing by."
        }
        val sample = ShortReplyFormatter.applyNaturalAddress(raw, activePreferredAddress())
        appendLog(LogLevel.TTS, "Voice test ($isHindi): $sample")
        speakReply(sample, autoFollowUp = false)
    }

    fun cycleFemaleTtsVoice() {
        val isHindi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        val switched = ttsManager.cycleFemaleVoice(isHindi)
        if (switched != null) {
            val (voiceName, friendlyLabel) = switched
            prefs.setPreferredTtsVoice(isHindi, voiceName)
            _state.update { it.copy(activeTtsVoiceLabel = friendlyLabel) }
            appendLog(LogLevel.TTS, "Female voice saved: $friendlyLabel ($voiceName)")
            val raw = if (isHindi) {
                "जी सर, यह मेरी नई आवाज़ है। सभी सिस्टम तैयार हैं।"
            } else {
                "Voice calibrated, Sir. All systems are standing by."
            }
            speakReply(ShortReplyFormatter.applyNaturalAddress(raw, activePreferredAddress()), autoFollowUp = false)
        } else {
            appendLog(LogLevel.TTS, "No alternate TTS voice installed for this language on the device.")
            testJarvisVoice()
        }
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
        _state.update { it.copy(handsFreeMode = enabled, isAutoListenQuietCycle = false) }
        consecutiveEmptyAutoListenCount = 0
        consecutiveAutoErrorCount = 0
        if (!enabled) {
            handsFreeJob?.cancel()
            handsFreeJob = null
            ttsFallbackJob?.cancel()
            ttsFallbackJob = null
            listenStartJob?.cancel()
            listenStartJob = null
            pendingAutoListenUtteranceId = null
            if (_state.value.isListening && currentListenWasAutoRetry) {
                directAudioRecorder.cancel()
                speechManager.cancel()
                abandonAudioFocus()
                releaseWakeLock()
            }
            appendLog(LogLevel.INFO, "Continuous Auto-Listen: OFF")
            if (_state.value.wakeWordAlwaysOn) {
                resumeStandbyOrAutoListen(350L)
            }
        } else {
            appendLog(LogLevel.INFO, "Continuous Auto-Listen: ON")
            val cur = _state.value
            if (cur.micPermissionGranted &&
                !cur.isListening &&
                !cur.isProcessing &&
                !cur.sensitiveAppActive &&
                !MyControlAccessibilityService.emergencyStopped.get()
            ) {
                if (cur.wakeWordAlwaysOn) {
                    resumeStandbyOrAutoListen(250L)
                } else {
                    startVoiceListening(isAutoRetry = false)
                }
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
            "HUD theme switched to ${if (enabled) "Iron Man Mr.Amit Stark HUD" else "Clean Light"}."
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
        val now = System.currentTimeMillis()
        if (MicStabilityPolicy.shouldDebounceVoiceToggle(now, lastVoiceToggleMs)) {
            return
        }
        lastVoiceToggleMs = now
        if (_state.value.isListening) {
            stopVoiceListening()
        } else {
            consecutiveEmptyAutoListenCount = 0
            consecutiveAutoErrorCount = 0
            startVoiceListening(isAutoRetry = false)
        }
    }

    fun startVoiceListening(isAutoRetry: Boolean = false) {
        try {
            checkMicPermissionFast()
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

            // Always pause continuous wake-word SpeechRecognizer before opening active mic capture.
            wakeWordManager.pause()

            handsFreeJob?.cancel()
            handsFreeJob = null
            ttsFallbackJob?.cancel()
            ttsFallbackJob = null
            speakingIndicatorJob?.cancel()
            speakingIndicatorJob = null
            listenStartJob?.cancel()
            listenStartJob = null
            pendingAutoListenUtteranceId = null
            currentListenWasAutoRetry = isAutoRetry
            triedAndroidFallbackForCurrentTap = false
            ttsManager.stop()
            MyControlAccessibilityService.emergencyStopped.set(false)

            val mode = _state.value.voiceCaptureMode
            val hasKey = prefs.getApiKey().isNotEmpty()
            val voiceLockRequiresDirect = _state.value.voiceLockEnabled && _state.value.voiceProfiles.any { it.enabled }
            val useDirectAudio = voiceLockRequiresDirect ||
                mode == VoiceCaptureMode.GEMINI_AUDIO ||
                (mode == VoiceCaptureMode.AUTO && hasKey)

            if (useDirectAudio && !hasKey) {
                val msg = "Gemini Direct Audio needs your API key in Settings. Switching to Android Speech..."
                appendLog(LogLevel.SAFETY, msg)
                _state.update { it.copy(lastOverlayError = msg) }
            }

            val actuallyDirect = useDirectAudio && hasKey
            usingDirectRecorderForCurrentSession = actuallyDirect

            // Skip exclusive audio focus on quiet Auto-Listen retries so music/YouTube isn't paused repeatedly.
            if (!isAutoRetry) {
                requestRecordingAudioFocus()
            }
            acquireShortWakeLock(45_000L)

            _state.update {
                it.copy(
                    isListening = true,
                    isAutoListenQuietCycle = isAutoRetry,
                    isSpeaking = false,
                    killSwitchBanner = null,
                    suggestSystemVoicePopup = false,
                    lastOverlayError = "",
                    isHearingSpeech = false,
                    partialTranscript = "",
                    activeVoiceEngineLabel = if (actuallyDirect) "Gemini Direct Audio" else "Android Speech",
                    pipeline = PipelineStatus(
                        recognizedSpeech = if (isAutoRetry) {
                            "Auto-Listen active..."
                        } else if (actuallyDirect) {
                            "Listening (${it.speechPauseMode.label})... bolte rahiye"
                        } else {
                            "Listening (${it.selectedLocale.tag})..."
                        },
                        speechStatus = PipelineStageStatus.RUNNING
                    )
                )
            }

            val timeoutMs = if (_state.value.handsFreeMode || (_state.value.wakeWordAlwaysOn && wakeWordFallbackToDirectAudio)) {
                AUTO_LISTEN_TIMEOUT_MS
            } else {
                DirectAudioRecorder.DEFAULT_NO_SPEECH_TIMEOUT_MS
            }

            // Launch capture immediately without ToneGenerator to avoid AudioFlinger/HAL contention.
            launchActiveVoiceCapture(actuallyDirect, timeoutMs)
        } catch (t: Throwable) {
            val detail = t.message ?: t.javaClass.simpleName
            JarvisApplication.saveDiagnosticMessage(appContext, "MicStartError", detail)
            appendLog(LogLevel.ERROR, "Mic start error: $detail")
            abandonAudioFocus()
            releaseWakeLock()
            _state.update {
                it.copy(
                    isListening = false,
                    isHearingSpeech = false,
                    isAutoListenQuietCycle = false,
                    voiceRmsLevel = 0f,
                    lastOverlayError = "Mic start error: $detail",
                    suggestSystemVoicePopup = true
                )
            }
        }
    }

    private fun launchActiveVoiceCapture(useDirectAudio: Boolean, noSpeechTimeoutMs: Long) {
        if (useDirectAudio) {
            speechManager.cancel()
            val nc = _state.value.noiseCancellationLevel
            val pauseMode = _state.value.speechPauseMode
            val statusLabel = if (currentListenWasAutoRetry) {
                "Auto-Listen active..."
            } else {
                "Listening... bolte rahiye"
            }
            if (!currentListenWasAutoRetry || consecutiveEmptyAutoListenCount == 0) {
                appendLog(
                    LogLevel.SPEECH,
                    "Started Direct Audio (NC=${nc.label}, pause=${pauseMode.silenceMs}ms, auto=${currentListenWasAutoRetry})."
                )
            }
            directAudioRecorder.startRecording(
                noSpeechTimeoutMs = noSpeechTimeoutMs,
                noiseCancellationLevel = nc,
                silenceAutoStopMs = pauseMode.silenceMs,
                shortSpeechSilenceMs = pauseMode.shortSpeechSilenceMs,
                statusLabel = statusLabel,
                enrollmentMode = false,
                allowSoftSpeechFallback = !currentListenWasAutoRetry
            )
        } else {
            directAudioRecorder.cancel()
            val silenceMs = _state.value.speechPauseMode.silenceMs
            if (!currentListenWasAutoRetry || consecutiveEmptyAutoListenCount == 0) {
                appendLog(LogLevel.SPEECH, "Started Android SpeechRecognizer (${_state.value.selectedLocale.tag}, silence=${silenceMs}ms).")
            }
            speechManager.startListening(_state.value.selectedLocale.tag, silenceMs)
        }
    }

    fun stopVoiceListening() {
        listenStartJob?.cancel()
        listenStartJob = null
        _voiceRms.value = 0f
        if (usingDirectRecorderForCurrentSession && directAudioRecorder.isRecording()) {
            directAudioRecorder.stopAndSubmit()
        } else if (usingDirectRecorderForCurrentSession) {
            abandonAudioFocus()
            releaseWakeLock()
            _state.update {
                it.copy(
                    isListening = false,
                    isHearingSpeech = false,
                    isAutoListenQuietCycle = false,
                    voiceRmsLevel = 0f,
                    partialTranscript = "",
                    activeNoteDictationId = null
                )
            }
        } else {
            speechManager.stopListening()
        }
    }

    private fun handleWakeWordTriggered(
        fullTranscript: String,
        commandAfterWake: String,
        isPartial: Boolean
    ) {
        if (MyControlAccessibilityService.emergencyStopped.get() || _state.value.sensitiveAppActive) {
            return
        }
        consecutiveEmptyAutoListenCount = 0
        consecutiveAutoErrorCount = 0
        val hasVoiceLock = _state.value.voiceLockEnabled && _state.value.voiceProfiles.any { it.enabled }
        appendLog(LogLevel.SPEECH, "Wake word 'Jarvis' detected: \"$fullTranscript\"")
        if (!hasVoiceLock && commandAfterWake.isNotBlank() && !isPartial) {
            handleTranscript(commandAfterWake, "wake-word")
        } else {
            startVoiceListening(isAutoRetry = false)
            if (commandAfterWake.isBlank()) {
                val cue = if (_state.value.selectedLocale == SpeechLocaleOption.HINGLISH) {
                    "जी सर, सुन रही हूँ... बोलिए"
                } else {
                    "Yes, listening..."
                }
                _state.update { it.copy(partialTranscript = cue) }
            }
        }
    }

    private fun handleOsSilencedMic(reason: String) {
        _voiceRms.value = 0f
        appendLog(LogLevel.ERROR, "BG Mic blocked: $reason")
        if (_state.value.voiceCaptureMode == VoiceCaptureMode.AUTO && !triedAndroidFallbackForCurrentTap) {
            triedAndroidFallbackForCurrentTap = true
            usingDirectRecorderForCurrentSession = false
            val msg = "Direct mic blocked in BG — trying Android Speech..."
            appendLog(LogLevel.INFO, msg)
            _state.update { s ->
                s.copy(
                    isHearingSpeech = false,
                    isAutoListenQuietCycle = false,
                    partialTranscript = msg,
                    voiceRmsLevel = 0f,
                    activeVoiceEngineLabel = "Android Speech",
                    pipeline = s.pipeline.copy(
                        recognizedSpeech = msg,
                        speechStatus = PipelineStageStatus.WARNING
                    )
                )
            }
            speechManager.startListening(_state.value.selectedLocale.tag, _state.value.speechPauseMode.silenceMs)
        } else {
            abandonAudioFocus()
            releaseWakeLock()
            val guidance = "Background mic muted by Android/OEM. Re-open JarvisLite and restart Floating Orb."
            _state.update { s ->
                s.copy(
                    isListening = false,
                    isHearingSpeech = false,
                    isAutoListenQuietCycle = false,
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
            if (_state.value.handsFreeMode || _state.value.wakeWordAlwaysOn) {
                scheduleAutoRecoveryAfterError()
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

    fun startVoiceGuidedTask() {
        nextVoiceIsGuidedTask = true
        appendLog(LogLevel.INFO, "Voice Guided Task armed — speak your step-by-step goal.")
        if (_state.value.isListening) {
            stopVoiceListening()
        }
        startVoiceListening(isAutoRetry = false)
    }

    fun setPermanentHumorEnabled(enabled: Boolean) {
        prefs.setPermanentHumorEnabled(enabled)
        _state.update { it.copy(permanentHumorEnabled = enabled) }
        appendLog(
            LogLevel.INFO,
            "Permanent Humor/Banter Instruction: ${if (enabled) "ON (Hansi-Majak enabled)" else "OFF (Serious mode)"}."
        )
    }

    private fun activeCustomInstructionsBlock(): String {
        return CustomInstructionFormatter.formatForPrompt(
            instructions = _state.value.customInstructions,
            enabled = _state.value.customInstructionsEnabled,
            humorEnabled = _state.value.permanentHumorEnabled
        )
    }

    private fun activeCustomInstructionsReminder(honorificHint: String? = null): String {
        return CustomInstructionFormatter.formatTurnReminder(
            instructions = _state.value.customInstructions,
            enabled = _state.value.customInstructionsEnabled,
            suggestedHonorific = honorificHint,
            humorEnabled = _state.value.permanentHumorEnabled
        )
    }

    private fun activeLinkedAppsBlock(): String {
        return LinkedAppMatcher.formatForPrompt(_state.value.linkedApps)
    }

    private fun activeSavedNotesBlock(): String {
        return com.jarvislite.app.model.NoteVoiceHelper.formatNotesForPrompt(_state.value.appleNotes)
    }

    private fun activeOperatingManualBlock(): String {
        return JarvisOperatingManual.buildPromptBlock(
            enabled = _state.value.operatingManualEnabled,
            customNotes = _state.value.operatingManualCustomText,
            localeTag = _state.value.selectedLocale.tag
        )
    }

    private fun activeLearnedPatternsBlock(): String {
        return CommandPatternLearner.formatForPrompt(
            patterns = _state.value.learnedPatterns,
            enabled = _state.value.patternLearningEnabled
        )
    }

    private fun nextDynamicHonorific(): String? {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return CustomInstructionFormatter.pickDynamicHonorific(
            instructions = _state.value.customInstructions,
            enabled = _state.value.customInstructionsEnabled,
            localeTag = _state.value.selectedLocale.tag,
            turnCounter = replyHonorificTurn.getAndIncrement(),
            hourOfDay = hour
        )
    }

    private fun activePreferredAddress(): String? = nextDynamicHonorific()

    private fun activePreferredLanguage() = CustomInstructionFormatter.extractPreferredLanguage(
        instructions = _state.value.customInstructions,
        enabled = _state.value.customInstructionsEnabled
    )

    private fun applyPreferredAddress(reply: String): String {
        return ShortReplyFormatter.applyNaturalAddress(reply, activePreferredAddress())
    }

    private fun shouldRejectForMissingWakeWord(transcript: String): Boolean {
        val current = _state.value
        val wakeGuardActive = (current.handsFreeMode && current.wakeWordAutoListenOnly) ||
            (current.wakeWordAlwaysOn && wakeWordFallbackToDirectAudio)
        if (!currentListenWasAutoRetry || !wakeGuardActive) {
            return false
        }
        if (VoiceprintEngine.containsWakeWord(transcript)) {
            return false
        }
        appendLog(
            LogLevel.SPEECH,
            "Auto-Listen ignored stray room speech (no 'Jarvis' wake word): \"${transcript.take(60)}\""
        )
        handleQuietAutoListenRetry("No voice detected", sourceLabel = "Wake-Word Guard")
        return true
    }

    private fun processCapturedAudio(wavBytes: ByteArray, durationMs: Long) {
        activeCommandJob?.cancel()
        val voiceWasTask = nextVoiceIsGuidedTask
        nextVoiceIsGuidedTask = false
        val apiKey = prefs.getApiKey()
        val model = resolveActiveModelForRequest()
        val localeTag = _state.value.selectedLocale.tag
        val fgPkg = MyControlAccessibilityService.foregroundPackage.value
        val history = _state.value.chatHistory
        val customRulesBlock = activeCustomInstructionsBlock()
        val customRulesReminder = activeCustomInstructionsReminder(nextDynamicHonorific())
        val linkedAppsBlock = activeLinkedAppsBlock()
        val savedNotesBlock = activeSavedNotesBlock()
        val operatingManualBlock = activeOperatingManualBlock()
        val learnedBlock = activeLearnedPatternsBlock()

        if (apiKey.isEmpty()) {
            releaseWakeLock()
            val msg = "Gemini API key missing for Direct Audio. Add key in Settings."
            appendLog(LogLevel.ERROR, msg)
            _state.update {
                it.copy(
                    isProcessing = false,
                    processingStage = JarvisProcessingStage.NONE,
                    lastOverlayError = msg,
                    pipeline = it.pipeline.copy(
                        apiStatus = msg,
                        apiStageStatus = PipelineStageStatus.ERROR
                    )
                )
            }
            return
        }

        acquireShortWakeLock(45_000L)
        val kb = (wavBytes.size / 1024).coerceAtLeast(1)
        val rulesTag = if (customRulesBlock.isNotBlank()) " [Custom Rules]" else ""
        val manualTag = if (operatingManualBlock.isNotBlank()) " [Manual]" else ""
        val patTag = if (learnedBlock.isNotBlank()) " [Patterns]" else ""
        val linkedTag = if (linkedAppsBlock.isNotBlank()) " [Linked Apps]" else ""
        appendLog(LogLevel.API, "POST audio/wav (${kb}KB, ${durationMs}ms) -> $model$rulesTag$linkedTag$manualTag$patTag")
        _state.update { s ->
            s.copy(
                isProcessing = true,
                processingStage = JarvisProcessingStage.AUDIO_DECODING,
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
            val snapDeferred = async { captureLiveScreenSnapshotIfActive(includeScreenshot = true) }
            val screenSnapshot = snapDeferred.await()
            _state.update { s ->
                if (s.isProcessing) s.copy(processingStage = JarvisProcessingStage.AUDIO_DECODING) else s
            }
            when (
                val result = geminiClient.interpretAudioCommand(
                    apiKey = apiKey,
                    model = model,
                    wavBytes = wavBytes,
                    localeTag = localeTag,
                    foregroundPackage = fgPkg,
                    recentHistory = history,
                    screenSnapshot = screenSnapshot,
                    customInstructionsBlock = customRulesBlock,
                    learnedPatternsBlock = learnedBlock,
                    operatingManualBlock = operatingManualBlock,
                    customInstructionsReminder = customRulesReminder,
                    linkedAppsBlock = linkedAppsBlock,
                    savedNotesBlock = savedNotesBlock,
                    replyMode = _state.value.chatReplyMode,
                    isTaskPlanning = voiceWasTask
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
                        val failedPlan = s.activeTaskPlan
                            ?.takeIf { it.status == TaskRunStatus.PLANNING }
                            ?.let {
                                TaskPlanFormatter.markStepFailed(it, 0, result.errorMessage, System.currentTimeMillis())
                            }
                        s.copy(
                            isProcessing = false,
                            processingStage = JarvisProcessingStage.NONE,
                            lastOverlayError = result.errorMessage,
                            latestAssistantReply = if (result.httpCode == 503 || result.httpCode == 429) "Server busy. Retry." else "API error.",
                            latestReplyId = nextReplyId(),
                            activeTaskPlan = failedPlan ?: s.activeTaskPlan,
                            recentTasks = if (failedPlan != null) {
                                (listOf(failedPlan) + s.recentTasks.filterNot { it.id == failedPlan.id }).take(5)
                            } else {
                                s.recentTasks
                            },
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
                        "Server busy. Retry."
                    } else {
                        "API error."
                    }
                    val recover = shouldAutoFollowUpAfterError()
                    postActionAutoDelayMs = 2400L
                    speakReply(spokenError, autoFollowUp = recover)
                }

                is GeminiCallResult.Success -> {
                    applyModelOutcome(result.usedModel, result.autoMigratedFrom, result.fallbackReason)
                    var action = result.action
                    var replyFromGemini = true

                    // Filter silence / fan-noise-only audio without polluting chat with "(Voice command)".
                    if (action.transcript.isBlank() &&
                        action.action == ActionType.NONE &&
                        action.spokenReply.isBlank() &&
                        action.steps.isEmpty()
                    ) {
                        releaseWakeLock()
                        appendLog(LogLevel.SPEECH, "Audio had only background noise / no clear speech.")
                        _state.update { s -> s.copy(isProcessing = false, processingStage = JarvisProcessingStage.NONE, partialTranscript = "") }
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

                    val rawTranscript = com.jarvislite.app.voice.VoiceCommandNormalizer.normalizeVoiceTranscript(action.transcript)
                    val heardText = rawTranscript.ifBlank { "(Voice command)" }

                    // Optional Auto-Listen wake-word guard rejects stray room speech.
                    if (rawTranscript.isNotBlank() && shouldRejectForMissingWakeWord(rawTranscript)) {
                        releaseWakeLock()
                        _state.update { it.copy(isProcessing = false, processingStage = JarvisProcessingStage.NONE, partialTranscript = "") }
                        return@launch
                    }

                    val strippedTranscript = if (rawTranscript.isNotBlank() && VoiceprintEngine.containsWakeWord(rawTranscript)) {
                        VoiceprintEngine.extractCommandAfterWakeWord(rawTranscript).ifBlank { rawTranscript }
                    } else {
                        rawTranscript
                    }

                    // v10.0.6 Unified Voice Meta-Command, Tap Training Macro & Advanced Instruction interception
                    if (strippedTranscript.isNotBlank()) {
                        val meta = com.jarvislite.app.voice.VoiceCommandNormalizer.detectMetaCommand(strippedTranscript)
                        if (meta != null) {
                            handleVoiceMetaCommand(meta)
                            return@launch
                        }
                        val matchedMacro = com.jarvislite.app.model.TapTrainingMatcher.findBestMacro(
                            strippedTranscript,
                            _state.value.trainedTapMacros
                        )
                        if (matchedMacro != null) {
                            appendLog(LogLevel.INFO, "Voice matched Trained Tap Macro: '${matchedMacro.name}'")
                            runTrainedTapMacro(matchedMacro.id)
                            return@launch
                        }
                        val ruleMatch = com.jarvislite.app.ai.AdvancedInstructionEngine.evaluateBeforeExecution(
                            command = strippedTranscript,
                            instructions = _state.value.customInstructions,
                            enabled = _state.value.customInstructionsEnabled
                        )
                        if (ruleMatch !is com.jarvislite.app.ai.InstructionMatchResult.NoDirectMatch) {
                            if (handleAdvancedInstructionMatch(strippedTranscript, ruleMatch)) {
                                return@launch
                            }
                        }
                        lastExecutedVoiceCommand = strippedTranscript
                    }

                    // Upgrade to local multi-step plan when Gemini missed compound steps on a clean transcript.
                    if (screenSnapshot == null &&
                        _state.value.fastLocalMode &&
                        action.steps.size < 2 &&
                        strippedTranscript.isNotBlank()
                    ) {
                        val multiPlan = MultiStepCommandParser.parse(strippedTranscript)
                        val ruleBlocked = multiPlan != null && CustomInstructionFormatter.ruleMayAffectCommand(
                            instructions = _state.value.customInstructions,
                            enabled = _state.value.customInstructionsEnabled,
                            command = strippedTranscript,
                            localAction = multiPlan
                        )
                        if (multiPlan != null && !ruleBlocked) {
                            appendLog(LogLevel.LOCAL, "Upgraded audio transcript to ${multiPlan.steps.size}-step plan.")
                            action = multiPlan.copy(
                                transcript = rawTranscript,
                                isLowConfidence = action.isLowConfidence
                            )
                            replyFromGemini = false
                        }
                    }

                    // Backup via Learned Command Pattern when Gemini returned NONE/low-confidence (single-step only).
                    if (screenSnapshot == null &&
                        _state.value.patternLearningEnabled &&
                        action.steps.size < 2 &&
                        (action.action == ActionType.NONE || action.isLowConfidence) &&
                        strippedTranscript.isNotBlank() &&
                        !MultiStepCommandParser.looksMultiStep(strippedTranscript)
                    ) {
                        val patternMatch = CommandPatternLearner.findBestMatch(
                            rawInput = strippedTranscript,
                            patterns = _state.value.learnedPatterns,
                            requireEstablished = true
                        )
                        if (patternMatch != null) {
                            val patAction = CommandPatternLearner.toAssistantAction(patternMatch, strippedTranscript)
                            val ruleBlocked = CustomInstructionFormatter.ruleMayAffectCommand(
                                instructions = _state.value.customInstructions,
                                enabled = _state.value.customInstructionsEnabled,
                                command = strippedTranscript,
                                localAction = patAction
                            )
                            if (!ruleBlocked) {
                                appendLog(
                                    LogLevel.LOCAL,
                                    "Audio transcript matched learned pattern '${patternMatch.samplePhrase}' (${patternMatch.hitCount}x)."
                                )
                                action = patAction.copy(
                                    spokenReply = applyPreferredAddress(patAction.spokenReply),
                                    isLowConfidence = false
                                )
                                replyFromGemini = false
                            }
                        }
                    }

                    // Zero-open Linked Personal App voice briefing / data query (no app launch unless requested!).
                    if (strippedTranscript.isNotBlank() &&
                        com.jarvislite.app.model.LinkedAppDataVaultHelper.detectAllLinkedAppsBriefingRequest(strippedTranscript) &&
                        _state.value.linkedApps.any { it.enabled }
                    ) {
                        appendLog(LogLevel.INFO, "Voice command routed to All Linked Apps zero-open briefing.")
                        answerAllLinkedAppsBriefing(strippedTranscript)
                        return@launch
                    }
                    if (strippedTranscript.isNotBlank()) {
                        val readMatch = LinkedAppMatcher.detectReadInfoRequest(strippedTranscript, _state.value.linkedApps)
                        if (readMatch != null && readMatch.first.allowReadInfo) {
                            val wantsExplicitOpen = com.jarvislite.app.model.LinkedAppDataVaultHelper.isExplicitOpenAndLiveReadRequest(strippedTranscript)
                            if (!wantsExplicitOpen || readMatch.first.isWebSource) {
                                appendLog(LogLevel.INFO, "Voice command routed to zero-open vault for '${readMatch.first.displayLabel}'.")
                                answerLinkedAppWithoutOpening(readMatch.first, readMatch.second)
                                return@launch
                            } else if (action.steps.size < 2) {
                                buildLinkedAppReadPlan(strippedTranscript)?.let { readPlan ->
                                    action = readPlan.copy(transcript = rawTranscript, isLowConfidence = action.isLowConfidence)
                                    replyFromGemini = false
                                    appendLog(LogLevel.INFO, "Upgraded voice command to explicit open & read 2-step task.")
                                }
                            }
                        }
                    }

                    // Force confirmation if Gemini proposed an action with an empty transcript.
                    if (action.action != ActionType.NONE && rawTranscript.isBlank()) {
                        action = action.copy(isLowConfidence = true)
                    }

                    // Transcript-vs-Action deterministic sanity guard (never override multi-step plans or read-info tasks!).
                    if (screenSnapshot == null &&
                        _state.value.fastLocalMode &&
                        action.steps.size < 2 &&
                        strippedTranscript.isNotBlank() &&
                        !MultiStepCommandParser.looksMultiStep(strippedTranscript) &&
                        !voiceWasTask
                    ) {
                        val localMatch = LocalCommandParser.parse(strippedTranscript)
                        val ruleBlocked = CustomInstructionFormatter.ruleMayAffectCommand(
                            instructions = _state.value.customInstructions,
                            enabled = _state.value.customInstructionsEnabled,
                            command = strippedTranscript,
                            localAction = localMatch
                        )
                        if (localMatch != null &&
                            localMatch.action != ActionType.NONE &&
                            !ruleBlocked &&
                            (action.action == ActionType.NONE || action.action != localMatch.action)
                        ) {
                            appendLog(
                                LogLevel.LOCAL,
                                "Verified/corrected audio action '${action.rawActionName}' -> '${localMatch.rawActionName}' from transcript."
                            )
                            action = localMatch.copy(
                                transcript = rawTranscript,
                                spokenReply = applyPreferredAddress(localMatch.spokenReply),
                                isLowConfidence = action.isLowConfidence
                            )
                            replyFromGemini = false
                        }
                    }

                    val activeModelLabel = result.usedModel.ifBlank { model }
                    appendLog(LogLevel.SPEECH, "Transcribed: \"$heardText\"")
                    appendLog(LogLevel.API, "HTTP ${result.httpCode} OK ($activeModelLabel) in ${result.latencyMs} ms")
                    appendLog(LogLevel.JSON, action.rawJson)
                    _state.update { s ->
                        s.copy(
                            isProcessing = false,
                            processingStage = JarvisProcessingStage.NONE,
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
                    val activeDictNoteId = _state.value.activeNoteDictationId
                    if (activeDictNoteId != null && heardText.isNotBlank()) {
                        completeNoteDictation(activeDictNoteId, heardText)
                        return@launch
                    }
                    dispatchActionOrQueue(
                        userCommand = heardText,
                        action = action,
                        fromGemini = replyFromGemini,
                        forceTaskTracker = voiceWasTask || TaskPlanFormatter.looksLikeTaskRequest(strippedTranscript)
                    )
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
        consecutiveAutoErrorCount = 0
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
        consecutiveAutoErrorCount = 0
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
        val activeDictNoteId = _state.value.activeNoteDictationId
        if (activeDictNoteId != null && transcript.isNotBlank()) {
            completeNoteDictation(activeDictNoteId, transcript)
            return
        }
        val voiceWasTask = nextVoiceIsGuidedTask
        nextVoiceIsGuidedTask = false
        consecutiveEmptyAutoListenCount = 0
        consecutiveAutoErrorCount = 0
        appendLog(LogLevel.SPEECH, "Recognized ($sourceTag): \"$transcript\"")
        _state.update { state ->
            state.copy(
                partialTranscript = "",
                isHearingSpeech = false,
                isAutoListenQuietCycle = false,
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
        processUserCommand(transcript, forceTaskTracker = voiceWasTask)
    }

    private fun buildLinkedAppReadPlan(command: String): AssistantAction? {
        val (app, question) = LinkedAppMatcher.detectReadInfoRequest(command, _state.value.linkedApps)
            ?: return null
        if (!app.allowReadInfo) return null
        val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        val openStep = PlannedStep(
            action = ActionType.OPEN_APP,
            rawActionName = "open_app",
            target = "pkg:${app.packageName}",
            spokenReply = if (isHi) "${app.displayLabel} खोल रही हूँ।" else "Opening ${app.displayLabel}.",
            delayAfterMs = 2600L,
            title = if (isHi) "${app.displayLabel} खोलो" else "Open ${app.displayLabel}"
        )
        val readStep = PlannedStep(
            action = ActionType.SCREEN_ACTION,
            rawActionName = "screen_action",
            target = "read_screen:$question",
            spokenReply = if (isHi) "जानकारी पढ़ रही हूँ।" else "Reading info.",
            delayAfterMs = 0L,
            title = if (isHi) "जानकारी पढ़ो" else "Read app info"
        )
        return AssistantAction(
            action = openStep.action,
            rawActionName = openStep.rawActionName,
            target = openStep.target,
            spokenReply = if (isHi) "जी सर, ${app.displayLabel} खोलकर जानकारी देख रही हूँ।" else "Opening ${app.displayLabel} to read the requested information.",
            rawJson = """{"task_title":"${app.displayLabel} Info","action":"open_app","target":"pkg:${app.packageName}","steps":2}""",
            steps = listOf(openStep, readStep),
            taskTitle = "${app.displayLabel} Info"
        )
    }

    private fun archiveFinishedTask(plan: ActiveTaskPlan) {
        _state.update { s ->
            s.copy(
                recentTasks = (listOf(plan) + s.recentTasks.filterNot { it.id == plan.id }).take(5)
            )
        }
    }

    /**
     * Launches an explicit Gemini-style step-by-step guided task from the Home Task Launcher or Recent Tasks.
     */
    fun startGuidedTask(taskGoal: String) {
        val trimmed = taskGoal.trim()
        if (trimmed.isEmpty()) return
        MyControlAccessibilityService.emergencyStopped.set(false)
        handsFreeJob?.cancel()
        handsFreeJob = null
        listenStartJob?.cancel()
        listenStartJob = null
        speakingIndicatorJob?.cancel()
        speakingIndicatorJob = null
        ttsFallbackJob?.cancel()
        ttsFallbackJob = null
        ttsManager.stop()
        speechManager.cancel()
        directAudioRecorder.cancel()
        wakeWordManager.pause()
        clearStepQueue()

        val plan = TaskPlanFormatter.createPlanning(
            id = taskIdCounter.incrementAndGet(),
            goal = trimmed,
            localeTag = _state.value.selectedLocale.tag,
            nowMs = System.currentTimeMillis()
        )
        activeQueueTaskId = plan.id
        currentTaskForceTracked = true
        val turnCmd = TaskPlanFormatter.stripTaskPrefix(trimmed)
        appendLog(LogLevel.INFO, "Starting guided task: \"$turnCmd\"")
        _state.update { s ->
            s.copy(
                isListening = false,
                isHearingSpeech = false,
                isAutoListenQuietCycle = false,
                isSpeaking = false,
                killSwitchBanner = null,
                lastOverlayError = "",
                latestUserText = turnCmd,
                activeTaskPlan = plan,
                pipeline = s.pipeline.copy(
                    recognizedSpeech = turnCmd,
                    speechStatus = PipelineStageStatus.SUCCESS,
                    apiStatus = "Planning step-by-step...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        processUserCommand(trimmed, allowLocalFastPath = true, forceTaskTracker = true)
    }

    fun dismissActiveTaskPlan() {
        val current = _state.value.activeTaskPlan ?: return
        if (current.isActive) return
        _state.update { it.copy(activeTaskPlan = null) }
    }

    fun rerunTaskPlan(goal: String) {
        startGuidedTask(goal)
    }

    private fun processUserCommand(
        command: String,
        allowLocalFastPath: Boolean = true,
        forceTaskTracker: Boolean = false,
        skipTriggerRuleRecursion: Boolean = false
    ) {
        activeCommandJob?.cancel()

        val normalizedInput = com.jarvislite.app.voice.VoiceCommandNormalizer.normalizeVoiceTranscript(command).ifBlank { command }
        val apiKey = prefs.getApiKey()
        val customRulesBlock = activeCustomInstructionsBlock()
        val customRulesReminder = activeCustomInstructionsReminder(nextDynamicHonorific())
        val linkedAppsBlock = activeLinkedAppsBlock()
        val operatingManualBlock = activeOperatingManualBlock()
        val learnedBlock = activeLearnedPatternsBlock()
        val wakeStripped = if (VoiceprintEngine.containsWakeWord(normalizedInput)) {
            VoiceprintEngine.extractCommandAfterWakeWord(normalizedInput).ifBlank { normalizedInput }
        } else {
            normalizedInput
        }
        val trackAsTask = forceTaskTracker || TaskPlanFormatter.looksLikeTaskRequest(wakeStripped)
        val cleanCmd = TaskPlanFormatter.stripTaskPrefix(wakeStripped)

        // 0a. v10.0.6 Voice Meta-Commands, Trained Tap Macros & Deterministic Rule Engine
        if (!skipTriggerRuleRecursion) {
            val meta = com.jarvislite.app.voice.VoiceCommandNormalizer.detectMetaCommand(cleanCmd)
            if (meta != null) {
                handleVoiceMetaCommand(meta)
                return
            }
            val matchedMacro = com.jarvislite.app.model.TapTrainingMatcher.findBestMacro(
                cleanCmd,
                _state.value.trainedTapMacros
            )
            if (matchedMacro != null) {
                appendLog(LogLevel.INFO, "Matched Trained Tap Macro: '${matchedMacro.name}'")
                runTrainedTapMacro(matchedMacro.id)
                return
            }
            val ruleMatch = com.jarvislite.app.ai.AdvancedInstructionEngine.evaluateBeforeExecution(
                command = cleanCmd,
                instructions = _state.value.customInstructions,
                enabled = _state.value.customInstructionsEnabled
            )
            if (ruleMatch !is com.jarvislite.app.ai.InstructionMatchResult.NoDirectMatch) {
                if (handleAdvancedInstructionMatch(cleanCmd, ruleMatch)) {
                    return
                }
            }
            if (cleanCmd.isNotBlank()) lastExecutedVoiceCommand = cleanCmd
        }

        val isMultiStepCandidate = MultiStepCommandParser.looksMultiStep(cleanCmd)
        val isLongChatPrompt = apiKey.isNotEmpty() &&
            com.jarvislite.app.model.ConversationReplyHelper.looksLikeLongConversationPrompt(cleanCmd)
        val skipGreedySingleStepLocal = (forceTaskTracker && apiKey.isNotEmpty() &&
            (cleanCmd.split(Regex("\\s+")).size >= 3 || isMultiStepCandidate)) || isLongChatPrompt

        // 0. Zero-Open Personal Linked App briefing & data vault reads (no app launch unless user explicitly asks to open!).
        if (com.jarvislite.app.model.LinkedAppDataVaultHelper.detectAllLinkedAppsBriefingRequest(cleanCmd) &&
            _state.value.linkedApps.any { it.enabled }
        ) {
            appendLog(LogLevel.INFO, "Command routed to All Linked Apps zero-open briefing.")
            answerAllLinkedAppsBriefing(cleanCmd)
            return
        }
        LinkedAppMatcher.detectReadInfoRequest(cleanCmd, _state.value.linkedApps)?.let { (linkedApp, q) ->
            if (linkedApp.allowReadInfo) {
                val wantsExplicitOpen = com.jarvislite.app.model.LinkedAppDataVaultHelper.isExplicitOpenAndLiveReadRequest(cleanCmd)
                if (!wantsExplicitOpen || linkedApp.isWebSource) {
                    appendLog(LogLevel.INFO, "Command routed to zero-open vault for '${linkedApp.displayLabel}'.")
                    answerLinkedAppWithoutOpening(linkedApp, q)
                    return
                }
            }
        }
        buildLinkedAppReadPlan(cleanCmd)?.let { readPlan ->
            appendLog(LogLevel.INFO, "Linked App explicit open & read-info plan created (${readPlan.target}).")
            _state.update { s ->
                s.copy(
                    isProcessing = false,
                    processingStage = JarvisProcessingStage.NONE,
                    pipeline = s.pipeline.copy(
                        apiStatus = "LINKED APP READ-INFO (2 steps)",
                        apiStageStatus = PipelineStageStatus.SUCCESS,
                        parsedJson = readPlan.rawJson,
                        jsonStatus = PipelineStageStatus.SUCCESS
                    )
                )
            }
            dispatchActionOrQueue(cleanCmd, readPlan, fromGemini = false, forceTaskTracker = true)
            return
        }

        // 1. Multi-Step Sequential Command Parser (runs BEFORE greedy single-step shortcuts)
        if (allowLocalFastPath && _state.value.fastLocalMode) {
            val multiAction = MultiStepCommandParser.parse(cleanCmd)
            if (multiAction != null) {
                val ruleAffects = apiKey.isNotEmpty() && CustomInstructionFormatter.ruleMayAffectCommand(
                    instructions = _state.value.customInstructions,
                    enabled = _state.value.customInstructionsEnabled,
                    command = cleanCmd,
                    localAction = multiAction
                )
                if (!ruleAffects) {
                    appendLog(LogLevel.LOCAL, "Local multi-step plan (${multiAction.steps.size} steps).")
                    appendLog(LogLevel.JSON, multiAction.rawJson)
                    _state.update { s ->
                        s.copy(
                            isProcessing = false,
                            processingStage = JarvisProcessingStage.NONE,
                            pipeline = s.pipeline.copy(
                                apiStatus = "MULTI-STEP PLAN (${multiAction.steps.size} steps)",
                                apiStageStatus = PipelineStageStatus.SUCCESS,
                                parsedJson = multiAction.rawJson,
                                jsonStatus = PipelineStageStatus.SUCCESS
                            )
                        )
                    }
                    dispatchActionOrQueue(cleanCmd, multiAction, fromGemini = false, forceTaskTracker = trackAsTask)
                    return
                }
            }
        }

        // 1a. Learned Command Pattern Fast-Path (<10ms, skipped for compound multi-step or guided tasks)
        if (allowLocalFastPath && _state.value.patternLearningEnabled && _state.value.fastLocalMode && !isMultiStepCandidate && !skipGreedySingleStepLocal) {
            val matchedPattern = CommandPatternLearner.findBestMatch(
                rawInput = cleanCmd,
                patterns = _state.value.learnedPatterns,
                requireEstablished = true
            )
            if (matchedPattern != null) {
                val patternAction = CommandPatternLearner.toAssistantAction(matchedPattern, cleanCmd).let {
                    it.copy(spokenReply = applyPreferredAddress(it.spokenReply))
                }
                val ruleAffects = apiKey.isNotEmpty() && CustomInstructionFormatter.ruleMayAffectCommand(
                    instructions = _state.value.customInstructions,
                    enabled = _state.value.customInstructionsEnabled,
                    command = cleanCmd,
                    localAction = patternAction
                )
                if (!ruleAffects) {
                    appendLog(
                        LogLevel.LOCAL,
                        "Learned pattern (${matchedPattern.hitCount}x) -> ${patternAction.rawActionName} ('${patternAction.target}')"
                    )
                    appendLog(LogLevel.JSON, patternAction.rawJson)
                    _state.update { s ->
                        s.copy(
                            isProcessing = false,
                            processingStage = JarvisProcessingStage.NONE,
                            pipeline = s.pipeline.copy(
                                apiStatus = "LEARNED PATTERN (<10 ms)",
                                apiStageStatus = PipelineStageStatus.SUCCESS,
                                parsedJson = patternAction.rawJson,
                                jsonStatus = PipelineStageStatus.SUCCESS
                            )
                        )
                    }
                    dispatchActionOrQueue(
                        cleanCmd,
                        patternAction,
                        allowVisionRetry = true,
                        fromGemini = false,
                        forceTaskTracker = trackAsTask
                    )
                    return
                }
            }
        }

        // 1b. Instant on-device fast-path (<20ms, skipped for compound multi-step or guided tasks so Gemini orders all clauses)
        if (allowLocalFastPath && _state.value.fastLocalMode && !isMultiStepCandidate && !skipGreedySingleStepLocal) {
            val localAction = LocalCommandParser.parse(cleanCmd)?.let {
                it.copy(spokenReply = applyPreferredAddress(it.spokenReply))
            }
            val ruleAffects = apiKey.isNotEmpty() && CustomInstructionFormatter.ruleMayAffectCommand(
                instructions = _state.value.customInstructions,
                enabled = _state.value.customInstructionsEnabled,
                command = cleanCmd,
                localAction = localAction
            )
            if (localAction != null && !ruleAffects) {
                appendLog(LogLevel.LOCAL, "Instant local match -> ${localAction.rawActionName} ('${localAction.target}')")
                appendLog(LogLevel.JSON, localAction.rawJson)
                _state.update { s ->
                    s.copy(
                        isProcessing = false,
                        processingStage = JarvisProcessingStage.NONE,
                        pipeline = s.pipeline.copy(
                            apiStatus = "LOCAL FAST-PATH (<20 ms)",
                            apiStageStatus = PipelineStageStatus.SUCCESS,
                            parsedJson = localAction.rawJson,
                            jsonStatus = PipelineStageStatus.SUCCESS
                        )
                    )
                }
                dispatchActionOrQueue(
                    cleanCmd,
                    localAction,
                    allowVisionRetry = true,
                    fromGemini = false,
                    forceTaskTracker = trackAsTask
                )
                return
            }
        }

        // 1b. Gemini Live Screen Cast Q&A auto-routing (grounded visual explanation/OCR/translate/solve + Insight Card)
        if (_state.value.screenCastEnabled &&
            !isUiInForeground &&
            !trackAsTask &&
            apiKey.isNotEmpty() &&
            !_state.value.sensitiveAppActive &&
            MyControlAccessibilityService.isConnected.value &&
            CommandPatternLearner.isLiveScreenVisualQuestion(cleanCmd)
        ) {
            appendLog(LogLevel.INFO, "Screen Cast visual question detected — routing to Gemini Live Q&A.")
            askAboutLiveScreen(question = cleanCmd, useGoogleSearch = true, speakSummary = true)
            return
        }

        // 2. Online Gemini REST API (with 404/503/429 multi-model failover + smart Screen Cast Vision + 12-Step + Operating Manual + Custom Rules + Linked Apps)
        val model = resolveActiveModelForRequest()
        val localeTag = _state.value.selectedLocale.tag
        val fgPkg = MyControlAccessibilityService.foregroundPackage.value
        val history = _state.value.chatHistory

        if (apiKey.isEmpty()) {
            releaseWakeLock()
            val fallback = (MultiStepCommandParser.parse(cleanCmd) ?: LocalCommandParser.parse(cleanCmd))?.let {
                it.copy(spokenReply = applyPreferredAddress(it.spokenReply))
            }
            if (fallback != null) {
                appendLog(LogLevel.LOCAL, "No API key — executed via local offline parser.")
                _state.update { s ->
                    s.copy(
                        isProcessing = false,
                        processingStage = JarvisProcessingStage.NONE,
                        pipeline = s.pipeline.copy(
                            apiStatus = "Offline local parser (no API key)",
                            apiStageStatus = PipelineStageStatus.WARNING,
                            parsedJson = fallback.rawJson,
                            jsonStatus = PipelineStageStatus.SUCCESS
                        )
                    )
                }
                dispatchActionOrQueue(cleanCmd, fallback, fromGemini = false, forceTaskTracker = trackAsTask)
                return
            }

            val msg = "API key missing. Add in Settings."
            appendLog(LogLevel.ERROR, msg)
            _state.update { s ->
                val failedPlan = s.activeTaskPlan
                    ?.takeIf { it.status == TaskRunStatus.PLANNING }
                    ?.let { TaskPlanFormatter.markStepFailed(it, 0, msg, System.currentTimeMillis()) }
                s.copy(
                    isProcessing = false,
                    processingStage = JarvisProcessingStage.NONE,
                    lastOverlayError = msg,
                    latestAssistantReply = msg,
                    latestReplyId = nextReplyId(),
                    activeTaskPlan = failedPlan ?: s.activeTaskPlan,
                    recentTasks = if (failedPlan != null) {
                        (listOf(failedPlan) + s.recentTasks.filterNot { it.id == failedPlan.id }).take(5)
                    } else {
                        s.recentTasks
                    },
                    pipeline = s.pipeline.copy(
                        apiStatus = msg,
                        apiStageStatus = PipelineStageStatus.ERROR
                    )
                )
            }
            speakReply(msg, autoFollowUp = false)
            return
        }

        acquireShortWakeLock(35_000L)
        val planningCard = if (trackAsTask) {
            val existing = _state.value.activeTaskPlan
            if (existing != null && existing.status == TaskRunStatus.PLANNING) {
                existing
            } else {
                TaskPlanFormatter.createPlanning(
                    id = taskIdCounter.incrementAndGet(),
                    goal = cleanCmd,
                    localeTag = localeTag,
                    nowMs = System.currentTimeMillis()
                )
            }
        } else {
            null
        }
        if (planningCard != null) {
            activeQueueTaskId = planningCard.id
            currentTaskForceTracked = true
        }
        _state.update { s ->
            s.copy(
                isProcessing = true,
                processingStage = JarvisProcessingStage.AI_THINKING,
                activeTaskPlan = planningCard ?: s.activeTaskPlan,
                pipeline = s.pipeline.copy(
                    apiStatus = "Calling $model...",
                    apiStageStatus = PipelineStageStatus.RUNNING
                )
            )
        }
        val shouldCaptureVision = !allowLocalFastPath || CommandPatternLearner.needsScreenVision(cleanCmd)
        val rulesTag = if (customRulesBlock.isNotBlank()) " [Custom Rules]" else ""
        val linkedTag = if (linkedAppsBlock.isNotBlank()) " [Linked Apps]" else ""
        val manualTag = if (operatingManualBlock.isNotBlank()) " [Manual]" else ""
        val patTag = if (learnedBlock.isNotBlank()) " [Patterns]" else ""
        val visionTag = if (_state.value.screenCastEnabled && !shouldCaptureVision) " [Vision Skipped]" else ""
        appendLog(LogLevel.API, "POST generateContent -> model=$model (locale=$localeTag)$rulesTag$linkedTag$manualTag$patTag$visionTag")

        val geminiPromptText = if (trackAsTask) {
            "STEP-BY-STEP TASK MODE: Break this goal into clear ordered atomic steps (use delay_ms=2600 after open_app before screen actions/read_screen/screenshots): $cleanCmd"
        } else {
            cleanCmd
        }

        activeCommandJob = scope.launch {
            val screenSnapshot = if (shouldCaptureVision) {
                captureLiveScreenSnapshotIfActive(includeScreenshot = true)
            } else {
                null
            }
            when (
                val result = geminiClient.interpretCommand(
                    apiKey = apiKey,
                    model = model,
                    userCommand = geminiPromptText,
                    localeTag = localeTag,
                    foregroundPackage = fgPkg,
                    recentHistory = history,
                    screenSnapshot = screenSnapshot,
                    customInstructionsBlock = customRulesBlock,
                    learnedPatternsBlock = learnedBlock,
                    operatingManualBlock = operatingManualBlock,
                    customInstructionsReminder = customRulesReminder,
                    linkedAppsBlock = linkedAppsBlock,
                    savedNotesBlock = activeSavedNotesBlock(),
                    replyMode = _state.value.chatReplyMode,
                    isTaskPlanning = trackAsTask
                )
            ) {
                is GeminiCallResult.Error -> {
                    releaseWakeLock()
                    val offlineFallback = MultiStepCommandParser.parse(cleanCmd) ?: LocalCommandParser.parse(cleanCmd)
                    if (offlineFallback != null) {
                        appendLog(
                            LogLevel.LOCAL,
                            "Gemini failed (${result.errorMessage}); ran offline fallback '${offlineFallback.rawActionName}'."
                        )
                        _state.update { s ->
                            s.copy(
                                isProcessing = false,
                                processingStage = JarvisProcessingStage.NONE,
                                pipeline = s.pipeline.copy(
                                    apiStatus = "API error -> local fallback used",
                                    apiStageStatus = PipelineStageStatus.WARNING,
                                    parsedJson = offlineFallback.rawJson,
                                    jsonStatus = PipelineStageStatus.SUCCESS
                                )
                            )
                        }
                        dispatchActionOrQueue(cleanCmd, offlineFallback, fromGemini = false, forceTaskTracker = trackAsTask)
                        return@launch
                    }

                    appendLog(
                        LogLevel.ERROR,
                        "Gemini API error (${result.latencyMs} ms): ${result.errorMessage}"
                    )
                    if (result.rawBodySnippet.isNotBlank()) {
                        appendLog(LogLevel.ERROR, "Response snippet: ${result.rawBodySnippet}")
                    }
                    val shortErr = if (result.httpCode == 503 || result.httpCode == 429) "Server busy. Retry." else "API error."
                    _state.update { s ->
                        val failedPlan = s.activeTaskPlan
                            ?.takeIf { it.status == TaskRunStatus.PLANNING }
                            ?.let { TaskPlanFormatter.markStepFailed(it, 0, result.errorMessage, System.currentTimeMillis()) }
                        s.copy(
                            isProcessing = false,
                            processingStage = JarvisProcessingStage.NONE,
                            lastOverlayError = result.errorMessage,
                            latestAssistantReply = shortErr,
                            latestReplyId = nextReplyId(),
                            activeTaskPlan = failedPlan ?: s.activeTaskPlan,
                            recentTasks = if (failedPlan != null) {
                                (listOf(failedPlan) + s.recentTasks.filterNot { it.id == failedPlan.id }).take(5)
                            } else {
                                s.recentTasks
                            },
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
                    val recover = shouldAutoFollowUpAfterError()
                    postActionAutoDelayMs = 2400L
                    speakReply(shortErr, autoFollowUp = recover)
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
                            processingStage = JarvisProcessingStage.NONE,
                            lastOverlayError = "",
                            pipeline = s.pipeline.copy(
                                apiStatus = "HTTP ${result.httpCode} OK ($activeModelLabel, ${result.latencyMs} ms)",
                                apiStageStatus = PipelineStageStatus.SUCCESS,
                                parsedJson = action.rawJson,
                                jsonStatus = PipelineStageStatus.SUCCESS
                            )
                        )
                    }
                    dispatchActionOrQueue(cleanCmd, action, fromGemini = true, forceTaskTracker = trackAsTask)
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

    private fun dispatchActionOrQueue(
        userCommand: String,
        action: AssistantAction,
        allowVisionRetry: Boolean = false,
        fromGemini: Boolean = false,
        forceTaskTracker: Boolean = false
    ) {
        val localeTag = _state.value.selectedLocale.tag
        val (effectiveAction, appOverrideRule) = if (action.steps.size < 2) {
            com.jarvislite.app.ai.AdvancedInstructionEngine.applyAppOverrides(
                action = action,
                instructions = _state.value.customInstructions,
                enabled = _state.value.customInstructionsEnabled
            )
        } else {
            action to null
        }
        if (appOverrideRule != null) {
            val updatedRules = prefs.incrementCustomInstructionHit(appOverrideRule.id)
            _state.update {
                it.copy(
                    customInstructions = updatedRules,
                    lastTriggeredRuleBanner = "📱 Rule: ${appOverrideRule.text.take(40)}"
                )
            }
            appendLog(LogLevel.INFO, "App override rule fired: ${appOverrideRule.text} -> ${effectiveAction.target}")
        }
        if (effectiveAction.steps.size >= 2) {
            clearStepQueue()
            val limitedSteps = effectiveAction.steps.take(MultiStepCommandParser.MAX_STEPS)
            pendingStepQueue.addAll(limitedSteps)
            totalStepsInCurrentPlan = pendingStepQueue.size
            activeQueueUserCommand = userCommand
            activeQueueFromGemini = fromGemini
            activeQueueGeminiReply = if (fromGemini) effectiveAction.spokenReply else ""
            currentTaskForceTracked = false

            val existingPlanning = _state.value.activeTaskPlan?.takeIf { it.status == TaskRunStatus.PLANNING }
            val basePlan = existingPlanning ?: TaskPlanFormatter.createPlanning(
                id = taskIdCounter.incrementAndGet(),
                goal = userCommand,
                localeTag = localeTag,
                nowMs = System.currentTimeMillis()
            )
            val resolvedTitle = TaskPlanFormatter.buildTaskTitle(
                goal = userCommand,
                steps = limitedSteps,
                explicitTitle = effectiveAction.taskTitle,
                localeTag = localeTag
            )
            val populated = TaskPlanFormatter.populatePlan(basePlan, resolvedTitle, limitedSteps, localeTag)
            activeQueueTaskId = populated.id
            _state.update { it.copy(activeTaskPlan = populated) }
            appendLog(LogLevel.INFO, "Starting ${totalStepsInCurrentPlan}-step task: \"$resolvedTitle\".")
            runNextQueuedStep()
        } else {
            val planningExisting = _state.value.activeTaskPlan?.takeIf { it.status == TaskRunStatus.PLANNING }
            if (forceTaskTracker || planningExisting != null) {
                if (effectiveAction.action != ActionType.NONE) {
                    val singleStep = PlannedStep(
                        action = effectiveAction.action,
                        rawActionName = effectiveAction.rawActionName,
                        target = effectiveAction.target,
                        spokenReply = effectiveAction.spokenReply,
                        isSensitiveScreenTarget = effectiveAction.isSensitiveScreenTarget,
                        delayAfterMs = 0L,
                        title = effectiveAction.taskTitle
                    )
                    val basePlan = planningExisting ?: TaskPlanFormatter.createPlanning(
                        id = taskIdCounter.incrementAndGet(),
                        goal = userCommand,
                        localeTag = localeTag,
                        nowMs = System.currentTimeMillis()
                    )
                    val resolvedTitle = TaskPlanFormatter.buildTaskTitle(
                        goal = userCommand,
                        steps = listOf(singleStep),
                        explicitTitle = effectiveAction.taskTitle,
                        localeTag = localeTag
                    )
                    val runningPlan = TaskPlanFormatter.markStepRunning(
                        TaskPlanFormatter.populatePlan(basePlan, resolvedTitle, listOf(singleStep), localeTag),
                        stepNumber = 1,
                        detail = if (localeTag.startsWith("hi", ignoreCase = true)) "प्रक्रिया जारी है..." else "Running..."
                    )
                    activeQueueTaskId = runningPlan.id
                    currentTaskForceTracked = true
                    _state.update { it.copy(activeTaskPlan = runningPlan) }
                } else if (planningExisting != null) {
                    currentTaskForceTracked = false
                    activeQueueTaskId = 0L
                    _state.update { it.copy(activeTaskPlan = null) }
                }
            } else {
                currentTaskForceTracked = false
            }
            evaluateAndDispatch(userCommand, effectiveAction, allowVisionRetry = allowVisionRetry, fromGemini = fromGemini)
        }
    }

    private fun clearStepQueue(resetRetryState: Boolean = true) {
        stepQueueJob?.cancel()
        stepQueueJob = null
        pendingStepQueue.clear()
        completedStepsInQueue.clear()
        totalStepsInCurrentPlan = 0
        activeQueueUserCommand = ""
        pendingConfirmationFromQueue = false
        pendingConfirmedStepTitle = ""
        previousQueuedStepAction = null
        activeQueueFromGemini = false
        activeQueueGeminiReply = ""
        lastQueuedReadInfoSummary = ""
        currentTaskForceTracked = false
        if (resetRetryState) {
            failedTaskStepForRetry = null
            failedTaskStepNumber = 0
            remainingStepsAfterFailure = emptyList()
        }
        _state.update {
            it.copy(
                activeStepIndex = 0,
                totalStepsCount = 0,
                activeStepSummary = "",
                canRetryFailedTask = if (resetRetryState) false else it.canRetryFailedTask,
                canSkipFailedTask = if (resetRetryState) false else it.canSkipFailedTask,
                processingStage = if (it.processingStage == JarvisProcessingStage.EXECUTING_ACTION) JarvisProcessingStage.NONE else it.processingStage
            )
        }
    }

    fun retryFailedTaskStep() {
        val retryStep = failedTaskStepForRetry ?: return
        val plan = _state.value.activeTaskPlan ?: return
        val startStepNum = failedTaskStepNumber.coerceAtLeast(1)
        val remaining = remainingStepsAfterFailure.toList()
        val prevUserCmd = plan.goal.ifBlank { activeQueueUserCommand }
        MyControlAccessibilityService.emergencyStopped.set(false)
        val resumedPlan = TaskPlanFormatter.prepareRetryFromStep(plan, startStepNum)
        pendingStepQueue.clear()
        pendingStepQueue.add(retryStep)
        pendingStepQueue.addAll(remaining)
        completedStepsInQueue.clear()
        resumedPlan.steps.filter { it.status == com.jarvislite.app.model.TaskStepStatus.COMPLETED }.forEach { s ->
            completedStepsInQueue.add(
                PlannedStep(
                    action = s.action,
                    rawActionName = s.action.wireName,
                    target = s.target,
                    spokenReply = "",
                    title = s.title
                )
            )
        }
        totalStepsInCurrentPlan = resumedPlan.steps.size
        activeQueueUserCommand = prevUserCmd
        activeQueueTaskId = resumedPlan.id
        lastQueuedReadInfoSummary = ""
        failedTaskStepForRetry = null
        failedTaskStepNumber = 0
        remainingStepsAfterFailure = emptyList()
        _state.update {
            it.copy(
                activeTaskPlan = resumedPlan,
                lastOverlayError = "",
                canRetryFailedTask = false,
                canSkipFailedTask = false
            )
        }
        appendLog(LogLevel.INFO, "Retrying task from step $startStepNum/$totalStepsInCurrentPlan...")
        acquireShortWakeLock(35_000L)
        runNextQueuedStep()
    }

    fun skipFailedTaskStep() {
        val plan = _state.value.activeTaskPlan ?: return
        val failedNum = failedTaskStepNumber.coerceAtLeast(1)
        val remaining = remainingStepsAfterFailure.toList()
        if (remaining.isEmpty()) {
            dismissActiveTaskPlan()
            return
        }
        val prevUserCmd = plan.goal.ifBlank { activeQueueUserCommand }
        MyControlAccessibilityService.emergencyStopped.set(false)
        val resumedPlan = TaskPlanFormatter.prepareSkipFailedStep(plan, failedNum)
        pendingStepQueue.clear()
        pendingStepQueue.addAll(remaining)
        completedStepsInQueue.clear()
        resumedPlan.steps.filter { it.status == com.jarvislite.app.model.TaskStepStatus.COMPLETED }.forEach { s ->
            completedStepsInQueue.add(
                PlannedStep(
                    action = s.action,
                    rawActionName = s.action.wireName,
                    target = s.target,
                    spokenReply = "",
                    title = s.title
                )
            )
        }
        totalStepsInCurrentPlan = resumedPlan.steps.size
        activeQueueUserCommand = prevUserCmd
        activeQueueTaskId = resumedPlan.id
        lastQueuedReadInfoSummary = ""
        failedTaskStepForRetry = null
        failedTaskStepNumber = 0
        remainingStepsAfterFailure = emptyList()
        _state.update {
            it.copy(
                activeTaskPlan = resumedPlan,
                lastOverlayError = "",
                canRetryFailedTask = false,
                canSkipFailedTask = false
            )
        }
        appendLog(LogLevel.INFO, "Skipped step $failedNum — continuing with ${remaining.size} step(s)...")
        acquireShortWakeLock(35_000L)
        runNextQueuedStep()
    }

    private fun updateActiveTaskPlan(transform: (ActiveTaskPlan) -> ActiveTaskPlan): ActiveTaskPlan? {
        var result: ActiveTaskPlan? = null
        _state.update { s ->
            val current = s.activeTaskPlan ?: return@update s
            val updated = transform(current)
            result = updated
            s.copy(activeTaskPlan = updated)
        }
        return result
    }

    private fun runNextQueuedStep() {
        if (MyControlAccessibilityService.emergencyStopped.get()) {
            _state.value.activeTaskPlan?.takeIf { it.isActive }?.let {
                val cancelled = TaskPlanFormatter.markCancelled(it, "Emergency stop", System.currentTimeMillis())
                _state.update { s -> s.copy(activeTaskPlan = cancelled) }
                archiveFinishedTask(cancelled)
            }
            clearStepQueue()
            releaseWakeLock()
            return
        }
        val isHindiUi = _state.value.selectedLocale == SpeechLocaleOption.HINGLISH
        if (pendingStepQueue.isEmpty()) {
            val doneSteps = completedStepsInQueue.toList()
            val total = totalStepsInCurrentPlan.coerceAtLeast(doneSteps.size)
            val cmdText = activeQueueUserCommand
            val lastType = doneSteps.lastOrNull()?.action ?: ActionType.NONE
            val hasActiveRules = _state.value.customInstructionsEnabled && _state.value.customInstructions.any { it.enabled }
            val preferredAddr = activePreferredAddress()
            val preferredLang = activePreferredLanguage()
            val capturedReadInfo = lastQueuedReadInfoSummary
            val summary = when {
                capturedReadInfo.isNotBlank() -> {
                    ShortReplyFormatter.applyNaturalAddress(capturedReadInfo, preferredAddr)
                }
                activeQueueFromGemini && hasActiveRules && activeQueueGeminiReply.isNotBlank() -> {
                    ShortReplyFormatter.applyNaturalAddress(
                        ShortReplyFormatter.compress(activeQueueGeminiReply, maxWords = 18, maxChars = 120),
                        preferredAddr
                    )
                }
                else -> {
                    ShortReplyFormatter.formatNaturalMultiStepSummary(
                        completedSteps = doneSteps,
                        totalRequested = total,
                        localeTag = _state.value.selectedLocale.tag,
                        preferredAddress = preferredAddr,
                        preferredLanguage = preferredLang
                    )
                }
            }
            val finishedPlan = updateActiveTaskPlan {
                TaskPlanFormatter.markAllCompleted(it, summary, System.currentTimeMillis())
            }
            if (finishedPlan != null) {
                archiveFinishedTask(finishedPlan)
            }
            clearStepQueue()
            val turn = ChatTurn(
                userText = cmdText,
                assistantReply = summary,
                actionSummary = "Task ($total steps)",
                timestamp = shortTimeFormatter.format(Date()),
                isTaskOrAction = true,
                modelUsed = if (activeQueueFromGemini) resolveActiveModelForRequest() else "Local"
            )
            appendLog(LogLevel.EXEC, summary)
            var savedHistory: List<ChatTurn>? = null
            _state.update { s ->
                val updatedHistory = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
                savedHistory = updatedHistory
                s.copy(
                    lastOverlayError = "",
                    latestAssistantReply = summary,
                    latestReplyId = nextReplyId(),
                    latestActionSummary = summary,
                    chatHistory = updatedHistory,
                    pipeline = s.pipeline.copy(
                        executionResult = summary,
                        executionStatus = PipelineStageStatus.SUCCESS
                    )
                )
            }
            savedHistory?.let { prefs.saveChatHistory(it) }
            val auto = shouldAutoContinue(lastType, isStopScreenRecord = false)
            postActionAutoDelayMs = if (lastType in APP_LAUNCH_DELAY_ACTIONS) 1350L else 550L
            speakReply(summary, autoFollowUp = auto)
            return
        }

        val nextStep = pendingStepQueue.removeFirst()
        val stepNum = (totalStepsInCurrentPlan - pendingStepQueue.size).coerceAtLeast(1)
        val stepLabel = nextStep.title.ifBlank { ShortReplyFormatter.summarizeStepLabel(nextStep) }
        updateActiveTaskPlan {
            TaskPlanFormatter.markStepRunning(
                it,
                stepNum,
                if (isHindiUi) "प्रक्रिया जारी है..." else "Running..."
            )
        }
        _state.update {
            it.copy(
                activeStepIndex = stepNum,
                totalStepsCount = totalStepsInCurrentPlan,
                activeStepSummary = stepLabel,
                processingStage = JarvisProcessingStage.EXECUTING_ACTION
            )
        }
        val stepAction = AssistantAction(
            action = nextStep.action,
            rawActionName = nextStep.rawActionName,
            target = nextStep.target,
            spokenReply = nextStep.spokenReply.ifBlank { stepLabel },
            rawJson = """{"step":$stepNum,"total":$totalStepsInCurrentPlan,"action":"${nextStep.rawActionName}","target":"${nextStep.target.replace("\"", "\\\"")}"}""",
            isSensitiveScreenTarget = nextStep.isSensitiveScreenTarget
        )

        val currentFg = MyControlAccessibilityService.foregroundPackage.value
        val activePaymentSite = MyControlAccessibilityService.activePaymentSiteLabel.value
        val targetElementLabel = if (stepAction.action == ActionType.SCREEN_ACTION) {
            val elements = latestScreenSnapshot?.elements ?: MyControlAccessibilityService.getLastCapturedElements()
            ScreenActionTargetParser.findNearestElementLabel(
                elements = elements,
                parsed = ScreenActionTargetParser.parse(stepAction.target)
            )
        } else {
            null
        }
        when (
            val decision = SafetyPolicy.evaluate(
                action = stepAction,
                foregroundPackage = currentFg,
                confirmAllActions = prefs.isConfirmAllActionsEnabled(),
                screenCastEnabled = _state.value.screenCastEnabled,
                targetElementLabel = targetElementLabel,
                operatingManualFullControl = _state.value.operatingManualEnabled,
                blockedPaymentSiteLabel = activePaymentSite
            )
        ) {
            is SafetyDecision.HardBlock -> {
                val blockedPlan = updateActiveTaskPlan {
                    TaskPlanFormatter.markStepBlocked(it, stepNum, decision.reason, System.currentTimeMillis())
                }
                if (blockedPlan != null) {
                    archiveFinishedTask(blockedPlan)
                }
                clearStepQueue()
                releaseWakeLock()
                appendLog(LogLevel.SAFETY, "Step $stepNum HARD BLOCK: ${decision.reason}")
                val cue = applyPreferredAddress(
                    if (isHindiUi) "माफ़ कीजिए सर, सुरक्षा के लिए यह कार्य रोक दिया गया है।" else "I am sorry, Sir. That action is blocked for your safety."
                )
                _state.update {
                    it.copy(
                        lastOverlayError = decision.reason,
                        latestAssistantReply = cue,
                        latestReplyId = nextReplyId(),
                        latestActionSummary = "Blocked",
                        pipeline = it.pipeline.copy(
                            executionResult = decision.reason,
                            executionStatus = PipelineStageStatus.ERROR
                        )
                    )
                }
                speakReply(cue, autoFollowUp = shouldAutoFollowUpAfterError())
            }
            is SafetyDecision.RequireConfirmation -> {
                releaseWakeLock()
                pendingConfirmationFromQueue = true
                pendingConfirmedStepTitle = nextStep.title
                updateActiveTaskPlan {
                    TaskPlanFormatter.markStepAwaitingConfirmation(it, stepNum, decision.reason)
                }
                appendLog(LogLevel.SAFETY, "Step $stepNum/$totalStepsInCurrentPlan awaiting confirmation: ${decision.reason}")
                val cue = if (isHindiUi) "सर, चरण $stepNum की पुष्टि करें।" else "Please confirm step $stepNum, Sir."
                _state.update {
                    it.copy(
                        pendingConfirmation = PendingConfirmation(
                            action = stepAction,
                            reason = "Step $stepNum/$totalStepsInCurrentPlan: ${decision.reason}",
                            isStrictModePrompt = decision.reason.contains("Confirm-all-actions", ignoreCase = true)
                        ),
                        latestAssistantReply = "Confirm step $stepNum: $stepLabel",
                        latestReplyId = nextReplyId(),
                        latestActionSummary = "Needs confirmation",
                        pipeline = it.pipeline.copy(
                            executionResult = "Awaiting confirmation (step $stepNum/$totalStepsInCurrentPlan)",
                            executionStatus = PipelineStageStatus.WARNING
                        )
                    )
                }
                if (!_state.value.isMuted) {
                    speakReply(cue, autoFollowUp = false)
                }
            }
            is SafetyDecision.Allow -> {
                executeQueuedStepNow(nextStep, stepAction, stepNum, stepLabel)
            }
        }
    }

    private suspend fun awaitAppForegroundAndUiReady(
        expectedPackage: String?,
        stepNum: Int,
        minWaitMs: Long,
        maxWaitMs: Long = 4800L
    ) {
        val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        updateActiveTaskPlan {
            TaskPlanFormatter.markStepRunning(
                it,
                stepNum,
                if (isHi) "ऐप खुलने का इंतज़ार..." else "Waiting for app to load..."
            )
        }
        val startMs = System.currentTimeMillis()
        while (System.currentTimeMillis() - startMs < maxWaitMs) {
            if (MyControlAccessibilityService.emergencyStopped.get()) return
            val elapsed = System.currentTimeMillis() - startMs
            val fg = MyControlAccessibilityService.foregroundPackage.value
            val leftSelf = !fg.isNullOrBlank() && fg != appContext.packageName
            val matchesExpected = expectedPackage == null || fg.equals(expectedPackage, ignoreCase = true) || elapsed >= 2600L
            val uiReady = !MyControlAccessibilityService.isConnected.value ||
                MyControlAccessibilityService.hasInteractiveContentOnCurrentWindow(minElements = 2)
            if (elapsed >= minWaitMs.coerceAtLeast(1200L) && leftSelf && matchesExpected && uiReady) {
                delay(350L)
                return
            }
            delay(250L)
        }
    }

    private suspend fun awaitTargetReadyForStep(
        parsedScreen: com.jarvislite.app.accessibility.ParsedScreenTarget,
        stepNum: Int,
        afterAppLaunch: Boolean
    ): Boolean {
        if (!MyControlAccessibilityService.isConnected.value) return true
        when (parsedScreen) {
            com.jarvislite.app.accessibility.ParsedScreenTarget.ScrollDown,
            com.jarvislite.app.accessibility.ParsedScreenTarget.ScrollUp,
            com.jarvislite.app.accessibility.ParsedScreenTarget.SwipeLeft,
            com.jarvislite.app.accessibility.ParsedScreenTarget.SwipeRight,
            com.jarvislite.app.accessibility.ParsedScreenTarget.GoBack,
            com.jarvislite.app.accessibility.ParsedScreenTarget.GoHome,
            com.jarvislite.app.accessibility.ParsedScreenTarget.OpenRecents,
            com.jarvislite.app.accessibility.ParsedScreenTarget.OpenNotifications,
            com.jarvislite.app.accessibility.ParsedScreenTarget.OpenQuickSettings -> return true
            else -> Unit
        }
        val maxWait = com.jarvislite.app.model.TaskStepTimingPolicy.maxTargetAppearanceWaitMs(
            parsedScreen,
            afterAppLaunch = afterAppLaunch
        )
        val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        val startMs = System.currentTimeMillis()
        var notifiedWaiting = false
        while (System.currentTimeMillis() - startMs < maxWait) {
            if (MyControlAccessibilityService.emergencyStopped.get()) return false
            if (MyControlAccessibilityService.hasMatchingTargetOnCurrentWindow(parsedScreen)) {
                delay(280L)
                return true
            }
            if (!notifiedWaiting && System.currentTimeMillis() - startMs >= 350L) {
                notifiedWaiting = true
                updateActiveTaskPlan {
                    TaskPlanFormatter.markStepRunning(
                        it,
                        stepNum,
                        if (isHi) "स्क्रीन और विकल्प लोड होने का इंतज़ार..." else "Waiting for screen & options..."
                    )
                }
            }
            delay(350L)
        }
        return false
    }

    private suspend fun awaitScreenSettledAfterStep(
        completedStep: PlannedStep,
        upcomingStep: PlannedStep,
        beforeSig: com.jarvislite.app.model.UiWindowSignature?,
        expectedPkg: String?,
        stepNum: Int
    ) {
        val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        // Wait for any async typing callback to finish first.
        if (completedStep.action == ActionType.SCREEN_ACTION &&
            completedStep.target.lowercase().startsWith("type_")
        ) {
            val typeWaitStart = System.currentTimeMillis()
            while (MyControlAccessibilityService.isDelayedTypePending.get() &&
                System.currentTimeMillis() - typeWaitStart < 2800L
            ) {
                if (MyControlAccessibilityService.emergencyStopped.get()) return
                delay(150L)
            }
        }
        val minWait = com.jarvislite.app.model.TaskStepTimingPolicy.minTransitionWaitMs(
            completedAction = completedStep.action,
            completedTarget = completedStep.target,
            upcomingAction = upcomingStep.action
        )
        val maxWait = com.jarvislite.app.model.TaskStepTimingPolicy.maxSettleWaitMs(
            completedAction = completedStep.action,
            upcomingAction = upcomingStep.action
        )
        updateActiveTaskPlan {
            TaskPlanFormatter.markStepRunning(
                it,
                stepNum,
                if (isHi) "नई स्क्रीन खुलने का इंतज़ार..." else "Waiting for next screen..."
            )
        }
        val upcomingParsed = if (upcomingStep.action == ActionType.SCREEN_ACTION) {
            ScreenActionTargetParser.parse(upcomingStep.target)
        } else {
            null
        }
        val isAfterOpen = completedStep.action in APP_LAUNCH_DELAY_ACTIONS
        val startMs = System.currentTimeMillis()
        var lastSig: com.jarvislite.app.model.UiWindowSignature? = null
        var stableCount = 0
        var sawChange = false
        while (System.currentTimeMillis() - startMs < maxWait) {
            if (MyControlAccessibilityService.emergencyStopped.get()) return
            val elapsed = System.currentTimeMillis() - startMs
            if (isAfterOpen) {
                val fg = MyControlAccessibilityService.foregroundPackage.value
                val leftSelf = !fg.isNullOrBlank() && fg != appContext.packageName
                val matchesPkg = expectedPkg == null || fg.equals(expectedPkg, ignoreCase = true) || elapsed >= 3000L
                val uiReady = !MyControlAccessibilityService.isConnected.value ||
                    MyControlAccessibilityService.hasInteractiveContentOnCurrentWindow(minElements = 3)
                if (!leftSelf || !matchesPkg || !uiReady) {
                    delay(350L)
                    continue
                }
            }
            val currentSig = MyControlAccessibilityService.captureWindowUiSignature()
            if (currentSig != null) {
                if (currentSig.hasChangedFrom(beforeSig)) {
                    sawChange = true
                }
                if (currentSig.isStableMatch(lastSig)) {
                    stableCount++
                } else {
                    stableCount = 0
                }
                lastSig = currentSig
            } else {
                stableCount++
            }
            val targetReady = upcomingParsed == null ||
                MyControlAccessibilityService.hasMatchingTargetOnCurrentWindow(upcomingParsed)
            if (elapsed >= minWait && stableCount >= 2 && (sawChange || targetReady || !MyControlAccessibilityService.isConnected.value)) {
                return
            }
            delay(350L)
        }
    }

    private suspend fun executeReadScreenStep(question: String): ExecutionResult {
        if (!MyControlAccessibilityService.isConnected.value) {
            return ExecutionResult.Error("Enable JarvisLite Screen Control in Accessibility Settings to read app info.")
        }
        val fg = MyControlAccessibilityService.foregroundPackage.value
        val paymentSite = MyControlAccessibilityService.activePaymentSiteLabel.value
        if (SensitiveAppBlocklist.isBlockedPackage(fg) || !paymentSite.isNullOrBlank()) {
            return ExecutionResult.Blocked("Blocked: Financial/payment screen cannot be read for your safety.")
        }
        val linkedForFg = _state.value.linkedApps.firstOrNull {
            it.enabled && it.packageName.equals(fg, ignoreCase = true)
        }
        if (linkedForFg != null && !linkedForFg.allowReadInfo) {
            return ExecutionResult.Blocked("Read Info is turned OFF for ${linkedForFg.displayLabel} in Linked Apps.")
        }
        _state.update { it.copy(processingStage = JarvisProcessingStage.SCREEN_SCANNING) }
        val includeShot = _state.value.screenCastEnabled || Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val snapshot = withTimeoutOrNull(3500L) {
            suspendCancellableCoroutine<ScreenSnapshot?> { cont ->
                MyControlAccessibilityService.captureLiveSnapshot(includeShot) { res ->
                    if (cont.isActive) cont.resume(res)
                }
            }
        }
        if (snapshot == null || (snapshot.elements.isEmpty() && snapshot.screenshotJpeg == null)) {
            return ExecutionResult.Error("Could not read text from the active app screen.")
        }
        val apiKey = prefs.getApiKey()
        if (apiKey.isNotEmpty()) {
            _state.update { it.copy(processingStage = JarvisProcessingStage.AI_THINKING) }
            val askText = question.ifBlank { "Is screen par jo mukhya jankari aur updates dikh rahe hain, unhe short me batao." }
            val readPrompt = "READ-ONLY INFO TASK: Answer the user's question about the active app screen in 1-2 short, clear sentences in spoken_reply with action \"none\". Question: $askText"
            val result = geminiClient.interpretCommand(
                apiKey = apiKey,
                model = resolveActiveModelForRequest(),
                userCommand = readPrompt,
                localeTag = _state.value.selectedLocale.tag,
                foregroundPackage = snapshot.packageName,
                recentHistory = emptyList(),
                screenSnapshot = snapshot,
                customInstructionsBlock = activeCustomInstructionsBlock(),
                operatingManualBlock = activeOperatingManualBlock(),
                customInstructionsReminder = activeCustomInstructionsReminder(nextDynamicHonorific()),
                linkedAppsBlock = activeLinkedAppsBlock()
            )
            if (result is GeminiCallResult.Success && result.action.spokenReply.isNotBlank()) {
                val summary = ShortReplyFormatter.compress(result.action.spokenReply, maxWords = 34, maxChars = 220, maxSentences = 2)
                return ExecutionResult.Success(summary, spokenOverride = summary)
            }
        }
        val visibleLabels = snapshot.elements.map { it.label }.filter { it.isNotBlank() }.distinct().take(6)
        val offlineSummary = if (visibleLabels.isNotEmpty()) {
            val prefix = if (_state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)) "स्क्रीन पर दिख रहा है: " else "On screen: "
            prefix + visibleLabels.joinToString(", ")
        } else {
            return ExecutionResult.Error("Screen par koi readable text nahi mila.")
        }
        return ExecutionResult.Success(offlineSummary, spokenOverride = offlineSummary)
    }

    private fun executeQueuedStepNow(
        step: PlannedStep,
        stepAction: AssistantAction,
        stepNum: Int,
        stepLabel: String
    ) {
        stepQueueJob?.cancel()
        stepQueueJob = scope.launch {
            if (MyControlAccessibilityService.emergencyStopped.get()) {
                _state.value.activeTaskPlan?.takeIf { it.isActive }?.let {
                    val cancelled = TaskPlanFormatter.markCancelled(it, "Emergency stop", System.currentTimeMillis())
                    _state.update { s -> s.copy(activeTaskPlan = cancelled) }
                    archiveFinishedTask(cancelled)
                }
                clearStepQueue()
                releaseWakeLock()
                return@launch
            }
            updateActiveTaskPlan {
                TaskPlanFormatter.markStepRunning(it, stepNum, stepLabel)
            }
            _state.update { it.copy(processingStage = JarvisProcessingStage.EXECUTING_ACTION) }

            val parsedScreen = if (step.action == ActionType.SCREEN_ACTION) {
                ScreenActionTargetParser.parse(step.target)
            } else {
                null
            }
            val beforeSig = if (com.jarvislite.app.model.TaskStepTimingPolicy.shouldWaitForScreenChange(step.action, step.target)) {
                MyControlAccessibilityService.captureWindowUiSignature()
            } else {
                null
            }

            // Patiently wait until the app's target button/field/content finishes rendering before executing.
            if (parsedScreen != null) {
                val afterAppOpen = previousQueuedStepAction in APP_LAUNCH_DELAY_ACTIONS
                awaitTargetReadyForStep(parsedScreen, stepNum, afterAppLaunch = afterAppOpen)
                if (MyControlAccessibilityService.emergencyStopped.get()) {
                    _state.value.activeTaskPlan?.takeIf { it.isActive }?.let {
                        val cancelled = TaskPlanFormatter.markCancelled(it, "Emergency stop", System.currentTimeMillis())
                        _state.update { s -> s.copy(activeTaskPlan = cancelled) }
                        archiveFinishedTask(cancelled)
                    }
                    clearStepQueue()
                    releaseWakeLock()
                    return@launch
                }
            }

            // Enforce Linked Personal App control permission for mutating screen actions.
            val currentFg = MyControlAccessibilityService.foregroundPackage.value
            val linkedFgApp = _state.value.linkedApps.firstOrNull {
                it.enabled && it.packageName.equals(currentFg, ignoreCase = true)
            }
            var outcome = when {
                parsedScreen is com.jarvislite.app.accessibility.ParsedScreenTarget.ReadScreen -> {
                    executeReadScreenStep(parsedScreen.question)
                }
                step.action == ActionType.SCREEN_ACTION &&
                    parsedScreen != null &&
                    !ScreenActionTargetParser.isSafeNavigation(parsedScreen) &&
                    linkedFgApp != null &&
                    !linkedFgApp.allowControl -> {
                    ExecutionResult.Blocked("Control is turned OFF for ${linkedFgApp.displayLabel} in Linked Apps.")
                }
                step.action == ActionType.TAKE_SCREENSHOT -> {
                    withTimeoutOrNull(4500L) {
                        suspendCancellableCoroutine<ExecutionResult> { cont ->
                            MyControlAccessibilityService.captureVoiceScreenshot { res ->
                                if (cont.isActive) cont.resume(res)
                            }
                        }
                    } ?: ExecutionResult.Error("Screenshot timed out.")
                }
                else -> {
                    actionExecutor.execute(stepAction)
                }
            }
            var usedAdaptiveVision = false
            val isMutatingScreenAction = step.action == ActionType.SCREEN_ACTION &&
                parsedScreen !is com.jarvislite.app.accessibility.ParsedScreenTarget.ReadScreen

            // Retry a failed SCREEN_ACTION once after 1000ms if preceded by an app launch or UI action.
            if (outcome is ExecutionResult.Error &&
                isMutatingScreenAction &&
                previousQueuedStepAction != null &&
                !MyControlAccessibilityService.emergencyStopped.get()
            ) {
                appendLog(LogLevel.INFO, "Step $stepNum UI still loading — retrying once after 1000ms...")
                delay(1000L)
                if (!MyControlAccessibilityService.emergencyStopped.get()) {
                    outcome = actionExecutor.execute(stepAction)
                }
            }

            // 3-Pass Adaptive Live-Screen Vision recovery (supports scroll reveal & step_already_done).
            if (outcome is ExecutionResult.Error &&
                isMutatingScreenAction &&
                !MyControlAccessibilityService.emergencyStopped.get() &&
                MyControlAccessibilityService.isConnected.value &&
                prefs.getApiKey().isNotEmpty()
            ) {
                for (attempt in 1..3) {
                    if (outcome !is ExecutionResult.Error || MyControlAccessibilityService.emergencyStopped.get()) break
                    val fg = MyControlAccessibilityService.foregroundPackage.value
                    val paymentSite = MyControlAccessibilityService.activePaymentSiteLabel.value
                    val blockedForVision = SensitiveAppBlocklist.isBlockedPackage(fg) || !paymentSite.isNullOrBlank()
                    if (blockedForVision) break
                    if (attempt > 1) delay(850L)
                    updateActiveTaskPlan {
                        TaskPlanFormatter.markStepRunning(
                            it,
                            stepNum,
                            when (attempt) {
                                1 -> "स्क्रीन देखकर सही बटन ढूँढ रही हूँ..."
                                2 -> "दोबारा स्क्रीन स्कैन कर रही हूँ..."
                                else -> "अंतिम बार स्क्रीन जाँच रही हूँ..."
                            }
                        )
                    }
                    _state.update { it.copy(processingStage = JarvisProcessingStage.SCREEN_SCANNING) }
                    val includeShot = _state.value.screenCastEnabled || Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    val snapshot = withTimeoutOrNull(3200L) {
                        suspendCancellableCoroutine<ScreenSnapshot?> { cont ->
                            MyControlAccessibilityService.captureLiveSnapshot(includeShot) { res ->
                                if (cont.isActive) cont.resume(res)
                            }
                        }
                    }
                    if (snapshot != null && (snapshot.elements.isNotEmpty() || snapshot.screenshotJpeg != null)) {
                        val recoverPrompt = "Adaptive recovery pass $attempt/3 for step $stepNum/$totalStepsInCurrentPlan ('$stepLabel', intended target='${step.target}') of goal '$activeQueueUserCommand'. Look carefully at the LIVE screen. Pick ONE exact screen_action (tap_id/tap_xy/click_text/type_into/type_into_label) to complete this step, OR emit screen_action \"scroll_down\" if the option is below the fold, OR if this step is visibly ALREADY DONE emit action \"none\" with target \"step_already_done\"."
                        _state.update { it.copy(processingStage = JarvisProcessingStage.AI_THINKING) }
                        val recoverResult = geminiClient.interpretCommand(
                            apiKey = prefs.getApiKey(),
                            model = resolveActiveModelForRequest(),
                            userCommand = recoverPrompt,
                            localeTag = _state.value.selectedLocale.tag,
                            foregroundPackage = fg,
                            recentHistory = emptyList(),
                            screenSnapshot = snapshot,
                            customInstructionsBlock = activeCustomInstructionsBlock(),
                            operatingManualBlock = activeOperatingManualBlock(),
                            linkedAppsBlock = activeLinkedAppsBlock(),
                            replyMode = com.jarvislite.app.model.ChatReplyMode.SHORT,
                            isTaskPlanning = true
                        )
                        if (recoverResult is GeminiCallResult.Success) {
                            val recoveredAction = recoverResult.action
                            if (com.jarvislite.app.model.TaskStepTimingPolicy.isStepAlreadyDoneMarker(recoveredAction)) {
                                outcome = ExecutionResult.Success("Already completed on screen.")
                                usedAdaptiveVision = true
                                appendLog(LogLevel.EXEC, "Step $stepNum confirmed already done via Vision pass $attempt.")
                                break
                            }
                            if (recoveredAction.action == ActionType.SCREEN_ACTION) {
                                val recParsed = ScreenActionTargetParser.parse(recoveredAction.target)
                                val recElemLabel = ScreenActionTargetParser.findNearestElementLabel(
                                    elements = snapshot.elements,
                                    parsed = recParsed
                                )
                                val recDecision = SafetyPolicy.evaluate(
                                    action = recoveredAction,
                                    foregroundPackage = MyControlAccessibilityService.foregroundPackage.value,
                                    confirmAllActions = prefs.isConfirmAllActionsEnabled(),
                                    screenCastEnabled = true,
                                    targetElementLabel = recElemLabel,
                                    operatingManualFullControl = _state.value.operatingManualEnabled,
                                    blockedPaymentSiteLabel = MyControlAccessibilityService.activePaymentSiteLabel.value
                                )
                                if (recDecision is SafetyDecision.Allow) {
                                    _state.update { it.copy(processingStage = JarvisProcessingStage.EXECUTING_ACTION) }
                                    val retryOutcome = actionExecutor.execute(recoveredAction)
                                    val isScrollReveal = recParsed is com.jarvislite.app.accessibility.ParsedScreenTarget.ScrollDown ||
                                        recParsed is com.jarvislite.app.accessibility.ParsedScreenTarget.ScrollUp
                                    if (isScrollReveal && retryOutcome is ExecutionResult.Success) {
                                        appendLog(LogLevel.EXEC, "Step $stepNum Vision pass $attempt scrolled to reveal target; waiting...")
                                        delay(1100L)
                                        continue
                                    }
                                    if (retryOutcome is ExecutionResult.Success) {
                                        outcome = retryOutcome
                                        usedAdaptiveVision = true
                                        appendLog(
                                            LogLevel.EXEC,
                                            "Step $stepNum recovered via Adaptive Vision pass $attempt -> '${recoveredAction.target}'"
                                        )
                                    }
                                } else {
                                    appendLog(LogLevel.SAFETY, "Adaptive Vision recovery skipped: $recDecision")
                                    break
                                }
                            }
                        }
                    }
                }
            }

            val isHindiUi = _state.value.selectedLocale == SpeechLocaleOption.HINGLISH
            when (outcome) {
                is ExecutionResult.Success -> {
                    if (parsedScreen is com.jarvislite.app.accessibility.ParsedScreenTarget.ReadScreen) {
                        lastQueuedReadInfoSummary = outcome.spokenOverride?.takeIf { it.isNotBlank() } ?: outcome.message
                    }
                    previousQueuedStepAction = step.action
                    completedStepsInQueue.add(step)
                    val stepDetail = if (usedAdaptiveVision) {
                        "Screen dekh kar poora kiya"
                    } else {
                        ShortReplyFormatter.compress(outcome.message, maxWords = 7, maxChars = 46)
                    }
                    updateActiveTaskPlan {
                        TaskPlanFormatter.markStepCompleted(
                            it,
                            stepNum,
                            detail = stepDetail,
                            isAdaptiveVision = usedAdaptiveVision
                        )
                    }
                    appendLog(LogLevel.EXEC, "Step $stepNum/$totalStepsInCurrentPlan OK ($stepLabel): ${outcome.message}")
                    if (pendingStepQueue.isNotEmpty()) {
                        val upcoming = pendingStepQueue.first()
                        val waitMs = step.delayAfterMs.coerceIn(450L, 3500L)
                        if (com.jarvislite.app.model.TaskStepTimingPolicy.shouldWaitForScreenChange(step.action, step.target)) {
                            val expectedPkg = if (step.action == ActionType.OPEN_APP) {
                                withContext(Dispatchers.IO) { actionExecutor.resolvePackageForAppQuery(step.target) }
                            } else {
                                null
                            }
                            awaitScreenSettledAfterStep(
                                completedStep = step,
                                upcomingStep = upcoming,
                                beforeSig = beforeSig,
                                expectedPkg = expectedPkg,
                                stepNum = stepNum
                            )
                        } else {
                            delay(waitMs)
                        }
                    }
                    runNextQueuedStep()
                }
                is ExecutionResult.Blocked -> {
                    val blockedPlan = updateActiveTaskPlan {
                        TaskPlanFormatter.markStepBlocked(it, stepNum, outcome.reason, System.currentTimeMillis())
                    }
                    if (blockedPlan != null) {
                        archiveFinishedTask(blockedPlan)
                    }
                    clearStepQueue()
                    releaseWakeLock()
                    appendLog(LogLevel.SAFETY, "Step $stepNum BLOCKED: ${outcome.reason}")
                    val cue = applyPreferredAddress(
                        if (isHindiUi) "सर, चरण $stepNum सुरक्षा कारणों से रोक दिया गया है।" else "Step $stepNum was blocked for safety, Sir."
                    )
                    _state.update {
                        it.copy(
                            lastOverlayError = outcome.reason,
                            latestAssistantReply = cue,
                            latestReplyId = nextReplyId(),
                            latestActionSummary = "Blocked",
                            pipeline = it.pipeline.copy(
                                executionResult = outcome.reason,
                                executionStatus = PipelineStageStatus.WARNING
                            )
                        )
                    }
                    speakReply(cue, autoFollowUp = shouldAutoFollowUpAfterError())
                }
                is ExecutionResult.Error -> {
                    val savedRemaining = pendingStepQueue.toList()
                    failedTaskStepForRetry = step
                    failedTaskStepNumber = stepNum
                    remainingStepsAfterFailure = savedRemaining
                    val failedPlan = updateActiveTaskPlan {
                        TaskPlanFormatter.markStepFailed(it, stepNum, outcome.message, System.currentTimeMillis())
                    }
                    if (failedPlan != null) {
                        archiveFinishedTask(failedPlan)
                    }
                    clearStepQueue(resetRetryState = false)
                    releaseWakeLock()
                    appendLog(LogLevel.ERROR, "Step $stepNum failed: ${outcome.message}")
                    val cue = applyPreferredAddress(
                        if (isHindiUi) {
                            "माफ़ कीजिए सर, चरण $stepNum पूरा नहीं हो सका। आप फिर से कोशिश या स्किप कर सकते हैं।"
                        } else {
                            "I am sorry, Sir. Step $stepNum could not be completed. You can retry or skip it."
                        }
                    )
                    _state.update {
                        it.copy(
                            lastOverlayError = outcome.message,
                            latestAssistantReply = cue,
                            latestReplyId = nextReplyId(),
                            latestActionSummary = "Error",
                            canRetryFailedTask = true,
                            canSkipFailedTask = savedRemaining.isNotEmpty(),
                            pipeline = it.pipeline.copy(
                                executionResult = outcome.message,
                                executionStatus = PipelineStageStatus.ERROR
                            )
                        )
                    }
                    val recover = shouldAutoFollowUpAfterError()
                    postActionAutoDelayMs = 2000L
                    speakReply(cue, autoFollowUp = recover)
                }
            }
        }
    }

    private fun evaluateAndDispatch(
        userCommand: String,
        action: AssistantAction,
        allowVisionRetry: Boolean = false,
        fromGemini: Boolean = false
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

        val isHindiUi = _state.value.selectedLocale == SpeechLocaleOption.HINGLISH
        val currentFg = MyControlAccessibilityService.foregroundPackage.value
        val activePaymentSite = MyControlAccessibilityService.activePaymentSiteLabel.value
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
                targetElementLabel = targetElementLabel,
                operatingManualFullControl = _state.value.operatingManualEnabled,
                blockedPaymentSiteLabel = activePaymentSite
            )
        ) {
            is SafetyDecision.HardBlock -> {
                if (currentTaskForceTracked) {
                    val blockedPlan = updateActiveTaskPlan {
                        TaskPlanFormatter.markStepBlocked(it, 1, decision.reason, System.currentTimeMillis())
                    }
                    if (blockedPlan != null) {
                        archiveFinishedTask(blockedPlan)
                    }
                    currentTaskForceTracked = false
                }
                releaseWakeLock()
                appendLog(LogLevel.SAFETY, "HARD BLOCK: ${decision.reason}")
                val cue = applyPreferredAddress(
                    if (isHindiUi) "माफ़ कीजिए सर, सुरक्षा के लिए यह कार्य रोक दिया गया है।" else "I am sorry, Sir. That action is blocked for your safety."
                )
                _state.update {
                    it.copy(
                        processingStage = JarvisProcessingStage.NONE,
                        lastOverlayError = decision.reason,
                        latestAssistantReply = cue,
                        latestReplyId = nextReplyId(),
                        latestActionSummary = "Blocked",
                        pipeline = it.pipeline.copy(
                            executionResult = decision.reason,
                            executionStatus = PipelineStageStatus.ERROR
                        )
                    )
                }
                speakReply(cue, autoFollowUp = false)
            }

            is SafetyDecision.RequireConfirmation -> {
                if (currentTaskForceTracked) {
                    updateActiveTaskPlan {
                        TaskPlanFormatter.markStepAwaitingConfirmation(it, 1, decision.reason)
                    }
                }
                releaseWakeLock()
                pendingConfirmationFromQueue = false
                val isStrictPrompt = decision.reason.contains("Confirm-all-actions", ignoreCase = true)
                appendLog(LogLevel.SAFETY, "Awaiting user confirmation: ${decision.reason}")
                _state.update {
                    it.copy(
                        processingStage = JarvisProcessingStage.NONE,
                        pendingConfirmation = PendingConfirmation(
                            action = action,
                            reason = decision.reason,
                            isStrictModePrompt = isStrictPrompt
                        ),
                        latestAssistantReply = "Confirm: ${action.rawActionName}",
                        latestReplyId = nextReplyId(),
                        latestActionSummary = "Needs confirmation",
                        pipeline = it.pipeline.copy(
                            executionResult = "Awaiting confirmation: ${decision.reason}",
                            executionStatus = PipelineStageStatus.WARNING
                        )
                    )
                }
                if (!_state.value.isMuted) {
                    val cue = if (action.isLowConfidence) {
                        if (isHindiUi) "माफ़ कीजिए सर, आवाज़ स्पष्ट नहीं थी। कृपया इस निर्देश की पुष्टि करें।" else "I did not catch that clearly, Sir. Please confirm this command."
                    } else {
                        if (isHindiUi) "सर, आगे बढ़ने से पहले आपकी पुष्टि आवश्यक है।" else "Confirmation is required before I proceed, Sir."
                    }
                    speakReply(cue, autoFollowUp = false)
                }
            }

            is SafetyDecision.Allow -> executeActionNow(
                userCommand = userCommand,
                action = action,
                allowVisionRetry = allowVisionRetry,
                fromGemini = fromGemini
            )
        }
    }

    fun confirmPendingAction() {
        val pending = _state.value.pendingConfirmation ?: return
        val fromQueue = pendingConfirmationFromQueue
        val savedTitle = pendingConfirmedStepTitle
        pendingConfirmationFromQueue = false
        pendingConfirmedStepTitle = ""
        _state.update { it.copy(pendingConfirmation = null) }
        appendLog(LogLevel.SAFETY, "User confirmed '${pending.action.rawActionName}' -> '${pending.action.target}'")
        if (fromQueue) {
            acquireShortWakeLock(35_000L)
            val step = PlannedStep(
                action = pending.action.action,
                rawActionName = pending.action.rawActionName,
                target = pending.action.target,
                spokenReply = pending.action.spokenReply,
                isSensitiveScreenTarget = pending.action.isSensitiveScreenTarget,
                delayAfterMs = MultiStepCommandParser.computeDelayAfterMs(
                    pending.action.action,
                    pendingStepQueue.firstOrNull()?.action
                ),
                title = savedTitle
            )
            val stepNum = (totalStepsInCurrentPlan - pendingStepQueue.size).coerceAtLeast(1)
            executeQueuedStepNow(step, pending.action, stepNum, savedTitle.ifBlank { ShortReplyFormatter.summarizeStepLabel(step) })
        } else {
            acquireShortWakeLock(25_000L)
            executeActionNow(_state.value.latestUserText, pending.action, allowVisionRetry = false, fromGemini = false)
        }
    }

    fun disableConfirmAllAndExecutePending() {
        val pending = _state.value.pendingConfirmation ?: return
        val fromQueue = pendingConfirmationFromQueue
        val savedTitle = pendingConfirmedStepTitle
        pendingConfirmationFromQueue = false
        pendingConfirmedStepTitle = ""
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
        if (fromQueue) {
            acquireShortWakeLock(35_000L)
            val step = PlannedStep(
                action = pending.action.action,
                rawActionName = pending.action.rawActionName,
                target = pending.action.target,
                spokenReply = pending.action.spokenReply,
                isSensitiveScreenTarget = pending.action.isSensitiveScreenTarget,
                delayAfterMs = MultiStepCommandParser.computeDelayAfterMs(
                    pending.action.action,
                    pendingStepQueue.firstOrNull()?.action
                ),
                title = savedTitle
            )
            val stepNum = (totalStepsInCurrentPlan - pendingStepQueue.size).coerceAtLeast(1)
            executeQueuedStepNow(step, pending.action, stepNum, savedTitle.ifBlank { ShortReplyFormatter.summarizeStepLabel(step) })
        } else {
            acquireShortWakeLock(25_000L)
            executeActionNow(_state.value.latestUserText, pending.action, allowVisionRetry = false, fromGemini = false)
        }
    }

    fun dismissPendingAction() {
        val pending = _state.value.pendingConfirmation ?: return
        val fromQueue = pendingConfirmationFromQueue
        _state.value.activeTaskPlan?.takeIf { it.isActive }?.let {
            val cancelled = TaskPlanFormatter.markCancelled(it, "Canceled by user", System.currentTimeMillis())
            _state.update { s -> s.copy(activeTaskPlan = cancelled) }
            archiveFinishedTask(cancelled)
        }
        if (fromQueue) {
            clearStepQueue()
        } else {
            currentTaskForceTracked = false
        }
        _state.update {
            it.copy(
                processingStage = JarvisProcessingStage.NONE,
                pendingConfirmation = null,
                latestActionSummary = "Canceled",
                pipeline = it.pipeline.copy(
                    executionResult = "Canceled by user.",
                    executionStatus = PipelineStageStatus.WARNING
                )
            )
        }
        appendLog(LogLevel.SAFETY, "User canceled '${pending.action.rawActionName}'.")
        if (_state.value.handsFreeMode || _state.value.wakeWordAlwaysOn) {
            resumeStandbyOrAutoListen(900L)
        }
    }

    private fun executeActionNow(
        userCommand: String,
        action: AssistantAction,
        allowVisionRetry: Boolean = false,
        fromGemini: Boolean = false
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

        _state.update { it.copy(processingStage = JarvisProcessingStage.EXECUTING_ACTION) }
        if (action.action == ActionType.TAKE_SCREENSHOT) {
            scope.launch {
                val outcome = withTimeoutOrNull(4500L) {
                    suspendCancellableCoroutine<ExecutionResult> { cont ->
                        MyControlAccessibilityService.captureVoiceScreenshot { res ->
                            if (cont.isActive) cont.resume(res)
                        }
                    }
                } ?: ExecutionResult.Error(
                    "Screenshot timed out. Ensure JarvisLite Accessibility Service is active."
                )
                handleExecutionOutcome(userCommand, action, outcome, allowVisionRetry = false, fromGemini = fromGemini)
            }
            return
        }

        if (action.action == ActionType.SCREEN_ACTION) {
            val parsed = ScreenActionTargetParser.parse(action.target)
            if (parsed is com.jarvislite.app.accessibility.ParsedScreenTarget.ReadScreen) {
                scope.launch {
                    val outcome = executeReadScreenStep(parsed.question)
                    handleExecutionOutcome(userCommand, action, outcome, allowVisionRetry = false, fromGemini = fromGemini)
                }
                return
            }
        }

        val outcome = actionExecutor.execute(action)
        handleExecutionOutcome(userCommand, action, outcome, allowVisionRetry = allowVisionRetry, fromGemini = fromGemini)
    }

    private fun handleExecutionOutcome(
        userCommand: String,
        action: AssistantAction,
        outcome: ExecutionResult,
        allowVisionRetry: Boolean = false,
        fromGemini: Boolean = false
    ) {
        val localeTag = _state.value.selectedLocale.tag
        val preferredAddr = activePreferredAddress()
        val preferredLang = activePreferredLanguage()
        val hasActiveRules = _state.value.customInstructionsEnabled && _state.value.customInstructions.any { it.enabled }

        when (outcome) {
            is ExecutionResult.Success -> {
                val rawSpoken = outcome.spokenOverride?.takeIf { it.isNotBlank() } ?: action.spokenReply
                val preserveFullChat = fromGemini &&
                    action.spokenReply.isNotBlank() &&
                    outcome.spokenOverride.isNullOrBlank() &&
                    com.jarvislite.app.model.ConversationReplyHelper.shouldPreserveFullReply(action.action, _state.value.chatReplyMode)
                val preserveGeminiVoice = fromGemini &&
                    action.spokenReply.isNotBlank() &&
                    outcome.spokenOverride.isNullOrBlank() &&
                    (hasActiveRules ||
                        action.action == ActionType.NONE ||
                        action.action == ActionType.PLAY_YOUTUBE ||
                        action.action == ActionType.SEARCH_WEB ||
                        action.action == ActionType.NAVIGATE_MAPS ||
                        action.action == ActionType.QUICK_NOTE ||
                        action.spokenReply.split(' ').count { it.isNotBlank() } <= 14)
                val rawNaturalSpoken = if (preserveFullChat) {
                    com.jarvislite.app.model.ConversationReplyHelper.formatConversationalReply(
                        rawReply = action.spokenReply,
                        preferredAddress = preferredAddr,
                        replyMode = _state.value.chatReplyMode
                    )
                } else if (preserveGeminiVoice) {
                    // Preserve Gemini's refined Iron Man female J.A.R.V.I.S. (and custom-instruction-guided) reply.
                    ShortReplyFormatter.applyNaturalAddress(
                        ShortReplyFormatter.compress(action.spokenReply, maxWords = 24, maxChars = 165, maxSentences = 2),
                        preferredAddr
                    )
                } else {
                    ShortReplyFormatter.formatNaturalActionReply(
                        action = action.action,
                        target = action.target,
                        fallbackReply = rawSpoken,
                        localeTag = localeTag,
                        preferredAddress = preferredAddr,
                        preferredLanguage = preferredLang,
                        humorEnabled = _state.value.permanentHumorEnabled,
                        humorSeed = replyHonorificTurn.get()
                    )
                }
                val naturalSpoken = com.jarvislite.app.ai.AdvancedInstructionEngine.enforceReplyRules(
                    reply = rawNaturalSpoken,
                    instructions = _state.value.customInstructions,
                    enabled = _state.value.customInstructionsEnabled
                )
                val isActionTurn = action.action != ActionType.NONE
                val shouldExpandOrbChat = !isUiInForeground &&
                    com.jarvislite.app.model.OrbChatDisplayHelper.shouldShowExpandedOrbChat(
                        reply = naturalSpoken,
                        isTaskOrAction = isActionTurn,
                        replyMode = _state.value.chatReplyMode
                    )
                if (currentTaskForceTracked) {
                    val donePlan = updateActiveTaskPlan {
                        val completed = TaskPlanFormatter.markStepCompleted(
                            it,
                            stepNumber = 1,
                            detail = ShortReplyFormatter.compress(outcome.message, maxWords = 7, maxChars = 46)
                        )
                        TaskPlanFormatter.markAllCompleted(completed, naturalSpoken, System.currentTimeMillis())
                    }
                    if (donePlan != null) {
                        archiveFinishedTask(donePlan)
                    }
                    currentTaskForceTracked = false
                }
                appendLog(LogLevel.EXEC, outcome.message)
                val summary = if (action.action == ActionType.NONE) "Reply" else "${action.rawActionName}: ${action.target}"
                val turn = ChatTurn(
                    userText = userCommand,
                    assistantReply = naturalSpoken,
                    actionSummary = summary,
                    timestamp = shortTimeFormatter.format(Date()),
                    isTaskOrAction = isActionTurn,
                    modelUsed = if (fromGemini) resolveActiveModelForRequest() else "Local"
                )
                val updatedPatterns = if (_state.value.patternLearningEnabled &&
                    userCommand.isNotBlank() &&
                    action.action != ActionType.NONE
                ) {
                    CommandPatternLearner.recordExecution(
                        existing = _state.value.learnedPatterns,
                        rawPhrase = userCommand,
                        action = action.copy(spokenReply = naturalSpoken)
                    ).also { saved ->
                        if (saved != _state.value.learnedPatterns) {
                            prefs.saveLearnedPatterns(saved)
                        }
                    }
                } else {
                    _state.value.learnedPatterns
                }
                var savedHistory: List<ChatTurn>? = null
                _state.update { s ->
                    val updatedHistory = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
                    savedHistory = updatedHistory
                    s.copy(
                        processingStage = JarvisProcessingStage.NONE,
                        lastOverlayError = "",
                        latestAssistantReply = naturalSpoken,
                        latestReplyId = nextReplyId(),
                        latestActionSummary = outcome.message,
                        chatHistory = updatedHistory,
                        learnedPatterns = updatedPatterns,
                        orbChatExpanded = if (shouldExpandOrbChat) true else s.orbChatExpanded,
                        pipeline = s.pipeline.copy(
                            executionResult = outcome.message,
                            executionStatus = PipelineStageStatus.SUCCESS
                        )
                    )
                }
                savedHistory?.let { prefs.saveChatHistory(it) }
                val isStopRec = action.action == ActionType.SCREEN_RECORD &&
                    action.target.trim().equals("stop", ignoreCase = true)
                postActionAutoDelayMs = if (action.action in APP_LAUNCH_DELAY_ACTIONS) 1350L else 550L
                val spokenForTts = if (shouldExpandOrbChat) {
                    com.jarvislite.app.model.OrbChatDisplayHelper.buildSpokenDigestForLongReply(
                        fullReply = naturalSpoken,
                        isDetailedMode = _state.value.chatReplyMode == com.jarvislite.app.model.ChatReplyMode.DETAILED
                    )
                } else {
                    naturalSpoken
                }
                speakReply(spokenForTts, autoFollowUp = shouldAutoContinue(action.action, isStopRec))
            }

            is ExecutionResult.Blocked -> {
                if (currentTaskForceTracked) {
                    val blockedPlan = updateActiveTaskPlan {
                        TaskPlanFormatter.markStepBlocked(it, 1, outcome.reason, System.currentTimeMillis())
                    }
                    if (blockedPlan != null) {
                        archiveFinishedTask(blockedPlan)
                    }
                    currentTaskForceTracked = false
                }
                releaseWakeLock()
                appendLog(LogLevel.SAFETY, "BLOCKED: ${outcome.reason}")
                val cue = if (localeTag.startsWith("hi", ignoreCase = true)) "माफ़ कीजिए सर, सुरक्षा के लिए यह कार्य रोक दिया गया है।" else "I am sorry, Sir. That action is blocked for your safety."
                _state.update {
                    it.copy(
                        processingStage = JarvisProcessingStage.NONE,
                        lastOverlayError = outcome.reason,
                        latestAssistantReply = cue,
                        latestReplyId = nextReplyId(),
                        latestActionSummary = "Blocked",
                        pipeline = it.pipeline.copy(
                            executionResult = outcome.reason,
                            executionStatus = PipelineStageStatus.WARNING
                        )
                    )
                }
                speakReply(cue, autoFollowUp = shouldAutoFollowUpAfterError())
            }

            is ExecutionResult.Error -> {
                if (allowVisionRetry &&
                    action.action == ActionType.SCREEN_ACTION &&
                    (action.target.startsWith("click_text:", ignoreCase = true) ||
                        action.target.startsWith("long_press_text:", ignoreCase = true) ||
                        action.target.startsWith("type_into_label:", ignoreCase = true)) &&
                    MyControlAccessibilityService.isConnected.value &&
                    !_state.value.sensitiveAppActive &&
                    !isUiInForeground &&
                    prefs.getApiKey().isNotEmpty()
                ) {
                    appendLog(
                        LogLevel.INFO,
                        "Local tap/type missed ('${action.target}') — escalating to Gemini HD Vision tap..."
                    )
                    escalateTapToGeminiVision(
                        userCommand = userCommand,
                        failedTarget = action.target,
                        forceTaskTracker = currentTaskForceTracked
                    )
                    return
                }
                if (currentTaskForceTracked) {
                    val failedPlan = updateActiveTaskPlan {
                        TaskPlanFormatter.markStepFailed(it, 1, outcome.message, System.currentTimeMillis())
                    }
                    if (failedPlan != null) {
                        archiveFinishedTask(failedPlan)
                    }
                    currentTaskForceTracked = false
                }
                releaseWakeLock()
                appendLog(LogLevel.ERROR, "Execution failed: ${outcome.message}")
                val shortErr = ShortReplyFormatter.compress(outcome.message, maxWords = 8, maxChars = 60)
                    .ifBlank { if (localeTag.startsWith("hi", ignoreCase = true)) "माफ़ कीजिए सर, यह कार्य पूरा नहीं हो सका।" else "I am sorry, Sir. That action could not be completed." }
                _state.update {
                    it.copy(
                        processingStage = JarvisProcessingStage.NONE,
                        lastOverlayError = outcome.message,
                        latestAssistantReply = shortErr,
                        latestReplyId = nextReplyId(),
                        latestActionSummary = "Error",
                        pipeline = it.pipeline.copy(
                            executionResult = outcome.message,
                            executionStatus = PipelineStageStatus.ERROR
                        )
                    )
                }
                val recover = shouldAutoFollowUpAfterError()
                postActionAutoDelayMs = 2000L
                speakReply(shortErr, autoFollowUp = recover)
            }
        }
    }

    private fun shouldAutoContinue(actionType: ActionType, isStopScreenRecord: Boolean = false): Boolean {
        val current = _state.value
        if (!current.handsFreeMode && !current.wakeWordAlwaysOn) return false
        if (current.sensitiveAppActive) return false
        if (actionType == ActionType.MAKE_CALL) return false
        if (actionType == ActionType.SCREEN_RECORD && !isStopScreenRecord) return false
        return true
    }

    private fun shouldAutoFollowUpAfterError(): Boolean {
        val current = _state.value
        if (!current.handsFreeMode && !current.wakeWordAlwaysOn) return false
        if (current.sensitiveAppActive || MyControlAccessibilityService.emergencyStopped.get()) return false
        if (!(isUiInForeground || current.isOverlayRunning)) return false
        consecutiveAutoErrorCount++
        return true
    }

    private fun scheduleAutoRecoveryAfterError() {
        if (shouldAutoFollowUpAfterError()) {
            val backoffMs = MicStabilityPolicy.computeAutoListenBackoffMs(consecutiveAutoErrorCount)
            resumeStandbyOrAutoListen(backoffMs)
        }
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
        val continuousActive = current.handsFreeMode || (current.wakeWordAlwaysOn && wakeWordFallbackToDirectAudio)
        if (!continuousActive ||
            !(isUiInForeground || current.isOverlayRunning) ||
            current.sensitiveAppActive ||
            MyControlAccessibilityService.emergencyStopped.get() ||
            !isQuietNoSpeechError(errorMsg)
        ) {
            return false
        }

        consecutiveEmptyAutoListenCount += 1
        // Never turn off handsFreeMode after 5 quiet cycles! Use gentle adaptive backoff instead.
        val nextDelay = when {
            consecutiveEmptyAutoListenCount <= 3 -> 500L
            consecutiveEmptyAutoListenCount <= 8 -> 950L
            else -> 1400L
        }
        if (consecutiveEmptyAutoListenCount == 1 || consecutiveEmptyAutoListenCount % 5 == 0) {
            appendLog(LogLevel.INFO, "$sourceLabel quiet (#$consecutiveEmptyAutoListenCount) — staying ready.")
        }
        _state.update { s ->
            s.copy(
                isHearingSpeech = false,
                isAutoListenQuietCycle = false,
                partialTranscript = "",
                voiceRmsLevel = 0f,
                lastOverlayError = "",
                suggestSystemVoicePopup = false,
                pipeline = s.pipeline.copy(
                    recognizedSpeech = "Auto-Listen ready...",
                    speechStatus = PipelineStageStatus.IDLE
                )
            )
        }
        resumeStandbyOrAutoListen(nextDelay)
        return true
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
                resumeStandbyOrAutoListen(postActionAutoDelayMs)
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
            val maxSpeakMs = (text.length * 95L).coerceIn(3500L, 180_000L)
            speakingIndicatorJob = scope.launch {
                delay(maxSpeakMs)
                _state.update { it.copy(isSpeaking = false) }
            }
        } else {
            // Brief Purple OUTPUT indicator even when muted so user always sees the reply phase.
            _state.update { it.copy(isSpeaking = true) }
            speakingIndicatorJob = scope.launch {
                delay(1100L)
                _state.update { it.copy(isSpeaking = false) }
            }
        }
        if (autoFollowUp) {
            if (id != null) {
                pendingAutoListenUtteranceId = id
                val fallbackDelayMs = (text.length * 85L).coerceIn(2800L, 180_000L)
                ttsFallbackJob = scope.launch {
                    delay(fallbackDelayMs)
                    if (pendingAutoListenUtteranceId == id) {
                        pendingAutoListenUtteranceId = null
                        _state.update { it.copy(isSpeaking = false) }
                        abandonAudioFocus()
                        resumeStandbyOrAutoListen(postActionAutoDelayMs)
                    }
                }
            } else {
                pendingAutoListenUtteranceId = null
                abandonAudioFocus()
                releaseWakeLock()
                resumeStandbyOrAutoListen(maxOf(700L, postActionAutoDelayMs))
            }
        } else {
            pendingAutoListenUtteranceId = null
            if (id == null) {
                abandonAudioFocus()
                releaseWakeLock()
            }
        }
    }

    private fun resumeStandbyOrAutoListen(delayMs: Long = 550L) {
        val cur = _state.value
        val blockedByContext = MyControlAccessibilityService.emergencyStopped.get() ||
            cur.sensitiveAppActive ||
            cur.isEnrollingVoice ||
            (cur.isAppLocked && isUiInForeground) ||
            cur.pendingConfirmation != null ||
            pendingStepQueue.isNotEmpty() ||
            stepQueueJob?.isActive == true ||
            !cur.micPermissionGranted ||
            !(isUiInForeground || cur.isOverlayRunning) ||
            (!cur.handsFreeMode && !cur.wakeWordAlwaysOn)

        if (blockedByContext) {
            wakeWordManager.pause()
            abandonAudioFocus()
            releaseWakeLock()
            return
        }

        handsFreeJob?.cancel()
        handsFreeJob = scope.launch {
            delay(delayMs)
            val s = _state.value
            if (MyControlAccessibilityService.emergencyStopped.get() ||
                s.sensitiveAppActive ||
                s.isEnrollingVoice ||
                (s.isAppLocked && isUiInForeground) ||
                s.pendingConfirmation != null ||
                pendingStepQueue.isNotEmpty() ||
                stepQueueJob?.isActive == true ||
                !s.micPermissionGranted ||
                !(isUiInForeground || s.isOverlayRunning) ||
                s.isListening ||
                s.isProcessing ||
                s.isSpeaking
            ) {
                return@launch
            }
            if (s.wakeWordAlwaysOn) {
                if (!wakeWordFallbackToDirectAudio) {
                    val hasVoiceLock = s.voiceLockEnabled && s.voiceProfiles.any { it.enabled }
                    wakeWordManager.startStandby(s.selectedLocale.tag, forceImmediate = hasVoiceLock)
                } else {
                    startVoiceListening(isAutoRetry = true)
                }
            } else if (s.handsFreeMode) {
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
            audioFocusExecutor.execute {
                runCatching {
                    activeAudioFocusRequest?.let { oldReq ->
                        audioManager?.abandonAudioFocusRequest(oldReq)
                    }
                    activeAudioFocusRequest = null
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                    val req = AudioFocusRequest.Builder(focusGain)
                        .setAudioAttributes(attrs)
                        .setAcceptsDelayedFocusGain(false)
                        .build()
                    audioManager?.requestAudioFocus(req)
                    activeAudioFocusRequest = req
                }
            }
        }
    }

    private fun abandonAudioFocus() {
        runCatching {
            audioFocusExecutor.execute {
                runCatching {
                    activeAudioFocusRequest?.let { req ->
                        audioManager?.abandonAudioFocusRequest(req)
                    }
                    activeAudioFocusRequest = null
                }
            }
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

    @Suppress("UNUSED_PARAMETER")
    private fun playFeedbackTone(toneType: Int, durationMs: Int, volume: Int = 45) {
        // Disabled in v10.0.1 to prevent native ToneGenerator/AudioFlinger contention with AudioRecord.
    }

    /**
     * Soft single-command cancel: stops ONLY the currently listening, processing, speaking,
     * queued steps, or pending command. Keeps Screen Cast, Auto-Listen, Wake-Word, Orb, and flashlight ON.
     */
    fun cancelCurrentCommand() {
        listenStartJob?.cancel()
        listenStartJob = null
        activeCommandJob?.cancel()
        activeCommandJob = null
        ttsFallbackJob?.cancel()
        ttsFallbackJob = null
        speakingIndicatorJob?.cancel()
        speakingIndicatorJob = null
        handsFreeJob?.cancel()
        handsFreeJob = null
        pendingAutoListenUtteranceId = null
        _voiceRms.value = 0f
        _state.value.activeTaskPlan?.takeIf { it.isActive }?.let { active ->
            val cancelled = TaskPlanFormatter.markCancelled(active, "Command canceled", System.currentTimeMillis())
            _state.update { it.copy(activeTaskPlan = cancelled) }
            archiveFinishedTask(cancelled)
        }
        clearStepQueue()

        geminiClient.cancelAll()
        directAudioRecorder.cancel()
        speechManager.cancel()
        ttsManager.stop()
        abandonAudioFocus()
        releaseWakeLock()

        appendLog(LogLevel.INFO, "Command canceled by user (Jarvis remains Ready).")
        _state.update { s ->
            s.copy(
                isListening = false,
                isHearingSpeech = false,
                isAutoListenQuietCycle = false,
                isProcessing = false,
                processingStage = JarvisProcessingStage.NONE,
                isSpeaking = false,
                voiceRmsLevel = 0f,
                partialTranscript = "",
                activeNoteDictationId = null,
                pendingConfirmation = null,
                lastOverlayError = "",
                latestActionSummary = "Canceled",
                pipeline = s.pipeline.copy(
                    recognizedSpeech = "Command canceled — Ready",
                    speechStatus = PipelineStageStatus.WARNING,
                    apiStatus = "Canceled by user",
                    apiStageStatus = PipelineStageStatus.WARNING,
                    executionResult = "Stopped current command only",
                    executionStatus = PipelineStageStatus.WARNING
                )
            )
        }
        if (_state.value.handsFreeMode || _state.value.wakeWordAlwaysOn) {
            resumeStandbyOrAutoListen(1000L)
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
        _voiceRms.value = 0f
        consecutiveEmptyAutoListenCount = 0
        consecutiveAutoErrorCount = 0
        wakeWordFallbackToDirectAudio = false
        wakeWordManager.pause()
        _state.value.activeTaskPlan?.takeIf { it.isActive }?.let { active ->
            val cancelled = TaskPlanFormatter.markCancelled(active, "Emergency Stop", System.currentTimeMillis())
            _state.update { it.copy(activeTaskPlan = cancelled) }
            archiveFinishedTask(cancelled)
        }
        clearStepQueue()
        prefs.setHandsFreeModeEnabled(false)
        prefs.setWakeWordAlwaysOn(false)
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
        val recStopped = ScreenRecordService.isRecording.value
        if (recStopped) {
            ScreenRecordService.requestStop(appContext)
        }

        val summary = buildString {
            append("EMERGENCY STOP triggered: canceled voice, Wake-Word, Screen Cast, Auto-Listen, AI requests, TTS, pending steps")
            if (recStopped) append(", stopped screen recording")
            if (torchOff) append(", and turned flashlight OFF")
            append(".")
        }

        appendLog(LogLevel.KILL, summary)
        _state.update { state ->
            state.copy(
                isListening = false,
                isHearingSpeech = false,
                isAutoListenQuietCycle = false,
                isProcessing = false,
                processingStage = JarvisProcessingStage.NONE,
                isSpeaking = false,
                handsFreeMode = false,
                wakeWordAlwaysOn = false,
                isWakeWordStandbyActive = false,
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
        prefs.clearChatHistory()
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
        prefs.saveAppleNotes(emptyList())
        _state.update { it.copy(appleNotes = emptyList(), savedNotesCount = 0) }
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
        appendLog(LogLevel.INFO, "Cleared unlocked custom instructions (${updated.size} locked rules preserved).")
    }

    // --- v10.0.6 Advanced Rules, Voice Meta-Commands, Multi-Screen Tap Training & Orb Chat ---
    fun addAdvancedCustomInstruction(
        text: String,
        category: com.jarvislite.app.model.InstructionCategory = com.jarvislite.app.model.InstructionCategory.BEHAVIOR,
        triggerPhrase: String = "",
        actionDirective: String = "",
        priority: Int = 1
    ) {
        val updated = prefs.addAdvancedCustomInstruction(
            text = text,
            category = category,
            triggerPhrase = triggerPhrase,
            actionDirective = actionDirective,
            priority = priority
        )
        _state.update { it.copy(customInstructions = updated) }
        appendLog(LogLevel.INFO, "Saved advanced instruction (${updated.size} total).")
    }

    fun updateAdvancedCustomInstruction(
        id: String,
        newText: String,
        category: com.jarvislite.app.model.InstructionCategory? = null,
        triggerPhrase: String? = null,
        actionDirective: String? = null,
        priority: Int? = null
    ) {
        val updated = prefs.updateAdvancedCustomInstruction(
            id = id,
            newText = newText,
            category = category,
            triggerPhrase = triggerPhrase,
            actionDirective = actionDirective,
            priority = priority
        )
        _state.update { it.copy(customInstructions = updated) }
        appendLog(LogLevel.INFO, "Updated advanced instruction.")
    }

    fun testCustomInstruction(item: CustomInstructionItem) {
        val compiled = com.jarvislite.app.ai.AdvancedInstructionEngine.compileRule(item)
        when {
            compiled.trigger.isNotBlank() && compiled.directive.isNotBlank() -> {
                processUserCommand(compiled.trigger, allowLocalFastPath = true, forceTaskTracker = false)
            }
            compiled.category == com.jarvislite.app.model.InstructionCategory.BLOCK_GUARD && compiled.blockedTarget.isNotBlank() -> {
                processUserCommand("open ${compiled.blockedTarget}", allowLocalFastPath = true, forceTaskTracker = false)
            }
            else -> {
                val sample = com.jarvislite.app.ai.AdvancedInstructionEngine.enforceReplyRules(
                    reply = "Ji Boss, aapka instruction '${item.text.take(40)}' active hai! 🚀",
                    instructions = listOf(item.copy(enabled = true)),
                    enabled = true
                )
                _state.update {
                    it.copy(
                        latestAssistantReply = sample,
                        latestReplyId = nextReplyId(),
                        lastTriggeredRuleBanner = "✓ Tested: ${item.text.take(36)}"
                    )
                }
                speakReply(sample, autoFollowUp = false)
            }
        }
    }

    private fun handleVoiceMetaCommand(meta: com.jarvislite.app.voice.VoiceMetaCommand) {
        when (meta) {
            com.jarvislite.app.voice.VoiceMetaCommand.CancelOrStop -> {
                cancelCurrentCommand()
                speakReply("Ji Sir, rok diya.", autoFollowUp = false)
            }
            com.jarvislite.app.voice.VoiceMetaCommand.RepeatLastCommand -> {
                val last = lastExecutedVoiceCommand.trim()
                if (last.isNotEmpty()) {
                    appendLog(LogLevel.INFO, "Voice Repeat -> '$last'")
                    processUserCommand(last, allowLocalFastPath = true, forceTaskTracker = false)
                } else {
                    speakReply("Abhi koi pichhli command saved nahi hai, Boss.", autoFollowUp = false)
                }
            }
            is com.jarvislite.app.voice.VoiceMetaCommand.SaveVoiceInstruction -> {
                addAdvancedCustomInstruction(meta.ruleText)
                val msg = "Instruction save kar diya, Boss: ${meta.ruleText.take(60)}"
                _state.update {
                    it.copy(
                        isProcessing = false,
                        processingStage = JarvisProcessingStage.NONE,
                        latestAssistantReply = msg,
                        latestReplyId = nextReplyId(),
                        lastTriggeredRuleBanner = "✓ Rule Saved by Voice"
                    )
                }
                speakReply("Instruction save kar diya, Boss.", autoFollowUp = false)
            }
            is com.jarvislite.app.voice.VoiceMetaCommand.StartTapTraining -> {
                val trigger = meta.triggerHint.ifBlank { "My Tap Command" }
                startTapTrainingRecording(name = trigger, voiceTrigger = trigger)
                speakReply("Tap Training shuru hai! Ab 4-5 screens par tap karke Orb par Save dabayein.", autoFollowUp = false)
            }
            is com.jarvislite.app.voice.VoiceMetaCommand.SetReplyDepth -> {
                setChatReplyMode(meta.mode)
                val label = when (meta.mode) {
                    com.jarvislite.app.model.ChatReplyMode.DETAILED -> "Detailed long chat"
                    com.jarvislite.app.model.ChatReplyMode.SHORT -> "Short reply"
                    com.jarvislite.app.model.ChatReplyMode.AUTO -> "Auto Gemini"
                }
                speakReply("$label mode active hai, Sir.", autoFollowUp = false)
            }
            is com.jarvislite.app.voice.VoiceMetaCommand.AskScreenCommand -> {
                askAboutLiveScreen(meta.question, useGoogleSearch = true, speakSummary = true)
            }
        }
    }

    private fun handleAdvancedInstructionMatch(
        command: String,
        match: com.jarvislite.app.ai.InstructionMatchResult
    ): Boolean {
        return when (match) {
            is com.jarvislite.app.ai.InstructionMatchResult.BlockCommand -> {
                val updated = prefs.incrementCustomInstructionHit(match.rule.id)
                val msg = com.jarvislite.app.ai.AdvancedInstructionEngine.enforceReplyRules(
                    match.reason, updated, _state.value.customInstructionsEnabled
                )
                val turn = ChatTurn(
                    userText = command,
                    assistantReply = msg,
                    actionSummary = "Rule Guard",
                    timestamp = shortTimeFormatter.format(Date()),
                    isTaskOrAction = false,
                    modelUsed = "Rule Engine"
                )
                _state.update { s ->
                    val hist = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
                    prefs.saveChatHistory(hist)
                    s.copy(
                        isProcessing = false,
                        processingStage = JarvisProcessingStage.NONE,
                        customInstructions = updated,
                        lastTriggeredRuleBanner = "🚫 Guard: ${match.rule.text.take(36)}",
                        chatHistory = hist,
                        latestAssistantReply = msg,
                        latestReplyId = nextReplyId(),
                        latestActionSummary = "Blocked by Rule"
                    )
                }
                appendLog(LogLevel.SAFETY, "Blocked by user rule '${match.rule.text}': $command")
                speakReply(msg, autoFollowUp = false)
                true
            }
            is com.jarvislite.app.ai.InstructionMatchResult.DirectReply -> {
                val updated = prefs.incrementCustomInstructionHit(match.rule.id)
                val reply = com.jarvislite.app.ai.AdvancedInstructionEngine.enforceReplyRules(
                    match.replyText, updated, _state.value.customInstructionsEnabled
                )
                val turn = ChatTurn(
                    userText = command,
                    assistantReply = reply,
                    actionSummary = "⚡ Trigger Rule",
                    timestamp = shortTimeFormatter.format(Date()),
                    isTaskOrAction = false,
                    modelUsed = "Rule Engine"
                )
                _state.update { s ->
                    val hist = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
                    prefs.saveChatHistory(hist)
                    s.copy(
                        isProcessing = false,
                        processingStage = JarvisProcessingStage.NONE,
                        customInstructions = updated,
                        lastTriggeredRuleBanner = "⚡ Rule: ${match.rule.text.take(36)}",
                        chatHistory = hist,
                        latestAssistantReply = reply,
                        latestReplyId = nextReplyId(),
                        latestActionSummary = "Rule Reply"
                    )
                }
                appendLog(LogLevel.INFO, "Direct reply rule fired: '${match.rule.text}'")
                speakReply(reply, autoFollowUp = false)
                true
            }
            is com.jarvislite.app.ai.InstructionMatchResult.RewriteToCommand -> {
                val updated = prefs.incrementCustomInstructionHit(match.rule.id)
                _state.update {
                    it.copy(
                        customInstructions = updated,
                        lastTriggeredRuleBanner = "⚡ Rule: ${match.rule.text.take(36)}"
                    )
                }
                appendLog(LogLevel.INFO, "Rule rewrite: '$command' -> '${match.rewrittenCommand}'")
                processUserCommand(
                    command = match.rewrittenCommand,
                    allowLocalFastPath = true,
                    forceTaskTracker = match.runAsTask,
                    skipTriggerRuleRecursion = true
                )
                true
            }
            com.jarvislite.app.ai.InstructionMatchResult.NoDirectMatch -> false
        }
    }

    fun startTapTrainingRecording(
        name: String,
        voiceTrigger: String,
        startPackageName: String = "",
        startAppLabel: String = ""
    ) {
        val cleanPkg = startPackageName.trim()
        if (cleanPkg.isNotBlank() && !com.jarvislite.app.model.TapTrainingMatcher.isSafeToRecordPackage(cleanPkg, appContext.packageName)) {
            appendLog(LogLevel.SAFETY, "Tap training blocked on sensitive package: $cleanPkg")
            speakReply("Banking ya sensitive app par tap training allowed nahi hai, Sir.", autoFollowUp = false)
            return
        }
        val cleanTrig = voiceTrigger.trim().ifBlank { name.trim() }.ifBlank { "Trained Tap" }
        val cleanName = name.trim().ifBlank { cleanTrig }
        MyControlAccessibilityService.isTapRecordingActive = true
        _state.update {
            it.copy(
                tapTrainingSession = com.jarvislite.app.model.TapTrainingSessionState(
                    isRecording = true,
                    macroName = cleanName,
                    voiceTrigger = cleanTrig,
                    startPackageName = cleanPkg,
                    startAppLabel = startAppLabel.trim(),
                    recordedSteps = emptyList(),
                    lastStepTimestampMs = System.currentTimeMillis(),
                    statusMessage = "Recording ON — 4-5 screens par tap karein!"
                )
            )
        }
        appendLog(LogLevel.INFO, "Tap training started: '$cleanName' (trigger='$cleanTrig')")
    }

    fun onRecordedTapCaptured(step: com.jarvislite.app.model.TrainedTapStep) {
        val now = System.currentTimeMillis()
        _state.update { s ->
            val cur = s.tapTrainingSession
            if (!cur.isRecording) return@update s
            if (cur.recordedSteps.size >= com.jarvislite.app.model.TapTrainingMatcher.MAX_STEPS_PER_MACRO) return@update s
            val gapMs = if (cur.recordedSteps.isEmpty() || cur.lastStepTimestampMs <= 0L) {
                1400L
            } else {
                (now - cur.lastStepTimestampMs).coerceIn(700L, 4000L)
            }
            val updatedSteps = cur.recordedSteps.toMutableList()
            if (updatedSteps.isNotEmpty()) {
                val lastIdx = updatedSteps.lastIndex
                updatedSteps[lastIdx] = updatedSteps[lastIdx].copy(delayAfterMs = gapMs)
            }
            val newStep = step.copy(index = updatedSteps.size, delayAfterMs = 1400L)
            updatedSteps.add(newStep)
            val resolvedStartPkg = cur.startPackageName.ifBlank { step.packageName }
            val resolvedStartLabel = cur.startAppLabel.ifBlank { step.appLabel }
            s.copy(
                tapTrainingSession = cur.copy(
                    startPackageName = resolvedStartPkg,
                    startAppLabel = resolvedStartLabel,
                    recordedSteps = updatedSteps,
                    lastStepTimestampMs = now,
                    statusMessage = "Captured ${updatedSteps.size}: ${newStep.displayLabel}"
                )
            )
        }
    }

    fun addManualTapTrainingStep(
        actionKind: String,
        xNorm: Int = 500,
        yNorm: Int = 500,
        label: String = "",
        inputText: String = ""
    ) {
        val kind = actionKind.lowercase().trim()
        val now = System.currentTimeMillis()
        val capturedFromA11y = if (kind == "tap" || kind == "long_press") {
            MyControlAccessibilityService.instance?.capturePointAtNormalized(xNorm, yNorm, kind)
        } else {
            null
        }
        val step = capturedFromA11y ?: com.jarvislite.app.model.TrainedTapStep(
            index = 0,
            packageName = _state.value.tapTrainingSession.startPackageName,
            appLabel = _state.value.tapTrainingSession.startAppLabel,
            nodeText = label.trim().take(60),
            xNorm = xNorm.coerceIn(0, 1000),
            yNorm = yNorm.coerceIn(0, 1000),
            actionKind = kind,
            inputText = inputText.trim().take(120),
            delayAfterMs = 1400L
        )
        _state.update { s ->
            val cur = s.tapTrainingSession
            val list = cur.recordedSteps
            if (list.size >= com.jarvislite.app.model.TapTrainingMatcher.MAX_STEPS_PER_MACRO) return@update s
            val newStep = step.copy(index = list.size)
            s.copy(
                tapTrainingSession = cur.copy(
                    recordedSteps = list + newStep,
                    lastStepTimestampMs = now,
                    statusMessage = "Added ${list.size + 1}: ${newStep.displayLabel}"
                )
            )
        }
    }

    fun undoLastRecordedTapStep() {
        _state.update { s ->
            val cur = s.tapTrainingSession
            if (cur.recordedSteps.isEmpty()) return@update s
            val trimmed = cur.recordedSteps.dropLast(1)
            s.copy(
                tapTrainingSession = cur.copy(
                    recordedSteps = trimmed,
                    statusMessage = if (trimmed.isEmpty()) "Steps cleared" else "${trimmed.size} steps left"
                )
            )
        }
    }

    fun removeRecordedTapStepAt(index: Int) {
        _state.update { s ->
            val cur = s.tapTrainingSession
            if (index !in cur.recordedSteps.indices) return@update s
            val trimmed = cur.recordedSteps.filterIndexed { i, _ -> i != index }
                .mapIndexed { i, st -> st.copy(index = i) }
            s.copy(tapTrainingSession = cur.copy(recordedSteps = trimmed))
        }
    }

    fun updateRecordedTapStepDelay(index: Int, delayMs: Long) {
        _state.update { s ->
            val cur = s.tapTrainingSession
            if (index !in cur.recordedSteps.indices) return@update s
            val updated = cur.recordedSteps.mapIndexed { i, st ->
                if (i == index) st.copy(delayAfterMs = delayMs.coerceIn(500L, 4500L)) else st
            }
            s.copy(tapTrainingSession = cur.copy(recordedSteps = updated))
        }
    }

    fun stopTapTrainingRecordingAndSave(): Pair<Boolean, String> {
        MyControlAccessibilityService.isTapRecordingActive = false
        val session = _state.value.tapTrainingSession
        if (session.recordedSteps.isEmpty()) {
            _state.update { it.copy(tapTrainingSession = com.jarvislite.app.model.TapTrainingSessionState()) }
            return false to "Koi tap step record nahi hua."
        }
        val trig = session.voiceTrigger.trim().ifBlank { session.macroName.trim() }.ifBlank { "Custom Tap Macro" }
        val macro = com.jarvislite.app.model.TrainedTapMacro(
            id = "tap_${System.currentTimeMillis()}",
            name = session.macroName.trim().ifBlank { trig },
            voiceTrigger = trig,
            startPackageName = session.startPackageName,
            startAppLabel = session.startAppLabel,
            steps = session.recordedSteps.mapIndexed { i, st -> st.copy(index = i) },
            enabled = true,
            createdAtMs = System.currentTimeMillis(),
            useCount = 0
        )
        val saved = prefs.upsertTrainedTapMacro(macro)
        _state.update {
            it.copy(
                trainedTapMacros = saved,
                tapTrainingSession = com.jarvislite.app.model.TapTrainingSessionState(),
                latestAssistantReply = "Trained '${macro.name}' (${macro.steps.size} steps)! Ab bas bolen: \"${macro.voiceTrigger}\"",
                latestReplyId = nextReplyId()
            )
        }
        appendLog(LogLevel.INFO, "Saved Trained Tap Macro '${macro.name}' (${macro.steps.size} steps, trigger='${macro.voiceTrigger}')")
        speakReply("${macro.name} train ho gaya! Ab voice se bol kar chalayein.", autoFollowUp = false)
        return true to "Saved '${macro.name}' (${macro.steps.size} steps)!"
    }

    fun cancelTapTrainingRecording() {
        MyControlAccessibilityService.isTapRecordingActive = false
        _state.update { it.copy(tapTrainingSession = com.jarvislite.app.model.TapTrainingSessionState()) }
        appendLog(LogLevel.INFO, "Tap training cancelled.")
    }

    fun runTrainedTapMacro(macroId: String) {
        val macro = _state.value.trainedTapMacros.firstOrNull { it.id == macroId } ?: return
        if (!macro.enabled || macro.steps.isEmpty()) return
        MyControlAccessibilityService.emergencyStopped.set(false)
        val updatedMacros = prefs.incrementTrainedTapMacroUse(macro.id)
        _state.update { it.copy(trainedTapMacros = updatedMacros) }
        val action = com.jarvislite.app.model.TapTrainingMatcher.toExecutableAssistantAction(
            macro = macro,
            localeTag = _state.value.selectedLocale.tag
        )
        appendLog(LogLevel.INFO, "Executing Trained Tap Macro '${macro.name}' (${action.steps.size} steps).")
        dispatchActionOrQueue(macro.voiceTrigger, action, fromGemini = false, forceTaskTracker = true)
    }

    fun toggleTrainedTapMacro(macroId: String) {
        val cur = _state.value.trainedTapMacros.firstOrNull { it.id == macroId } ?: return
        val updated = prefs.upsertTrainedTapMacro(cur.copy(enabled = !cur.enabled))
        _state.update { it.copy(trainedTapMacros = updated) }
    }

    fun deleteTrainedTapMacro(macroId: String) {
        val updated = prefs.removeTrainedTapMacro(macroId)
        _state.update { it.copy(trainedTapMacros = updated) }
        appendLog(LogLevel.INFO, "Deleted Trained Tap Macro $macroId")
    }

    fun updateTrainedTapMacro(macro: com.jarvislite.app.model.TrainedTapMacro) {
        val updated = prefs.upsertTrainedTapMacro(macro)
        _state.update { it.copy(trainedTapMacros = updated) }
    }

    fun setOrbChatExpanded(expanded: Boolean) {
        _state.update { it.copy(orbChatExpanded = expanded) }
    }

    // --- v9.7 Personal Linked Apps ---
    fun loadInstalledAppsForLinking() {
        if (_state.value.isLoadingInstalledApps) return
        _state.update { it.copy(isLoadingInstalledApps = true) }
        scope.launch {
            val linkedPkgs = _state.value.linkedApps.map { it.packageName }.toSet()
            val candidates = withContext(Dispatchers.IO) {
                actionExecutor.listInstalledLauncherApps(linkedPkgs)
            }
            _state.update {
                it.copy(
                    installedAppCandidates = candidates,
                    isLoadingInstalledApps = false
                )
            }
        }
    }

    private fun syncPassiveCachePackages(apps: List<LinkedAppItem>) {
        MyControlAccessibilityService.passiveCachePackages = apps
            .filter { it.enabled && it.autoCacheOnVisit && !it.isWebSource && LinkedAppMatcher.isLinkablePackage(it.packageName, it.appName) }
            .map { it.packageName }
            .toSet()
    }

    fun clearLinkedAppVaultData(packageName: String) {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isEmpty()) return
        com.jarvislite.app.linked.LinkedAppDataVault.clearPackage(cleanPkg)
        _state.update {
            it.copy(
                linkedAppVaultSummaries = com.jarvislite.app.linked.LinkedAppDataVault.buildVaultSummaries(it.linkedApps)
            )
        }
        appendLog(LogLevel.INFO, "Cleared cached vault data for $cleanPkg")
    }

    fun linkPersonalApp(
        packageName: String,
        appName: String,
        alias: String,
        allowReadInfo: Boolean,
        allowControl: Boolean,
        usageNotes: String,
        pinnedToOrb: Boolean,
        syncNotifications: Boolean = true,
        autoCacheOnVisit: Boolean = true,
        dataEndpointUrl: String = "",
        dataEndpointHeader: String = ""
    ): Pair<Boolean, String> {
        val cleanPkg = packageName.trim()
        val cleanName = appName.trim().ifBlank { cleanPkg }
        if (!LinkedAppMatcher.isLinkablePackage(cleanPkg, cleanName, appContext.packageName)) {
            val msg = "Banking/UPI ya sensitive app safety shield ke karan link nahi kiya ja sakta."
            appendLog(LogLevel.SAFETY, "Rejected linking sensitive app: $cleanName ($cleanPkg)")
            return false to msg
        }
        val cleanUrl = LinkedAppMatcher.sanitizeEndpointUrl(dataEndpointUrl)
        if (cleanUrl.isNotBlank() && !com.jarvislite.app.model.LinkedAppDataVaultHelper.isSafeDataEndpointUrl(cleanUrl)) {
            return false to "Sirf safe public HTTPS data URL allow hai."
        }
        val item = LinkedAppItem(
            packageName = cleanPkg,
            appName = cleanName,
            alias = LinkedAppMatcher.sanitizeAlias(alias),
            allowReadInfo = allowReadInfo,
            allowControl = allowControl,
            usageNotes = LinkedAppMatcher.sanitizeNotes(usageNotes),
            pinnedToOrb = pinnedToOrb,
            enabled = true,
            linkedAtMs = System.currentTimeMillis(),
            syncNotifications = syncNotifications,
            autoCacheOnVisit = autoCacheOnVisit,
            dataEndpointUrl = cleanUrl,
            dataEndpointHeader = LinkedAppMatcher.sanitizeEndpointHeader(dataEndpointHeader)
        )
        val updated = prefs.upsertLinkedApp(item)
        syncPassiveCachePackages(updated)
        val summaries = com.jarvislite.app.linked.LinkedAppDataVault.buildVaultSummaries(updated)
        val updatedCandidates = _state.value.installedAppCandidates.map { c ->
            if (c.packageName.equals(cleanPkg, ignoreCase = true)) c.copy(isAlreadyLinked = true) else c
        }.sortedWith(
            compareBy<com.jarvislite.app.model.InstalledAppCandidate> { it.isBlockedSensitive }
                .thenByDescending { it.isAlreadyLinked }
                .thenBy { it.appName.lowercase() }
        )
        _state.update {
            it.copy(
                linkedApps = updated,
                linkedAppVaultSummaries = summaries,
                installedAppCandidates = updatedCandidates
            )
        }
        appendLog(LogLevel.INFO, "Linked personal app: ${item.displayLabel} ($cleanPkg)")
        return true to "${item.displayLabel} linked successfully."
    }

    fun linkWebDataSource(
        name: String,
        alias: String,
        endpointUrl: String,
        endpointHeader: String,
        usageNotes: String,
        pinnedToOrb: Boolean
    ): Pair<Boolean, String> {
        val cleanName = name.trim().take(36)
        val cleanUrl = LinkedAppMatcher.sanitizeEndpointUrl(endpointUrl)
        if (cleanName.isEmpty()) return false to "Source name zaroori hai."
        if (!com.jarvislite.app.model.LinkedAppDataVaultHelper.isSafeDataEndpointUrl(cleanUrl)) {
            return false to "Sirf safe public HTTPS URL allow hai (no localhost/payment sites)."
        }
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "source_${System.currentTimeMillis() % 10000}" }
        val pkgId = "web:$slug"
        if (!LinkedAppMatcher.isLinkablePackage(pkgId, cleanName, appContext.packageName)) {
            return false to "Sensitive/banking source link nahi kiya ja sakta."
        }
        return linkPersonalApp(
            packageName = pkgId,
            appName = cleanName,
            alias = alias,
            allowReadInfo = true,
            allowControl = false,
            usageNotes = usageNotes,
            pinnedToOrb = pinnedToOrb,
            syncNotifications = false,
            autoCacheOnVisit = false,
            dataEndpointUrl = cleanUrl,
            dataEndpointHeader = endpointHeader
        )
    }

    fun updateLinkedApp(item: LinkedAppItem) {
        val cleanUrl = LinkedAppMatcher.sanitizeEndpointUrl(item.dataEndpointUrl)
        val sanitized = if (cleanUrl.isNotBlank() && !com.jarvislite.app.model.LinkedAppDataVaultHelper.isSafeDataEndpointUrl(cleanUrl)) {
            item.copy(dataEndpointUrl = "")
        } else {
            item.copy(dataEndpointUrl = cleanUrl)
        }
        val updated = prefs.upsertLinkedApp(sanitized)
        syncPassiveCachePackages(updated)
        val summaries = com.jarvislite.app.linked.LinkedAppDataVault.buildVaultSummaries(updated)
        _state.update { it.copy(linkedApps = updated, linkedAppVaultSummaries = summaries) }
        appendLog(LogLevel.INFO, "Updated linked app settings: ${sanitized.displayLabel}")
    }

    fun unlinkPersonalApp(packageName: String) {
        val cleanPkg = packageName.trim()
        val updated = prefs.removeLinkedApp(cleanPkg)
        syncPassiveCachePackages(updated)
        com.jarvislite.app.linked.LinkedAppDataVault.clearPackage(cleanPkg)
        val summaries = com.jarvislite.app.linked.LinkedAppDataVault.buildVaultSummaries(updated)
        val updatedCandidates = _state.value.installedAppCandidates.map { c ->
            if (c.packageName.equals(cleanPkg, ignoreCase = true)) c.copy(isAlreadyLinked = false) else c
        }.sortedWith(
            compareBy<com.jarvislite.app.model.InstalledAppCandidate> { it.isBlockedSensitive }
                .thenByDescending { it.isAlreadyLinked }
                .thenBy { it.appName.lowercase() }
        )
        _state.update {
            it.copy(
                linkedApps = updated,
                linkedAppVaultSummaries = summaries,
                installedAppCandidates = updatedCandidates
            )
        }
        appendLog(LogLevel.INFO, "Unlinked app: $cleanPkg")
    }

    fun openLinkedApp(packageName: String) {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isEmpty() || cleanPkg.startsWith("web:", ignoreCase = true)) return
        MyControlAccessibilityService.emergencyStopped.set(false)
        val app = _state.value.linkedApps.firstOrNull { it.packageName.equals(cleanPkg, ignoreCase = true) }
        val openAction = AssistantAction(
            action = ActionType.OPEN_APP,
            rawActionName = "open_app",
            target = "pkg:$cleanPkg",
            spokenReply = "Opening ${app?.displayLabel ?: cleanPkg}.",
            rawJson = """{"action":"open_app","target":"pkg:$cleanPkg"}"""
        )
        evaluateAndDispatch("Open ${app?.displayLabel ?: cleanPkg}", openAction, fromGemini = false)
    }

    fun readLinkedAppInfo(packageName: String) {
        val app = _state.value.linkedApps.firstOrNull {
            it.enabled && it.packageName.equals(packageName.trim(), ignoreCase = true)
        } ?: return
        if (!app.allowReadInfo) {
            appendLog(LogLevel.SAFETY, "Read Info is disabled for ${app.displayLabel}.")
            speakReply("माफ़ कीजिए सर, ${app.displayLabel} के लिए Read Info बंद है।", autoFollowUp = false)
            return
        }
        // Always try ZERO-OPEN background voice vault first!
        answerLinkedAppWithoutOpening(app, "${app.displayLabel} ka latest data, messages aur updates batao")
    }

    /**
     * Answers voice/text questions about a linked personal app STRICTLY WITHOUT opening it,
     * combining live HTTPS API endpoint, sanitized notification history, and passive screen cache.
     * Falls back cleanly to a 3-step auto-return Quick Peek only if zero background data exists.
     */
    fun answerLinkedAppWithoutOpening(app: LinkedAppItem, question: String) {
        if (!app.allowReadInfo) {
            val deny = "माफ़ कीजिए सर, ${app.displayLabel} के लिए Read Info बंद है।"
            speakReply(deny, autoFollowUp = false)
            return
        }
        val cleanQ = question.trim().ifBlank { "${app.displayLabel} ka latest update batao" }
        _state.update {
            it.copy(
                isProcessing = true,
                processingStage = JarvisProcessingStage.AI_THINKING,
                isAnalyzingScreenInsight = true
            )
        }
        activeCommandJob = scope.launch(Dispatchers.IO) {
            val nowMs = System.currentTimeMillis()
            if (app.syncNotifications && !app.isWebSource) {
                com.jarvislite.app.linked.JarvisNotificationListenerService.instance?.refreshActiveNotificationsNow()
            }
            val endpointRes = if (app.dataEndpointUrl.isNotBlank()) {
                com.jarvislite.app.linked.LinkedAppDataVault.fetchLiveEndpointText(
                    url = app.dataEndpointUrl,
                    rawHeader = app.dataEndpointHeader
                )
            } else {
                null
            }
            val endpointText = endpointRes?.getOrNull()
            if (endpointRes != null && endpointRes.isFailure) {
                appendLog(LogLevel.ERROR, "Linked API fetch failed for ${app.displayLabel}: ${endpointRes.exceptionOrNull()?.message}")
            }
            val notifs = if (app.syncNotifications && !app.isWebSource) {
                com.jarvislite.app.linked.LinkedAppDataVault.getNotifications(app.packageName)
            } else {
                emptyList()
            }
            val cache = if (app.autoCacheOnVisit && !app.isWebSource) {
                com.jarvislite.app.linked.LinkedAppDataVault.getScreenCache(app.packageName)
            } else {
                null
            }
            val hasAnyData = !endpointText.isNullOrBlank() || notifs.isNotEmpty() || (cache != null && cache.summaryText.isNotBlank())

            if (!hasAnyData) {
                _state.update { it.copy(isProcessing = false, processingStage = JarvisProcessingStage.NONE, isAnalyzingScreenInsight = false) }
                if (!app.isWebSource && app.allowControl && MyControlAccessibilityService.isConnected.value) {
                    val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
                    val openStep = PlannedStep(
                        action = ActionType.OPEN_APP,
                        rawActionName = "open_app",
                        target = "pkg:${app.packageName}",
                        spokenReply = "",
                        delayAfterMs = 2600L,
                        title = if (isHi) "${app.displayLabel} खोलो" else "Open ${app.displayLabel}"
                    )
                    val readStep = PlannedStep(
                        action = ActionType.SCREEN_ACTION,
                        rawActionName = "screen_action",
                        target = "read_screen:$cleanQ",
                        spokenReply = "",
                        delayAfterMs = 900L,
                        title = if (isHi) "डेटा पढ़ो" else "Read data"
                    )
                    val backStep = PlannedStep(
                        action = ActionType.SCREEN_ACTION,
                        rawActionName = "screen_action",
                        target = "go_back",
                        spokenReply = "",
                        delayAfterMs = 0L,
                        title = if (isHi) "वापस आओ" else "Return"
                    )
                    val quickPeek = AssistantAction(
                        action = openStep.action,
                        rawActionName = openStep.rawActionName,
                        target = openStep.target,
                        spokenReply = if (isHi) "बैकग्राउंड डेटा अभी खाली है सर, झटपट देखकर वापस आ रही हूँ।" else "No cached data yet, Sir. Taking a quick peek and returning.",
                        rawJson = """{"task_title":"${app.displayLabel} Quick Peek","steps":3}""",
                        steps = listOf(openStep, readStep, backStep),
                        taskTitle = "${app.displayLabel} Quick Peek"
                    )
                    launch(Dispatchers.Main) {
                        dispatchActionOrQueue(cleanQ, quickPeek, fromGemini = false, forceTaskTracker = true)
                    }
                } else {
                    val hint = if (app.isWebSource) {
                        "बॉस, ${app.displayLabel} के Live API URL से डेटा नहीं मिल सका। कृपया URL जांच लें।"
                    } else {
                        "सर, ${app.displayLabel} का कोई बैकग्राउंड डेटा अभी नहीं मिला। Personal Linked Apps में Notification Access चालू करें या Live HTTPS URL जोड़ें।"
                    }
                    _state.update {
                        it.copy(
                            latestAssistantReply = hint,
                            latestReplyId = nextReplyId(),
                            latestActionSummary = "No Cached Data"
                        )
                    }
                    speakReply(hint, autoFollowUp = false)
                }
                return@launch
            }

            val bgContext = com.jarvislite.app.model.LinkedAppDataVaultHelper.formatBackgroundContextForPrompt(
                app = app,
                notifications = notifs,
                screenCache = cache,
                endpointText = endpointText,
                nowMs = nowMs
            )
            val apiKey = prefs.getApiKey()
            val localeTag = _state.value.selectedLocale.tag
            val honorific = nextDynamicHonorific() ?: "Sir"
            val answerText = if (apiKey.isNotEmpty()) {
                val prompt = "User asked about linked personal app '${app.displayLabel}' WITHOUT opening it: '$cleanQ'. " +
                    "Use ONLY the provided background vault data (notifications, passive screen cache, or live HTTPS API). " +
                    "Clearly mention how fresh the data is if relevant. Reply concisely in poised feminine J.A.R.V.I.S. tone ($localeTag), addressing user as '$honorific'. " +
                    "Never expose OTPs, card numbers, CVVs, or PINs."
                val res = geminiClient.analyzeVisualWithGrounding(
                    apiKey = apiKey,
                    model = resolveActiveModelForRequest(),
                    imageJpeg = null,
                    prompt = prompt,
                    localeTag = localeTag,
                    useGoogleSearch = false,
                    screenContextText = bgContext,
                    customInstructionsBlock = activeCustomInstructionsBlock(),
                    customInstructionsReminder = activeCustomInstructionsReminder(honorific)
                )
                res.getOrNull()?.answerText?.trim().takeIf { !it.isNullOrBlank() } ?: buildOfflineVaultFallback(app, notifs, cache, endpointText, nowMs)
            } else {
                buildOfflineVaultFallback(app, notifs, cache, endpointText, nowMs)
            }

            val insight = com.jarvislite.app.scanner.ScreenInsightResult(
                id = System.currentTimeMillis(),
                question = cleanQ,
                answer = answerText,
                appLabel = "${app.displayLabel} (No Open)",
                sources = emptyList(),
                usedWebGrounding = !endpointText.isNullOrBlank(),
                timestampMs = System.currentTimeMillis()
            )
            val turn = ChatTurn(
                userText = "🔗 ${app.displayLabel} (No Open): $cleanQ",
                assistantReply = answerText,
                actionSummary = "Zero-Open Vault",
                timestamp = shortTimeFormatter.format(Date()),
                isTaskOrAction = false
            )
            val summaries = com.jarvislite.app.linked.LinkedAppDataVault.buildVaultSummaries(_state.value.linkedApps)
            _state.update { s ->
                val updatedHistory = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
                prefs.saveChatHistory(updatedHistory)
                s.copy(
                    isProcessing = false,
                    processingStage = JarvisProcessingStage.NONE,
                    isAnalyzingScreenInsight = false,
                    activeScreenInsight = insight,
                    linkedAppVaultSummaries = summaries,
                    chatHistory = updatedHistory,
                    latestAssistantReply = answerText,
                    latestReplyId = nextReplyId(),
                    latestActionSummary = "Zero-Open Vault"
                )
            }
            val spoken = ShortReplyFormatter.compress(answerText.replace("**", "").replace("#", ""), maxWords = 42, maxChars = 280, maxSentences = 3)
            if (spoken.isNotBlank()) speakReply(spoken, autoFollowUp = shouldAutoContinue(ActionType.NONE))
        }
    }

    /**
     * Generates a single zero-open voice briefing across ALL enabled Personal Linked Apps.
     */
    fun answerAllLinkedAppsBriefing(question: String) {
        val enabledApps = _state.value.linkedApps.filter { it.enabled && it.allowReadInfo }
        if (enabledApps.isEmpty()) {
            speakReply("बॉस, अभी कोई Personal Linked App चालू नहीं है।", autoFollowUp = false)
            return
        }
        _state.update {
            it.copy(
                isProcessing = true,
                processingStage = JarvisProcessingStage.AI_THINKING,
                isAnalyzingScreenInsight = true
            )
        }
        activeCommandJob = scope.launch(Dispatchers.IO) {
            val nowMs = System.currentTimeMillis()
            com.jarvislite.app.linked.JarvisNotificationListenerService.instance?.refreshActiveNotificationsNow()
            val sections = mutableListOf<String>()
            for (app in enabledApps.take(10)) {
                val ep = if (app.dataEndpointUrl.isNotBlank()) {
                    com.jarvislite.app.linked.LinkedAppDataVault.fetchLiveEndpointText(app.dataEndpointUrl, app.dataEndpointHeader).getOrNull()
                } else null
                val notifs = if (app.syncNotifications && !app.isWebSource) {
                    com.jarvislite.app.linked.LinkedAppDataVault.getNotifications(app.packageName)
                } else emptyList()
                val cache = if (app.autoCacheOnVisit && !app.isWebSource) {
                    com.jarvislite.app.linked.LinkedAppDataVault.getScreenCache(app.packageName)
                } else null
                if (!ep.isNullOrBlank() || notifs.isNotEmpty() || cache != null) {
                    sections.add(
                        com.jarvislite.app.model.LinkedAppDataVaultHelper.formatBackgroundContextForPrompt(
                            app = app,
                            notifications = notifs.take(4),
                            screenCache = cache,
                            endpointText = ep?.take(800),
                            nowMs = nowMs
                        )
                    )
                }
            }
            if (sections.isEmpty()) {
                val msg = "सर, अभी किसी linked app का नया notification, cache या API डेटा उपलब्ध नहीं है।"
                _state.update {
                    it.copy(
                        isProcessing = false,
                        processingStage = JarvisProcessingStage.NONE,
                        isAnalyzingScreenInsight = false,
                        latestAssistantReply = msg,
                        latestReplyId = nextReplyId()
                    )
                }
                speakReply(msg, autoFollowUp = false)
                return@launch
            }
            val combinedContext = sections.joinToString("\n\n---\n\n").take(6500)
            val apiKey = prefs.getApiKey()
            val localeTag = _state.value.selectedLocale.tag
            val honorific = nextDynamicHonorific() ?: "Sir"
            val answer = if (apiKey.isNotEmpty()) {
                val prompt = "Give a crisp, unified zero-open voice briefing covering all linked personal apps below. User asked: '$question'. " +
                    "Use poised feminine J.A.R.V.I.S. tone ($localeTag), address user as '$honorific', short bullet per app with updates."
                geminiClient.analyzeVisualWithGrounding(
                    apiKey = apiKey,
                    model = resolveActiveModelForRequest(),
                    imageJpeg = null,
                    prompt = prompt,
                    localeTag = localeTag,
                    useGoogleSearch = false,
                    screenContextText = combinedContext,
                    customInstructionsBlock = activeCustomInstructionsBlock(),
                    customInstructionsReminder = activeCustomInstructionsReminder(honorific)
                ).getOrNull()?.answerText?.trim().takeIf { !it.isNullOrBlank() } ?: combinedContext.take(420)
            } else {
                combinedContext.take(420)
            }
            val insight = com.jarvislite.app.scanner.ScreenInsightResult(
                id = System.currentTimeMillis(),
                question = question,
                answer = answer,
                appLabel = "All Linked Apps (${sections.size})",
                sources = emptyList(),
                usedWebGrounding = false,
                timestampMs = System.currentTimeMillis()
            )
            val turn = ChatTurn(
                userText = "🔗 All Linked Apps Briefing",
                assistantReply = answer,
                actionSummary = "Zero-Open Briefing",
                timestamp = shortTimeFormatter.format(Date()),
                isTaskOrAction = false
            )
            _state.update { s ->
                val updatedHistory = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
                prefs.saveChatHistory(updatedHistory)
                s.copy(
                    isProcessing = false,
                    processingStage = JarvisProcessingStage.NONE,
                    isAnalyzingScreenInsight = false,
                    activeScreenInsight = insight,
                    chatHistory = updatedHistory,
                    latestAssistantReply = answer,
                    latestReplyId = nextReplyId(),
                    latestActionSummary = "Zero-Open Briefing"
                )
            }
            val spoken = ShortReplyFormatter.compress(answer.replace("**", "").replace("#", ""), maxWords = 48, maxChars = 320, maxSentences = 4)
            if (spoken.isNotBlank()) speakReply(spoken, autoFollowUp = false)
        }
    }

    private fun buildOfflineVaultFallback(
        app: LinkedAppItem,
        notifs: List<com.jarvislite.app.model.LinkedAppNotificationEntry>,
        cache: com.jarvislite.app.model.LinkedAppScreenCache?,
        endpointText: String?,
        nowMs: Long
    ): String = buildString {
        if (!endpointText.isNullOrBlank()) {
            append("${app.displayLabel} Live API: ${endpointText.take(220)}")
        }
        if (notifs.isNotEmpty()) {
            if (isNotEmpty()) append("\n")
            val top = notifs.first()
            val age = com.jarvislite.app.model.LinkedAppDataVaultHelper.formatRelativeAge(top.timestampMs, nowMs)
            val head = top.sender.ifBlank { top.title }
            append("${app.displayLabel} ($age): $head — ${top.text.take(180)}")
        } else if (cache != null && isEmpty()) {
            val age = com.jarvislite.app.model.LinkedAppDataVaultHelper.formatRelativeAge(cache.capturedAtMs, nowMs)
            append("${app.displayLabel} cached ($age): ${cache.summaryText.take(220)}")
        }
    }.ifBlank { "${app.displayLabel} ka koi cached data nahi mila." }

    // --- v9.7 Translucent Sci-Fi Orb HUD Customizer ---
    fun updateOrbHudOpacity(percent: Int) {
        val updated = prefs.saveOrbHudConfig(_state.value.orbHudConfig.withOpacity(percent))
        _state.update { it.copy(orbHudConfig = updated) }
    }

    fun toggleOrbHudBuiltIn(buttonId: OrbHudButtonId) {
        val updated = prefs.saveOrbHudConfig(_state.value.orbHudConfig.toggleBuiltIn(buttonId))
        _state.update { it.copy(orbHudConfig = updated) }
        appendLog(LogLevel.INFO, "Orb HUD button '${buttonId.defaultLabel}' toggled.")
    }

    fun setOrbHudShowLegend(show: Boolean) {
        val updated = prefs.saveOrbHudConfig(_state.value.orbHudConfig.copy(showLegend = show))
        _state.update { it.copy(orbHudConfig = updated) }
    }

    fun setOrbHudShowTaskChip(show: Boolean) {
        val updated = prefs.saveOrbHudConfig(_state.value.orbHudConfig.copy(showTaskChipOnOrb = show))
        _state.update { it.copy(orbHudConfig = updated) }
    }

    fun addOrbCustomButton(
        label: String,
        command: String,
        linkedPackage: String = "",
        isTaskMode: Boolean = false
    ) {
        val updated = prefs.saveOrbHudConfig(
            _state.value.orbHudConfig.addCustomButton(
                label = label,
                command = command,
                linkedPackage = linkedPackage,
                isTaskMode = isTaskMode
            )
        )
        _state.update { it.copy(orbHudConfig = updated) }
        appendLog(LogLevel.INFO, "Added Orb HUD shortcut: $label")
    }

    fun removeOrbCustomButton(id: String) {
        val updated = prefs.saveOrbHudConfig(_state.value.orbHudConfig.removeCustomButton(id))
        _state.update { it.copy(orbHudConfig = updated) }
        appendLog(LogLevel.INFO, "Removed Orb HUD custom button.")
    }

    fun resetOrbHudConfig() {
        val reset = prefs.resetOrbHudConfig()
        _state.update { it.copy(orbHudConfig = reset) }
        appendLog(LogLevel.INFO, "Orb HUD layout reset to default sci-fi preset.")
    }

    // --- v9.3 Actionable Jarvis Operating Manual ---
    fun setOperatingManualEnabled(enabled: Boolean) {
        prefs.setOperatingManualEnabled(enabled)
        _state.update { it.copy(operatingManualEnabled = enabled) }
        appendLog(
            LogLevel.INFO,
            "Jarvis Operating Manual: ${if (enabled) "ON (Full Non-Money Control, 12 steps)" else "OFF"}."
        )
    }

    fun setOperatingManualCustomText(text: String) {
        val clean = JarvisOperatingManual.sanitizeCustomNotes(text)
        prefs.setOperatingManualCustomText(clean)
        _state.update { it.copy(operatingManualCustomText = clean) }
        appendLog(LogLevel.INFO, "Saved Operating Manual custom notes (${clean.length} chars).")
    }

    // --- v9.0 Voice Lock, 3-Sample Enrollment & Noise Cancellation ---
    fun setVoiceLockEnabled(enabled: Boolean) {
        prefs.setVoiceLockEnabled(enabled)
        _state.update { it.copy(voiceLockEnabled = enabled) }
        appendLog(LogLevel.SAFETY, "Voice Lock: ${if (enabled) "ON" else "OFF"}.")
    }

    fun setVoiceLockSensitivity(sensitivity: VoiceLockSensitivity) {
        prefs.setVoiceLockSensitivity(sensitivity.id)
        _state.update { it.copy(voiceLockSensitivity = sensitivity) }
        appendLog(LogLevel.SAFETY, "Voice Lock sensitivity: ${sensitivity.label} (${(sensitivity.threshold * 100).toInt()}%).")
    }

    fun setNoiseCancellationLevel(level: NoiseCancellationLevel) {
        prefs.setNoiseCancellationLevel(level.id)
        _state.update { it.copy(noiseCancellationLevel = level) }
        appendLog(LogLevel.INFO, "Noise Cancellation set to ${level.label}.")
    }

    fun setWakeWordAutoListenOnly(enabled: Boolean) {
        prefs.setWakeWordAutoListenOnly(enabled)
        _state.update { it.copy(wakeWordAutoListenOnly = enabled) }
        appendLog(LogLevel.INFO, "Auto-Listen Wake-Word ('Jarvis') Guard: ${if (enabled) "ON" else "OFF"}.")
    }

    // --- v9.2 Cancel Button Toggle, Long-Speech Pause Patience & Hey Jarvis Wake-Word ---
    fun setShowCancelCommandButton(show: Boolean) {
        prefs.setShowCancelCommandButton(show)
        _state.update { it.copy(showCancelCommandButton = show) }
        appendLog(LogLevel.INFO, "Cancel Command Button: ${if (show) "SHOWN" else "HIDDEN"}.")
    }

    fun setSpeechPauseMode(mode: SpeechPauseMode) {
        prefs.setSpeechPauseMode(mode.id)
        _state.update { it.copy(speechPauseMode = mode) }
        appendLog(LogLevel.INFO, "Speech pause patience: ${mode.label} (${mode.silenceMs}ms).")
    }

    fun setWakeWordAlwaysOn(enabled: Boolean) {
        prefs.setWakeWordAlwaysOn(enabled)
        wakeWordFallbackToDirectAudio = false
        consecutiveEmptyAutoListenCount = 0
        consecutiveAutoErrorCount = 0
        _state.update {
            it.copy(
                wakeWordAlwaysOn = enabled,
                isWakeWordStandbyActive = if (!enabled) false else it.isWakeWordStandbyActive
            )
        }
        appendLog(LogLevel.INFO, "'Hey Jarvis' Wake-Word Standby: ${if (enabled) "ON" else "OFF"}.")
        if (enabled) {
            resumeStandbyOrAutoListen(250L)
        } else {
            wakeWordManager.pause()
            if (_state.value.handsFreeMode) {
                resumeStandbyOrAutoListen(400L)
            }
        }
    }

    fun startVoiceEnrollment(speakerName: String, isOwner: Boolean) {
        val cleanName = speakerName.trim().take(30).ifEmpty { if (isOwner) "My Voice" else "Approved Speaker" }
        if (!_state.value.micPermissionGranted) {
            _state.update {
                it.copy(enrollmentStatusMessage = "Grant Microphone permission first before enrolling voice.")
            }
            return
        }
        if (_state.value.voiceProfiles.size >= VoiceprintEngine.MAX_PROFILES) {
            _state.update {
                it.copy(enrollmentStatusMessage = "Maximum ${VoiceprintEngine.MAX_PROFILES} voices reached. Delete one first.")
            }
            return
        }
        enrollmentSamples.clear()
        enrollmentIsOwner = isOwner
        _state.update {
            it.copy(
                isEnrollingVoice = true,
                enrollmentSpeakerName = cleanName,
                enrollmentSamplesCollected = 0,
                enrollmentStatusMessage = "Sample 1/3: Tap Record and say 'Jarvis, mera assistant start karo'"
            )
        }
        appendLog(LogLevel.INFO, "Started voice enrollment for '$cleanName' (isOwner=$isOwner).")
        recordNextEnrollmentSample()
    }

    fun recordNextEnrollmentSample() {
        val current = _state.value
        if (!current.isEnrollingVoice) return
        if (!current.micPermissionGranted) {
            _state.update { it.copy(enrollmentStatusMessage = "Microphone permission needed.") }
            return
        }
        wakeWordManager.pause()
        handsFreeJob?.cancel()
        handsFreeJob = null
        ttsManager.stop()
        speechManager.cancel()
        directAudioRecorder.cancel()
        requestRecordingAudioFocus()
        acquireShortWakeLock(15_000L)
        val nextNum = current.enrollmentSamplesCollected + 1
        _state.update {
            it.copy(
                isListening = true,
                enrollmentStatusMessage = "Listening sample $nextNum/3... Speak clearly close to mic."
            )
        }
        directAudioRecorder.startRecording(
            noSpeechTimeoutMs = 5500L,
            noiseCancellationLevel = current.noiseCancellationLevel,
            silenceAutoStopMs = 720L,
            enrollmentMode = true,
            allowSoftSpeechFallback = false
        )
    }

    fun cancelVoiceEnrollment() {
        enrollmentSamples.clear()
        directAudioRecorder.cancel()
        abandonAudioFocus()
        releaseWakeLock()
        _voiceRms.value = 0f
        _state.update {
            it.copy(
                isEnrollingVoice = false,
                isListening = false,
                isHearingSpeech = false,
                voiceRmsLevel = 0f,
                enrollmentSpeakerName = "",
                enrollmentSamplesCollected = 0,
                enrollmentStatusMessage = ""
            )
        }
    }

    private fun handleVoiceEnrollmentSample(cleanPcm: ShortArray) {
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                VoiceprintEngine.extractEmbedding(cleanPcm)
            }
            when (res) {
                is VoiceprintEngine.VoiceprintExtractionResult.InsufficientSpeech -> {
                    releaseWakeLock()
                    _state.update {
                        it.copy(
                            enrollmentStatusMessage = "Sample unclear: ${res.reason} Please retry."
                        )
                    }
                }
                is VoiceprintEngine.VoiceprintExtractionResult.Success -> {
                    enrollmentSamples.add(res.embedding)
                    val count = enrollmentSamples.size
                    if (count < 3) {
                        releaseWakeLock()
                        val promptHint = if (count == 1) {
                            "Sample 2/3 ready — tap Record and say 'Torch on karo ya volume badhao'"
                        } else {
                            "Sample 3/3 ready — tap Record and say 'Open YouTube, Hello Jarvis'"
                        }
                        _state.update {
                            it.copy(
                                enrollmentSamplesCollected = count,
                                enrollmentStatusMessage = promptHint
                            )
                        }
                    } else {
                        val samplesCopy = enrollmentSamples.toList()
                        val (centroid, qualityPct) = withContext(Dispatchers.Default) {
                            val c = VoiceprintEngine.createCentroidEmbedding(samplesCopy)
                            val q = (VoiceprintEngine.computeConsistencyScore(samplesCopy, c) * 100).toInt()
                            c to q
                        }
                        val name = _state.value.enrollmentSpeakerName.ifBlank { "My Voice" }
                        val profile = VoiceProfile(
                            id = "vp_${System.currentTimeMillis()}",
                            name = name,
                            isOwner = enrollmentIsOwner,
                            embedding = centroid.toList(),
                            sampleCount = count,
                            enabled = true,
                            createdAtMs = System.currentTimeMillis()
                        )
                        val updated = prefs.addVoiceProfile(profile)
                        prefs.setVoiceLockEnabled(true)
                        enrollmentSamples.clear()
                        releaseWakeLock()
                        _state.update {
                            it.copy(
                                voiceProfiles = updated,
                                voiceLockEnabled = true,
                                isEnrollingVoice = false,
                                enrollmentSpeakerName = "",
                                enrollmentSamplesCollected = 0,
                                enrollmentStatusMessage = "Enrolled '$name' (quality $qualityPct%). Voice Lock is now ON!"
                            )
                        }
                        appendLog(LogLevel.SAFETY, "Voice Lock profile enrolled: '$name' (quality=$qualityPct%).")
                    }
                }
            }
        }
    }

    fun toggleVoiceProfile(id: String) {
        val updated = prefs.toggleVoiceProfile(id)
        _state.update { it.copy(voiceProfiles = updated) }
    }

    fun deleteVoiceProfile(id: String) {
        val updated = prefs.deleteVoiceProfile(id)
        val shouldDisableLock = updated.none { it.enabled } && _state.value.voiceLockEnabled
        if (shouldDisableLock) {
            prefs.setVoiceLockEnabled(false)
        }
        _state.update {
            it.copy(
                voiceProfiles = updated,
                voiceLockEnabled = if (shouldDisableLock) false else it.voiceLockEnabled
            )
        }
        appendLog(LogLevel.SAFETY, "Deleted voice profile (${updated.size} remaining).")
    }

    // --- v9.0 Command Pattern Learning & Turbo Speed ---
    fun setPatternLearningEnabled(enabled: Boolean) {
        prefs.setPatternLearningEnabled(enabled)
        _state.update { it.copy(patternLearningEnabled = enabled) }
        appendLog(LogLevel.INFO, "Command Pattern Learning: ${if (enabled) "ON" else "OFF"}.")
    }

    fun setTurboSpeedMode(enabled: Boolean) {
        prefs.setTurboSpeedModeEnabled(enabled)
        _state.update { it.copy(turboSpeedMode = enabled) }
        appendLog(LogLevel.INFO, "Turbo Speed Mode: ${if (enabled) "ON" else "OFF"}.")
    }

    fun teachCustomPattern(phrase: String, action: ActionType, target: String) {
        val cleanPhrase = phrase.trim()
        val norm = CommandPatternLearner.normalizePhrase(cleanPhrase)
        if (norm.length < 2 || action == ActionType.NONE) return
        val cleanTarget = target.trim()
        val now = System.currentTimeMillis()
        val newItem = LearnedCommandPattern(
            id = "pat_${now}_${norm.hashCode().toUInt()}",
            normalizedPhrase = norm,
            samplePhrase = cleanPhrase.take(80),
            action = action,
            target = cleanTarget,
            spokenReply = "हो गया सर।",
            hitCount = CommandPatternLearner.MIN_AUTO_RECALL_HITS,
            pinned = true,
            lastUsedMs = now
        )
        val updated = (_state.value.learnedPatterns.filterNot { it.normalizedPhrase == norm } + newItem)
            .sortedWith(
                compareByDescending<LearnedCommandPattern> { it.pinned }
                    .thenByDescending { it.hitCount }
                    .thenByDescending { it.lastUsedMs }
            )
            .take(CommandPatternLearner.MAX_LEARNED_PATTERNS)
        prefs.saveLearnedPatterns(updated)
        _state.update { it.copy(learnedPatterns = updated) }
        appendLog(LogLevel.LOCAL, "Taught pinned pattern '$cleanPhrase' -> ${action.wireName}('$cleanTarget').")
    }

    fun togglePinPattern(id: String) {
        val updated = _state.value.learnedPatterns.map { p ->
            if (p.id == id) p.copy(pinned = !p.pinned) else p
        }.sortedWith(
            compareByDescending<LearnedCommandPattern> { it.pinned }
                .thenByDescending { it.hitCount }
                .thenByDescending { it.lastUsedMs }
        )
        prefs.saveLearnedPatterns(updated)
        _state.update { it.copy(learnedPatterns = updated) }
    }

    fun deleteLearnedPattern(id: String) {
        val updated = _state.value.learnedPatterns.filterNot { it.id == id }
        prefs.saveLearnedPatterns(updated)
        _state.update { it.copy(learnedPatterns = updated) }
    }

    fun clearLearnedPatterns() {
        prefs.saveLearnedPatterns(emptyList())
        _state.update { it.copy(learnedPatterns = emptyList()) }
        appendLog(LogLevel.INFO, "Cleared all learned command patterns.")
    }

    // --- v9.0 App Lock (Fingerprint + Multi-User Passcode) ---
    fun unlockWithPasscode(pin: String): Pair<Boolean, String> {
        val now = System.currentTimeMillis()
        val current = _state.value
        if (now < current.appLockLockoutUntilMs) {
            val waitSec = ((current.appLockLockoutUntilMs - now) / 1000L).coerceAtLeast(1L)
            return false to "Too many wrong attempts. Wait ${waitSec}s."
        }
        val matched = AppLockManager.matchPasscodeUser(pin, current.allowedPasscodeUsers)
        return if (matched != null) {
            _state.update {
                it.copy(
                    isAppLocked = false,
                    activeUnlockedUserName = matched.name,
                    activeUnlockedIsOwner = matched.isOwner,
                    appLockFailedAttempts = 0,
                    appLockLockoutUntilMs = 0L
                )
            }
            appendLog(LogLevel.SAFETY, "App unlocked by ${matched.name} (${if (matched.isOwner) "Owner" else "Allowed User"}).")
            if (_state.value.handsFreeMode || _state.value.wakeWordAlwaysOn) {
                resumeStandbyOrAutoListen(500L)
            }
            true to "Unlocked"
        } else {
            val nextFails = current.appLockFailedAttempts + 1
            val lockoutUntil = if (nextFails >= AppLockManager.MAX_FAILED_ATTEMPTS) {
                now + AppLockManager.LOCKOUT_DURATION_MS
            } else {
                0L
            }
            _state.update {
                it.copy(
                    appLockFailedAttempts = if (lockoutUntil > 0L) 0 else nextFails,
                    appLockLockoutUntilMs = lockoutUntil
                )
            }
            if (lockoutUntil > 0L) {
                false to "Locked for 15 seconds after ${AppLockManager.MAX_FAILED_ATTEMPTS} wrong tries."
            } else {
                false to "Wrong passcode (${nextFails}/${AppLockManager.MAX_FAILED_ATTEMPTS})."
            }
        }
    }

    fun unlockWithBiometric() {
        _state.update {
            it.copy(
                isAppLocked = false,
                activeUnlockedUserName = "Fingerprint (Verified)",
                activeUnlockedIsOwner = true,
                appLockFailedAttempts = 0,
                appLockLockoutUntilMs = 0L
            )
        }
        appendLog(LogLevel.SAFETY, "App unlocked via Fingerprint.")
        if (_state.value.handsFreeMode || _state.value.wakeWordAlwaysOn) {
            resumeStandbyOrAutoListen(500L)
        }
    }

    fun verifyOwnerPasscode(pin: String): Boolean {
        val ok = AppLockManager.verifyOwnerPasscode(pin, _state.value.allowedPasscodeUsers)
        if (ok) {
            val ownerName = _state.value.allowedPasscodeUsers.firstOrNull { it.isOwner }?.name ?: "Owner"
            _state.update {
                it.copy(
                    activeUnlockedUserName = ownerName,
                    activeUnlockedIsOwner = true
                )
            }
        }
        return ok
    }

    fun lockAppNow() {
        val current = _state.value
        if (!current.appLockEnabled) return
        if (!AppLockManager.hasAnyActiveCredentials(current.allowedPasscodeUsers, current.fingerprintUnlockEnabled)) {
            return
        }
        _state.update {
            it.copy(
                isAppLocked = true,
                appLockFailedAttempts = 0
            )
        }
        appendLog(LogLevel.SAFETY, "App manually locked.")
    }

    fun onAppBackgrounded() {
        lastBackgroundedAtMs = System.currentTimeMillis()
    }

    fun onAppResumed(suppressAutoLock: Boolean) {
        val current = _state.value
        val bioStatus = BiometricAuthHelper.checkStatus(appContext)
        if (bioStatus != current.biometricStatus) {
            _state.update { it.copy(biometricStatus = bioStatus) }
        }
        val shouldSuppress = suppressAutoLock || suppressNextAutoLockOnce
        suppressNextAutoLockOnce = false
        if (shouldSuppress || !current.appLockEnabled || lastBackgroundedAtMs == 0L) {
            return
        }
        val elapsed = System.currentTimeMillis() - lastBackgroundedAtMs
        if (elapsed >= current.appLockTimeout.delayMs &&
            AppLockManager.hasAnyActiveCredentials(current.allowedPasscodeUsers, current.fingerprintUnlockEnabled)
        ) {
            _state.update { it.copy(isAppLocked = true) }
        }
    }

    fun setAppLockEnabled(enabled: Boolean): Pair<Boolean, String> {
        if (enabled) {
            val current = _state.value
            val fpReady = current.fingerprintUnlockEnabled && current.biometricStatus == BiometricHardwareStatus.READY
            val hasPin = current.allowedPasscodeUsers.any { it.enabled }
            if (!hasPin && !fpReady) {
                return false to "Pehle Owner Passcode set karein (ya phone me Fingerprint enable karein)."
            }
        }
        prefs.setAppLockEnabled(enabled)
        _state.update {
            it.copy(
                appLockEnabled = enabled,
                isAppLocked = if (!enabled) false else it.isAppLocked
            )
        }
        appendLog(LogLevel.SAFETY, "App Lock: ${if (enabled) "ON" else "OFF"}.")
        return true to if (enabled) "App Lock enabled." else "App Lock disabled."
    }

    fun setFingerprintUnlockEnabled(enabled: Boolean) {
        prefs.setFingerprintUnlockEnabled(enabled)
        val current = _state.value
        val autoDisable = !enabled && current.allowedPasscodeUsers.none { it.enabled } && current.appLockEnabled
        if (autoDisable) {
            prefs.setAppLockEnabled(false)
        }
        _state.update {
            it.copy(
                fingerprintUnlockEnabled = enabled,
                appLockEnabled = if (autoDisable) false else it.appLockEnabled
            )
        }
        appendLog(LogLevel.SAFETY, "Fingerprint Unlock: ${if (enabled) "ON" else "OFF"}.")
    }

    fun setAppLockTimeout(timeout: AppLockTimeout) {
        prefs.setAppLockTimeout(timeout.id)
        _state.update { it.copy(appLockTimeout = timeout) }
    }

    fun setOwnerPasscode(pin: String, ownerName: String): Pair<Boolean, String> {
        if (!AppLockManager.isValidPasscode(pin)) {
            return false to "Passcode must be ${AppLockManager.MIN_PIN_LENGTH}–${AppLockManager.MAX_PIN_LENGTH} digits."
        }
        val cleanName = ownerName.trim().take(30).ifEmpty { "Owner" }
        val hash = AppLockManager.hashPasscode(pin)
        val existing = _state.value.allowedPasscodeUsers.filterNot { it.isOwner }
        val owner = AllowedPasscodeUser(
            id = "owner_pin",
            name = cleanName,
            isOwner = true,
            passcodeHash = hash,
            enabled = true,
            createdAtMs = System.currentTimeMillis()
        )
        val updated = listOf(owner) + existing
        prefs.saveAllowedPasscodeUsers(updated)
        _state.update {
            it.copy(
                allowedPasscodeUsers = updated,
                activeUnlockedIsOwner = true,
                activeUnlockedUserName = cleanName
            )
        }
        appendLog(LogLevel.SAFETY, "Owner passcode updated for '$cleanName'.")
        return true to "Owner passcode saved."
    }

    fun addAllowedPasscodeUser(name: String, pin: String): Pair<Boolean, String> {
        val cleanName = name.trim().take(30)
        if (cleanName.isEmpty()) return false to "Enter a name for the allowed person."
        if (!AppLockManager.isValidPasscode(pin)) {
            return false to "Passcode must be ${AppLockManager.MIN_PIN_LENGTH}–${AppLockManager.MAX_PIN_LENGTH} digits."
        }
        val current = _state.value.allowedPasscodeUsers
        if (current.size >= AppLockManager.MAX_ALLOWED_USERS) {
            return false to "Maximum ${AppLockManager.MAX_ALLOWED_USERS} users reached."
        }
        if (current.any { it.enabled && AppLockManager.verifyPasscode(pin, it.passcodeHash) }) {
            return false to "Choose a unique passcode for this person."
        }
        val user = AllowedPasscodeUser(
            id = "usr_${System.currentTimeMillis()}",
            name = cleanName,
            isOwner = false,
            passcodeHash = AppLockManager.hashPasscode(pin),
            enabled = true,
            createdAtMs = System.currentTimeMillis()
        )
        val updated = current + user
        prefs.saveAllowedPasscodeUsers(updated)
        _state.update { it.copy(allowedPasscodeUsers = updated) }
        appendLog(LogLevel.SAFETY, "Added allowed passcode user: '$cleanName'.")
        return true to "Added $cleanName."
    }

    fun toggleAllowedPasscodeUser(id: String) {
        val updated = _state.value.allowedPasscodeUsers.map { u ->
            if (u.id == id && !u.isOwner) u.copy(enabled = !u.enabled) else u
        }
        prefs.saveAllowedPasscodeUsers(updated)
        _state.update { it.copy(allowedPasscodeUsers = updated) }
    }

    fun deleteAllowedPasscodeUser(id: String) {
        val target = _state.value.allowedPasscodeUsers.firstOrNull { it.id == id } ?: return
        if (target.isOwner) return
        val updated = _state.value.allowedPasscodeUsers.filterNot { it.id == id }
        prefs.saveAllowedPasscodeUsers(updated)
        _state.update { it.copy(allowedPasscodeUsers = updated) }
        appendLog(LogLevel.SAFETY, "Removed allowed passcode user '${target.name}'.")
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

    // --- v9.8 Unified Long Chat & Live Gemini Model Fetcher ---
    fun setChatReplyMode(mode: com.jarvislite.app.model.ChatReplyMode) {
        prefs.setChatReplyMode(mode)
        _state.update { it.copy(chatReplyMode = mode) }
        appendLog(LogLevel.INFO, "Chat reply mode -> ${mode.label}")
    }

    fun sendChatMessage(message: String, forceTask: Boolean = false) {
        val clean = message.trim()
        if (clean.isEmpty()) return
        MyControlAccessibilityService.emergencyStopped.set(false)
        if (forceTask) {
            startGuidedTask(clean)
        } else {
            runQuickCommand(clean)
        }
    }

    fun speakTextNow(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        speakReply(clean, autoFollowUp = false)
    }

    fun stopSpeakingNow() {
        ttsFallbackJob?.cancel()
        ttsFallbackJob = null
        speakingIndicatorJob?.cancel()
        speakingIndicatorJob = null
        pendingAutoListenUtteranceId = null
        ttsManager.stop()
        abandonAudioFocus()
        _state.update { it.copy(isSpeaking = false) }
    }

    fun fetchAvailableGeminiModels() {
        val key = prefs.getApiKey()
        if (key.isEmpty()) {
            _state.update {
                it.copy(
                    isFetchingModels = false,
                    fetchModelsStatus = "Save your Gemini API key first."
                )
            }
            return
        }
        _state.update {
            it.copy(
                isFetchingModels = true,
                fetchModelsStatus = "Checking Google AI Studio models..."
            )
        }
        scope.launch {
            val res = geminiClient.fetchAvailableModels(key)
            res.onSuccess { list ->
                _state.update {
                    it.copy(
                        availableModels = list,
                        isFetchingModels = false,
                        fetchModelsStatus = "Found ${list.size} compatible Gemini models."
                    )
                }
                appendLog(LogLevel.API, "Fetched ${list.size} live Gemini models: ${list.take(6).joinToString(", ")}")
            }.onFailure { err ->
                val msg = err.message ?: err.javaClass.simpleName
                _state.update {
                    it.copy(
                        isFetchingModels = false,
                        fetchModelsStatus = "Fetch failed: $msg"
                    )
                }
                appendLog(LogLevel.ERROR, "Model fetch failed: $msg")
            }
        }
    }

    // --- v9.9 Customizable Reminders, Apple Camera Scanner & Gemini Live Screen Cast Q&A ---

    fun reloadRemindersFromStorage() {
        val loaded = prefs.getReminders()
        val defaults = prefs.getReminderDefaults()
        _state.update { it.copy(reminders = loaded, reminderDefaults = defaults) }
    }

    fun addOrUpdateReminder(item: com.jarvislite.app.model.ReminderItem): com.jarvislite.app.model.ReminderItem {
        val clean = item.sanitized()
        val existing = prefs.getReminders().filterNot { it.id == clean.id }
        val saved = prefs.saveReminders(existing + clean)
        if (clean.enabled && !clean.completed) {
            com.jarvislite.app.reminder.ReminderScheduler.scheduleReminder(appContext, clean)
        } else {
            com.jarvislite.app.reminder.ReminderScheduler.cancelReminder(appContext, clean)
        }
        _state.update { it.copy(reminders = saved) }
        appendLog(LogLevel.INFO, "Reminder saved: '${clean.title}' (${clean.repeatMode.label}, ${clean.category.label}).")
        return clean
    }

    fun toggleReminderEnabled(id: String) {
        val updated = prefs.getReminders().map { item ->
            if (item.id != id) {
                item
            } else {
                val now = System.currentTimeMillis()
                val nextEnabled = !item.enabled
                val nextTrigger = if (nextEnabled && item.triggerAtMs <= now + 5_000L && item.repeatMode != com.jarvislite.app.model.ReminderRepeatMode.ONCE) {
                    com.jarvislite.app.model.ReminderScheduleHelper.computeNextOccurrenceMs(item.copy(enabled = true, completed = false), now)
                        ?: (now + 3_600_000L)
                } else {
                    item.triggerAtMs
                }
                val toggled = item.copy(
                    enabled = nextEnabled,
                    completed = if (nextEnabled) false else item.completed,
                    triggerAtMs = nextTrigger
                )
                if (nextEnabled) {
                    com.jarvislite.app.reminder.ReminderScheduler.scheduleReminder(appContext, toggled, now)
                } else {
                    com.jarvislite.app.reminder.ReminderScheduler.cancelReminder(appContext, toggled)
                }
                toggled
            }
        }
        val saved = prefs.saveReminders(updated)
        _state.update { it.copy(reminders = saved) }
    }

    fun markReminderCompleted(id: String) {
        val now = System.currentTimeMillis()
        val updated = prefs.getReminders().map { item ->
            if (item.id != id) {
                item
            } else if (item.repeatMode == com.jarvislite.app.model.ReminderRepeatMode.ONCE) {
                com.jarvislite.app.reminder.ReminderScheduler.cancelReminder(appContext, item)
                item.copy(completed = true, enabled = false, lastFiredAtMs = now)
            } else {
                val nextMs = com.jarvislite.app.model.ReminderScheduleHelper.computeNextOccurrenceMs(item, now + 60_000L)
                    ?: (now + 86_400_000L)
                val next = item.copy(triggerAtMs = nextMs, lastFiredAtMs = now)
                com.jarvislite.app.reminder.ReminderScheduler.scheduleReminder(appContext, next, now)
                next
            }
        }
        val saved = prefs.saveReminders(updated)
        _state.update { it.copy(reminders = saved) }
    }

    fun snoozeReminderNow(id: String, customMinutes: Int? = null) {
        val updated = prefs.getReminders().map { item ->
            if (item.id != id) {
                item
            } else {
                val mins = customMinutes ?: item.snoozeMinutes
                val nextMs = com.jarvislite.app.reminder.ReminderScheduler.scheduleSnooze(appContext, item, mins)
                appendLog(LogLevel.INFO, "Reminder '${item.title}' snoozed for ${mins}m.")
                item.copy(triggerAtMs = nextMs, enabled = true, completed = false)
            }
        }
        val saved = prefs.saveReminders(updated)
        _state.update { it.copy(reminders = saved) }
    }

    fun deleteReminder(id: String) {
        val existing = prefs.getReminders()
        existing.firstOrNull { it.id == id }?.let {
            com.jarvislite.app.reminder.ReminderScheduler.cancelReminder(appContext, it)
        }
        val saved = prefs.saveReminders(existing.filterNot { it.id == id })
        _state.update { it.copy(reminders = saved) }
        appendLog(LogLevel.INFO, "Reminder deleted.")
    }

    fun updateReminderDefaults(defaults: com.jarvislite.app.model.ReminderDefaults) {
        val saved = prefs.saveReminderDefaults(defaults)
        _state.update { it.copy(reminderDefaults = saved) }
        appendLog(LogLevel.INFO, "Reminder defaults updated (snooze=${saved.snoozeMinutes}m, lead=${saved.leadMinutes}m).")
    }

    private fun handleVoiceReminderTarget(rawTarget: String): ExecutionResult {
        val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        val parsed = com.jarvislite.app.ai.ReminderParser.parseVoiceOrTarget(
            raw = rawTarget,
            nowMs = System.currentTimeMillis(),
            defaultCategory = prefs.getReminderDefaults().category
        ) ?: return ExecutionResult.Error("Could not understand reminder command from '$rawTarget'.")

        when (parsed.intentKind) {
            com.jarvislite.app.ai.ReminderIntentKind.LIST -> {
                val active = prefs.getReminders().filter { it.enabled && !it.completed }
                if (active.isEmpty()) {
                    val msg = if (isHi) "जी सर, अभी कोई सक्रिय रिमाइंडर नहीं है।" else "No active reminders right now, Sir."
                    return ExecutionResult.Success("No active reminders.", spokenOverride = msg)
                }
                val now = System.currentTimeMillis()
                val lines = active.take(4).joinToString(", ") { r ->
                    val rel = com.jarvislite.app.model.ReminderScheduleHelper.formatRelativeTime(r.triggerAtMs, now, isHi)
                    "${r.title} ($rel)"
                }
                val spoken = if (isHi) {
                    "जी सर, आपके ${active.size} रिमाइंडर हैं: $lines।"
                } else {
                    "You have ${active.size} active reminders, Sir: $lines."
                }
                return ExecutionResult.Success(spoken, spokenOverride = spoken)
            }

            com.jarvislite.app.ai.ReminderIntentKind.DELETE_ALL -> {
                val all = prefs.getReminders()
                if (all.isEmpty()) {
                    val msg = if (isHi) "जी सर, हटाने के लिए कोई रिमाइंडर नहीं है।" else "There are no reminders to delete, Sir."
                    return ExecutionResult.Success("No reminders to clear.", spokenOverride = msg)
                }
                all.forEach { com.jarvislite.app.reminder.ReminderScheduler.cancelReminder(appContext, it) }
                prefs.saveReminders(emptyList())
                _state.update { it.copy(reminders = emptyList()) }
                val msg = if (isHi) {
                    "जी सर, सभी ${all.size} रिमाइंडर हटा दिए हैं।"
                } else {
                    "Deleted all ${all.size} reminders, Sir."
                }
                return ExecutionResult.Success("Deleted all ${all.size} reminders.", spokenOverride = msg)
            }

            com.jarvislite.app.ai.ReminderIntentKind.DELETE_LAST -> {
                val target = prefs.getReminders().maxByOrNull { it.createdAtMs }
                    ?: return ExecutionResult.Success(
                        "No reminders to delete.",
                        spokenOverride = if (isHi) "जी सर, कोई रिमाइंडर नहीं मिला।" else "No reminders found to delete, Sir."
                    )
                deleteReminder(target.id)
                val msg = if (isHi) {
                    "जी सर, '${target.title}' रिमाइंडर हटा दिया है।"
                } else {
                    "Deleted your '${target.title}' reminder, Sir."
                }
                return ExecutionResult.Success("Deleted reminder '${target.title}'.", spokenOverride = msg)
            }

            com.jarvislite.app.ai.ReminderIntentKind.DELETE_QUERY -> {
                val match = com.jarvislite.app.ai.ReminderParser.findMatchingReminder(
                    prefs.getReminders(),
                    parsed.matchQuery
                )
                if (match == null) {
                    val msg = if (isHi) {
                        "माफ़ कीजिए सर, '${parsed.matchQuery}' जैसा कोई रिमाइंडर नहीं मिला।"
                    } else {
                        "Couldn't find a reminder matching '${parsed.matchQuery}', Sir."
                    }
                    return ExecutionResult.Success("Reminder not found for '${parsed.matchQuery}'.", spokenOverride = msg)
                }
                deleteReminder(match.id)
                val msg = if (isHi) {
                    "जी सर, '${match.title}' वाला रिमाइंडर हटा दिया है।"
                } else {
                    "Removed '${match.title}' reminder, Sir."
                }
                return ExecutionResult.Success("Deleted reminder '${match.title}'.", spokenOverride = msg)
            }

            com.jarvislite.app.ai.ReminderIntentKind.COMPLETE_QUERY -> {
                val match = com.jarvislite.app.ai.ReminderParser.findMatchingReminder(
                    prefs.getReminders().filter { !it.completed },
                    parsed.matchQuery
                )
                if (match == null) {
                    val msg = if (isHi) {
                        "माफ़ कीजिए सर, '${parsed.matchQuery}' का सक्रिय रिमाइंडर नहीं मिला।"
                    } else {
                        "Couldn't find an active reminder matching '${parsed.matchQuery}', Sir."
                    }
                    return ExecutionResult.Success("Active reminder not found.", spokenOverride = msg)
                }
                markReminderCompleted(match.id)
                val msg = if (isHi) {
                    "जी सर, '${match.title}' रिमाइंडर पूरा मार्क कर दिया है।"
                } else {
                    "Marked '${match.title}' reminder as completed, Sir."
                }
                return ExecutionResult.Success("Completed reminder '${match.title}'.", spokenOverride = msg)
            }

            com.jarvislite.app.ai.ReminderIntentKind.SET -> {
                val defaults = prefs.getReminderDefaults()
                val item = com.jarvislite.app.model.ReminderItem(
                    id = "rem_${System.currentTimeMillis()}_${(100..999).random()}",
                    title = parsed.title,
                    triggerAtMs = parsed.triggerAtMs,
                    repeatMode = parsed.repeatMode,
                    customDaysOfWeek = parsed.customDaysOfWeek,
                    alertStyle = defaults.alertStyle,
                    snoozeMinutes = defaults.snoozeMinutes,
                    leadMinutes = defaults.leadMinutes,
                    category = parsed.category,
                    enabled = true,
                    completed = false,
                    createdAtMs = System.currentTimeMillis()
                )
                addOrUpdateReminder(item)
                val whenText = com.jarvislite.app.model.ReminderScheduleHelper.formatRelativeTime(
                    triggerAtMs = item.triggerAtMs,
                    nowMs = System.currentTimeMillis(),
                    isHindi = isHi
                )
                val repeatSuffix = if (item.repeatMode != com.jarvislite.app.model.ReminderRepeatMode.ONCE) {
                    " (${if (isHi) item.repeatMode.labelHi else item.repeatMode.label})"
                } else {
                    ""
                }
                val spoken = if (isHi) {
                    "जी सर, '${item.title}' का रिमाइंडर $whenText$repeatSuffix के लिए सेट कर दिया है।"
                } else {
                    "Reminder set for '${item.title}' — $whenText$repeatSuffix, Sir."
                }
                return ExecutionResult.Success("Scheduled '${item.title}' at $whenText$repeatSuffix.", spokenOverride = spoken)
            }
        }
    }

    fun announceTriggeredReminder(item: com.jarvislite.app.model.ReminderItem) {
        val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        val defaults = prefs.getReminderDefaults()
        val honorific = nextDynamicHonorific() ?: if (isHi) "सर" else "Sir"
        val spoken = if (defaults.speakTitleOnFire) {
            if (isHi) {
                "$honorific, आपका रिमाइंडर है: ${item.title}।"
            } else {
                "$honorific, this is your reminder: ${item.title}."
            }
        } else {
            if (isHi) "$honorific, आपका एक रिमाइंडर अभी का है।" else "$honorific, you have a scheduled reminder now."
        }
        appendLog(LogLevel.INFO, "⏰ Reminder fired: ${item.title}")
        val turn = ChatTurn(
            userText = "⏰ Reminder Alert",
            assistantReply = "${item.title}${if (item.notes.isNotBlank()) "\n${item.notes}" else ""}",
            actionSummary = "Reminder · ${item.category.label}",
            timestamp = shortTimeFormatter.format(Date()),
            isTaskOrAction = true,
            modelUsed = "Reminder"
        )
        _state.update { s ->
            val updated = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
            prefs.saveChatHistory(updated)
            s.copy(
                chatHistory = updated,
                latestAssistantReply = spoken,
                latestReplyId = nextReplyId()
            )
        }
        if (!prefs.isMuted() && !MyControlAccessibilityService.isSensitiveAppActive.value) {
            speakReply(spoken, autoFollowUp = false)
        }
    }

    fun openScannerScreen(modeId: String = "document"): ExecutionResult {
        val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        val trimmed = modeId.trim()
        val forceOrb = trimmed.startsWith("orb:", ignoreCase = true)
        val payload = if (forceOrb) trimmed.substring(4).trim() else trimmed
        val parts = payload.split("|", limit = 2)
        val rawMode = parts.getOrNull(0).orEmpty().ifBlank { if (forceOrb) "lidar" else "document" }
        val question = parts.getOrNull(1)?.trim().orEmpty()
        val cleanMode = com.jarvislite.app.scanner.ScanMode.fromId(rawMode).id

        return try {
            if (forceOrb || (_state.value.isOverlayRunning && !isUiInForeground)) {
                val orbIntent = Intent(appContext, com.jarvislite.app.overlay.OrbQuickScanActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(com.jarvislite.app.overlay.OrbQuickScanActivity.EXTRA_MODE, cleanMode)
                    putExtra(com.jarvislite.app.overlay.OrbQuickScanActivity.EXTRA_QUESTION, question)
                    putExtra(com.jarvislite.app.overlay.OrbQuickScanActivity.EXTRA_AUTO_CAPTURE, true)
                }
                appContext.startActivity(orbIntent)
                val spoken = if (isHi) "जी सर, सीधे 3D स्कैन कर रही हूँ।" else "Scanning directly now, Sir."
                ExecutionResult.Success("Launched direct Orb 3D Scanner ($cleanMode).", spokenOverride = spoken)
            } else {
                val intent = Intent(appContext, com.jarvislite.app.MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(com.jarvislite.app.MainActivity.EXTRA_OPEN_ROUTE, com.jarvislite.app.MainActivity.ROUTE_SCANNER)
                    putExtra(com.jarvislite.app.MainActivity.EXTRA_SCANNER_MODE, cleanMode)
                }
                appContext.startActivity(intent)
                ExecutionResult.Success("Opened Apple-style Scanner ($cleanMode).")
            }
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open Scanner: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    fun analyzeOrbCameraScan(
        jpegBytes: ByteArray,
        question: String = "",
        mode: com.jarvislite.app.scanner.ScanMode = com.jarvislite.app.scanner.ScanMode.LIDAR_3D,
        useGoogleSearch: Boolean = true
    ) {
        if (jpegBytes.isEmpty()) {
            _state.update { it.copy(lastOverlayError = "No image captured to scan.") }
            return
        }
        val key = prefs.getApiKey()
        if (key.isEmpty()) {
            _state.update { it.copy(lastOverlayError = "Save your Gemini API key in Settings first.") }
            return
        }
        val cleanQ = question.trim().ifBlank { "Is object/document ko scan karke detail me samjhao." }
        _state.update {
            it.copy(
                isAnalyzingScreenInsight = true,
                activeScreenInsight = null,
                processingStage = JarvisProcessingStage.SCREEN_SCANNING,
                lastOverlayError = ""
            )
        }
        scope.launch {
            val honorific = nextDynamicHonorific() ?: "Sir"
            val prompt = com.jarvislite.app.scanner.VisualPromptBuilder.buildScannerPrompt(
                mode = mode,
                userQuestion = question,
                localeTag = _state.value.selectedLocale.tag,
                honorific = honorific
            )
            val res = geminiClient.analyzeVisualWithGrounding(
                apiKey = key,
                model = resolveActiveModelForRequest(),
                imageJpeg = jpegBytes,
                prompt = prompt,
                localeTag = _state.value.selectedLocale.tag,
                useGoogleSearch = useGoogleSearch,
                customInstructionsBlock = activeCustomInstructionsBlock(),
                customInstructionsReminder = activeCustomInstructionsReminder(honorific)
            )
            res.onSuccess { visual ->
                val insight = com.jarvislite.app.scanner.ScreenInsightResult(
                    id = System.currentTimeMillis(),
                    question = cleanQ,
                    answer = visual.answerText,
                    appLabel = mode.label,
                    sources = visual.sources,
                    usedWebGrounding = visual.usedWebGrounding,
                    timestampMs = System.currentTimeMillis(),
                    isCameraScan = true
                )
                val turn = ChatTurn(
                    userText = "📷 ${mode.label}: $cleanQ",
                    assistantReply = visual.answerText,
                    actionSummary = if (visual.usedWebGrounding) "Orb 3D Scan + Search" else "Orb 3D Scan",
                    timestamp = shortTimeFormatter.format(Date()),
                    isTaskOrAction = false,
                    modelUsed = visual.usedModel
                )
                _state.update { s ->
                    val updated = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
                    prefs.saveChatHistory(updated)
                    s.copy(
                        isAnalyzingScreenInsight = false,
                        processingStage = JarvisProcessingStage.NONE,
                        activeScreenInsight = insight,
                        lastVisualResult = visual,
                        visualAnalysisError = "",
                        chatHistory = updated,
                        latestAssistantReply = visual.answerText,
                        latestReplyId = nextReplyId()
                    )
                }
                appendLog(
                    LogLevel.API,
                    "Orb 3D Scan OK (${visual.usedModel}, ${visual.latencyMs}ms, sources=${visual.sources.size})"
                )
                if (!prefs.isMuted() && !MyControlAccessibilityService.isSensitiveAppActive.value) {
                    val spokenShort = ShortReplyFormatter.compress(
                        visual.answerText.replace("**", "").replace("#", ""),
                        maxWords = 38,
                        maxChars = 240,
                        maxSentences = 2
                    )
                    if (spokenShort.isNotBlank()) speakReply(spokenShort, autoFollowUp = false)
                }
            }.onFailure { err ->
                val msg = err.message ?: err.javaClass.simpleName
                _state.update {
                    it.copy(
                        isAnalyzingScreenInsight = false,
                        processingStage = JarvisProcessingStage.NONE,
                        lastOverlayError = msg
                    )
                }
                appendLog(LogLevel.ERROR, "Orb 3D Scan failed: $msg")
            }
        }
    }

    // --- v10.0 Apple Notes CRUD, Voice Dictation & Voice Q&A ---

    fun addOrUpdateAppleNote(item: com.jarvislite.app.model.AppleNoteItem): com.jarvislite.app.model.AppleNoteItem {
        val clean = item.sanitized().copy(updatedAtMs = System.currentTimeMillis())
        val existing = prefs.getAppleNotes()
        val updated = (listOf(clean) + existing.filterNot { it.id == clean.id })
            .sortedWith(compareByDescending<com.jarvislite.app.model.AppleNoteItem> { it.pinned }.thenByDescending { it.updatedAtMs })
            .take(com.jarvislite.app.model.NoteVoiceHelper.MAX_NOTES)
        val saved = prefs.saveAppleNotes(updated)
        _state.update { it.copy(appleNotes = saved, savedNotesCount = saved.size) }
        appendLog(LogLevel.INFO, "Apple Note saved: '${clean.title}' (${saved.size} total).")
        return clean
    }

    fun deleteAppleNote(id: String) {
        val updated = prefs.getAppleNotes().filterNot { it.id == id }
        val saved = prefs.saveAppleNotes(updated)
        _state.update { it.copy(appleNotes = saved, savedNotesCount = saved.size) }
        appendLog(LogLevel.INFO, "Apple Note deleted (${saved.size} left).")
    }

    fun togglePinAppleNote(id: String) {
        val updated = prefs.getAppleNotes().map { n ->
            if (n.id == id) n.copy(pinned = !n.pinned, updatedAtMs = System.currentTimeMillis()) else n
        }.sortedWith(compareByDescending<com.jarvislite.app.model.AppleNoteItem> { it.pinned }.thenByDescending { it.updatedAtMs })
        val saved = prefs.saveAppleNotes(updated)
        _state.update { it.copy(appleNotes = saved, savedNotesCount = saved.size) }
    }

    fun saveTextAsAppleNote(
        title: String,
        body: String,
        folder: com.jarvislite.app.model.NoteFolder = com.jarvislite.app.model.NoteFolder.SCANS
    ): com.jarvislite.app.model.AppleNoteItem {
        val now = System.currentTimeMillis()
        val item = com.jarvislite.app.model.AppleNoteItem(
            id = "note_${now}_${(100..999).random()}",
            title = title.ifBlank { "Jarvis Note" },
            body = body,
            folder = folder,
            pinned = false,
            createdAtMs = now,
            updatedAtMs = now
        )
        return addOrUpdateAppleNote(item)
    }

    fun openNotesScreen(): ExecutionResult {
        return try {
            val intent = Intent(appContext, com.jarvislite.app.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(com.jarvislite.app.MainActivity.EXTRA_OPEN_ROUTE, com.jarvislite.app.MainActivity.ROUTE_NOTES)
            }
            appContext.startActivity(intent)
            ExecutionResult.Success("Opened Apple Notes.")
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open Notes: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    fun startVoiceDictationForNote(noteId: String?) {
        val targetId = noteId ?: NEW_VOICE_NOTE_SENTINEL
        if (_state.value.isListening && _state.value.activeNoteDictationId == targetId) {
            stopVoiceListening()
            _state.update { it.copy(activeNoteDictationId = null) }
            return
        }
        _state.update { it.copy(activeNoteDictationId = targetId) }
        startVoiceListening(isAutoRetry = false)
    }

    private fun completeNoteDictation(noteId: String, spokenText: String) {
        val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        val cleanText = spokenText.trim()
        _state.update { it.copy(activeNoteDictationId = null) }
        if (cleanText.isEmpty()) return

        val now = System.currentTimeMillis()
        val savedItem = if (noteId == NEW_VOICE_NOTE_SENTINEL) {
            saveTextAsAppleNote(
                title = cleanText.take(48),
                body = cleanText,
                folder = com.jarvislite.app.model.NoteFolder.VOICE
            )
        } else {
            val existing = prefs.getAppleNotes().firstOrNull { it.id == noteId }
            if (existing != null) {
                val mergedBody = if (existing.body.isBlank()) cleanText else "${existing.body.trimEnd()}\n$cleanText"
                addOrUpdateAppleNote(existing.copy(body = mergedBody, updatedAtMs = now))
            } else {
                addOrUpdateAppleNote(
                    com.jarvislite.app.model.AppleNoteItem(
                        id = noteId,
                        title = cleanText.take(48),
                        body = cleanText,
                        folder = com.jarvislite.app.model.NoteFolder.VOICE,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
            }
        }
        val spoken = if (isHi) {
            "जी सर, '${savedItem.title}' नोट में लिख दिया है।"
        } else {
            "Added to your note '${savedItem.title}', Sir."
        }
        appendLog(LogLevel.INFO, "Voice dictation saved to note '${savedItem.title}'.")
        if (!prefs.isMuted() && !MyControlAccessibilityService.isSensitiveAppActive.value) {
            speakReply(spoken, autoFollowUp = false)
        }
    }

    private fun handleQuickNoteTarget(rawTarget: String): ExecutionResult {
        val isHi = _state.value.selectedLocale.tag.startsWith("hi", ignoreCase = true)
        val parsed = com.jarvislite.app.model.NoteVoiceHelper.parseVoiceCommand(rawTarget)
            ?: com.jarvislite.app.model.ParsedNoteVoiceCommand(
                kind = com.jarvislite.app.model.NoteVoiceIntentKind.ADD,
                content = rawTarget.trim()
            )
        val notes = prefs.getAppleNotes()
        return when (parsed.kind) {
            com.jarvislite.app.model.NoteVoiceIntentKind.OPEN_PAGE -> openNotesScreen()

            com.jarvislite.app.model.NoteVoiceIntentKind.CLEAR_ALL -> {
                clearSavedNotes()
                val msg = if (isHi) "जी सर, सभी नोट्स हटा दिए हैं।" else "All saved notes cleared, Sir."
                ExecutionResult.Success("Cleared all notes.", spokenOverride = msg)
            }

            com.jarvislite.app.model.NoteVoiceIntentKind.DELETE_LAST -> {
                val target = notes.maxByOrNull { it.updatedAtMs }
                    ?: return ExecutionResult.Success(
                        "No notes to delete.",
                        spokenOverride = if (isHi) "जी सर, अभी कोई नोट नहीं है।" else "No notes found to delete, Sir."
                    )
                deleteAppleNote(target.id)
                val msg = if (isHi) "जी सर, '${target.title}' नोट हटा दिया है।" else "Deleted note '${target.title}', Sir."
                ExecutionResult.Success("Deleted note '${target.title}'.", spokenOverride = msg)
            }

            com.jarvislite.app.model.NoteVoiceIntentKind.DELETE_MATCH -> {
                val match = com.jarvislite.app.model.NoteVoiceHelper.findMatchingNotes(notes, parsed.query).firstOrNull()
                    ?: return ExecutionResult.Success(
                        "Note not found.",
                        spokenOverride = if (isHi) "माफ़ कीजिए सर, '${parsed.query}' नोट नहीं मिला।" else "Couldn't find note '${parsed.query}', Sir."
                    )
                deleteAppleNote(match.id)
                val msg = if (isHi) "जी सर, '${match.title}' नोट हटा दिया है।" else "Deleted note '${match.title}', Sir."
                ExecutionResult.Success("Deleted note '${match.title}'.", spokenOverride = msg)
            }

            com.jarvislite.app.model.NoteVoiceIntentKind.READ_ALL -> {
                val spoken = com.jarvislite.app.model.NoteVoiceHelper.buildSpokenNotesSummary(notes, "", isHi)
                ExecutionResult.Success(spoken, spokenOverride = spoken)
            }

            com.jarvislite.app.model.NoteVoiceIntentKind.QUERY -> {
                val spoken = com.jarvislite.app.model.NoteVoiceHelper.buildSpokenNotesSummary(notes, parsed.query, isHi)
                ExecutionResult.Success(spoken, spokenOverride = spoken)
            }

            com.jarvislite.app.model.NoteVoiceIntentKind.APPEND -> {
                val match = if (parsed.titleHint.isNotBlank()) {
                    com.jarvislite.app.model.NoteVoiceHelper.findMatchingNotes(notes, parsed.titleHint).firstOrNull()
                } else {
                    notes.maxByOrNull { it.updatedAtMs }
                }
                val saved = if (match != null) {
                    val merged = if (match.body.isBlank()) parsed.content else "${match.body.trimEnd()}\n${parsed.content}"
                    addOrUpdateAppleNote(match.copy(body = merged, updatedAtMs = System.currentTimeMillis()))
                } else {
                    saveTextAsAppleNote(
                        title = parsed.titleHint.ifBlank { parsed.content.take(48) },
                        body = parsed.content,
                        folder = com.jarvislite.app.model.NoteFolder.VOICE
                    )
                }
                val msg = if (isHi) {
                    "जी सर, '${saved.title}' नोट में जोड़ दिया है।"
                } else {
                    "Updated note '${saved.title}', Sir."
                }
                ExecutionResult.Success("Updated note '${saved.title}'.", spokenOverride = msg)
            }

            com.jarvislite.app.model.NoteVoiceIntentKind.ADD -> {
                val content = parsed.content.ifBlank { rawTarget.trim() }
                if (content.isEmpty()) {
                    return ExecutionResult.Error("Note content is empty.")
                }
                val title = parsed.titleHint.ifBlank { content.take(48) }
                val saved = saveTextAsAppleNote(
                    title = title,
                    body = content,
                    folder = com.jarvislite.app.model.NoteFolder.VOICE
                )
                val msg = if (isHi) {
                    "जी सर, नोट सेव कर दिया है: ${saved.title}।"
                } else {
                    "Saved note '${saved.title}', Sir."
                }
                ExecutionResult.Success("Saved note '${saved.title}'.", spokenOverride = msg)
            }
        }
    }

    fun clearVisualAnalysis() {
        _state.update { it.copy(isAnalyzingVisual = false, lastVisualResult = null, visualAnalysisError = "") }
    }

    fun analyzeCameraImage(
        jpegBytes: ByteArray,
        question: String,
        mode: com.jarvislite.app.scanner.ScanMode,
        useGoogleSearch: Boolean
    ) {
        if (jpegBytes.isEmpty()) {
            _state.update { it.copy(visualAnalysisError = "No image captured to analyze.") }
            return
        }
        val key = prefs.getApiKey()
        if (key.isEmpty()) {
            _state.update { it.copy(visualAnalysisError = "Save your Gemini API key in Settings first.") }
            return
        }
        _state.update {
            it.copy(
                isAnalyzingVisual = true,
                lastVisualResult = null,
                visualAnalysisError = ""
            )
        }
        scope.launch {
            val honorific = nextDynamicHonorific() ?: "Sir"
            val prompt = com.jarvislite.app.scanner.VisualPromptBuilder.buildScannerPrompt(
                mode = mode,
                userQuestion = question,
                localeTag = _state.value.selectedLocale.tag,
                honorific = honorific
            )
            val res = geminiClient.analyzeVisualWithGrounding(
                apiKey = key,
                model = resolveActiveModelForRequest(),
                imageJpeg = jpegBytes,
                prompt = prompt,
                localeTag = _state.value.selectedLocale.tag,
                useGoogleSearch = useGoogleSearch,
                customInstructionsBlock = activeCustomInstructionsBlock(),
                customInstructionsReminder = activeCustomInstructionsReminder(honorific)
            )
            res.onSuccess { visual ->
                val userLabel = question.trim().ifBlank { "📷 ${mode.label}" }
                val turn = ChatTurn(
                    userText = userLabel,
                    assistantReply = visual.answerText,
                    actionSummary = if (visual.usedWebGrounding) "Lens + Search" else "Scanner · ${mode.label}",
                    timestamp = shortTimeFormatter.format(Date()),
                    isTaskOrAction = false,
                    modelUsed = visual.usedModel
                )
                _state.update { s ->
                    val updated = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
                    prefs.saveChatHistory(updated)
                    s.copy(
                        isAnalyzingVisual = false,
                        lastVisualResult = visual,
                        visualAnalysisError = "",
                        chatHistory = updated,
                        latestAssistantReply = visual.answerText,
                        latestReplyId = nextReplyId()
                    )
                }
                appendLog(
                    LogLevel.API,
                    "Visual Lens OK (${visual.usedModel}, ${visual.latencyMs}ms, search=${visual.usedWebGrounding}, sources=${visual.sources.size})"
                )
            }.onFailure { err ->
                val msg = err.message ?: err.javaClass.simpleName
                _state.update {
                    it.copy(
                        isAnalyzingVisual = false,
                        visualAnalysisError = msg
                    )
                }
                appendLog(LogLevel.ERROR, "Visual Lens failed: $msg")
            }
        }
    }

    fun dismissScreenInsight() {
        _state.update { it.copy(activeScreenInsight = null, isAnalyzingScreenInsight = false) }
    }

    fun speakScreenInsightNow() {
        val text = _state.value.activeScreenInsight?.answer?.trim().orEmpty()
        if (text.isNotEmpty()) {
            speakReply(text, autoFollowUp = false)
        }
    }

    private fun escalateTapToGeminiVision(
        userCommand: String,
        failedTarget: String,
        forceTaskTracker: Boolean
    ) {
        val apiKey = prefs.getApiKey()
        if (apiKey.isEmpty() || !MyControlAccessibilityService.isConnected.value || _state.value.sensitiveAppActive) {
            return
        }
        val model = resolveActiveModelForRequest()
        val localeTag = _state.value.selectedLocale.tag
        val fgPkg = MyControlAccessibilityService.foregroundPackage.value
        val honorific = nextDynamicHonorific() ?: "Sir"
        _state.update {
            it.copy(
                isProcessing = true,
                processingStage = JarvisProcessingStage.SCREEN_SCANNING
            )
        }
        activeCommandJob = scope.launch {
            val snap = captureLiveScreenSnapshotIfActive(includeScreenshot = true, forceCapture = true)
            if (snap == null || (snap.elements.isEmpty() && snap.screenshotJpeg == null)) {
                if (forceTaskTracker) {
                    currentTaskForceTracked = false
                }
                releaseWakeLock()
                val shortErr = if (localeTag.startsWith("hi", true)) {
                    "माफ़ कीजिए सर, स्क्रीन स्कैन नहीं हो सकी।"
                } else {
                    "Sorry Sir, could not capture the screen."
                }
                _state.update {
                    it.copy(
                        isProcessing = false,
                        processingStage = JarvisProcessingStage.NONE,
                        lastOverlayError = "Could not capture screen for Vision tap.",
                        latestAssistantReply = shortErr,
                        latestReplyId = nextReplyId()
                    )
                }
                speakReply(shortErr, autoFollowUp = shouldAutoFollowUpAfterError())
                return@launch
            }
            _state.update { it.copy(processingStage = JarvisProcessingStage.AI_THINKING) }
            val prompt = "Local tap for '$failedTarget' missed. Inspect the LIVE HD screenshot and reading-order UI map. " +
                "Emit ONE exact screen_action using tap_id:<id>, tap_xy:<x>,<y>, long_press_xy:<x>,<y>, or type_into:<x>,<y>|<text>|enter " +
                "(or scroll_down if below the fold) to fulfill: $userCommand"
            when (
                val res = geminiClient.interpretCommand(
                    apiKey = apiKey,
                    model = model,
                    userCommand = prompt,
                    localeTag = localeTag,
                    foregroundPackage = fgPkg,
                    recentHistory = emptyList(),
                    screenSnapshot = snap,
                    customInstructionsBlock = activeCustomInstructionsBlock(),
                    customInstructionsReminder = activeCustomInstructionsReminder(honorific),
                    linkedAppsBlock = activeLinkedAppsBlock(),
                    savedNotesBlock = activeSavedNotesBlock(),
                    replyMode = com.jarvislite.app.model.ChatReplyMode.SHORT,
                    isTaskPlanning = false
                )
            ) {
                is GeminiCallResult.Success -> {
                    _state.update { it.copy(isProcessing = false, processingStage = JarvisProcessingStage.NONE) }
                    dispatchActionOrQueue(
                        userCommand = userCommand,
                        action = res.action,
                        allowVisionRetry = false,
                        fromGemini = true,
                        forceTaskTracker = forceTaskTracker
                    )
                }
                is GeminiCallResult.Error -> {
                    releaseWakeLock()
                    val shortErr = if (localeTag.startsWith("hi", true)) "माफ़ कीजिए सर, स्क्रीन पर वह विकल्प नहीं मिला।" else "Sorry Sir, could not locate that target."
                    _state.update {
                        it.copy(
                            isProcessing = false,
                            processingStage = JarvisProcessingStage.NONE,
                            lastOverlayError = res.errorMessage,
                            latestAssistantReply = shortErr,
                            latestReplyId = nextReplyId()
                        )
                    }
                    speakReply(shortErr, autoFollowUp = shouldAutoFollowUpAfterError())
                }
            }
        }
    }

    fun askAboutLiveScreen(
        question: String,
        useGoogleSearch: Boolean = true,
        speakSummary: Boolean = true
    ) {
        if (!MyControlAccessibilityService.isConnected.value) {
            val msg = "Enable JarvisLite Screen Control in Accessibility Settings to ask about your live screen."
            appendLog(LogLevel.ERROR, msg)
            _state.update { it.copy(lastOverlayError = msg, isAnalyzingScreenInsight = false) }
            return
        }
        val fgPkg = MyControlAccessibilityService.foregroundPackage.value
        val paymentSite = MyControlAccessibilityService.activePaymentSiteLabel.value
        if (SensitiveAppBlocklist.isBlockedPackage(fgPkg) || !paymentSite.isNullOrBlank()) {
            val reason = if (!paymentSite.isNullOrBlank()) {
                "Blocked for safety: $paymentSite is a protected payment/checkout site."
            } else {
                "Blocked for safety: ${SensitiveAppBlocklist.describeBlockedPackage(fgPkg)} is protected."
            }
            appendLog(LogLevel.SAFETY, reason)
            _state.update { it.copy(lastOverlayError = reason, isAnalyzingScreenInsight = false) }
            speakReply(
                if (_state.value.selectedLocale.tag.startsWith("hi", true)) {
                    "माफ़ कीजिए सर, सुरक्षा कारणों से मैं इस बैंकिंग या पेमेंट स्क्रीन को नहीं देख सकती।"
                } else {
                    "Sorry Sir, I cannot inspect banking or payment screens for your safety."
                },
                autoFollowUp = false
            )
            return
        }
        val apiKey = prefs.getApiKey()
        if (apiKey.isEmpty()) {
            val msg = "Save your Gemini API key in Settings first."
            _state.update { it.copy(lastOverlayError = msg, isAnalyzingScreenInsight = false) }
            return
        }
        if (!_state.value.screenCastEnabled) {
            setScreenCastEnabled(true)
        }

        val cleanQ = question.trim().ifBlank {
            if (_state.value.selectedLocale.tag.startsWith("hi", true)) {
                "Is screen par kya dikh raha hai? Mukhya jankari aur explanation batao."
            } else {
                "Explain what is on this screen clearly and concisely."
            }
        }
        _state.update {
            it.copy(
                isAnalyzingScreenInsight = true,
                processingStage = JarvisProcessingStage.SCREEN_SCANNING,
                lastOverlayError = ""
            )
        }
        scope.launch {
            val snapshot = withTimeoutOrNull(3500L) {
                suspendCancellableCoroutine<ScreenSnapshot?> { cont ->
                    MyControlAccessibilityService.captureLiveSnapshot(includeScreenshot = true) { snap ->
                        if (cont.isActive) cont.resume(snap)
                    }
                }
            }
            if (snapshot == null || (snapshot.elements.isEmpty() && snapshot.screenshotJpeg == null)) {
                _state.update {
                    it.copy(
                        isAnalyzingScreenInsight = false,
                        processingStage = JarvisProcessingStage.NONE,
                        lastOverlayError = "Could not capture the active screen."
                    )
                }
                return@launch
            }
            _state.update { it.copy(processingStage = JarvisProcessingStage.AI_THINKING) }
            val historySnapshot = synchronized(liveCastHistory) {
                if (snapshot.packageName != liveCastHistoryPkg) {
                    liveCastHistory.clear()
                    liveCastHistoryPkg = snapshot.packageName
                }
                liveCastHistory.toList()
            }
            val appLabel = snapshot.packageName.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }.ifBlank { "App" }
            val honorific = nextDynamicHonorific() ?: "Sir"
            val prompt = com.jarvislite.app.scanner.VisualPromptBuilder.buildLiveScreenPrompt(
                question = cleanQ,
                appLabel = appLabel,
                localeTag = _state.value.selectedLocale.tag,
                honorific = honorific,
                recentScreenHistory = historySnapshot
            )
            val res = geminiClient.analyzeVisualWithGrounding(
                apiKey = apiKey,
                model = resolveActiveModelForRequest(),
                imageJpeg = snapshot.screenshotJpeg,
                prompt = prompt,
                localeTag = _state.value.selectedLocale.tag,
                useGoogleSearch = useGoogleSearch,
                screenContextText = snapshot.toPromptContext(),
                customInstructionsBlock = activeCustomInstructionsBlock(),
                customInstructionsReminder = activeCustomInstructionsReminder(honorific)
            )
            res.onSuccess { visual ->
                synchronized(liveCastHistory) {
                    liveCastHistory.add(cleanQ to visual.answerText.take(400))
                    while (liveCastHistory.size > 4) liveCastHistory.removeAt(0)
                }
                val insight = com.jarvislite.app.scanner.ScreenInsightResult(
                    id = System.currentTimeMillis(),
                    question = cleanQ,
                    answer = visual.answerText,
                    appLabel = appLabel,
                    sources = visual.sources,
                    usedWebGrounding = visual.usedWebGrounding,
                    timestampMs = System.currentTimeMillis()
                )
                val turn = ChatTurn(
                    userText = "✦ Screen ($appLabel): $cleanQ",
                    assistantReply = visual.answerText,
                    actionSummary = if (visual.usedWebGrounding) "Ask Screen + Search" else "Ask Screen",
                    timestamp = shortTimeFormatter.format(Date()),
                    isTaskOrAction = false,
                    modelUsed = visual.usedModel
                )
                _state.update { s ->
                    val updated = (s.chatHistory + turn).takeLast(MAX_CHAT_HISTORY)
                    prefs.saveChatHistory(updated)
                    s.copy(
                        isAnalyzingScreenInsight = false,
                        processingStage = JarvisProcessingStage.NONE,
                        activeScreenInsight = insight,
                        chatHistory = updated,
                        latestAssistantReply = visual.answerText,
                        latestReplyId = nextReplyId()
                    )
                }
                appendLog(
                    LogLevel.API,
                    "Ask Screen OK on $appLabel (${visual.usedModel}, ${visual.latencyMs}ms, sources=${visual.sources.size})"
                )
                if (speakSummary) {
                    val spokenShort = ShortReplyFormatter.compress(
                        visual.answerText.replace("**", "").replace("#", ""),
                        maxWords = 38,
                        maxChars = 260,
                        maxSentences = 2
                    )
                    if (spokenShort.isNotBlank()) speakReply(spokenShort, autoFollowUp = shouldAutoContinue(ActionType.NONE))
                }
            }.onFailure { err ->
                val msg = err.message ?: err.javaClass.simpleName
                _state.update {
                    it.copy(
                        isAnalyzingScreenInsight = false,
                        processingStage = JarvisProcessingStage.NONE,
                        lastOverlayError = msg
                    )
                }
                appendLog(LogLevel.ERROR, "Ask Screen failed: $msg")
            }
        }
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
        private const val MAX_CHAT_HISTORY = 60
        private const val MAX_CONSECUTIVE_AUTO_ERRORS = 5
        private const val AUTO_LISTEN_TIMEOUT_MS = 12_000L
        private const val NEW_VOICE_NOTE_SENTINEL = "__new_voice_note__"

        private val APP_LAUNCH_DELAY_ACTIONS = setOf(
            ActionType.OPEN_APP,
            ActionType.PLAY_YOUTUBE,
            ActionType.SEARCH_WEB,
            ActionType.NAVIGATE_MAPS,
            ActionType.OPEN_CAMERA,
            ActionType.OPEN_SETTINGS
        )

        @Volatile
        private var INSTANCE: JarvisEngine? = null

        fun getInstance(context: Context): JarvisEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: JarvisEngine(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
