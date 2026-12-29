package com.jarvislite.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.overlay.JarvisOverlayService
import com.jarvislite.app.ui.screens.HomeScreen
import com.jarvislite.app.ui.screens.SettingsScreen
import com.jarvislite.app.ui.theme.JarvisLiteTheme
import com.jarvislite.app.viewmodel.AssistantViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true

        setContent {
            JarvisLiteTheme {
                val assistantViewModel: AssistantViewModel = viewModel()
                val uiState by assistantViewModel.uiState.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    assistantViewModel.refreshSystemStatuses()
                    if (granted) {
                        assistantViewModel.logUiMessage(LogLevel.INFO, "Microphone permission granted.")
                    } else {
                        assistantViewModel.logUiMessage(
                            LogLevel.ERROR,
                            "Microphone permission denied. Tap Mic badge to enable in Settings."
                        )
                    }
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
                ) { granted ->
                    if (granted && Settings.canDrawOverlays(this@MainActivity)) {
                        startOverlayService(assistantViewModel)
                    } else {
                        assistantViewModel.logUiMessage(
                            LogLevel.INFO,
                            "Notification permission updated; starting Floating Orb."
                        )
                        if (Settings.canDrawOverlays(this@MainActivity)) {
                            startOverlayService(assistantViewModel)
                        }
                    }
                }

                // Native Google Voice Sheet fallback (works reliably even on strict OEM ROMs)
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
                        stopOverlayService(assistantViewModel)
                    } else if (!Settings.canDrawOverlays(this@MainActivity)) {
                        assistantViewModel.logUiMessage(
                            LogLevel.INFO,
                            "Grant 'Display over other apps' permission to launch Floating Jarvis Orb."
                        )
                        openOverlayPermissionSettings()
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        startOverlayService(assistantViewModel)
                    }
                }

                val launchGoogleMicPopup: () -> Unit = {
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

                // Refresh all permissions/statuses and track UI visibility for overlay confirmation card
                DisposableEffect(this) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> {
                                assistantViewModel.setUiInForeground(true)
                                assistantViewModel.refreshSystemStatuses()
                            }
                            Lifecycle.Event.ON_PAUSE -> {
                                assistantViewModel.setUiInForeground(false)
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

                BackHandler(enabled = showSettings) {
                    assistantViewModel.resetApiTestResult()
                    showSettings = false
                }

                if (showSettings) {
                    SettingsScreen(
                        uiState = uiState,
                        onNavigateBack = { showSettings = false },
                        onSaveSettings = { key, model, confirmAll ->
                            assistantViewModel.saveSettings(key, model, confirmAll)
                        },
                        onClearApiKey = { assistantViewModel.clearApiKey() },
                        onTestConnection = { key, model ->
                            assistantViewModel.testApiConnection(key, model)
                        },
                        onResetTestResult = { assistantViewModel.resetApiTestResult() },
                        onToggleFastLocalMode = { assistantViewModel.toggleFastLocalMode(it) },
                        onToggleHandsFreeMode = { assistantViewModel.toggleHandsFreeMode(it) },
                        onToggleOverlay = requestOverlayToggle,
                        onClearConversationMemory = { assistantViewModel.clearConversationHistory() }
                    )
                } else {
                    HomeScreen(
                        uiState = uiState,
                        onOpenSettings = { showSettings = true },
                        onToggleOverlay = requestOverlayToggle,
                        onMicBadgeClick = {
                            if (uiState.micPermissionGranted) openAppSettings()
                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onOpenAccessibilitySettings = { openAccessibilitySettings() },
                        onRequestContactsPermission = {
                            if (uiState.contactsPermissionGranted) openAppSettings()
                            else contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        },
                        onRequestMicPermission = {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onOpenGoogleMicPopup = launchGoogleMicPopup,
                        onLocaleSelected = { assistantViewModel.onLocaleChange(it) },
                        onToggleHandsFree = { assistantViewModel.toggleHandsFreeMode(it) },
                        onToggleListening = { assistantViewModel.toggleVoiceListening() },
                        onToggleMute = { assistantViewModel.toggleMute() },
                        onReplayReply = { assistantViewModel.replayLatestReply() },
                        onTextInputChange = { assistantViewModel.onTextInputChange(it) },
                        onSubmitText = { assistantViewModel.submitTextCommand() },
                        onRunQuickCommand = { assistantViewModel.runQuickCommand(it) },
                        onKillSwitchClick = { assistantViewModel.triggerEmergencyKillSwitch() },
                        onClearLogs = { assistantViewModel.clearLogs() },
                        onConfirmPendingAction = { assistantViewModel.confirmPendingAction() },
                        onDismissPendingAction = { assistantViewModel.dismissPendingAction() }
                    )
                }
            }
        }
    }

    private fun startOverlayService(viewModel: AssistantViewModel) {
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

    private fun stopOverlayService(viewModel: AssistantViewModel) {
        runCatching {
            stopService(Intent(this, JarvisOverlayService::class.java))
        }
        viewModel.logUiMessage(LogLevel.INFO, "Floating Jarvis Orb stopped.")
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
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
}
