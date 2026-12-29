package com.jarvislite.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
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
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvislite.app.model.LogLevel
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
                            "Microphone permission denied. Tap Microphone Settings to enable it."
                        )
                    }
                }

                // Refresh Microphone & Accessibility badges whenever the user returns from Settings.
                DisposableEffect(this) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            assistantViewModel.refreshSystemStatuses()
                        }
                    }
                    lifecycle.addObserver(observer)
                    onDispose { lifecycle.removeObserver(observer) }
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
                        onResetTestResult = { assistantViewModel.resetApiTestResult() }
                    )
                } else {
                    HomeScreen(
                        uiState = uiState,
                        onOpenSettings = { showSettings = true },
                        onOpenMicSettings = { openAppSettings() },
                        onOpenAccessibilitySettings = { openAccessibilitySettings() },
                        onRequestMicPermission = {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onLocaleSelected = { assistantViewModel.onLocaleChange(it) },
                        onStartListening = { assistantViewModel.startVoiceListening() },
                        onStopListening = { assistantViewModel.stopVoiceListening() },
                        onTextInputChange = { assistantViewModel.onTextInputChange(it) },
                        onSubmitText = { assistantViewModel.submitTextCommand() },
                        onKillSwitchClick = { assistantViewModel.triggerEmergencyKillSwitch() },
                        onClearLogs = { assistantViewModel.clearLogs() },
                        onConfirmPendingAction = { assistantViewModel.confirmPendingAction() },
                        onDismissPendingAction = { assistantViewModel.dismissPendingAction() }
                    )
                }
            }
        }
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
}
