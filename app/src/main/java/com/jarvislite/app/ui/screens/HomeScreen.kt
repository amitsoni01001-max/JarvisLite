package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.ui.components.DebugConsolePanel
import com.jarvislite.app.ui.components.JarvisVoiceOrb
import com.jarvislite.app.ui.components.SensitiveActionDialog
import com.jarvislite.app.ui.components.StatusBadgesRow
import com.jarvislite.app.ui.theme.BackgroundLight
import com.jarvislite.app.ui.theme.KillSwitchCrimson
import com.jarvislite.app.ui.theme.OutlineLight
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.PrimaryCobaltContainer
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.StatusWarningAmberBg
import com.jarvislite.app.ui.theme.SurfaceLight
import com.jarvislite.app.ui.theme.SurfaceVariantLight
import com.jarvislite.app.ui.theme.TextPrimary
import com.jarvislite.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: AssistantUiState,
    onOpenSettings: () -> Unit,
    onToggleOverlay: () -> Unit,
    onMicBadgeClick: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenGoogleMicPopup: () -> Unit,
    onLocaleSelected: (SpeechLocaleOption) -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onToggleListening: () -> Unit,
    onToggleMute: () -> Unit,
    onReplayReply: () -> Unit,
    onTextInputChange: (String) -> Unit,
    onSubmitText: () -> Unit,
    onRunQuickCommand: (String) -> Unit,
    onKillSwitchClick: () -> Unit,
    onClearLogs: () -> Unit,
    onConfirmPendingAction: () -> Unit,
    onDismissPendingAction: () -> Unit
) {
    var consoleExpanded by rememberSaveable { mutableStateOf(false) }

    uiState.pendingConfirmation?.let { pending ->
        SensitiveActionDialog(
            pending = pending,
            onConfirm = onConfirmPendingAction,
            onDismiss = onDismissPendingAction
        )
    }

    Scaffold(
        containerColor = BackgroundLight,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceLight,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "JarvisLite",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = if (uiState.fastLocalMode) StatusActiveGreenBg else PrimaryCobaltContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (uiState.fastLocalMode) "v2 · Fast" else uiState.modelName,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.fastLocalMode) StatusActiveGreen else PrimaryCobalt,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                },
                actions = {
                    Surface(
                        color = if (uiState.isOverlayRunning) StatusActiveGreenBg else PrimaryCobaltContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clickable { onToggleOverlay() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BubbleChart,
                                contentDescription = "Toggle Floating Orb",
                                tint = if (uiState.isOverlayRunning) StatusActiveGreen else PrimaryCobalt,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (uiState.isOverlayRunning) "Orb ON" else "Orb",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.isOverlayRunning) StatusActiveGreen else PrimaryCobalt
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Open Settings",
                            tint = TextPrimary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Spacious scrollable main stage (never squished on small screens or with keyboard)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatusBadgesRow(
                    micGranted = uiState.micPermissionGranted,
                    accessibilityActive = uiState.accessibilityServiceConnected,
                    accessibilityEnabledWaitingBind = uiState.accessibilityEnabledInSettings && !uiState.accessibilityServiceConnected,
                    overlayRunning = uiState.isOverlayRunning,
                    overlayGranted = uiState.overlayPermissionGranted,
                    contactsGranted = uiState.contactsPermissionGranted,
                    sensitiveAppActive = uiState.sensitiveAppActive,
                    foregroundPackage = uiState.foregroundPackage,
                    onMicClick = onMicBadgeClick,
                    onAccessibilityClick = onOpenAccessibilitySettings,
                    onOverlayClick = onToggleOverlay,
                    onContactsClick = onRequestContactsPermission
                )

                // Helpful prompt when API key is missing (local fast commands still work!)
                if (!uiState.apiKeyConfigured) {
                    Surface(
                        color = StatusWarningAmberBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusWarningAmber.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSettings() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = StatusWarningAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Local commands ready! Tap here to add Gemini key for full AI chat.",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = StatusWarningAmber
                            )
                        }
                    }
                }

                // Suggest Google Voice Popup fallback if inline recognizer hit an OEM/client error
                if (uiState.suggestSystemVoicePopup) {
                    Surface(
                        color = PrimaryCobaltContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenGoogleMicPopup() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = PrimaryCobalt,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Inline mic had an error — tap here to use reliable Google Mic popup.",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrimaryCobalt
                            )
                        }
                    }
                }

                // Hero Animated Jarvis Voice Orb
                JarvisVoiceOrb(
                    isListening = uiState.isListening,
                    isProcessing = uiState.isProcessing,
                    micGranted = uiState.micPermissionGranted,
                    voiceRmsLevel = uiState.voiceRmsLevel,
                    partialTranscript = uiState.partialTranscript,
                    selectedLocale = uiState.selectedLocale,
                    handsFreeMode = uiState.handsFreeMode,
                    onLocaleSelected = onLocaleSelected,
                    onToggleHandsFree = onToggleHandsFree,
                    onToggleListening = onToggleListening,
                    onRequestMicPermission = onRequestMicPermission,
                    onOpenGoogleMicPopup = onOpenGoogleMicPopup
                )

                // Conversation card showing latest You -> Jarvis turn + replay/mute controls
                ConversationSummaryCard(
                    userText = uiState.latestUserText,
                    replyText = uiState.latestAssistantReply,
                    actionSummary = uiState.latestActionSummary,
                    isMuted = uiState.isMuted,
                    onToggleMute = onToggleMute,
                    onReplay = onReplayReply
                )

                // 1-Tap Quick Action Chips for instant testing
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickChip("Torch On", Icons.Rounded.FlashlightOn) {
                        onRunQuickCommand("torch on")
                    }
                    QuickChip("YouTube", Icons.Rounded.PlayCircle) {
                        onRunQuickCommand("open youtube")
                    }
                    QuickChip("Play Arijit", Icons.Rounded.MusicNote) {
                        onRunQuickCommand("play Arijit Singh on youtube")
                    }
                    QuickChip("5m Timer", Icons.Rounded.Timer) {
                        onRunQuickCommand("5 minute timer")
                    }
                    QuickChip("7am Alarm", Icons.Rounded.Alarm) {
                        onRunQuickCommand("set alarm for 7 am")
                    }
                    QuickChip("Battery", Icons.Rounded.BatteryChargingFull) {
                        onRunQuickCommand("battery kitni hai")
                    }
                    QuickChip("Wi-Fi", Icons.Rounded.Wifi) {
                        onRunQuickCommand("wifi settings open")
                    }
                }
            }

            // Pinned Bottom Controls: Command Input + Kill Switch + Expandable Debug Console
            Surface(
                color = SurfaceLight,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.textInput,
                            onValueChange = onTextInputChange,
                            placeholder = {
                                Text(
                                    text = "Type Hindi, Hinglish, or English...",
                                    fontSize = 13.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BackgroundLight,
                                unfocusedContainerColor = BackgroundLight,
                                focusedBorderColor = PrimaryCobalt,
                                unfocusedBorderColor = OutlineLight
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onSubmitText() }),
                            modifier = Modifier.weight(1f)
                        )

                        FilledIconButton(
                            onClick = onSubmitText,
                            enabled = uiState.textInput.isNotBlank() && !uiState.isProcessing,
                            shape = RoundedCornerShape(12.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = PrimaryCobalt,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send command"
                            )
                        }

                        // Compact always-accessible Emergency Stop / Kill Switch
                        FilledIconButton(
                            onClick = onKillSwitchClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = KillSwitchCrimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.StopCircle,
                                contentDescription = "Emergency Stop / Kill Switch"
                            )
                        }
                    }

                    DebugConsolePanel(
                        pipeline = uiState.pipeline,
                        logs = uiState.logs,
                        expanded = consoleExpanded,
                        onToggleExpanded = { consoleExpanded = !consoleExpanded },
                        onClearLogs = onClearLogs
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationSummaryCard(
    userText: String,
    replyText: String,
    actionSummary: String,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onReplay: () -> Unit
) {
    Surface(
        color = SurfaceLight,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OutlineLight.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (actionSummary.isNotBlank()) "JARVIS · $actionSummary" else "JARVIS ASSISTANT",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryCobalt,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    if (replyText.isNotBlank()) {
                        IconButton(
                            onClick = onReplay,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = "Replay reply",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = if (isMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = if (isMuted) "Unmute voice" else "Mute voice",
                            tint = if (isMuted) KillSwitchCrimson else PrimaryCobalt,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (userText.isBlank() && replyText.isBlank()) {
                Text(
                    text = "Try saying: \"YouTube kholo\", \"Torch on\", \"Play Kesariya on YouTube\", or \"5 minute timer\".",
                    fontSize = 12.5.sp,
                    color = TextSecondary
                )
            } else {
                if (userText.isNotBlank()) {
                    Surface(
                        color = SurfaceVariantLight,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "You: $userText",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
                if (replyText.isNotBlank()) {
                    Text(
                        text = replyText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PrimaryCobalt,
                modifier = Modifier.size(15.dp)
            )
        }
    )
}
