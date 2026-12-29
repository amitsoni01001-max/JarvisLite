package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.jarvislite.app.ui.theme.JarvisCyan
import com.jarvislite.app.ui.theme.JarvisDeepCore
import com.jarvislite.app.ui.theme.JarvisElectricBlue
import com.jarvislite.app.ui.theme.JarvisHeroBorder
import com.jarvislite.app.ui.theme.JarvisHeroTint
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
    onOpenGuide: () -> Unit,
    onToggleOverlay: () -> Unit,
    onMicBadgeClick: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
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
                        Canvas(modifier = Modifier.size(26.dp)) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val outerR = size.minDimension * 0.46f
                            val coreR = size.minDimension * 0.27f
                            drawCircle(
                                color = JarvisCyan.copy(alpha = 0.22f),
                                radius = outerR,
                                center = center
                            )
                            drawCircle(
                                color = JarvisElectricBlue.copy(alpha = 0.65f),
                                radius = outerR - 1.5.dp.toPx(),
                                center = center,
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White, JarvisCyan, JarvisElectricBlue, JarvisDeepCore),
                                    center = Offset(center.x - coreR * 0.28f, center.y - coreR * 0.28f),
                                    radius = coreR * 1.4f
                                ),
                                radius = coreR,
                                center = center
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "JarvisLite",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = if (uiState.fastLocalMode) StatusActiveGreenBg else PrimaryCobaltContainer,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                1.dp,
                                (if (uiState.fastLocalMode) StatusActiveGreen else PrimaryCobalt).copy(alpha = 0.28f)
                            )
                        ) {
                            Text(
                                text = "v4.0",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.fastLocalMode) StatusActiveGreen else PrimaryCobalt,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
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
                    IconButton(onClick = onOpenGuide) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "Open User Guide",
                            tint = PrimaryCobalt
                        )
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
                    batteryOptimizationIgnored = uiState.batteryOptimizationIgnored,
                    contactsGranted = uiState.contactsPermissionGranted,
                    sensitiveAppActive = uiState.sensitiveAppActive,
                    foregroundPackage = uiState.foregroundPackage,
                    onMicClick = onMicBadgeClick,
                    onAccessibilityClick = onOpenAccessibilitySettings,
                    onOverlayClick = onToggleOverlay,
                    onBatteryClick = onRequestBatteryOptimization,
                    onContactsClick = onRequestContactsPermission
                )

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
                                text = "Add Gemini key in Settings to unlock Gemini Direct Audio & AI chat.",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = StatusWarningAmber
                            )
                        }
                    }
                }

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
                                text = "Voice engine error — tap here for Google Mic popup (or check Guide).",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrimaryCobalt
                            )
                        }
                    }
                }

                JarvisVoiceOrb(
                    isListening = uiState.isListening,
                    isHearingSpeech = uiState.isHearingSpeech,
                    isProcessing = uiState.isProcessing,
                    micGranted = uiState.micPermissionGranted,
                    voiceRmsLevel = uiState.voiceRmsLevel,
                    partialTranscript = uiState.partialTranscript,
                    activeEngineLabel = uiState.activeVoiceEngineLabel,
                    selectedLocale = uiState.selectedLocale,
                    handsFreeMode = uiState.handsFreeMode,
                    onLocaleSelected = onLocaleSelected,
                    onToggleHandsFree = onToggleHandsFree,
                    onToggleListening = onToggleListening,
                    onRequestMicPermission = onRequestMicPermission,
                    onOpenGoogleMicPopup = onOpenGoogleMicPopup
                )

                ConversationSummaryCard(
                    userText = uiState.latestUserText,
                    replyText = uiState.latestAssistantReply,
                    actionSummary = uiState.latestActionSummary,
                    isMuted = uiState.isMuted,
                    onToggleMute = onToggleMute,
                    onReplay = onReplayReply
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickChip("Guide", Icons.Rounded.Info) { onOpenGuide() }
                    QuickChip("Torch On", Icons.Rounded.FlashlightOn) { onRunQuickCommand("torch on") }
                    QuickChip("YouTube", Icons.Rounded.PlayCircle) { onRunQuickCommand("open youtube") }
                    QuickChip("Play Arijit", Icons.Rounded.MusicNote) { onRunQuickCommand("play Arijit Singh on youtube") }
                    QuickChip("5m Timer", Icons.Rounded.Timer) { onRunQuickCommand("5 minute timer") }
                    QuickChip("7am Alarm", Icons.Rounded.Alarm) { onRunQuickCommand("set alarm for 7 am") }
                    QuickChip("Battery", Icons.Rounded.BatteryChargingFull) { onRunQuickCommand("battery kitni hai") }
                    QuickChip("Wi-Fi", Icons.Rounded.Wifi) { onRunQuickCommand("wifi settings open") }
                }
            }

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
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, JarvisHeroBorder.copy(alpha = 0.85f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(JarvisCyan, JarvisElectricBlue)
                                )
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "JARVIS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        color = PrimaryCobalt
                    )
                    if (actionSummary.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = PrimaryCobaltContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = actionSummary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrimaryCobalt,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (replyText.isNotBlank()) {
                        IconButton(
                            onClick = onReplay,
                            modifier = Modifier.size(28.dp)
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
                        modifier = Modifier.size(28.dp)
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
                Surface(
                    color = JarvisHeroTint,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tap the glowing Orb to speak, or tap the Info icon (top right) for the Hinglish/English User Guide & 5-step setup.",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
                    )
                }
            } else {
                if (userText.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            color = SurfaceVariantLight,
                            shape = RoundedCornerShape(
                                topStart = 14.dp,
                                topEnd = 4.dp,
                                bottomEnd = 14.dp,
                                bottomStart = 14.dp
                            ),
                            border = BorderStroke(1.dp, OutlineLight.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "YOU",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = TextSecondary
                                )
                                Text(
                                    text = userText,
                                    fontSize = 12.5.sp,
                                    color = TextPrimary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (replyText.isNotBlank()) {
                    Surface(
                        color = JarvisHeroTint,
                        shape = RoundedCornerShape(
                            topStart = 4.dp,
                            topEnd = 14.dp,
                            bottomEnd = 14.dp,
                            bottomStart = 14.dp
                        ),
                        border = BorderStroke(1.dp, JarvisHeroBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(end = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(34.dp)
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(JarvisCyan, JarvisElectricBlue)
                                        )
                                    )
                            )
                            Text(
                                text = replyText,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)
                            )
                        }
                    }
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
