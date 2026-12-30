package com.jarvislite.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.ChatTurn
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
import com.jarvislite.app.ui.theme.LocalStarkHudTheme
import com.jarvislite.app.ui.theme.OutlineLight
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.PrimaryCobaltContainer
import com.jarvislite.app.ui.theme.StarkArcBlue
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkBgMid
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkSurface
import com.jarvislite.app.ui.theme.StarkSurfaceElevated
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary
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
    onToggleScreenCast: () -> Unit,
    onToggleTheme: () -> Unit,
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
    onDisableConfirmAllAndRun: () -> Unit,
    onDismissPendingAction: () -> Unit
) {
    val isStark = LocalStarkHudTheme.current
    var consoleExpanded by rememberSaveable { mutableStateOf(false) }

    val screenBg = if (isStark) StarkBgDeep else BackgroundLight
    val barBg = if (isStark) Color(0xFF040D1C) else SurfaceLight
    val barTitleColor = if (isStark) StarkNeonCyan else TextPrimary
    val barSubColor = if (isStark) StarkTextSecondary else TextSecondary

    val infiniteScan = rememberInfiniteTransition(label = "stark_scan_line")
    val scanY by infiniteScan.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_progress"
    )

    uiState.pendingConfirmation?.let { pending ->
        SensitiveActionDialog(
            pending = pending,
            onConfirm = onConfirmPendingAction,
            onDismiss = onDismissPendingAction,
            onDisableConfirmAll = onDisableConfirmAllAndRun
        )
    }

    Scaffold(
        containerColor = screenBg,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = barBg,
                        titleContentColor = barTitleColor
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Mini Mark-85 6-coil Arc-Reactor badge
                            Canvas(modifier = Modifier.size(28.dp)) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val outerR = size.minDimension * 0.45f
                                val coilR = size.minDimension * 0.36f
                                val coreR = size.minDimension * 0.22f
                                val cyan = if (isStark) StarkNeonCyan else JarvisCyan
                                val mid = if (isStark) StarkArcBlue else JarvisElectricBlue
                                drawCircle(
                                    color = cyan.copy(alpha = 0.20f),
                                    radius = outerR,
                                    center = center
                                )
                                val coilRect = Offset(center.x - coilR, center.y - coilR)
                                val coilSize = Size(coilR * 2f, coilR * 2f)
                                for (k in 0 until 6) {
                                    drawArc(
                                        color = mid.copy(alpha = if (isStark) 0.9f else 0.7f),
                                        startAngle = k * 60f + 8f,
                                        sweepAngle = 44f,
                                        useCenter = false,
                                        topLeft = coilRect,
                                        size = coilSize,
                                        style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Butt)
                                    )
                                }
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color.White, cyan, mid, JarvisDeepCore),
                                        center = Offset(center.x - coreR * 0.25f, center.y - coreR * 0.25f),
                                        radius = coreR * 1.4f
                                    ),
                                    radius = coreR,
                                    center = center
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "J.A.R.V.I.S",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.4.sp,
                                    maxLines = 1,
                                    color = barTitleColor
                                )
                                Text(
                                    text = if (uiState.screenCastEnabled) "MARK-85 · VISION HUD" else "MARK-85 · AI HUD",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.9.sp,
                                    maxLines = 1,
                                    color = if (uiState.screenCastEnabled && isStark) StarkNeonCyan else barSubColor
                                )
                            }
                        }
                    },
                    actions = {
                        val orbActiveBg = if (isStark) Color(0xFF062925) else StatusActiveGreenBg
                        val orbIdleBg = if (isStark) StarkSurfaceElevated else PrimaryCobaltContainer
                        val orbActiveFg = if (isStark) StarkEmerald else StatusActiveGreen
                        val orbIdleFg = if (isStark) StarkNeonCyan else PrimaryCobalt
                        Surface(
                            color = if (uiState.isOverlayRunning) orbActiveBg else orbIdleBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                (if (uiState.isOverlayRunning) orbActiveFg else orbIdleFg).copy(alpha = if (isStark) 0.55f else 0.25f)
                            ),
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .clickable { onToggleOverlay() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BubbleChart,
                                    contentDescription = "Toggle Floating Orb",
                                    tint = if (uiState.isOverlayRunning) orbActiveFg else orbIdleFg,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (uiState.isOverlayRunning) "Orb ON" else "Orb",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (uiState.isOverlayRunning) orbActiveFg else orbIdleFg
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isStark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (isStark) "Switch to Clean Light theme" else "Switch to Stark HUD dark theme",
                                tint = if (isStark) StarkMarkGold else PrimaryCobalt,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenGuide,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Open User Guide",
                                tint = if (isStark) StarkNeonCyan else PrimaryCobalt,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Open Settings",
                                tint = if (isStark) StarkTextPrimary else TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                )
                if (isStark) {
                    HorizontalDivider(color = StarkBorderCyan.copy(alpha = 0.7f), thickness = 1.dp)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Subtle animated Iron Man tactical blueprint grid & scan-line behind HUD
            if (isStark) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 32.dp.toPx()
                    val gridColor = StarkNeonCyan.copy(alpha = 0.045f)
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                    val lineY = scanY * size.height
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                StarkNeonCyan.copy(alpha = 0.075f),
                                Color.Transparent
                            ),
                            startY = lineY - 26.dp.toPx(),
                            endY = lineY + 26.dp.toPx()
                        ),
                        topLeft = Offset(0f, (lineY - 26.dp.toPx()).coerceAtLeast(0f)),
                        size = Size(size.width, 52.dp.toPx())
                    )
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 13.dp, vertical = 10.dp),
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

                    // Sleek 1-row Stark Live Screen Cast · Vision toggle card
                    val castActive = uiState.screenCastEnabled
                    val castAccent = when {
                        castActive && uiState.sensitiveAppActive -> if (isStark) StarkMarkGold else StatusWarningAmber
                        castActive -> if (isStark) StarkNeonCyan else PrimaryCobalt
                        else -> if (isStark) StarkTextSecondary else TextSecondary
                    }
                    val castBg = when {
                        castActive && isStark -> Color(0xFF042133)
                        castActive -> PrimaryCobaltContainer.copy(alpha = 0.65f)
                        isStark -> StarkSurface
                        else -> SurfaceLight
                    }
                    Surface(
                        color = castBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (castActive) castAccent.copy(alpha = if (isStark) 0.78f else 0.45f)
                            else if (isStark) StarkBorderCyan
                            else OutlineLight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleScreenCast() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = castAccent.copy(alpha = 0.16f),
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (castActive) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                                        contentDescription = null,
                                        tint = castAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "LIVE SCREEN CAST · VISION",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    color = if (castActive) castAccent else if (isStark) StarkTextPrimary else TextPrimary
                                )
                                Text(
                                    text = when {
                                        castActive && uiState.sensitiveAppActive -> "Paused on banking/UPI app for safety"
                                        castActive && uiState.lastScreenElementCount > 0 ->
                                            "Active · ${uiState.lastScreenElementCount} targets mapped · Tap Orb over any app"
                                        castActive -> "Active — open any app & tap Floating Orb to see and tap"
                                        !uiState.accessibilityServiceConnected -> "Tap to enable Accessibility for full screen control"
                                        else -> "Let J.A.R.V.I.S see, tap, type & swipe your whole screen"
                                    },
                                    fontSize = 11.sp,
                                    color = if (isStark) StarkTextSecondary else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = if (castActive) castAccent else if (isStark) StarkSurfaceElevated else SurfaceVariantLight,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (castActive) castAccent else if (isStark) StarkBorderCyan else OutlineLight
                                )
                            ) {
                                Text(
                                    text = if (castActive) "ON" else "OFF",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (castActive) (if (isStark) StarkBgDeep else Color.White) else castAccent,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (!uiState.apiKeyConfigured) {
                        val warnBg = if (isStark) Color(0xFF2D1E06) else StatusWarningAmberBg
                        val warnFg = if (isStark) StarkMarkGold else StatusWarningAmber
                        Surface(
                            color = warnBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, warnFg.copy(alpha = if (isStark) 0.5f else 0.3f)),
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
                                    tint = warnFg,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Add Gemini key in Settings to unlock Direct Audio & J.A.R.V.I.S neural core.",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = warnFg
                                )
                            }
                        }
                    }

                    if (uiState.suggestSystemVoicePopup) {
                        val infoBg = if (isStark) Color(0xFF042638) else PrimaryCobaltContainer
                        val infoFg = if (isStark) StarkNeonCyan else PrimaryCobalt
                        Surface(
                            color = infoBg,
                            shape = RoundedCornerShape(10.dp),
                            border = if (isStark) BorderStroke(1.dp, StarkBorderCyan) else null,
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
                                    tint = infoFg,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Voice engine error — tap here for Google Mic popup (or check Guide).",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = infoFg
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
                        modelName = uiState.modelName,
                        batteryPercent = uiState.batteryPercent,
                        isCharging = uiState.isCharging,
                        savedNotesCount = uiState.savedNotesCount,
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
                        QuickChip(
                            if (uiState.screenCastEnabled) "Cast ON" else "Cast OFF",
                            if (uiState.screenCastEnabled) Icons.Rounded.CastConnected else Icons.Rounded.Cast
                        ) { onToggleScreenCast() }
                        QuickChip("Scan Screen", Icons.Rounded.TouchApp) { onRunQuickCommand("screen par kya dikh raha hai") }
                        QuickChip("Guide", Icons.Rounded.Info) { onOpenGuide() }
                        QuickChip("Selfie", Icons.Rounded.CameraAlt) { onRunQuickCommand("selfie lo") }
                        QuickChip("Torch", Icons.Rounded.FlashlightOn) { onRunQuickCommand("torch toggle") }
                        QuickChip("Next Song", Icons.Rounded.SkipNext) { onRunQuickCommand("next song") }
                        QuickChip("YouTube", Icons.Rounded.PlayCircle) { onRunQuickCommand("open youtube") }
                        QuickChip("5m Timer", Icons.Rounded.Timer) { onRunQuickCommand("5 minute timer") }
                        QuickChip("My Notes", Icons.Rounded.NoteAdd) { onRunQuickCommand("mere notes dikhao") }
                        QuickChip("Sys Status", Icons.Rounded.Memory) { onRunQuickCommand("system status") }
                        QuickChip("Maps", Icons.Rounded.Map) { onRunQuickCommand("directions to nearest petrol pump") }
                    }
                }

                // Bottom Command Dock + J.A.R.V.I.S Telemetry Console
                Surface(
                    color = if (isStark) Color(0xFF040D1C) else SurfaceLight,
                    border = if (isStark) BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.55f)) else null,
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
                                        text = "Command J.A.R.V.I.S (Hindi / Eng)...",
                                        fontSize = 13.sp,
                                        color = if (isStark) StarkTextSecondary else TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = if (isStark) StarkSurface else BackgroundLight,
                                    unfocusedContainerColor = if (isStark) StarkSurface else BackgroundLight,
                                    focusedBorderColor = if (isStark) StarkNeonCyan else PrimaryCobalt,
                                    unfocusedBorderColor = if (isStark) StarkBorderCyan else OutlineLight,
                                    focusedTextColor = if (isStark) StarkTextPrimary else TextPrimary,
                                    unfocusedTextColor = if (isStark) StarkTextPrimary else TextPrimary,
                                    cursorColor = if (isStark) StarkNeonCyan else PrimaryCobalt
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
                                    containerColor = if (isStark) StarkNeonCyan else PrimaryCobalt,
                                    contentColor = if (isStark) StarkBgDeep else Color.White,
                                    disabledContainerColor = if (isStark) StarkSurfaceElevated else OutlineLight.copy(alpha = 0.45f),
                                    disabledContentColor = if (isStark) StarkTextSecondary.copy(alpha = 0.5f) else TextSecondary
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
                                    containerColor = if (isStark) StarkCrimson else KillSwitchCrimson,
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
    val isStark = LocalStarkHudTheme.current
    var showHistory by rememberSaveable { mutableStateOf(false) }

    val cardBg = if (isStark) StarkSurface else SurfaceLight
    val cardBorder = if (isStark) StarkBorderCyan else JarvisHeroBorder.copy(alpha = 0.85f)
    val accent = if (isStark) StarkNeonCyan else PrimaryCobalt
    val primaryTxt = if (isStark) StarkTextPrimary else TextPrimary
    val secondaryTxt = if (isStark) StarkTextSecondary else TextSecondary
    val userBubbleBg = if (isStark) StarkSurfaceElevated else SurfaceVariantLight
    val replyBubbleBg = if (isStark) StarkBgMid else JarvisHeroTint
    val replyBubbleBorder = if (isStark) StarkBorderCyan else JarvisHeroBorder

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isStark) 4.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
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
                                    colors = if (isStark) listOf(StarkNeonCyan, StarkArcBlue)
                                    else listOf(JarvisCyan, JarvisElectricBlue)
                                )
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "J.A.R.V.I.S",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = accent
                    )
                    if (actionSummary.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = if (isStark) Color(0xFF042638) else PrimaryCobaltContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(6.dp),
                            border = if (isStark) BorderStroke(1.dp, StarkBorderCyan) else null
                        ) {
                            Text(
                                text = actionSummary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (chatHistory.size > 1) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showHistory = !showHistory }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${chatHistory.size}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryTxt
                            )
                            Icon(
                                imageVector = if (showHistory) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Toggle history",
                                tint = secondaryTxt,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (replyText.isNotBlank()) {
                        IconButton(
                            onClick = onReplay,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = "Replay reply",
                                tint = secondaryTxt,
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
                            tint = if (isMuted) (if (isStark) StarkCrimson else KillSwitchCrimson) else accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (userText.isBlank() && replyText.isBlank()) {
                Surface(
                    color = replyBubbleBg,
                    shape = RoundedCornerShape(12.dp),
                    border = if (isStark) BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.55f)) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Mark-85 neural core standing by, sir. Tap the Arc Reactor to speak, or tap Info (top right) for the User Guide & commands.",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = secondaryTxt,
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
                            color = userBubbleBg,
                            shape = RoundedCornerShape(
                                topStart = 14.dp,
                                topEnd = 4.dp,
                                bottomEnd = 14.dp,
                                bottomStart = 14.dp
                            ),
                            border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "YOU",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = secondaryTxt
                                )
                                Text(
                                    text = userText,
                                    fontSize = 12.5.sp,
                                    color = primaryTxt,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (replyText.isNotBlank()) {
                    Surface(
                        color = replyBubbleBg,
                        shape = RoundedCornerShape(
                            topStart = 4.dp,
                            topEnd = 14.dp,
                            bottomEnd = 14.dp,
                            bottomStart = 14.dp
                        ),
                        border = BorderStroke(1.dp, replyBubbleBorder),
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
                                            colors = if (isStark) listOf(StarkNeonCyan, StarkArcBlue)
                                            else listOf(JarvisCyan, JarvisElectricBlue)
                                        )
                                    )
                            )
                            Text(
                                text = replyText,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = primaryTxt,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (showHistory && chatHistory.size > 1) {
                HorizontalDivider(color = cardBorder.copy(alpha = 0.45f))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    chatHistory.dropLast(1).takeLast(4).reversed().forEach { turn ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${turn.userText} → ${turn.assistantReply}",
                                fontSize = 10.5.sp,
                                color = secondaryTxt,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = turn.timestamp,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                color = secondaryTxt.copy(alpha = 0.7f)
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
    val isStark = LocalStarkHudTheme.current
    val fg = if (isStark) StarkNeonCyan else PrimaryCobalt
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
        },
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = if (isStark) StarkBorderCyan else OutlineLight
        ),
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (isStark) StarkSurface else SurfaceLight,
            labelColor = if (isStark) StarkTextPrimary else TextPrimary,
            leadingIconContentColor = fg
        )
    )
}
