package com.jarvislite.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.overlay.JarvisOverlayService
import com.jarvislite.app.security.BiometricAuthHelper
import com.jarvislite.app.ui.screens.AppLockScreen
import com.jarvislite.app.ui.screens.HomeScreen
import com.jarvislite.app.ui.screens.InstructionsScreen
import com.jarvislite.app.ui.screens.LinkedAppsScreen
import com.jarvislite.app.ui.screens.ChatScreen
import com.jarvislite.app.ui.screens.NotesScreen
import com.jarvislite.app.ui.screens.OrbCustomizerScreen
import com.jarvislite.app.ui.screens.RemindersScreen
import com.jarvislite.app.ui.screens.ScannerLensScreen
import com.jarvislite.app.ui.screens.SettingsScreen
import com.jarvislite.app.ui.screens.TapTrainingScreen
import com.jarvislite.app.ui.screens.UserGuideScreen
import com.jarvislite.app.ui.screens.VoiceSecurityScreen
import com.jarvislite.app.ui.theme.JarvisLiteTheme
import com.jarvislite.app.viewmodel.AssistantViewModel

private enum class AppRoute {
    HOME,
    CHAT,
    NOTES,
    REMINDERS,
    SCANNER,
    SETTINGS,
    GUIDE,
    INSTRUCTIONS,
    VOICE_SECURITY,
    LINKED_APPS,
    ORB_CUSTOMIZER,
    TAP_TRAINING
}

class MainActivity : ComponentActivity() {

    private var pendingIntentRoute by mutableStateOf<String?>(null)
    private var pendingScannerMode by mutableStateOf("document")

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntentRoute = intent.getStringExtra(EXTRA_OPEN_ROUTE)
        intent.getStringExtra(EXTRA_SCANNER_MODE)?.let { pendingScannerMode = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingIntentRoute = intent?.getStringExtra(EXTRA_OPEN_ROUTE)
        intent?.getStringExtra(EXTRA_SCANNER_MODE)?.let { pendingScannerMode = it }

        setContent {
            val assistantViewModel: AssistantViewModel = viewModel()
            val uiState by assistantViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.starkHudTheme) {
                runCatching {
                    val barColor = if (uiState.starkHudTheme) {
                        android.graphics.Color.parseColor("#000000")
                    } else {
                        android.graphics.Color.parseColor("#F2F2F7")
                    }
                    window.statusBarColor = barColor
                    window.navigationBarColor = barColor
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !uiState.starkHudTheme
                    controller.isAppearanceLightNavigationBars = !uiState.starkHudTheme
                }
            }

            JarvisLiteTheme(starkHud = uiState.starkHudTheme) {
                var currentRoute by rememberSaveable { mutableStateOf(AppRoute.HOME) }
                var instructionsInitialTab by rememberSaveable { mutableStateOf(0) }
                var homeModalInitialMode by rememberSaveable { mutableStateOf<String?>(null) }
                var pendingAutoStartOverlay by rememberSaveable { mutableStateOf(false) }
                var suppressNextAutoLock by remember { mutableStateOf(false) }

                androidx.compose.runtime.LaunchedEffect(pendingIntentRoute) {
                    when (pendingIntentRoute) {
                        ROUTE_CHAT -> {
                            currentRoute = AppRoute.CHAT
                            pendingIntentRoute = null
                        }
                        ROUTE_NOTES -> {
                            currentRoute = AppRoute.NOTES
                            pendingIntentRoute = null
                        }
                        ROUTE_REMINDERS -> {
                            currentRoute = AppRoute.REMINDERS
                            pendingIntentRoute = null
                        }
                        ROUTE_SCANNER -> {
                            currentRoute = AppRoute.SCANNER
                            pendingIntentRoute = null
                        }
                        ROUTE_LINKED_APPS -> {
                            currentRoute = AppRoute.LINKED_APPS
                            pendingIntentRoute = null
                        }
                        ROUTE_ORB_CUSTOMIZER -> {
                            currentRoute = AppRoute.ORB_CUSTOMIZER
                            pendingIntentRoute = null
                        }
                        ROUTE_TAP_TRAINING -> {
                            currentRoute = AppRoute.TAP_TRAINING
                            pendingIntentRoute = null
                        }
                    }
                }

                val triggerBiometricUnlock: () -> Unit = {
                    BiometricAuthHelper.authenticate(
                        activity = this@MainActivity,
                        title = "Unlock J.A.R.V.I.S.",
                        subtitle = "Touch fingerprint sensor to open Jarvis",
                        onSuccess = { assistantViewModel.unlockWithBiometric() },
                        onFallbackToPasscode = { /* Keep passcode keypad visible */ },
                        onError = { err -> assistantViewModel.logUiMessage(LogLevel.INFO, "Biometric: $err") }
                    )
                }

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    assistantViewModel.refreshSystemStatuses()
                    assistantViewModel.logUiMessage(
                        if (granted) LogLevel.INFO else LogLevel.ERROR,
                        if (granted) "Microphone permission granted."
                        else "Microphone permission denied. Tap Mic badge to enable in Settings."
                    )
                }

                val cameraPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    assistantViewModel.refreshSystemStatuses()
                    assistantViewModel.logUiMessage(
                        if (granted) LogLevel.INFO else LogLevel.ERROR,
                        if (granted) "Camera permission granted (Apple Scanner & Visual Lens ready)."
                        else "Camera permission denied. You can still import photos from Gallery."
                    )
                }

                val contactsPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    assistantViewModel.refreshSystemStatuses()
                    assistantViewModel.logUiMessage(
                        if (granted) LogLevel.INFO else LogLevel.ERROR,
                        if (granted) "Contacts permission granted (call/WhatsApp by name enabled)."
                        else "Contacts permission denied (you can still call by phone number)."
                    )
                }

                val notificationsPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { _ ->
                    if (Settings.canDrawOverlays(this@MainActivity)) {
                        startOverlayService(assistantViewModel)
                    }
                }

                val systemVoiceLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                        val spoken = matches?.firstOrNull()?.trim().orEmpty()
                        if (spoken.isNotEmpty()) {
                            assistantViewModel.handleSystemVoiceResult(spoken)
                        } else {
                            assistantViewModel.logUiMessage(LogLevel.ERROR, "Google Mic popup returned empty text.")
                        }
                    }
                }

                val requestOverlayToggle: () -> Unit = {
                    if (uiState.isOverlayRunning) {
                        pendingAutoStartOverlay = false
                        stopOverlayService(assistantViewModel)
                    } else if (!Settings.canDrawOverlays(this@MainActivity)) {
                        pendingAutoStartOverlay = true
                        suppressNextAutoLock = true
                        assistantViewModel.logUiMessage(
                            LogLevel.INFO,
                            "Grant 'Display over other apps' permission — Floating Orb will auto-start when you return."
                        )
                        openOverlayPermissionSettings()
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        suppressNextAutoLock = true
                        runCatching { notificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    } else {
                        startOverlayService(assistantViewModel)
                    }
                }

                val toggleScreenCast: () -> Unit = {
                    if (uiState.screenCastEnabled) {
                        assistantViewModel.setScreenCastEnabled(false)
                    } else if (!uiState.accessibilityServiceConnected) {
                        suppressNextAutoLock = true
                        assistantViewModel.logUiMessage(
                            LogLevel.INFO,
                            "Enable 'Jarvis Screen Control' in Accessibility Settings first to activate Live Screen Cast."
                        )
                        openAccessibilitySettings()
                    } else {
                        assistantViewModel.setScreenCastEnabled(true)
                        if (!uiState.isOverlayRunning) {
                            if (Settings.canDrawOverlays(this@MainActivity)) {
                                startOverlayService(assistantViewModel)
                            } else {
                                pendingAutoStartOverlay = true
                                suppressNextAutoLock = true
                                assistantViewModel.logUiMessage(
                                    LogLevel.INFO,
                                    "Grant 'Display over other apps' so the Floating Orb can cast and tap over other apps."
                                )
                                openOverlayPermissionSettings()
                            }
                        }
                    }
                }

                val launchGoogleMicPopup: () -> Unit = {
                    suppressNextAutoLock = true
                    val voiceIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, uiState.selectedLocale.tag)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak Hindi, Hinglish or English...")
                    }
                    runCatching {
                        systemVoiceLauncher.launch(voiceIntent)
                    }.onFailure { e ->
                        assistantViewModel.logUiMessage(
                            LogLevel.ERROR,
                            "Google Mic popup unavailable: ${e.message ?: e.javaClass.simpleName}"
                        )
                    }
                }

                val toggleHandsFreeSmart: (Boolean) -> Unit = { enabled ->
                    assistantViewModel.toggleHandsFreeMode(enabled)
                    if (enabled && !uiState.isOverlayRunning) {
                        if (Settings.canDrawOverlays(this@MainActivity)) {
                            startOverlayService(assistantViewModel)
                        } else {
                            assistantViewModel.logUiMessage(
                                LogLevel.INFO,
                                "Auto-Listen ON (foreground). Grant Background Orb overlay permission for cross-app Auto-Listen."
                            )
                        }
                    }
                }

                val toggleWakeWordSmart: (Boolean) -> Unit = { enabled ->
                    assistantViewModel.setWakeWordAlwaysOn(enabled)
                    if (enabled && !uiState.isOverlayRunning) {
                        if (Settings.canDrawOverlays(this@MainActivity)) {
                            startOverlayService(assistantViewModel)
                        } else {
                            assistantViewModel.logUiMessage(
                                LogLevel.INFO,
                                "'Hey Jarvis' ON (foreground). Grant Background Orb overlay permission for cross-app wake word."
                            )
                        }
                    }
                }

                DisposableEffect(this) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> {
                                assistantViewModel.refreshSystemStatuses()
                                assistantViewModel.onAppResumed(suppressNextAutoLock)
                                assistantViewModel.setUiInForeground(true)
                                suppressNextAutoLock = false
                                val liveState = assistantViewModel.uiState.value
                                if (pendingAutoStartOverlay && Settings.canDrawOverlays(this@MainActivity)) {
                                    pendingAutoStartOverlay = false
                                    startOverlayService(assistantViewModel)
                                } else if (liveState.isOverlayRunning && !liveState.overlayMicFgsActive && liveState.micPermissionGranted) {
                                    window.decorView.postDelayed({
                                        if (!isFinishing && !isDestroyed && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                            refreshOverlayServiceFgs()
                                        }
                                    }, 400L)
                                }
                            }
                            Lifecycle.Event.ON_PAUSE -> {
                                assistantViewModel.setUiInForeground(false)
                            }
                            Lifecycle.Event.ON_STOP -> {
                                assistantViewModel.onAppBackgrounded()
                            }
                            else -> Unit
                        }
                    }
                    lifecycle.addObserver(observer)
                    onDispose {
                        assistantViewModel.setUiInForeground(false)
                        lifecycle.removeObserver(observer)
                    }
                }

                BackHandler(enabled = !uiState.isAppLocked && currentRoute != AppRoute.HOME) {
                    if (currentRoute == AppRoute.SETTINGS) {
                        assistantViewModel.resetApiTestResult()
                    }
                    currentRoute = AppRoute.HOME
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (currentRoute) {
                        AppRoute.GUIDE -> {
                            UserGuideScreen(
                                uiState = uiState,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onRequestMicPermission = {
                                    suppressNextAutoLock = true
                                    runCatching { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                                },
                                onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                                onToggleOverlay = requestOverlayToggle,
                                onToggleScreenCast = toggleScreenCast,
                                onRequestBatteryExemption = {
                                    suppressNextAutoLock = true
                                    requestIgnoreBatteryOptimizations(assistantViewModel)
                                },
                                onOpenOemBgPermissions = {
                                    suppressNextAutoLock = true
                                    openOemBackgroundPermissions()
                                },
                                onOpenAccessibilitySettings = {
                                    suppressNextAutoLock = true
                                    openAccessibilitySettings()
                                },
                                onTryCommand = { cmd ->
                                    currentRoute = AppRoute.HOME
                                    assistantViewModel.runQuickCommand(cmd)
                                }
                            )
                        }

                        AppRoute.INSTRUCTIONS -> {
                            InstructionsScreen(
                                uiState = uiState,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onToggleEnabled = { assistantViewModel.setCustomInstructionsEnabled(it) },
                                onAddInstruction = { assistantViewModel.addCustomInstruction(it) },
                                onAddAdvancedInstruction = { text, cat, trig, dir, prio ->
                                    assistantViewModel.addAdvancedCustomInstruction(text, cat, trig, dir, prio)
                                },
                                onUpdateInstruction = { id, text ->
                                    assistantViewModel.updateCustomInstruction(id, text)
                                },
                                onUpdateAdvancedInstruction = { id, text, cat, trig, dir, prio ->
                                    assistantViewModel.updateAdvancedCustomInstruction(id, text, cat, trig, dir, prio)
                                },
                                onTestInstruction = { assistantViewModel.testCustomInstruction(it) },
                                onToggleInstruction = { assistantViewModel.toggleCustomInstruction(it) },
                                onDeleteInstruction = { assistantViewModel.deleteCustomInstruction(it) },
                                onClearAll = { assistantViewModel.clearCustomInstructions() },
                                initialTab = instructionsInitialTab,
                                onToggleOperatingManual = { assistantViewModel.setOperatingManualEnabled(it) },
                                onSaveOperatingManualNotes = { assistantViewModel.setOperatingManualCustomText(it) },
                                onTogglePermanentHumor = { assistantViewModel.setPermanentHumorEnabled(it) }
                            )
                        }

                        AppRoute.VOICE_SECURITY -> {
                            VoiceSecurityScreen(
                                uiState = uiState,
                                voiceRmsFlow = assistantViewModel.voiceRmsFlow,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onSetAppLockEnabled = { assistantViewModel.setAppLockEnabled(it) },
                                onSetFingerprintUnlockEnabled = { assistantViewModel.setFingerprintUnlockEnabled(it) },
                                onSetAppLockTimeout = { assistantViewModel.setAppLockTimeout(it) },
                                onSetOwnerPasscode = { pin, name -> assistantViewModel.setOwnerPasscode(pin, name) },
                                onAddAllowedPasscodeUser = { name, pin -> assistantViewModel.addAllowedPasscodeUser(name, pin) },
                                onToggleAllowedPasscodeUser = { assistantViewModel.toggleAllowedPasscodeUser(it) },
                                onDeleteAllowedPasscodeUser = { assistantViewModel.deleteAllowedPasscodeUser(it) },
                                onLockAppNow = { assistantViewModel.lockAppNow() },
                                onVerifyOwnerPasscode = { assistantViewModel.verifyOwnerPasscode(it) },
                                onTriggerOwnerFingerprint = triggerBiometricUnlock,
                                onOpenBiometricSettings = {
                                    suppressNextAutoLock = true
                                    BiometricAuthHelper.openBiometricEnrollSettings(this@MainActivity)
                                },
                                onSetVoiceLockEnabled = { assistantViewModel.setVoiceLockEnabled(it) },
                                onSetVoiceLockSensitivity = { assistantViewModel.setVoiceLockSensitivity(it) },
                                onStartVoiceEnrollment = { name, isOwner -> assistantViewModel.startVoiceEnrollment(name, isOwner) },
                                onRecordNextEnrollmentSample = { assistantViewModel.recordNextEnrollmentSample() },
                                onStopVoiceRecording = { assistantViewModel.stopVoiceListening() },
                                onCancelVoiceEnrollment = { assistantViewModel.cancelVoiceEnrollment() },
                                onToggleVoiceProfile = { assistantViewModel.toggleVoiceProfile(it) },
                                onDeleteVoiceProfile = { assistantViewModel.deleteVoiceProfile(it) },
                                onSetNoiseCancellationLevel = { assistantViewModel.setNoiseCancellationLevel(it) },
                                onSetWakeWordAutoListenOnly = { assistantViewModel.setWakeWordAutoListenOnly(it) },
                                onSetWakeWordAlwaysOn = toggleWakeWordSmart,
                                onSetSpeechPauseMode = { assistantViewModel.setSpeechPauseMode(it) },
                                onRequestMicPermission = {
                                    suppressNextAutoLock = true
                                    runCatching { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                                },
                                onSetPatternLearningEnabled = { assistantViewModel.setPatternLearningEnabled(it) },
                                onSetTurboSpeedMode = { assistantViewModel.setTurboSpeedMode(it) },
                                onTeachCustomPattern = { phrase, action, target ->
                                    assistantViewModel.teachCustomPattern(phrase, action, target)
                                },
                                onTogglePinPattern = { assistantViewModel.togglePinPattern(it) },
                                onDeleteLearnedPattern = { assistantViewModel.deleteLearnedPattern(it) },
                                onClearLearnedPatterns = { assistantViewModel.clearLearnedPatterns() }
                            )
                        }

                        AppRoute.LINKED_APPS -> {
                            LinkedAppsScreen(
                                uiState = uiState,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onLoadInstalledApps = { assistantViewModel.loadInstalledAppsForLinking() },
                                onOpenNotificationListenerSettings = {
                                    suppressNextAutoLock = true
                                    runCatching {
                                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                    }.onFailure {
                                        openAppSettings()
                                    }
                                },
                                onLinkApp = { pkg, name, alias, readInfo, control, notes, pinned, syncNotif, autoCache, endpointUrl, endpointHeader ->
                                    assistantViewModel.linkPersonalApp(
                                        pkg, name, alias, readInfo, control, notes, pinned,
                                        syncNotif, autoCache, endpointUrl, endpointHeader
                                    )
                                },
                                onLinkWebSource = { name, alias, endpointUrl, endpointHeader, notes, pinned ->
                                    assistantViewModel.linkWebDataSource(name, alias, endpointUrl, endpointHeader, notes, pinned)
                                },
                                onUpdateLinkedApp = { assistantViewModel.updateLinkedApp(it) },
                                onUnlinkApp = { assistantViewModel.unlinkPersonalApp(it) },
                                onOpenLinkedApp = { assistantViewModel.openLinkedApp(it) },
                                onReadLinkedAppInfo = { assistantViewModel.readLinkedAppInfo(it) },
                                onAskAllBriefing = { assistantViewModel.askAllLinkedAppsBriefing() },
                                onClearVaultData = { assistantViewModel.clearLinkedAppVaultData(it) }
                            )
                        }

                        AppRoute.TAP_TRAINING -> {
                            TapTrainingScreen(
                                uiState = uiState,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onLoadInstalledApps = { assistantViewModel.loadInstalledAppsForLinking() },
                                onOpenAccessibilitySettings = {
                                    suppressNextAutoLock = true
                                    openAccessibilitySettings()
                                },
                                onStartRecording = { name, trigger, pkg, appLabel ->
                                    assistantViewModel.startTapTrainingRecording(name, trigger, pkg, appLabel)
                                    if (!uiState.isOverlayRunning && Settings.canDrawOverlays(this@MainActivity)) {
                                        startOverlayService(assistantViewModel)
                                    }
                                    if (pkg.isNotBlank()) {
                                        assistantViewModel.openLinkedApp(pkg)
                                    } else {
                                        suppressNextAutoLock = true
                                        runCatching { moveTaskToBack(true) }
                                    }
                                },
                                onStopAndSave = { assistantViewModel.stopTapTrainingRecordingAndSave() },
                                onCancelRecording = { assistantViewModel.cancelTapTrainingRecording() },
                                onAddManualStep = { kind, x, y, label, text ->
                                    assistantViewModel.addManualTapTrainingStep(kind, x, y, label, text)
                                },
                                onUndoStep = { assistantViewModel.undoLastRecordedTapStep() },
                                onRemoveStepAt = { assistantViewModel.removeRecordedTapStepAt(it) },
                                onUpdateStepDelay = { idx, ms -> assistantViewModel.updateRecordedTapStepDelay(idx, ms) },
                                onRunMacro = {
                                    suppressNextAutoLock = true
                                    assistantViewModel.runTrainedTapMacro(it)
                                },
                                onToggleMacro = { assistantViewModel.toggleTrainedTapMacro(it) },
                                onDeleteMacro = { assistantViewModel.deleteTrainedTapMacro(it) },
                                onUpdateMacro = { assistantViewModel.updateTrainedTapMacro(it) }
                            )
                        }

                        AppRoute.ORB_CUSTOMIZER -> {
                            OrbCustomizerScreen(
                                uiState = uiState,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onOpacityChange = { assistantViewModel.updateOrbHudOpacity(it) },
                                onToggleBuiltIn = { assistantViewModel.toggleOrbHudBuiltIn(it) },
                                onToggleShowLegend = { assistantViewModel.setOrbHudShowLegend(it) },
                                onToggleShowTaskChip = { assistantViewModel.setOrbHudShowTaskChip(it) },
                                onAddCustomButton = { label, command, pkg, isTask ->
                                    assistantViewModel.addOrbCustomButton(label, command, pkg, isTask)
                                },
                                onRemoveCustomButton = { assistantViewModel.removeOrbCustomButton(it) },
                                onResetDefaults = { assistantViewModel.resetOrbHudConfig() }
                            )
                        }

                        AppRoute.CHAT -> {
                            ChatScreen(
                                uiState = uiState,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onSendMessage = { msg, asTask -> assistantViewModel.sendChatMessage(msg, asTask) },
                                onToggleListening = { assistantViewModel.toggleVoiceListening() },
                                onToggleMute = { assistantViewModel.toggleMute() },
                                onSpeakText = { assistantViewModel.speakTextNow(it) },
                                onStopSpeaking = { assistantViewModel.stopSpeakingNow() },
                                onChatReplyModeSelected = { assistantViewModel.setChatReplyMode(it) },
                                onClearChat = { assistantViewModel.clearConversationHistory() },
                                onCancelCommand = { assistantViewModel.cancelCurrentCommand() },
                                onDismissTaskPlan = { assistantViewModel.dismissActiveTaskPlan() },
                                onRerunTaskPlan = { assistantViewModel.rerunTaskPlan(it) },
                                onRetryFailedTaskStep = { assistantViewModel.retryFailedTaskStep() },
                                onSkipFailedTaskStep = { assistantViewModel.skipFailedTaskStep() },
                                onOpenAskScreen = {
                                    homeModalInitialMode = com.jarvislite.app.ui.components.GeminiModalMode.ASK_SCREEN
                                    currentRoute = AppRoute.HOME
                                }
                            )
                        }

                        AppRoute.NOTES -> {
                            NotesScreen(
                                uiState = uiState,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onSaveNote = { assistantViewModel.addOrUpdateAppleNote(it) },
                                onDeleteNote = { assistantViewModel.deleteAppleNote(it) },
                                onTogglePin = { assistantViewModel.togglePinAppleNote(it) },
                                onSpeakText = { assistantViewModel.speakTextNow(it) },
                                onStartVoiceDictation = { noteId -> assistantViewModel.startVoiceDictationForNote(noteId) },
                                onAskAboutNote = { prompt ->
                                    currentRoute = AppRoute.CHAT
                                    assistantViewModel.sendChatMessage(prompt, forceTask = false)
                                }
                            )
                        }

                        AppRoute.REMINDERS -> {
                            RemindersScreen(
                                uiState = uiState,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onSaveReminder = { assistantViewModel.addOrUpdateReminder(it) },
                                onToggleEnabled = { assistantViewModel.toggleReminderEnabled(it) },
                                onMarkCompleted = { assistantViewModel.markReminderCompleted(it) },
                                onSnoozeNow = { id, mins -> assistantViewModel.snoozeReminderNow(id, mins) },
                                onDeleteReminder = { assistantViewModel.deleteReminder(it) },
                                onSaveDefaults = { assistantViewModel.updateReminderDefaults(it) },
                                onOpenExactAlarmSettings = {
                                    suppressNextAutoLock = true
                                    openExactAlarmSettings()
                                },
                                onOpenNotificationSettings = {
                                    suppressNextAutoLock = true
                                    openAppSettings()
                                },
                                onStartVoiceListening = { assistantViewModel.toggleVoiceListening() }
                            )
                        }

                        AppRoute.SCANNER -> {
                            ScannerLensScreen(
                                uiState = uiState,
                                initialModeId = pendingScannerMode,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onRequestCameraPermission = {
                                    suppressNextAutoLock = true
                                    runCatching { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                                },
                                onAnalyzeImage = { bytes, question, mode, useSearch ->
                                    assistantViewModel.analyzeCameraImage(bytes, question, mode, useSearch)
                                },
                                onClearAnalysis = { assistantViewModel.clearVisualAnalysis() },
                                onSpeakText = { assistantViewModel.speakTextNow(it) },
                                onOpenChat = { currentRoute = AppRoute.CHAT },
                                onSaveToNotes = { title, body ->
                                    assistantViewModel.saveTextAsAppleNote(
                                        title = title,
                                        body = body,
                                        folder = com.jarvislite.app.model.NoteFolder.SCANS
                                    )
                                }
                            )
                        }

                        AppRoute.SETTINGS -> {
                            SettingsScreen(
                                uiState = uiState,
                                onNavigateBack = { currentRoute = AppRoute.HOME },
                                onOpenGuide = { currentRoute = AppRoute.GUIDE },
                                onOpenNotes = { currentRoute = AppRoute.NOTES },
                                onOpenTapTraining = { currentRoute = AppRoute.TAP_TRAINING },
                                onOpenInstructions = {
                                    instructionsInitialTab = 0
                                    currentRoute = AppRoute.INSTRUCTIONS
                                },
                                onOpenOperatingManual = {
                                    instructionsInitialTab = 1
                                    currentRoute = AppRoute.INSTRUCTIONS
                                },
                                onToggleOperatingManual = { assistantViewModel.setOperatingManualEnabled(it) },
                                onOpenLinkedApps = { currentRoute = AppRoute.LINKED_APPS },
                                onOpenOrbCustomizer = { currentRoute = AppRoute.ORB_CUSTOMIZER },
                                onOpenReminders = { currentRoute = AppRoute.REMINDERS },
                                onOpenScanner = {
                                    pendingScannerMode = "lidar"
                                    currentRoute = AppRoute.SCANNER
                                },
                                onOpenVoiceSecurity = { currentRoute = AppRoute.VOICE_SECURITY },
                                onSaveSettings = { key, model, confirmAll ->
                                    assistantViewModel.saveSettings(key, model, confirmAll)
                                },
                                onClearApiKey = { assistantViewModel.clearApiKey() },
                                onTestConnection = { key, model ->
                                    assistantViewModel.testApiConnection(key, model)
                                },
                                onResetTestResult = { assistantViewModel.resetApiTestResult() },
                                onFetchAvailableModels = { assistantViewModel.fetchAvailableGeminiModels() },
                                onChatReplyModeSelected = { assistantViewModel.setChatReplyMode(it) },
                                onVoiceModeSelected = { assistantViewModel.setVoiceCaptureMode(it) },
                                onToggleFastLocalMode = { assistantViewModel.toggleFastLocalMode(it) },
                                onToggleHandsFreeMode = toggleHandsFreeSmart,
                                onToggleWakeWordAlwaysOn = toggleWakeWordSmart,
                                onToggleShowCancelButton = { assistantViewModel.setShowCancelCommandButton(it) },
                                onSpeechPauseModeSelected = { assistantViewModel.setSpeechPauseMode(it) },
                                onToggleScreenCast = toggleScreenCast,
                                onToggleStarkHudTheme = { assistantViewModel.toggleStarkHudTheme(it) },
                                onToggleOverlay = requestOverlayToggle,
                                onRequestBatteryExemption = {
                                    suppressNextAutoLock = true
                                    requestIgnoreBatteryOptimizations(assistantViewModel)
                                },
                                onOpenOemBgPermissions = {
                                    suppressNextAutoLock = true
                                    openOemBackgroundPermissions()
                                },
                                onClearConversationMemory = { assistantViewModel.clearConversationHistory() },
                                onClearSavedNotes = { assistantViewModel.clearSavedNotes() },
                                onTestJarvisVoice = { assistantViewModel.testJarvisVoice() },
                                onCycleFemaleVoice = { assistantViewModel.cycleFemaleTtsVoice() }
                            )
                        }

                        AppRoute.HOME -> {
                            HomeScreen(
                                uiState = uiState,
                                voiceRmsFlow = assistantViewModel.voiceRmsFlow,
                                onOpenChat = { currentRoute = AppRoute.CHAT },
                                onOpenNotes = { currentRoute = AppRoute.NOTES },
                                onOpenReminders = { currentRoute = AppRoute.REMINDERS },
                                onOpenScanner = {
                                    pendingScannerMode = "lidar"
                                    currentRoute = AppRoute.SCANNER
                                },
                                onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                                onOpenGuide = { currentRoute = AppRoute.GUIDE },
                                onOpenInstructions = {
                                    instructionsInitialTab = 0
                                    currentRoute = AppRoute.INSTRUCTIONS
                                },
                                onOpenOperatingManual = {
                                    instructionsInitialTab = 1
                                    currentRoute = AppRoute.INSTRUCTIONS
                                },
                                onToggleOperatingManual = { assistantViewModel.setOperatingManualEnabled(it) },
                                onOpenLinkedApps = { currentRoute = AppRoute.LINKED_APPS },
                                onOpenOrbCustomizer = { currentRoute = AppRoute.ORB_CUSTOMIZER },
                                onOpenTapTraining = { currentRoute = AppRoute.TAP_TRAINING },
                                onOpenVoiceSecurity = { currentRoute = AppRoute.VOICE_SECURITY },
                                homeModalInitialMode = homeModalInitialMode,
                                onConsumeModalInitialMode = { homeModalInitialMode = null },
                                onAskAboutLiveScreen = { q, useSearch ->
                                    assistantViewModel.askAboutLiveScreen(q, useSearch, speakSummary = true)
                                },
                                onDismissScreenInsight = { assistantViewModel.dismissScreenInsight() },
                                onSpeakScreenInsight = { assistantViewModel.speakScreenInsightNow() },
                                onSaveInsightAsNote = { title, body ->
                                    assistantViewModel.saveTextAsAppleNote(
                                        title = title,
                                        body = body,
                                        folder = com.jarvislite.app.model.NoteFolder.SCANS
                                    )
                                },
                                onReadLinkedAppInfo = { assistantViewModel.readLinkedAppInfo(it) },
                                onStartVoiceGuidedTask = { assistantViewModel.startVoiceGuidedTask() },
                                onSendChatFromModal = { msg ->
                                    currentRoute = AppRoute.CHAT
                                    assistantViewModel.sendChatMessage(msg, forceTask = false)
                                },
                                onChatReplyModeSelected = { assistantViewModel.setChatReplyMode(it) },
                                onLockNow = { assistantViewModel.lockAppNow() },
                                onToggleOverlay = requestOverlayToggle,
                                onToggleScreenCast = toggleScreenCast,
                                onTakeScreenshot = { assistantViewModel.triggerVoiceScreenshot() },
                                onToggleScreenRecord = {
                                    suppressNextAutoLock = true
                                    assistantViewModel.toggleScreenRecording()
                                },
                                onToggleTheme = { assistantViewModel.toggleStarkHudTheme(!uiState.starkHudTheme) },
                                onMicBadgeClick = {
                                    suppressNextAutoLock = true
                                    if (uiState.micPermissionGranted) openAppSettings()
                                    else runCatching { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                                },
                                onOpenAccessibilitySettings = {
                                    suppressNextAutoLock = true
                                    openAccessibilitySettings()
                                },
                                onRequestBatteryOptimization = {
                                    suppressNextAutoLock = true
                                    requestIgnoreBatteryOptimizations(assistantViewModel)
                                },
                                onRequestContactsPermission = {
                                    suppressNextAutoLock = true
                                    if (uiState.contactsPermissionGranted) openAppSettings()
                                    else runCatching { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) }
                                },
                                onRequestMicPermission = {
                                    suppressNextAutoLock = true
                                    runCatching { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                                },
                                onOpenGoogleMicPopup = launchGoogleMicPopup,
                                onLocaleSelected = { assistantViewModel.onLocaleChange(it) },
                                onToggleHandsFree = toggleHandsFreeSmart,
                                onToggleWakeWordAlwaysOn = toggleWakeWordSmart,
                                onToggleShowCancelButton = { assistantViewModel.setShowCancelCommandButton(it) },
                                onSpeechPauseModeSelected = { assistantViewModel.setSpeechPauseMode(it) },
                                onToggleListening = { assistantViewModel.toggleVoiceListening() },
                                onToggleMute = { assistantViewModel.toggleMute() },
                                onReplayReply = { assistantViewModel.replayLatestReply() },
                                onTextInputChange = { assistantViewModel.onTextInputChange(it) },
                                onSubmitText = { assistantViewModel.submitTextCommand() },
                                onRunQuickCommand = { assistantViewModel.runQuickCommand(it) },
                                onCancelCommand = { assistantViewModel.cancelCurrentCommand() },
                                onKillSwitchClick = { assistantViewModel.triggerEmergencyKillSwitch() },
                                onClearLogs = { assistantViewModel.clearLogs() },
                                onConfirmPendingAction = { assistantViewModel.confirmPendingAction() },
                                onDisableConfirmAllAndRun = { assistantViewModel.disableConfirmAllAndExecutePending() },
                                onDismissPendingAction = { assistantViewModel.dismissPendingAction() },
                                onStartGuidedTask = { assistantViewModel.startGuidedTask(it) },
                                onDismissTaskPlan = { assistantViewModel.dismissActiveTaskPlan() },
                                onRerunTaskPlan = { assistantViewModel.rerunTaskPlan(it) },
                                onRetryFailedTaskStep = { assistantViewModel.retryFailedTaskStep() },
                                onSkipFailedTaskStep = { assistantViewModel.skipFailedTaskStep() },
                                onSwitchToSafeMic = {
                                    assistantViewModel.setVoiceCaptureMode(
                                        com.jarvislite.app.model.VoiceCaptureMode.ANDROID_SPEECH
                                    )
                                },
                                onResumeAutoListenIfIdle = {
                                    assistantViewModel.ensureAutoListenActiveIfIdle()
                                }
                            )
                        }
                    }

                    // Full-screen Fingerprint & Passcode App Lock overlay
                    if (uiState.isAppLocked) {
                        BackHandler(enabled = true) {
                            moveTaskToBack(true)
                        }
                        AppLockScreen(
                            uiState = uiState,
                            onUnlockWithPasscode = { pin -> assistantViewModel.unlockWithPasscode(pin) },
                            onTriggerFingerprint = triggerBiometricUnlock
                        )
                    }
                }
            }
        }
    }

    private fun startOverlayService(viewModel: AssistantViewModel) {
        if (!Settings.canDrawOverlays(this)) return
        val intent = Intent(this, JarvisOverlayService::class.java)
        runCatching {
            ContextCompat.startForegroundService(this, intent)
        }.onFailure { e ->
            viewModel.logUiMessage(
                LogLevel.ERROR,
                "Failed to start Floating Jarvis Orb: ${e.message ?: e.javaClass.simpleName}"
            )
        }
    }

    private fun refreshOverlayServiceFgs() {
        val intent = Intent(this, JarvisOverlayService::class.java).apply {
            action = JarvisOverlayService.ACTION_REFRESH_FGS
        }
        runCatching {
            startService(intent)
        }
    }

    private fun stopOverlayService(viewModel: AssistantViewModel) {
        runCatching {
            stopService(Intent(this, JarvisOverlayService::class.java))
        }
        viewModel.logUiMessage(LogLevel.INFO, "Floating Jarvis Orb stopped.")
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations(viewModel: AssistantViewModel) {
        val pm = getSystemService(PowerManager::class.java)
        if (pm?.isIgnoringBatteryOptimizations(packageName) == true) {
            viewModel.logUiMessage(LogLevel.INFO, "Unrestricted background is already enabled.")
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
            return
        }

        val directIntent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName")
        )
        runCatching {
            startActivity(directIntent)
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }

    /**
     * Opens Xiaomi/MIUI/HyperOS Other Permissions editor (for "Display pop-up windows while
     * running in the background" + Autostart), falling back to standard App Info on other OEMs.
     */
    private fun openOemBackgroundPermissions() {
        val miuiIntent = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            putExtra("extra_pkgname", packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            startActivity(miuiIntent)
        }.isSuccess
        if (!launched) {
            openAppSettings()
        }
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val ok = runCatching { startActivity(intent) }.isSuccess
            if (!ok) openAppSettings()
        } else {
            openAppSettings()
        }
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    companion object {
        const val EXTRA_OPEN_ROUTE = "extra_open_route"
        const val EXTRA_SCANNER_MODE = "extra_scanner_mode"
        const val ROUTE_CHAT = "chat"
        const val ROUTE_NOTES = "notes"
        const val ROUTE_REMINDERS = "reminders"
        const val ROUTE_SCANNER = "scanner"
        const val ROUTE_LINKED_APPS = "linked_apps"
        const val ROUTE_ORB_CUSTOMIZER = "orb_customizer"
        const val ROUTE_TAP_TRAINING = "tap_training"
    }
}
