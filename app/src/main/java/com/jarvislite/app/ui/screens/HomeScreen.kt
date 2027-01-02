package com.jarvislite.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jarvislite.app.JarvisApplication
import com.jarvislite.app.capture.ScreenCaptureUtils
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.ChatTurn
import com.jarvislite.app.model.JarvisVisualPhase
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.model.SpeechPauseMode
import com.jarvislite.app.model.TaskRunStatus
import com.jarvislite.app.ui.components.DebugConsolePanel
import com.jarvislite.app.ui.components.GeminiSparkleGlyph
import com.jarvislite.app.ui.components.GeminiTaskProgressCard
import com.jarvislite.app.ui.components.SensitiveActionDialog
import com.jarvislite.app.ui.components.StarkGiantArcReactor
import com.jarvislite.app.ui.components.StatusBadgesRow
import com.jarvislite.app.ui.theme.AppleColors
import com.jarvislite.app.ui.theme.AppleGroupedCard
import com.jarvislite.app.ui.theme.AppleGroupedRow
import com.jarvislite.app.ui.theme.AppleInsetDivider
import com.jarvislite.app.ui.theme.AppleSectionHeader
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary
import com.jarvislite.app.ui.theme.rememberApplePalette

private val GlassSurface = Color(0xCC0D1829)
private val GlassCardBg = Color(0xFF101B2D)
private val GlassSheetBg = Color(0xF50A1220)
private val GlassBorder = Color.White.copy(alpha = 0.12f)
private val PhaseGreen = Color(0xFF10F088)
private val PhaseOrange = Color(0xFFFF9F1C)
private val PhasePurple = Color(0xFFC084FC)
private val PhaseRed = Color(0xFFFF3B30)

/**
 * Apple iOS & Google Gemini inspired minimal Home Screen featuring the
 * Electric Arc Plasma + Gold Stark HUD Core (v10.0.1).
 * All controls, Apple Notes, Reminders, 3D LiDAR Scanner, Custom Instructions, Operating Manual,
 * permissions, chat, and logs live inside the categorized Apple Control Center sheet.
 */
@Composable
fun HomeScreen(
    uiState: AssistantUiState,
    onOpenChat: () -> Unit = {},
    onOpenNotes: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenScanner: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenInstructions: () -> Unit,
    onOpenOperatingManual: () -> Unit,
    onToggleOperatingManual: (Boolean) -> Unit,
    onOpenLinkedApps: () -> Unit = {},
    onOpenOrbCustomizer: () -> Unit = {},
    onOpenVoiceSecurity: () -> Unit,
    onLockNow: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleScreenCast: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onToggleScreenRecord: () -> Unit,
    onToggleTheme: () -> Unit,
    onMicBadgeClick: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenGoogleMicPopup: () -> Unit,
    onLocaleSelected: (SpeechLocaleOption) -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onToggleWakeWordAlwaysOn: (Boolean) -> Unit,
    onToggleShowCancelButton: (Boolean) -> Unit,
    onSpeechPauseModeSelected: (SpeechPauseMode) -> Unit,
    onToggleListening: () -> Unit,
    onToggleMute: () -> Unit,
    onReplayReply: () -> Unit,
    onTextInputChange: (String) -> Unit,
    onSubmitText: () -> Unit,
    onRunQuickCommand: (String) -> Unit,
    onCancelCommand: () -> Unit,
    onKillSwitchClick: () -> Unit,
    onClearLogs: () -> Unit,
    onConfirmPendingAction: () -> Unit,
    onDisableConfirmAllAndRun: () -> Unit,
    onDismissPendingAction: () -> Unit,
    onStartGuidedTask: (String) -> Unit = {},
    onDismissTaskPlan: () -> Unit = {},
    onRerunTaskPlan: (String) -> Unit = {},
    onRetryFailedTaskStep: () -> Unit = {},
    onSkipFailedTaskStep: () -> Unit = {},
    onSwitchToSafeMic: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var crashBannerText by remember { mutableStateOf(JarvisApplication.getLastCrashSummary(context)) }
    var controlCenterOpen by rememberSaveable { mutableStateOf(false) }
    var taskDialogOpen by rememberSaveable { mutableStateOf(false) }
    var taskCardExpanded by rememberSaveable(uiState.activeTaskPlan?.id) { mutableStateOf(true) }

    BackHandler(enabled = controlCenterOpen) {
        controlCenterOpen = false
    }

    uiState.pendingConfirmation?.let { pending ->
        SensitiveActionDialog(
            pending = pending,
            onConfirm = onConfirmPendingAction,
            onDismiss = onDismissPendingAction,
            onDisableConfirmAll = onDisableConfirmAllAndRun
        )
    }

    val isStopped = uiState.killSwitchBanner != null
    val isMultiStepRunning = uiState.totalStepsCount > 1 && uiState.activeStepIndex > 0
    val isCommandBusy = uiState.isListening || uiState.isProcessing || uiState.isSpeaking ||
        uiState.pendingConfirmation != null || uiState.totalStepsCount > 1
    val activeRulesCount = if (uiState.customInstructionsEnabled) {
        uiState.customInstructions.count { it.enabled }
    } else {
        0
    }
    val needsSetupDot = !uiState.micPermissionGranted || !uiState.apiKeyConfigured

    val visualPhase = JarvisVisualPhase.resolve(
        sensitiveAppActive = uiState.sensitiveAppActive,
        isStopped = isStopped,
        isListening = uiState.isListening,
        isHearingSpeech = uiState.isHearingSpeech,
        processingStage = uiState.processingStage,
        isProcessing = uiState.isProcessing,
        isMultiStepRunning = isMultiStepRunning,
        isSpeaking = uiState.isSpeaking
    )
    val phasePair = visualPhase.colors
    val phaseColor = Color(phasePair.coreArgb)
    val accentColor = Color(phasePair.accentArgb)

    val phaseLabel = when {
        uiState.sensitiveAppActive -> "Shield Active"
        isStopped -> "Stopped"
        isMultiStepRunning -> "Step ${uiState.activeStepIndex}/${uiState.totalStepsCount}"
        uiState.isListening && uiState.isHearingSpeech -> "Hearing"
        uiState.isListening && uiState.isAutoListenQuietCycle -> "Auto ON"
        visualPhase != JarvisVisualPhase.READY -> visualPhase.labelEn
        uiState.isWakeWordStandbyActive -> "Hey Jarvis"
        uiState.screenCastEnabled -> "Ready · Cast"
        uiState.handsFreeMode -> "Auto ON"
        else -> "Ready"
    }
    val centerCaption = when {
        uiState.sensitiveAppActive ->
            if (!uiState.activePaymentSiteLabel.isNullOrBlank()) "Paused on payment site"
            else "Paused on banking / UPI app"
        isStopped -> uiState.killSwitchBanner.orEmpty()
        isMultiStepRunning ->
            "Step ${uiState.activeStepIndex}/${uiState.totalStepsCount} · ${uiState.activeStepSummary}"
        uiState.isListening && uiState.isAutoListenQuietCycle && !uiState.isHearingSpeech ->
            "Auto-Listen · Boliye..."
        uiState.isListening && uiState.partialTranscript.isNotBlank() -> uiState.partialTranscript
        uiState.isListening && uiState.isHearingSpeech -> "जी सर, सुन रही हूँ... बोलिए"
        uiState.isListening -> "Listening · बोलिए सर"
        visualPhase == JarvisVisualPhase.VOICE_UPLOAD -> "आवाज़ समझ रही हूँ..."
        visualPhase == JarvisVisualPhase.SCREEN_VISION -> "स्क्रीन देख रही हूँ..."
        visualPhase == JarvisVisualPhase.EXECUTING -> uiState.activeStepSummary.ifBlank { "काम कर रही हूँ, सर..." }
        visualPhase == JarvisVisualPhase.AI_THINKING -> "विश्लेषण कर रही हूँ..."
        uiState.isSpeaking -> uiState.latestAssistantReply.ifBlank { "Speaking..." }
        !uiState.micPermissionGranted -> "Tap Core to allow Microphone"
        uiState.isWakeWordStandbyActive -> "Say \"Jarvis\" or tap Core"
        uiState.handsFreeMode -> "Auto-Listen ON · Boliye ya tap karein"
        else -> "Tap to speak"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.13f),
                        Color(0xFF030205),
                        Color(0xFF000000)
                    ),
                    radius = 1150f
                )
            )
    ) {
        // Pure Apple-Clean Main Canvas: Dynamic Pill + Electric Arc Plasma + Gold Stark Core + Minimized Controls Pill
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top — Minimal Apple Dynamic Island Status Pill
            Surface(
                color = Color(0xCC0A0D14),
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    0.9.dp,
                    if (visualPhase == JarvisVisualPhase.READY) StarkMarkGold.copy(alpha = 0.45f)
                    else accentColor.copy(alpha = 0.62f)
                ),
                shadowElevation = 6.dp,
                modifier = Modifier.clickable { controlCenterOpen = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(phaseColor)
                            .border(1.6.dp, accentColor, CircleShape)
                    )
                    Text(
                        text = "J.A.R.V.I.S. · $phaseLabel",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp,
                        color = StarkTextPrimary,
                        maxLines = 1
                    )
                    if (uiState.isScreenRecording) {
                        Surface(
                            color = PhaseRed.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.8.dp, PhaseRed.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = "● REC ${ScreenCaptureUtils.formatDuration(uiState.screenRecordingDurationSec)}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFE4E6),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (activeRulesCount > 0) {
                        Surface(
                            color = StarkMarkGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "$activeRulesCount Rules",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StarkMarkGold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            if (crashBannerText.isNotBlank()) {
                val preview = remember(crashBannerText) {
                    crashBannerText.lineSequence().take(3).joinToString("\n")
                }
                Surface(
                    color = Color(0xE6360D14),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, AppleColors.Red.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Diagnostic Alert",
                                tint = AppleColors.Red,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Last Crash Diagnostic",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFE4E6)
                            )
                        }
                        Text(
                            text = preview,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFFFD6DC),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(crashBannerText))
                                }
                            ) {
                                Text("Copy", fontSize = 11.sp, color = Color(0xFFFFE4E6))
                            }
                            TextButton(
                                onClick = {
                                    onSwitchToSafeMic()
                                    JarvisApplication.clearLastCrashSummary(context)
                                    crashBannerText = ""
                                }
                            ) {
                                Text("Safe Mic", fontSize = 11.sp, color = StarkEmerald, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(
                                onClick = {
                                    JarvisApplication.clearLastCrashSummary(context)
                                    crashBannerText = ""
                                }
                            ) {
                                Text("Dismiss", fontSize = 11.sp, color = StarkTextSecondary)
                            }
                        }
                    }
                }
            }

            // Center — Unobstructed Electric Arc Plasma + Gold Stark HUD Core + Live Gemini Task Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentAlignment = Alignment.Center
                ) {
                    val maxBound = minOf(maxWidth, maxHeight)
                    val targetReactorSize = if (uiState.activeTaskPlan != null && taskCardExpanded) {
                        maxBound.coerceIn(176.dp, 224.dp)
                    } else {
                        maxBound.coerceIn(220.dp, 340.dp)
                    }
                    val reactorSize by animateDpAsState(
                        targetValue = targetReactorSize,
                        label = "reactor_size_anim"
                    )
                    StarkGiantArcReactor(
                        isListening = uiState.isListening,
                        isHearingSpeech = uiState.isHearingSpeech,
                        isProcessing = uiState.isProcessing,
                        micGranted = uiState.micPermissionGranted,
                        screenCastEnabled = uiState.screenCastEnabled,
                        sensitiveAppActive = uiState.sensitiveAppActive,
                        voiceRmsLevel = uiState.voiceRmsLevel,
                        isSpeaking = uiState.isSpeaking,
                        isStopped = isStopped,
                        visualPhase = visualPhase,
                        taskProgress = uiState.activeTaskPlan?.progressFraction ?: 0f,
                        isTaskActive = uiState.activeTaskPlan?.isActive == true,
                        onClick = {
                            when {
                                !uiState.micPermissionGranted -> onRequestMicPermission()
                                uiState.isProcessing || uiState.isSpeaking -> onCancelCommand()
                                else -> onToggleListening()
                            }
                        },
                        modifier = Modifier.size(reactorSize)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = centerCaption,
                    fontSize = 14.sp,
                    fontWeight = if (uiState.isListening || uiState.isProcessing || uiState.isSpeaking || isStopped) {
                        FontWeight.Medium
                    } else {
                        FontWeight.Normal
                    },
                    color = when {
                        uiState.isListening || uiState.isProcessing || uiState.isSpeaking || isStopped || uiState.sensitiveAppActive -> phaseColor
                        else -> StarkTextSecondary.copy(alpha = 0.78f)
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .clickable {
                            onOpenChat()
                        }
                )

                // Google Gemini-Inspired Live Step-by-Step ("चरण-दर-चरण") Task Progress Card
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.activeTaskPlan != null,
                    enter = fadeIn() + slideInVertically { it / 3 },
                    exit = fadeOut() + slideOutVertically { it / 3 }
                ) {
                    uiState.activeTaskPlan?.let { plan ->
                        GeminiTaskProgressCard(
                            plan = plan,
                            phaseColor = phaseColor,
                            accentColor = accentColor,
                            showCancelButton = uiState.showCancelCommandButton,
                            expanded = taskCardExpanded,
                            canRetryFailedStep = uiState.canRetryFailedTask,
                            canSkipFailedStep = uiState.canSkipFailedTask,
                            onToggleExpand = { taskCardExpanded = !taskCardExpanded },
                            onCancel = onCancelCommand,
                            onDismiss = onDismissTaskPlan,
                            onRerun = { onRerunTaskPlan(plan.goal) },
                            onRetryFailedStep = onRetryFailedTaskStep,
                            onSkipFailedStep = onSkipFailedTaskStep,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = isCommandBusy && uiState.showCancelCommandButton && uiState.activeTaskPlan?.isActive != true,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        color = Color(0xEE3B0B10),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .padding(top = 14.dp)
                            .clickable { onCancelCommand() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel Command",
                                tint = Color(0xFFFFE4E6),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Cancel Command",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFFE4E6)
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.isScreenRecording,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        color = Color(0xEE4A0A12),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, PhaseRed),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clickable { onToggleScreenRecord() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.StopCircle,
                                contentDescription = "Stop Recording",
                                tint = Color(0xFFFFE4E6),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "■ Stop Recording (${ScreenCaptureUtils.formatDuration(uiState.screenRecordingDurationSec)})",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFFE4E6)
                            )
                        }
                    }
                }
            }

            // Bottom — "Chat" + "Notes" + "Scan" + Apple-Style "⌃ Controls" Pills
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xE01C1C1E),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, AppleColors.Blue.copy(alpha = 0.60f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable { onOpenChat() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = "Open Chat",
                                tint = AppleColors.Blue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Chat",
                                fontSize = 12.2.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                    Surface(
                        color = Color(0xE01C1C1E),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, AppleColors.Yellow.copy(alpha = 0.65f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable { onOpenNotes() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = "Open Apple Notes",
                                tint = AppleColors.Yellow,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Notes",
                                fontSize = 12.2.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                    Surface(
                        color = Color(0xE01C1C1E),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, AppleColors.Teal.copy(alpha = 0.65f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable { onOpenScanner() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DocumentScanner,
                                contentDescription = "Open Apple 3D LiDAR Scanner",
                                tint = AppleColors.Teal,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Scan",
                                fontSize = 12.2.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                    Surface(
                        color = Color(0xE01C1C1E),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, Color(0xFF38383A)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable { controlCenterOpen = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Open Controls",
                                tint = StarkNeonCyan,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Controls",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StarkTextPrimary
                            )
                            if (needsSetupDot) {
                                Spacer(modifier = Modifier.width(2.dp))
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(StarkMarkGold)
                                )
                            }
                        }
                    }
                }

                // Subtle Apple Home Indicator bar
                Box(
                    modifier = Modifier
                        .width(116.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.24f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { controlCenterOpen = true }
                )
            }
        }

        // Inline Gemini Step-by-Step Task Quick Launcher Dialog
        if (taskDialogOpen) {
            QuickTaskLaunchDialog(
                phaseColor = phaseColor,
                accentColor = accentColor,
                onDismiss = { taskDialogOpen = false },
                onStartTask = { goal ->
                    taskDialogOpen = false
                    taskCardExpanded = true
                    onStartGuidedTask(goal)
                }
            )
        }

        // Scrim behind Apple Control Center Sheet
        androidx.compose.animation.AnimatedVisibility(
            visible = controlCenterOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x9E00040A))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { controlCenterOpen = false }
            )
        }

        // Apple iOS Control Center + Google Gemini Ask Sheet
        androidx.compose.animation.AnimatedVisibility(
            visible = controlCenterOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            ControlCenterSheet(
                uiState = uiState,
                activeRulesCount = activeRulesCount,
                onMinimize = { controlCenterOpen = false },
                onOpenChat = {
                    controlCenterOpen = false
                    onOpenChat()
                },
                onOpenNotes = {
                    controlCenterOpen = false
                    onOpenNotes()
                },
                onOpenTaskDialog = {
                    controlCenterOpen = false
                    taskDialogOpen = true
                },
                onOpenReminders = {
                    controlCenterOpen = false
                    onOpenReminders()
                },
                onOpenScanner = {
                    controlCenterOpen = false
                    onOpenScanner()
                },
                onOpenSettings = {
                    controlCenterOpen = false
                    onOpenSettings()
                },
                onOpenGuide = {
                    controlCenterOpen = false
                    onOpenGuide()
                },
                onOpenInstructions = {
                    controlCenterOpen = false
                    onOpenInstructions()
                },
                onOpenOperatingManual = {
                    controlCenterOpen = false
                    onOpenOperatingManual()
                },
                onToggleOperatingManual = onToggleOperatingManual,
                onOpenLinkedApps = {
                    controlCenterOpen = false
                    onOpenLinkedApps()
                },
                onOpenOrbCustomizer = {
                    controlCenterOpen = false
                    onOpenOrbCustomizer()
                },
                onOpenVoiceSecurity = {
                    controlCenterOpen = false
                    onOpenVoiceSecurity()
                },
                onLockNow = {
                    controlCenterOpen = false
                    onLockNow()
                },
                onToggleOverlay = onToggleOverlay,
                onToggleScreenCast = onToggleScreenCast,
                onTakeScreenshot = onTakeScreenshot,
                onToggleScreenRecord = onToggleScreenRecord,
                onToggleHandsFree = onToggleHandsFree,
                onToggleWakeWordAlwaysOn = onToggleWakeWordAlwaysOn,
                onToggleShowCancelButton = onToggleShowCancelButton,
                onSpeechPauseModeSelected = onSpeechPauseModeSelected,
                onToggleMute = onToggleMute,
                onMicBadgeClick = onMicBadgeClick,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onRequestBatteryOptimization = onRequestBatteryOptimization,
                onRequestContactsPermission = onRequestContactsPermission,
                onOpenGoogleMicPopup = onOpenGoogleMicPopup,
                onLocaleSelected = onLocaleSelected,
                onReplayReply = onReplayReply,
                onTextInputChange = onTextInputChange,
                onSubmitText = onSubmitText,
                isCommandBusy = isCommandBusy,
                onCancelCommand = onCancelCommand,
                onRunQuickCommand = onRunQuickCommand,
                onRerunTaskPlan = { goal ->
                    controlCenterOpen = false
                    taskCardExpanded = true
                    onRerunTaskPlan(goal)
                },
                onKillSwitchClick = onKillSwitchClick,
                onClearLogs = onClearLogs
            )
        }
    }
}

@Composable
private fun ControlCenterSheet(
    uiState: AssistantUiState,
    activeRulesCount: Int,
    isCommandBusy: Boolean,
    onCancelCommand: () -> Unit,
    onMinimize: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenTaskDialog: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenInstructions: () -> Unit,
    onOpenOperatingManual: () -> Unit,
    onToggleOperatingManual: (Boolean) -> Unit,
    onOpenLinkedApps: () -> Unit,
    onOpenOrbCustomizer: () -> Unit,
    onOpenVoiceSecurity: () -> Unit,
    onLockNow: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleScreenCast: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onToggleScreenRecord: () -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onToggleWakeWordAlwaysOn: (Boolean) -> Unit,
    onToggleShowCancelButton: (Boolean) -> Unit,
    onSpeechPauseModeSelected: (SpeechPauseMode) -> Unit,
    onToggleMute: () -> Unit,
    onMicBadgeClick: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onOpenGoogleMicPopup: () -> Unit,
    onLocaleSelected: (SpeechLocaleOption) -> Unit,
    onReplayReply: () -> Unit,
    onTextInputChange: (String) -> Unit,
    onSubmitText: () -> Unit,
    onRunQuickCommand: (String) -> Unit,
    onRerunTaskPlan: (String) -> Unit,
    onKillSwitchClick: () -> Unit,
    onClearLogs: () -> Unit
) {
    var permissionsExpanded by rememberSaveable {
        mutableStateOf(!uiState.micPermissionGranted || !uiState.apiKeyConfigured)
    }
    var telemetryExpanded by rememberSaveable { mutableStateOf(false) }

    Surface(
        color = GlassSheetBg,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        border = BorderStroke(1.dp, GlassBorder),
        shadowElevation = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.84f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Apple drag handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.25f))
            )

            // Header: J.A.R.V.I.S. + Minimize pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "J.A.R.V.I.S.",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    color = StarkTextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = AppleColors.Orange.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, AppleColors.Orange.copy(alpha = 0.55f)),
                        modifier = Modifier.clickable { onOpenTaskDialog() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Start Step Task",
                                tint = AppleColors.Orange,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "✦ Task",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AppleColors.Orange
                            )
                        }
                    }
                    Surface(
                        color = GlassCardBg,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.clickable { onMinimize() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Minimize",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StarkTextPrimary
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Minimize Controls",
                                tint = StarkTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Google Gemini-Style Rounded Ask Pill
                Surface(
                    color = GlassCardBg,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = uiState.textInput,
                            onValueChange = onTextInputChange,
                            placeholder = {
                                Text(
                                    text = "Ask J.A.R.V.I.S. (Hindi / English)...",
                                    fontSize = 13.5.sp,
                                    color = StarkTextSecondary.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedTextColor = StarkTextPrimary,
                                unfocusedTextColor = StarkTextPrimary,
                                cursorColor = StarkNeonCyan
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onSubmitText() }),
                            modifier = Modifier.weight(1f)
                        )
                        FilledIconButton(
                            onClick = onSubmitText,
                            enabled = uiState.textInput.isNotBlank() && !uiState.isProcessing,
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = StarkNeonCyan,
                                contentColor = StarkBgDeep,
                                disabledContainerColor = Color.White.copy(alpha = 0.10f),
                                disabledContentColor = StarkTextSecondary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send command",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Minimal pill actions row under Ask bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isHindi = uiState.selectedLocale == SpeechLocaleOption.HINGLISH
                    MinimalPillButton(
                        label = if (isHindi) "hi-IN" else "en-IN",
                        active = true,
                        onClick = {
                            onLocaleSelected(
                                if (isHindi) SpeechLocaleOption.ENGLISH_IN else SpeechLocaleOption.HINGLISH
                            )
                        }
                    )
                    val pauseShort = when (uiState.speechPauseMode) {
                        SpeechPauseMode.PATIENT -> "2.2s"
                        SpeechPauseMode.BALANCED -> "1.5s"
                        SpeechPauseMode.FAST -> "1.1s"
                    }
                    MinimalPillButton(
                        label = "Pause: $pauseShort",
                        active = uiState.speechPauseMode == SpeechPauseMode.PATIENT,
                        onClick = {
                            val nextMode = when (uiState.speechPauseMode) {
                                SpeechPauseMode.PATIENT -> SpeechPauseMode.BALANCED
                                SpeechPauseMode.BALANCED -> SpeechPauseMode.FAST
                                SpeechPauseMode.FAST -> SpeechPauseMode.PATIENT
                            }
                            onSpeechPauseModeSelected(nextMode)
                        }
                    )
                    MinimalPillButton(
                        label = "Google Mic",
                        icon = Icons.Rounded.RecordVoiceOver,
                        onClick = onOpenGoogleMicPopup
                    )
                    MinimalPillButton(
                        label = "Scan Screen",
                        icon = Icons.Rounded.TouchApp,
                        onClick = {
                            onRunQuickCommand("screen par kya dikh raha hai")
                            onMinimize()
                        }
                    )
                    MinimalPillButton(
                        label = "Screenshot",
                        icon = Icons.Rounded.CameraAlt,
                        onClick = {
                            onMinimize()
                            onTakeScreenshot()
                        }
                    )
                    MinimalPillButton(
                        label = if (uiState.isScreenRecording) "Stop REC" else "Screen Rec",
                        icon = if (uiState.isScreenRecording) Icons.Rounded.StopCircle else Icons.Rounded.Videocam,
                        active = uiState.isScreenRecording,
                        onClick = {
                            onMinimize()
                            onToggleScreenRecord()
                        }
                    )
                    if (uiState.latestAssistantReply.isNotBlank()) {
                        MinimalPillButton(
                            label = "Replay",
                            icon = Icons.Rounded.Replay,
                            onClick = onReplayReply
                        )
                    }
                    if (uiState.appLockEnabled) {
                        MinimalPillButton(
                            label = "Lock Now",
                            icon = Icons.Rounded.Lock,
                            onClick = onLockNow
                        )
                    }
                    if (isCommandBusy && uiState.showCancelCommandButton) {
                        MinimalPillButton(
                            label = "Cancel Cmd",
                            icon = Icons.Rounded.Close,
                            onClick = onCancelCommand
                        )
                    }
                }

                // Apple Control Center 3x2 Big Squircle Toggle Tiles
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppleToggleTile(
                            title = "Screen Cast",
                            subtitle = when {
                                uiState.screenCastEnabled && uiState.sensitiveAppActive -> "Shield Paused"
                                uiState.screenCastEnabled -> "Live Vision"
                                else -> "Off"
                            },
                            icon = if (uiState.screenCastEnabled) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                            active = uiState.screenCastEnabled,
                            activeColor = StarkNeonCyan,
                            onClick = onToggleScreenCast,
                            modifier = Modifier.weight(1f)
                        )
                        AppleToggleTile(
                            title = "Background Orb",
                            subtitle = if (uiState.isOverlayRunning) "Running" else "Off",
                            icon = Icons.Rounded.BubbleChart,
                            active = uiState.isOverlayRunning,
                            activeColor = PhaseGreen,
                            onClick = onToggleOverlay,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppleToggleTile(
                            title = "Auto-Listen",
                            subtitle = if (uiState.handsFreeMode) "Continuous ON" else "Tap Only",
                            icon = Icons.Rounded.Hearing,
                            active = uiState.handsFreeMode,
                            activeColor = StarkEmerald,
                            onClick = { onToggleHandsFree(!uiState.handsFreeMode) },
                            modifier = Modifier.weight(1f)
                        )
                        AppleToggleTile(
                            title = "Voice Sound",
                            subtitle = if (uiState.isMuted) "Muted" else "On",
                            icon = if (uiState.isMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            active = !uiState.isMuted,
                            activeColor = StarkNeonCyan,
                            inactiveTint = StarkCrimson,
                            onClick = onToggleMute,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppleToggleTile(
                            title = "Hey Jarvis",
                            subtitle = if (uiState.wakeWordAlwaysOn) {
                                if (uiState.isWakeWordStandbyActive) "Listening" else "Active"
                            } else {
                                "Off"
                            },
                            icon = Icons.Rounded.RecordVoiceOver,
                            active = uiState.wakeWordAlwaysOn,
                            activeColor = Color(0xFF5CFFE0),
                            onClick = { onToggleWakeWordAlwaysOn(!uiState.wakeWordAlwaysOn) },
                            modifier = Modifier.weight(1f)
                        )
                        AppleToggleTile(
                            title = "Cancel Button",
                            subtitle = if (uiState.showCancelCommandButton) "Shown" else "Hidden",
                            icon = Icons.Rounded.Close,
                            active = uiState.showCancelCommandButton,
                            activeColor = StarkMarkGold,
                            onClick = { onToggleShowCancelButton(!uiState.showCancelCommandButton) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Jarvis Operating Manual Quick Toggle Card (Full Non-Money Control Playbook)
                Surface(
                    color = if (uiState.operatingManualEnabled) StarkEmerald.copy(alpha = 0.14f) else GlassCardBg,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.operatingManualEnabled) StarkEmerald.copy(alpha = 0.45f) else GlassBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenOperatingManual() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (uiState.operatingManualEnabled) StarkEmerald else Color.White.copy(alpha = 0.10f)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = if (uiState.operatingManualEnabled) StarkBgDeep else StarkTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Operating Manual",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StarkTextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = if (uiState.operatingManualEnabled) {
                                    "ON · Full Control · Money/Payment Sites Excluded"
                                } else {
                                    "OFF · Tap to open playbook"
                                },
                                fontSize = 10.5.sp,
                                color = if (uiState.operatingManualEnabled) StarkEmerald else StarkTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = uiState.operatingManualEnabled,
                            onCheckedChange = onToggleOperatingManual
                        )
                    }
                }

                // Recent Step-by-Step Tasks (v9.6)
                if (uiState.recentTasks.isNotEmpty()) {
                    Surface(
                        color = GlassCardBg,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, StarkMarkGold.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GeminiSparkleGlyph(
                                    isAnimating = false,
                                    status = TaskRunStatus.COMPLETED,
                                    phaseColor = StarkNeonCyan,
                                    accentColor = StarkMarkGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Recent Step-by-Step Tasks",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StarkTextPrimary
                                )
                            }
                            uiState.recentTasks.take(5).forEachIndexed { idx, task ->
                                if (idx > 0) MenuHairline()
                                val badgeCol = when (task.status) {
                                    TaskRunStatus.COMPLETED -> StarkEmerald
                                    TaskRunStatus.FAILED, TaskRunStatus.BLOCKED -> StarkCrimson
                                    TaskRunStatus.CANCELLED -> StarkTextSecondary
                                    else -> StarkNeonCyan
                                }
                                val badgeTxt = when (task.status) {
                                    TaskRunStatus.COMPLETED -> "✓ ${task.totalCount}/${task.totalCount}"
                                    TaskRunStatus.CANCELLED -> "STOP"
                                    TaskRunStatus.FAILED -> "FAIL"
                                    TaskRunStatus.BLOCKED -> "LOCK"
                                    else -> "${task.completedCount}/${task.totalCount}"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = StarkTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = task.goal,
                                            fontSize = 10.sp,
                                            color = StarkTextSecondary.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        color = badgeCol.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(0.6.dp, badgeCol.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = badgeTxt,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeCol,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .clickable { onRerunTaskPlan(task.goal) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Re-run task",
                                            tint = StarkNeonCyan,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val applePalette = rememberApplePalette(isDark = true)
                val upcomingReminders = uiState.reminders.count { it.enabled && !it.completed }

                // Category 1: PRODUCTIVITY & AI
                AppleSectionHeader(title = "Productivity & AI", palette = applePalette)
                AppleGroupedCard(palette = applePalette) {
                    AppleGroupedRow(
                        icon = Icons.Rounded.Forum,
                        badgeColor = AppleColors.Blue,
                        title = "Gemini Chat (Long + Tasks)",
                        subtitle = "${uiState.chatHistory.size} turns · ${uiState.chatReplyMode.label} · ${uiState.modelName}",
                        palette = applePalette,
                        onClick = onOpenChat
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.EditNote,
                        badgeColor = AppleColors.Yellow,
                        iconTint = Color(0xFF1C1C1E),
                        title = "Apple Notes (Voice + Text)",
                        subtitle = if (uiState.appleNotes.isNotEmpty()) "${uiState.appleNotes.size} saved · Voice write & Q&A" else "Write or dictate notes by voice",
                        palette = applePalette,
                        onClick = onOpenNotes
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Alarm,
                        badgeColor = AppleColors.Orange,
                        title = "Reminders (Custom Alerts)",
                        subtitle = if (upcomingReminders > 0) "$upcomingReminders active · Voice set/delete" else "Set or delete reminders by voice",
                        palette = applePalette,
                        onClick = onOpenReminders
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.AutoAwesome,
                        badgeColor = AppleColors.Green,
                        title = "Step-by-Step Task",
                        subtitle = "Run multi-step Gemini guided tasks",
                        palette = applePalette,
                        onClick = onOpenTaskDialog
                    )
                }

                // Category 2: CAMERA, 3D LIDAR & OVERLAY
                AppleSectionHeader(title = "Camera, 3D LiDAR & Overlay", palette = applePalette)
                AppleGroupedCard(palette = applePalette) {
                    AppleGroupedRow(
                        icon = Icons.Rounded.DocumentScanner,
                        badgeColor = AppleColors.Teal,
                        iconTint = Color(0xFF001C24),
                        title = "Apple 3D LiDAR & Scanner",
                        subtitle = "3D Depth Mesh · PDF · Scan & Google Search",
                        palette = applePalette,
                        onClick = onOpenScanner
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.BubbleChart,
                        badgeColor = AppleColors.Blue,
                        title = if (uiState.isOverlayRunning) "Floating Orb (Active)" else "Floating Orb (OFF)",
                        subtitle = "Direct 3D scan & cross-app voice control",
                        palette = applePalette,
                        trailingText = if (uiState.isOverlayRunning) "ON" else "OFF",
                        onClick = onToggleOverlay
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = if (uiState.screenCastEnabled) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                        badgeColor = AppleColors.Indigo,
                        title = "Live Screen Cast Q&A",
                        subtitle = if (uiState.screenCastEnabled) "ON · Gemini Vision reading live screen" else "Tap to turn ON screen analysis",
                        palette = applePalette,
                        trailingText = if (uiState.screenCastEnabled) "ON" else "OFF",
                        onClick = onToggleScreenCast
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Tune,
                        badgeColor = AppleColors.Purple,
                        title = "Orb HUD Customizer",
                        subtitle = "${uiState.orbHudConfig.opacityPercent}% glass · ${uiState.orbHudConfig.enabledBuiltIns.size} buttons",
                        palette = applePalette,
                        onClick = onOpenOrbCustomizer
                    )
                }

                // Category 3: INTELLIGENCE & RULES
                AppleSectionHeader(title = "Intelligence & Rules", palette = applePalette)
                AppleGroupedCard(palette = applePalette) {
                    AppleGroupedRow(
                        icon = Icons.Rounded.AutoAwesome,
                        badgeColor = AppleColors.Pink,
                        title = "Instructions & Hansi-Majak",
                        subtitle = if (!uiState.customInstructionsEnabled) {
                            "Paused · Humor ${if (uiState.permanentHumorEnabled) "ON" else "OFF"}"
                        } else {
                            "$activeRulesCount rules active · Humor ${if (uiState.permanentHumorEnabled) "ON" else "OFF"}"
                        },
                        palette = applePalette,
                        onClick = onOpenInstructions
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.MenuBook,
                        badgeColor = AppleColors.Green,
                        title = "Jarvis Operating Manual",
                        subtitle = if (uiState.operatingManualEnabled) "ON · Active user guide rules" else "OFF · Tap to view or enable",
                        palette = applePalette,
                        trailingText = if (uiState.operatingManualEnabled) "ON" else "OFF",
                        onClick = onOpenOperatingManual
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Apps,
                        badgeColor = AppleColors.Teal,
                        iconTint = Color(0xFF001C24),
                        title = "Personal Linked Apps",
                        subtitle = "${uiState.linkedApps.count { it.enabled }} linked · Read Info & Control",
                        palette = applePalette,
                        onClick = onOpenLinkedApps
                    )
                }

                // Category 4: SECURITY & SYSTEM
                AppleSectionHeader(title = "Security & System", palette = applePalette)
                AppleGroupedCard(palette = applePalette, modifier = Modifier.animateContentSize()) {
                    val lockChip = if (uiState.appLockEnabled) "App Lock ON" else "App Lock OFF"
                    val voiceChip = if (uiState.voiceLockEnabled) {
                        "Voice Lock (${uiState.voiceProfiles.count { it.enabled }})"
                    } else {
                        "Voice Lock OFF"
                    }
                    AppleGroupedRow(
                        icon = Icons.Rounded.Fingerprint,
                        badgeColor = if (uiState.appLockEnabled || uiState.voiceLockEnabled) AppleColors.Green else AppleColors.Red,
                        title = "Voice Lock, App Lock & Patterns",
                        subtitle = "$lockChip · $voiceChip · ${uiState.learnedPatterns.size} patterns",
                        palette = applePalette,
                        onClick = onOpenVoiceSecurity
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Security,
                        badgeColor = if (!uiState.micPermissionGranted || !uiState.apiKeyConfigured) AppleColors.Orange else AppleColors.Green,
                        title = "Permissions & System Status",
                        subtitle = if (!uiState.micPermissionGranted || !uiState.apiKeyConfigured) "Action needed · Tap to expand" else "All core systems ready",
                        palette = applePalette,
                        showChevron = false,
                        trailingContent = {
                            Icon(
                                imageVector = if (permissionsExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = applePalette.labelTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = { permissionsExpanded = !permissionsExpanded }
                    )
                    if (permissionsExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!uiState.apiKeyConfigured) {
                                Surface(
                                    color = Color(0xFF281D07),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, AppleColors.Orange.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenSettings() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Key,
                                            contentDescription = null,
                                            tint = AppleColors.Orange,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Add Gemini API Key in Settings",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = AppleColors.Orange
                                        )
                                    }
                                }
                            }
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
                                batteryPercent = uiState.batteryPercent,
                                isCharging = uiState.isCharging,
                                screenCastEnabled = uiState.screenCastEnabled,
                                onScreenCastClick = onToggleScreenCast,
                                onMicClick = onMicBadgeClick,
                                onAccessibilityClick = onOpenAccessibilitySettings,
                                onOverlayClick = onToggleOverlay,
                                onBatteryClick = onRequestBatteryOptimization,
                                onContactsClick = onRequestContactsPermission
                            )
                        }
                    }
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Terminal,
                        badgeColor = AppleColors.Indigo,
                        title = "Chat & Live Telemetry",
                        subtitle = "${uiState.chatHistory.size} turns · ${uiState.logs.size} logs",
                        palette = applePalette,
                        showChevron = false,
                        trailingContent = {
                            Icon(
                                imageVector = if (telemetryExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = applePalette.labelTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = { telemetryExpanded = !telemetryExpanded }
                    )
                    if (telemetryExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ConversationSummaryCard(
                                userText = uiState.latestUserText,
                                replyText = uiState.latestAssistantReply,
                                actionSummary = uiState.latestActionSummary,
                                chatHistory = uiState.chatHistory,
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
                                QuickActionChip("Screenshot", Icons.Rounded.CameraAlt) {
                                    onMinimize()
                                    onTakeScreenshot()
                                }
                                QuickActionChip(
                                    if (uiState.isScreenRecording) "Stop REC" else "Screen Rec",
                                    Icons.Rounded.Videocam
                                ) {
                                    onMinimize()
                                    onToggleScreenRecord()
                                }
                                QuickActionChip("Selfie", Icons.Rounded.CameraAlt) { onRunQuickCommand("selfie lo") }
                                QuickActionChip("Torch", Icons.Rounded.FlashlightOn) { onRunQuickCommand("torch toggle") }
                                QuickActionChip("Next Song", Icons.Rounded.SkipNext) { onRunQuickCommand("next song") }
                                QuickActionChip("YouTube", Icons.Rounded.PlayCircle) { onRunQuickCommand("open youtube") }
                                QuickActionChip("5m Timer", Icons.Rounded.Timer) { onRunQuickCommand("5 minute timer") }
                                QuickActionChip("Notes", Icons.Rounded.NoteAdd) { onOpenNotes() }
                                QuickActionChip("Status", Icons.Rounded.Memory) { onRunQuickCommand("system status") }
                                QuickActionChip("Maps", Icons.Rounded.Map) { onRunQuickCommand("directions to nearest petrol pump") }
                            }
                            DebugConsolePanel(
                                pipeline = uiState.pipeline,
                                logs = uiState.logs,
                                expanded = false,
                                onToggleExpanded = {},
                                onClearLogs = onClearLogs
                            )
                        }
                    }
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Settings,
                        badgeColor = AppleColors.Gray,
                        title = "Settings",
                        subtitle = "API key, Gemini model & v10.0.0 preferences",
                        palette = applePalette,
                        onClick = onOpenSettings
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Info,
                        badgeColor = AppleColors.Blue,
                        title = "User Guide",
                        subtitle = "Setup steps & Hindi/English commands",
                        palette = applePalette,
                        onClick = onOpenGuide
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.StopCircle,
                        badgeColor = AppleColors.Red,
                        title = "Emergency Stop (Kill Switch)",
                        subtitle = "Full stop: Screen Cast, Auto-Listen, Torch & Voice",
                        palette = applePalette,
                        showChevron = false,
                        onClick = onKillSwitchClick
                    )
                }

                // Compact 5-Color Background Orb Legend Pill
                Surface(
                    color = GlassCardBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OrbLegendDot(StarkNeonCyan, "Ready")
                        OrbLegendDot(PhaseGreen, "Listen")
                        OrbLegendDot(PhaseOrange, "Think")
                        OrbLegendDot(PhasePurple, "Output")
                        OrbLegendDot(PhaseRed, "Stop")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun AppleToggleTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    inactiveTint: Color = StarkTextSecondary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (active) activeColor.copy(alpha = 0.16f) else GlassCardBg
    val borderColor = if (active) activeColor.copy(alpha = 0.45f) else GlassBorder
    val iconBg = if (active) activeColor else Color.White.copy(alpha = 0.10f)
    val iconFg = if (active) StarkBgDeep else inactiveTint

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconBg)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconFg,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StarkTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    color = if (active) activeColor else inactiveTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AppleMenuRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    titleColor: Color = StarkTextPrimary,
    trailingIcon: ImageVector? = Icons.Rounded.ChevronRight,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconTint.copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = StarkTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = StarkTextSecondary.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MenuHairline() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.08f),
        thickness = 0.7.dp,
        modifier = Modifier.padding(start = 58.dp)
    )
}

@Composable
private fun MinimalPillButton(
    label: String,
    icon: ImageVector? = null,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) StarkNeonCyan.copy(alpha = 0.16f) else GlassCardBg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            1.dp,
            if (active) StarkNeonCyan.copy(alpha = 0.5f) else GlassBorder
        ),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) StarkNeonCyan else StarkTextSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (active) StarkNeonCyan else StarkTextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OrbLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = StarkTextSecondary
        )
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = StarkTextPrimary
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = StarkNeonCyan,
                modifier = Modifier.size(14.dp)
            )
        },
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = GlassBorder
        ),
        colors = AssistChipDefaults.assistChipColors(
            containerColor = Color(0xFF0A1424)
        )
    )
}

@Composable
private fun ConversationSummaryCard(
    userText: String,
    replyText: String,
    actionSummary: String,
    chatHistory: List<ChatTurn>,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onReplay: () -> Unit
) {
    var showHistory by rememberSaveable { mutableStateOf(false) }

    Surface(
        color = Color(0xFF0A1424),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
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
                    Text(
                        text = "Latest Reply",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StarkMarkGold
                    )
                    if (actionSummary.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "· $actionSummary",
                            fontSize = 11.sp,
                            color = StarkNeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (chatHistory.size > 1) {
                        Text(
                            text = if (showHistory) "Hide" else "History (${chatHistory.size})",
                            fontSize = 10.5.sp,
                            color = StarkTextSecondary,
                            modifier = Modifier
                                .clickable { showHistory = !showHistory }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (replyText.isNotBlank()) {
                        IconButton(onClick = onReplay, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = "Replay reply",
                                tint = StarkTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    IconButton(onClick = onToggleMute, modifier = Modifier.size(26.dp)) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Mute toggle",
                            tint = if (isMuted) StarkCrimson else StarkNeonCyan,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (userText.isBlank() && replyText.isBlank()) {
                Text(
                    text = "No conversation yet. Tap the Central Arc Reactor to speak.",
                    fontSize = 12.sp,
                    color = StarkTextSecondary
                )
            } else {
                if (userText.isNotBlank()) {
                    Text(
                        text = "You: $userText",
                        fontSize = 12.sp,
                        color = StarkTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (replyText.isNotBlank()) {
                    Text(
                        text = replyText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 18.sp,
                        color = StarkTextPrimary
                    )
                }
            }

            if (showHistory && chatHistory.size > 1) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                chatHistory.dropLast(1).takeLast(5).reversed().forEach { turn ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${turn.userText} → ${turn.assistantReply}",
                            fontSize = 10.5.sp,
                            color = StarkTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = turn.timestamp,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = StarkMarkGold.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickTaskLaunchDialog(
    phaseColor: Color,
    accentColor: Color,
    onDismiss: () -> Unit,
    onStartTask: (String) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf("") }
    val presets = remember {
        listOf(
            "Pehle torch on karo, phir volume 50% karo, phir YouTube kholo",
            "YouTube kholo, Search me Arijit likho aur search karo",
            "Settings kholo aur screenshot lo"
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xF7071222),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeminiSparkleGlyph(
                        isAnimating = false,
                        status = TaskRunStatus.PLANNING,
                        phaseColor = phaseColor,
                        accentColor = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Naya Task (चरण-दर-चरण)",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkTextPrimary
                    )
                }

                Text(
                    text = "Apna goal likhein — Jarvis use chhote charano mein baant kar ek-ek karke poora karegi.",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = StarkTextSecondary
                )

                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = {
                        Text(
                            text = "e.g., YouTube khol kar Arijit search karo",
                            fontSize = 12.sp,
                            color = StarkTextSecondary.copy(alpha = 0.7f)
                        )
                    },
                    maxLines = 3,
                    singleLine = false,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = phaseColor,
                        unfocusedBorderColor = StarkNeonCyan.copy(alpha = 0.5f),
                        focusedTextColor = StarkTextPrimary,
                        unfocusedTextColor = StarkTextPrimary,
                        cursorColor = phaseColor,
                        focusedContainerColor = Color(0xFF040B15),
                        unfocusedContainerColor = Color(0xFF040B15)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Quick Examples",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StarkMarkGold
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        Surface(
                            color = Color(0xFF0B1C30),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, StarkNeonCyan.copy(alpha = 0.45f)),
                            modifier = Modifier.clickable { draft = preset }
                        ) {
                            Text(
                                text = preset,
                                fontSize = 10.5.sp,
                                color = StarkTextPrimary.copy(alpha = 0.92f),
                                lineHeight = 14.sp,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = StarkTextSecondary, fontSize = 12.5.sp)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val clean = draft.trim()
                            if (clean.isNotEmpty()) onStartTask(clean)
                        },
                        enabled = draft.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = phaseColor,
                            contentColor = Color(0xFF030A14)
                        )
                    ) {
                        Text("Start Task", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

