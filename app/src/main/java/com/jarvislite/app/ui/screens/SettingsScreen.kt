package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.ApiTestResult
import com.jarvislite.app.model.VoiceCaptureMode
import com.jarvislite.app.safety.SensitiveAppBlocklist
import com.jarvislite.app.ui.theme.BackgroundLight
import com.jarvislite.app.ui.theme.KillSwitchCrimson
import com.jarvislite.app.ui.theme.KillSwitchCrimsonBg
import com.jarvislite.app.ui.theme.OutlineLight
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.StatusWarningAmberBg
import com.jarvislite.app.ui.theme.SurfaceLight
import com.jarvislite.app.ui.theme.TextPrimary
import com.jarvislite.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onOpenGuide: () -> Unit,
    onSaveSettings: (apiKey: String, modelName: String, confirmAll: Boolean) -> Unit,
    onClearApiKey: () -> Unit,
    onTestConnection: (apiKey: String, modelName: String) -> Unit,
    onResetTestResult: () -> Unit,
    onVoiceModeSelected: (VoiceCaptureMode) -> Unit,
    onToggleFastLocalMode: (Boolean) -> Unit,
    onToggleHandsFreeMode: (Boolean) -> Unit,
    onToggleOverlay: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onOpenOemBgPermissions: () -> Unit,
    onClearConversationMemory: () -> Unit
) {
    var apiKeyInput by rememberSaveable(uiState.savedApiKey) { mutableStateOf(uiState.savedApiKey) }
    var modelInput by rememberSaveable(uiState.modelName) { mutableStateOf(uiState.modelName) }
    var confirmAll by rememberSaveable(uiState.confirmAllActions) { mutableStateOf(uiState.confirmAllActions) }
    var showApiKey by remember { mutableStateOf(false) }
    var savedToastVisible by remember { mutableStateOf(false) }
    var showBlocklist by remember { mutableStateOf(false) }

    val modelPresets = remember {
        listOf("gemini-3.5-flash-lite", "gemini-3.1-flash-lite", "gemini-3.6-flash", "gemini-3.8-flash")
    }
    val blockedApps = remember { SensitiveAppBlocklist.displayList() }

    Scaffold(
        containerColor = BackgroundLight,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceLight,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = {
                        onResetTestResult()
                        onNavigateBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
                title = {
                    Text(
                        text = "Settings · v4.1",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                },
                actions = {
                    TextButton(onClick = onOpenGuide) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = PrimaryCobalt,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Guide", color = PrimaryCobalt, fontSize = 12.sp)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Voice & Background Engine Card (v4.0)
            Surface(
                color = SurfaceLight,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, OutlineLight.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = PrimaryCobalt,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Voice & Background Engine",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    Text(
                        text = "Background Health",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HealthChip("Mic FGS", uiState.overlayMicFgsActive)
                        HealthChip("Battery", uiState.batteryOptimizationIgnored)
                        HealthChip("Notifications", uiState.notificationsPermissionGranted)
                        HealthChip("Overlay", uiState.overlayPermissionGranted)
                    }

                    Text(
                        text = "Voice Recognition Engine",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VoiceCaptureMode.entries.forEach { mode ->
                            val shortLabel = when (mode) {
                                VoiceCaptureMode.AUTO -> "Auto (Recommended)"
                                VoiceCaptureMode.GEMINI_AUDIO -> "Gemini Direct Audio"
                                VoiceCaptureMode.ANDROID_SPEECH -> "Android Speech"
                            }
                            FilterChip(
                                selected = uiState.voiceCaptureMode == mode,
                                onClick = { onVoiceModeSelected(mode) },
                                label = { Text(shortLabel, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text(
                        text = "Gemini Direct Audio records 16kHz WAV via AudioRecord (MIC source + auto-gain boost + AudioFocus) — best for Hindi/Hinglish and background Floating HUD.",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Instant Local Fast-Path",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Execute typed/Android-speech commands (<20ms) before calling Gemini.",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.fastLocalMode,
                            onCheckedChange = onToggleFastLocalMode
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hands-Free Auto-Listen",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            Text(
                                text = "After replies, automatically listen again (up to 5 quiet retries).",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.handsFreeMode,
                            onCheckedChange = onToggleHandsFreeMode
                        )
                    }

                    HorizontalDivider(color = OutlineLight.copy(alpha = 0.5f))

                    OutlinedButton(
                        onClick = onRequestBatteryExemption,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = if (uiState.batteryOptimizationIgnored) StatusActiveGreen else StatusWarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.batteryOptimizationIgnored) {
                                "Unrestricted Background Enabled ✓"
                            } else {
                                "Allow Unrestricted Background (Battery)"
                            },
                            fontSize = 12.sp
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenOemBgPermissions,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = PrimaryCobalt,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "OEM Pop-up & Autostart Permissions",
                            fontSize = 12.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onToggleOverlay,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isOverlayRunning) KillSwitchCrimson else PrimaryCobalt
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BubbleChart,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.isOverlayRunning) "Stop Orb" else "Start Orb",
                                fontSize = 12.sp
                            )
                        }

                        OutlinedButton(
                            onClick = onClearConversationMemory,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Clear Memory (${uiState.chatHistory.size})", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Gemini API Configuration Card
            Surface(
                color = SurfaceLight,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, OutlineLight.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Gemini REST API",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (uiState.storageEncrypted) StatusActiveGreen else StatusWarningAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = uiState.storageModeLabel,
                            fontSize = 11.sp,
                            color = if (uiState.storageEncrypted) StatusActiveGreen else StatusWarningAmber,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            savedToastVisible = false
                        },
                        label = { Text("Gemini API Key") },
                        placeholder = { Text("Paste your AI Studio API key") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            Row {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (showApiKey) "Hide key" else "Show key"
                                    )
                                }
                                if (apiKeyInput.isNotEmpty()) {
                                    IconButton(onClick = {
                                        apiKeyInput = ""
                                        savedToastVisible = false
                                        onClearApiKey()
                                    }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Clear API key",
                                            tint = KillSwitchCrimson
                                        )
                                    }
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryCobalt,
                            unfocusedBorderColor = OutlineLight
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = {
                            modelInput = it
                            savedToastVisible = false
                        },
                        label = { Text("Gemini Model Name") },
                        placeholder = { Text("gemini-3.5-flash-lite") },
                        singleLine = true,
                        supportingText = {
                            Text(
                                text = "Update anytime. Auto-fails over across Flash-Lite & Flash models on 503/429 busy or 404 retired errors.",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryCobalt,
                            unfocusedBorderColor = OutlineLight
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        modelPresets.forEach { preset ->
                            FilterChip(
                                selected = modelInput.trim() == preset,
                                onClick = {
                                    modelInput = preset
                                    savedToastVisible = false
                                },
                                label = { Text(preset, fontSize = 11.sp) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveSettings(apiKeyInput, modelInput, confirmAll)
                                savedToastVisible = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryCobalt),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Settings")
                        }

                        OutlinedButton(
                            onClick = {
                                onSaveSettings(apiKeyInput, modelInput, confirmAll)
                                onTestConnection(apiKeyInput, modelInput)
                            },
                            enabled = uiState.apiTestResult !is ApiTestResult.Testing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (uiState.apiTestResult is ApiTestResult.Testing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = PrimaryCobalt,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.WifiTethering,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test API", maxLines = 1)
                        }
                    }

                    if (savedToastVisible) {
                        Text(
                            text = "Settings saved locally.",
                            fontSize = 12.sp,
                            color = StatusActiveGreen,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    when (val test = uiState.apiTestResult) {
                        is ApiTestResult.Success -> {
                            Surface(
                                color = StatusActiveGreenBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StatusActiveGreen.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = StatusActiveGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Connected to ${test.model} (${test.latencyMs} ms)",
                                            color = StatusActiveGreen,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = test.reply,
                                            color = TextPrimary,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        is ApiTestResult.Failure -> {
                            Surface(
                                color = KillSwitchCrimsonBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, KillSwitchCrimson.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = KillSwitchCrimson,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = test.errorMessage,
                                        color = KillSwitchCrimson,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }

            // Safety Guardrails Card
            Surface(
                color = SurfaceLight,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, OutlineLight.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = StatusActiveGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Safety Guardrails",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Confirm every device action",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Screen actions, calls, WhatsApp messages, and sensitive apps always ask for confirmation.",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = confirmAll,
                            onCheckedChange = {
                                confirmAll = it
                                onSaveSettings(apiKeyInput, modelInput, it)
                            }
                        )
                    }

                    HorizontalDivider(color = OutlineLight.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sensitive App Blocklist (${blockedApps.size} apps)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        TextButton(onClick = { showBlocklist = !showBlocklist }) {
                            Text(
                                text = if (showBlocklist) "Hide" else "View List",
                                color = PrimaryCobalt,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Text(
                        text = "PhonePe, Google Pay, Paytm, BHIM, and Indian banking apps are hardcoded as blocked in AccessibilityService. Screen reading and clicks immediately abort whenever one is in the foreground.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )

                    if (showBlocklist) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            blockedApps.forEach { (appName, pkg) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = appName,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = pkg,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HealthChip(label: String, active: Boolean) {
    val tint = if (active) StatusActiveGreen else StatusWarningAmber
    val bg = if (active) StatusActiveGreenBg else StatusWarningAmberBg
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Text(
            text = if (active) "$label ✓" else "$label !",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
