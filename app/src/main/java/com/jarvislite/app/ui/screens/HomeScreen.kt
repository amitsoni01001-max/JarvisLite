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
import androidx.compose.material.icons.rounded.PlayArrow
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
import com.jarvislite.app.ui.theme.CompactSwitch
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
import com.jarvislite.app.ui.theme.AppleInfoIconButton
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
import kotlinx.coroutines.flow.StateFlow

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
 * Electric Arc Plasma + Gold Stark HUD Core (v10.0.5).
 * All controls, Apple Notes, Reminders, 3D LiDAR Scanner, Custom Instructions, Operating Manual,
 * permissions, chat, and logs live inside the categorized Apple Control Center sheet.
 */
@Composable
fun HomeScreen(
    uiState: AssistantUiState,
    voiceRmsFlow: StateFlow<Float>? = null,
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
    onOpenTapTraining: () -> Unit = {},
    onOpenVoiceSecurity: () -> Unit,
    homeModalInitialMode: String? = null,
    onConsumeModalInitialMode: () -> Unit = {},
    onAskAboutLiveScreen: (String, Boolean) -> Unit = { _, _ -> },
    onDismissScreenInsight: () -> Unit = {},
    onSpeakScreenInsight: () -> Unit = {},
    onSaveInsightAsNote: (String, String) -> Unit = { _, _ -> },
    onReadLinkedAppInfo: (String) -> Unit = {},
    onStartVoiceGuidedTask: () -> Unit = {},
    onSendChatFromModal: (String) -> Unit = {},
    onChatReplyModeSelected: (com.jarvislite.app.model.ChatReplyMode) -> Unit = {},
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
    onSwitchToSafeMic: () -> Unit = {},
    onResumeAutoListenIfIdle: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var crashBannerText by remember { mutableStateOf(JarvisApplication.getLastCrashSummary(context)) }
    var controlCenterOpen by rememberSaveable { mutableStateOf(false) }
    var activeModalMode by rememberSaveable { mutableStateOf<String?>(null) }
    var taskCardExpanded by rememberSaveable(uiState.activeTaskPlan?.id) { mutableStateOf(true) }

    androidx.compose.runtime.LaunchedEffect(homeModalInitialMode) {
        if (!homeModalInitialMode.isNullOrBlank()) {
            activeModalMode = homeModalInitialMode
            onConsumeModalInitialMode()
        }
    }

    val closeControls: () -> Unit = {
        controlCenterOpen = false
        onResumeAutoListenIfIdle()
    }

    BackHandler(enabled = controlCenterOpen) {
        closeControls()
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
                        voiceRmsLevel = 0f,
                        voiceRmsFlow = voiceRmsFlow,
                        isSpeaking = uiState.isSpeaking,
                        isStopped = isStopped,
                        visualPhase = visualPhase,
                        taskProgress = uiState.activeTaskPlan?.progressFraction ?: 0f,
                        isTaskActive = uiState.activeTaskPlan?.isActive == true,
                        paused = controlCenterOpen,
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
                            controlCenterOpen = true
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

                // Compact Live Rule Engine Fired Banner (when an instruction fires)
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.lastTriggeredRuleBanner.isNotBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        color = StarkEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, StarkEmerald.copy(alpha = 0.5f)),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Text(
                            text = uiState.lastTriggeredRuleBanner,
                            fontSize = 9.8.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StarkEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                // In-App Gemini Screen Insight Card (mirrors Floating Orb Insight Card directly inside the App!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.isAnalyzingScreenInsight || uiState.activeScreenInsight != null,
                    enter = fadeIn() + slideInVertically { it / 3 },
                    exit = fadeOut() + slideOutVertically { it / 3 }
                ) {
                    val insight = uiState.activeScreenInsight
                    Surface(
                        color = Color(0xEC061824),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(0.9.dp, StarkMarkGold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (uiState.isAnalyzingScreenInsight) "✦ Scanning with Gemini..."
                                    else if (insight?.isCameraScan == true) "📷 3D LiDAR · Scan Insight"
                                    else "✦ Gemini Screen Insight",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StarkMarkGold,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissScreenInsight,
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StarkTextSecondary, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(
                                text = if (uiState.isAnalyzingScreenInsight) "Analyzing screen with Gemini Vision & Search..."
                                else com.jarvislite.app.model.OrbChatDisplayHelper.cleanMarkdownForOrbDisplay(insight?.answer.orEmpty()),
                                fontSize = 10.8.sp,
                                lineHeight = 14.5.sp,
                                color = StarkTextPrimary,
                                maxLines = 7,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (insight != null && !uiState.isAnalyzingScreenInsight) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        color = Color(0xFF0A323A),
                                        shape = RoundedCornerShape(7.dp),
                                        modifier = Modifier.weight(1f).clickable { onSpeakScreenInsight() }
                                    ) {
                                        Text("🔊 Speak", fontSize = 9.5.sp, color = StarkNeonCyan, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
                                    }
                                    Surface(
                                        color = Color(0xFF0A2A3A),
                                        shape = RoundedCornerShape(7.dp),
                                        modifier = Modifier.weight(1f).clickable { clipboard.setText(AnnotatedString(insight.answer)) }
                                    ) {
                                        Text("Copy", fontSize = 9.5.sp, color = StarkTextPrimary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
                                    }
                                    Surface(
                                        color = Color(0xFF28200A),
                                        shape = RoundedCornerShape(7.dp),
                                        modifier = Modifier.weight(1f).clickable {
                                            onSaveInsightAsNote("Screen · ${insight.appLabel}", insight.answer)
                                        }
                                    ) {
                                        Text("Save Note", fontSize = 9.5.sp, color = StarkMarkGold, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
                                    }
                                    Surface(
                                        color = Color(0xFF0E2B1F),
                                        shape = RoundedCornerShape(7.dp),
                                        modifier = Modifier.weight(1f).clickable {
                                            activeModalMode = com.jarvislite.app.ui.components.GeminiModalMode.ASK_SCREEN
                                        }
                                    ) {
                                        Text("✦ Ask", fontSize = 9.5.sp, color = StarkEmerald, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
                                    }
                                }
                            }
                        }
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

            // Bottom — Single clean Apple-Style "⌃ Controls" Pill (zero duplicates on main page)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = Color(0xE01C1C1E),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.8.dp, Color(0xFF38383A)),
                    shadowElevation = 6.dp,
                    modifier = Modifier.clickable { controlCenterOpen = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Open Controls",
                            tint = StarkNeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Controls",
                            fontSize = 13.5.sp,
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

        // Shared 3-Tab Gemini Task / Ask Screen / Chat Modal (identical to Floating Orb!)
        activeModalMode?.let { mode ->
            com.jarvislite.app.ui.components.GeminiTaskAndAskScreenModal(
                uiState = uiState,
                initialMode = mode,
                onDismiss = { activeModalMode = null },
                onStartTask = { goal ->
                    taskCardExpanded = true
                    onStartGuidedTask(goal)
                },
                onStartVoiceTask = onStartVoiceGuidedTask,
                onAskScreen = onAskAboutLiveScreen,
                onSendChat = onSendChatFromModal,
                onSelectReplyMode = onChatReplyModeSelected,
                onReadLinkedApp = onReadLinkedAppInfo,
                onRerunTask = onRerunTaskPlan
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
                    ) { closeControls() }
            )
        }

        // Clean Zero-Duplicate Apple iOS Control Center Sheet
        androidx.compose.animation.AnimatedVisibility(
            visible = controlCenterOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            ControlCenterSheet(
                uiState = uiState,
                activeRulesCount = activeRulesCount,
                onMinimize = closeControls,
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
                    activeModalMode = com.jarvislite.app.ui.components.GeminiModalMode.TASK
                },
                onOpenAskScreen = {
                    controlCenterOpen = false
                    activeModalMode = com.jarvislite.app.ui.components.GeminiModalMode.ASK_SCREEN
                },
                onOpenTapTraining = {
                    controlCenterOpen = false
                    onOpenTapTraining()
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
    onMinimize: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenTaskDialog: () -> Unit,
    onOpenAskScreen: () -> Unit,
    onOpenTapTraining: () -> Unit,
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
    onKillSwitchClick: () -> Unit,
    onClearLogs: () -> Unit
) {
    var permissionsExpanded by rememberSaveable {
        mutableStateOf(!uiState.micPermissionGranted || !uiState.apiKeyConfigured)
    }
    var logsExpanded by rememberSaveable { mutableStateOf(false) }

    Surface(
        color = GlassSheetBg,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        border = BorderStroke(0.9.dp, GlassBorder),
        shadowElevation = 18.dp,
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
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Apple drag handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(32.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.25f))
            )

            // Clean Header: J.A.R.V.I.S. + Minimize pill only
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "J.A.R.V.I.S. · v10.0.6",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                    color = StarkTextPrimary
                )
                Surface(
                    color = GlassCardBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.8.dp, GlassBorder),
                    modifier = Modifier.clickable { onMinimize() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Minimize",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StarkTextPrimary
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize Controls",
                            tint = StarkTextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Ultra-compact 2×3 Apple Control Center Toggle Grid (cuts vertical bulk by ~40%)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        AppleToggleTile(
                            title = "Cast",
                            subtitle = when {
                                uiState.screenCastEnabled && uiState.sensitiveAppActive -> "Shield"
                                uiState.screenCastEnabled -> "Live"
                                else -> "Off"
                            },
                            icon = if (uiState.screenCastEnabled) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                            active = uiState.screenCastEnabled,
                            activeColor = StarkNeonCyan,
                            onClick = onToggleScreenCast,
                            modifier = Modifier.weight(1f)
                        )
                        AppleToggleTile(
                            title = "Orb",
                            subtitle = if (uiState.isOverlayRunning) "ON" else "Off",
                            icon = Icons.Rounded.BubbleChart,
                            active = uiState.isOverlayRunning,
                            activeColor = PhaseGreen,
                            onClick = onToggleOverlay,
                            modifier = Modifier.weight(1f)
                        )
                        AppleToggleTile(
                            title = "Auto",
                            subtitle = if (uiState.handsFreeMode) "ON" else "Tap",
                            icon = Icons.Rounded.Hearing,
                            active = uiState.handsFreeMode,
                            activeColor = StarkEmerald,
                            onClick = { onToggleHandsFree(!uiState.handsFreeMode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        AppleToggleTile(
                            title = "Sound",
                            subtitle = if (uiState.isMuted) "Muted" else "ON",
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
                        AppleToggleTile(
                            title = "Jarvis",
                            subtitle = if (uiState.wakeWordAlwaysOn) "ON" else "Off",
                            icon = Icons.Rounded.RecordVoiceOver,
                            active = uiState.wakeWordAlwaysOn,
                            activeColor = Color(0xFF5CFFE0),
                            onClick = { onToggleWakeWordAlwaysOn(!uiState.wakeWordAlwaysOn) },
                            modifier = Modifier.weight(1f)
                        )
                        AppleToggleTile(
                            title = "Cancel",
                            subtitle = if (uiState.showCancelCommandButton) "Show" else "Hide",
                            icon = Icons.Rounded.Close,
                            active = uiState.showCancelCommandButton,
                            activeColor = StarkMarkGold,
                            onClick = { onToggleShowCancelButton(!uiState.showCancelCommandButton) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val applePalette = rememberApplePalette(isDark = true)
                val upcomingReminders = uiState.reminders.count { it.enabled && !it.completed }
                val isHindi = uiState.selectedLocale == SpeechLocaleOption.HINGLISH
                val pauseShort = when (uiState.speechPauseMode) {
                    SpeechPauseMode.PATIENT -> "2.2s"
                    SpeechPauseMode.BALANCED -> "1.5s"
                    SpeechPauseMode.FAST -> "1.1s"
                }

                // Category 1: AI, TASKS & ASK SCREEN
                AppleSectionHeader(title = "AI, Tasks & Ask Screen", palette = applePalette)
                AppleGroupedCard(palette = applePalette) {
                    AppleGroupedRow(
                        icon = Icons.Rounded.AutoAwesome,
                        badgeColor = AppleColors.Yellow,
                        iconTint = Color(0xFF1C1C1E),
                        title = "Ask Screen · Gemini Live Q&A",
                        subtitle = "Task | Ask Screen | Chat + Search Grounding",
                        infoText = "Ab Orb jaisa hi Ask Screen, Task aur Chat feature seedha App ke andar bhi load hota hai!",
                        palette = applePalette,
                        onClick = onOpenAskScreen
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Forum,
                        badgeColor = AppleColors.Blue,
                        title = "Gemini Chat (Text & Long)",
                        subtitle = "${uiState.chatHistory.size} turns · ${uiState.modelName}",
                        infoText = "Long conversations, typed questions aur task follow-ups yahan karein.",
                        palette = applePalette,
                        onClick = onOpenChat
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.PlayArrow,
                        badgeColor = AppleColors.Green,
                        title = "Step-by-Step Task",
                        subtitle = if (uiState.recentTasks.isNotEmpty()) "${uiState.recentTasks.size} recent · Run guided task" else "Multi-step guided tasks",
                        infoText = "Koi bhi multi-step kaam dein — Jarvis step-by-step screen dekh kar pura karegi.",
                        palette = applePalette,
                        onClick = onOpenTaskDialog
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.TouchApp,
                        badgeColor = AppleColors.Purple,
                        title = "Tap Training Studio",
                        subtitle = "${uiState.trainedTapMacros.size} trained macros · 4-5 screens",
                        infoText = "4-5 screens par tap karke train karein — voice bolne par Jarvis wahi steps auto-follow karegi!",
                        palette = applePalette,
                        onClick = onOpenTapTraining
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.EditNote,
                        badgeColor = AppleColors.Yellow,
                        iconTint = Color(0xFF1C1C1E),
                        title = "Apple Notes",
                        subtitle = "${uiState.appleNotes.size} notes",
                        infoText = "Voice se notes likhein, padhwayein ya sawal poochein.",
                        palette = applePalette,
                        onClick = onOpenNotes
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Alarm,
                        badgeColor = AppleColors.Orange,
                        title = "Reminders",
                        subtitle = if (upcomingReminders > 0) "$upcomingReminders active" else "None active",
                        infoText = "Voice ya manual se custom alarms aur reminders lagayein ya hatayein.",
                        palette = applePalette,
                        onClick = onOpenReminders
                    )
                }

                // Category 2: VOICE, SPEECH & CAPTURE
                AppleSectionHeader(title = "Voice, Speech & Capture", palette = applePalette)
                AppleGroupedCard(palette = applePalette) {
                    AppleGroupedRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        badgeColor = AppleColors.Blue,
                        title = "Speech Language",
                        trailingText = if (isHindi) "hi-IN" else "en-IN",
                        showChevron = false,
                        infoText = "Hindi/Hinglish (hi-IN) aur Indian English (en-IN) ke beech switch karein.",
                        palette = applePalette,
                        onClick = {
                            onLocaleSelected(
                                if (isHindi) SpeechLocaleOption.ENGLISH_IN else SpeechLocaleOption.HINGLISH
                            )
                        }
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Timer,
                        badgeColor = AppleColors.Indigo,
                        title = "Speech Pause Wait",
                        trailingText = pauseShort,
                        showChevron = false,
                        infoText = "Lambi baat bolte waqt Jarvis kitni der ruke: Patient 2.2s, Balanced 1.5s, Fast 1.1s.",
                        palette = applePalette,
                        onClick = {
                            val nextMode = when (uiState.speechPauseMode) {
                                SpeechPauseMode.PATIENT -> SpeechPauseMode.BALANCED
                                SpeechPauseMode.BALANCED -> SpeechPauseMode.FAST
                                SpeechPauseMode.FAST -> SpeechPauseMode.PATIENT
                            }
                            onSpeechPauseModeSelected(nextMode)
                        }
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Hearing,
                        badgeColor = AppleColors.Green,
                        title = "Google Mic Popup",
                        trailingText = "Tap",
                        showChevron = false,
                        infoText = "Android ka built-in Google Mic popup sidha kholne ke liye.",
                        palette = applePalette,
                        onClick = onOpenGoogleMicPopup
                    )
                    if (uiState.latestAssistantReply.isNotBlank()) {
                        AppleInsetDivider(palette = applePalette)
                        AppleGroupedRow(
                            icon = Icons.Rounded.Replay,
                            badgeColor = AppleColors.Teal,
                            iconTint = Color(0xFF001C24),
                            title = "Replay Last Reply",
                            trailingText = "Play",
                            showChevron = false,
                            palette = applePalette,
                            onClick = onReplayReply
                        )
                    }
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.DocumentScanner,
                        badgeColor = AppleColors.Teal,
                        iconTint = Color(0xFF001C24),
                        title = "Apple 3D LiDAR & Scanner",
                        infoText = "Camera se 3D LiDAR scan, PDF document scan aur Google visual search karein.",
                        palette = applePalette,
                        onClick = onOpenScanner
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.CameraAlt,
                        badgeColor = AppleColors.Blue,
                        title = "Screenshot",
                        trailingText = "Capture",
                        showChevron = false,
                        infoText = "Turant full-screen screenshot lekar Gallery me save karein.",
                        palette = applePalette,
                        onClick = {
                            onMinimize()
                            onTakeScreenshot()
                        }
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = if (uiState.isScreenRecording) Icons.Rounded.StopCircle else Icons.Rounded.Videocam,
                        badgeColor = if (uiState.isScreenRecording) AppleColors.Red else AppleColors.Purple,
                        title = "Screen Recording",
                        trailingText = if (uiState.isScreenRecording) "Stop REC" else "Start",
                        showChevron = false,
                        infoText = "HD screen recording start ya stop karein (banking apps par auto-blocked).",
                        palette = applePalette,
                        onClick = {
                            onMinimize()
                            onToggleScreenRecord()
                        }
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Tune,
                        badgeColor = AppleColors.Purple,
                        title = "Orb HUD Customizer",
                        trailingText = "${uiState.orbHudConfig.opacityPercent}%",
                        infoText = "Floating Orb ki transparency aur buttons customize karein.",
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
                        trailingText = if (uiState.customInstructionsEnabled) "$activeRulesCount rules" else "Paused",
                        infoText = "Apne personal rules aur Hansi-Majak (Humor) mode manage karein.",
                        palette = applePalette,
                        onClick = onOpenInstructions
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.MenuBook,
                        badgeColor = AppleColors.Green,
                        title = "Operating Manual",
                        infoText = "Full non-money device control playbook (banking/payment sites excluded).",
                        palette = applePalette,
                        showChevron = false,
                        trailingContent = {
                            CompactSwitch(
                                checked = uiState.operatingManualEnabled,
                                onCheckedChange = onToggleOperatingManual
                            )
                        },
                        onClick = onOpenOperatingManual
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Apps,
                        badgeColor = AppleColors.Teal,
                        iconTint = Color(0xFF001C24),
                        title = "Personal Linked Apps",
                        trailingText = "${uiState.linkedApps.count { it.enabled }} linked",
                        infoText = "Apne personal apps link karein taaki Jarvis unhe khol sake aur jankari padh sake.",
                        palette = applePalette,
                        onClick = onOpenLinkedApps
                    )
                }

                // Category 4: SECURITY & SYSTEM
                AppleSectionHeader(title = "Security & System", palette = applePalette)
                AppleGroupedCard(palette = applePalette, modifier = Modifier.animateContentSize()) {
                    AppleGroupedRow(
                        icon = Icons.Rounded.Fingerprint,
                        badgeColor = if (uiState.appLockEnabled || uiState.voiceLockEnabled) AppleColors.Green else AppleColors.Red,
                        title = "Voice Lock, App Lock & Patterns",
                        infoText = "Fingerprint/PIN App Lock, Voice Lock, Noise Cancellation aur Learned Patterns.",
                        palette = applePalette,
                        onClick = onOpenVoiceSecurity
                    )
                    if (uiState.appLockEnabled) {
                        AppleInsetDivider(palette = applePalette)
                        AppleGroupedRow(
                            icon = Icons.Rounded.Lock,
                            badgeColor = AppleColors.Orange,
                            title = "Lock App Now",
                            showChevron = false,
                            palette = applePalette,
                            onClick = onLockNow
                        )
                    }
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Security,
                        badgeColor = if (!uiState.micPermissionGranted || !uiState.apiKeyConfigured) AppleColors.Orange else AppleColors.Green,
                        title = "Permissions & System Status",
                        subtitle = if (!uiState.micPermissionGranted || !uiState.apiKeyConfigured) "Action needed" else "Ready",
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
                        title = "Live Logs",
                        subtitle = "${uiState.logs.size} events",
                        palette = applePalette,
                        showChevron = false,
                        trailingContent = {
                            Icon(
                                imageVector = if (logsExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = applePalette.labelTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = { logsExpanded = !logsExpanded }
                    )
                    if (logsExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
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
                        trailingText = "v10.0.6",
                        infoText = "Gemini API key, model selection, female voice aur engine settings.",
                        palette = applePalette,
                        onClick = onOpenSettings
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.Info,
                        badgeColor = AppleColors.Blue,
                        title = "User Guide",
                        infoText = "Setup steps aur Hindi/English voice commands ki guide.",
                        palette = applePalette,
                        onClick = onOpenGuide
                    )
                    AppleInsetDivider(palette = applePalette)
                    AppleGroupedRow(
                        icon = Icons.Rounded.StopCircle,
                        badgeColor = AppleColors.Red,
                        title = "Emergency Stop",
                        infoText = "Screen Cast, Auto-Listen, Torch aur Voice ko turant band karne ka Kill Switch.",
                        palette = applePalette,
                        showChevron = false,
                        onClick = onKillSwitchClick
                    )
                }

                // Compact 5-Color Background Orb Legend Pill
                Surface(
                    color = GlassCardBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.8.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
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

                Spacer(modifier = Modifier.height(4.dp))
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
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(0.8.dp, borderColor),
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(iconBg)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconFg,
                    modifier = Modifier.size(13.5.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StarkTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 8.8.sp,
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
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(27.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(iconTint.copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.5.dp)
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
                        color = StarkTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    AppleInfoIconButton(
                        title = "Step-by-Step Task",
                        infoText = "Apna goal likhein — Jarvis use chhote charano mein baant kar ek-ek karke poora karegi.",
                        tint = StarkNeonCyan
                    )
                }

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

