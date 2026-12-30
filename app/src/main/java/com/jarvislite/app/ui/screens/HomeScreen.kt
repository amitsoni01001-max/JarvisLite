package com.jarvislite.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hearing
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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
import com.jarvislite.app.ui.components.CoreStabilitySegmentedBar
import com.jarvislite.app.ui.components.DebugConsolePanel
import com.jarvislite.app.ui.components.EnergyOutputChartCanvas
import com.jarvislite.app.ui.components.HudCornerBracketBox
import com.jarvislite.app.ui.components.HudPowerIconCanvas
import com.jarvislite.app.ui.components.MiniDiagnosticsRadarCanvas
import com.jarvislite.app.ui.components.MiniStarkEmblemCanvas
import com.jarvislite.app.ui.components.MiniTriangleArcReactor
import com.jarvislite.app.ui.components.MiniUserRadarCanvas
import com.jarvislite.app.ui.components.MiniWaveformCanvas
import com.jarvislite.app.ui.components.SensitiveActionDialog
import com.jarvislite.app.ui.components.StarkGiantArcReactor
import com.jarvislite.app.ui.components.StatusBadgesRow
import com.jarvislite.app.ui.theme.LocalStarkHudTheme
import com.jarvislite.app.ui.theme.StarkArcBlue
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkBgMid
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkCoreWhite
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkGoldDeep
import com.jarvislite.app.ui.theme.StarkGoldMid
import com.jarvislite.app.ui.theme.StarkHudPanelBg
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkSurface
import com.jarvislite.app.ui.theme.StarkSurfaceElevated
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DeckTab(val label: String) {
    CONTROLS("CONTROLS"),
    CHAT("CHAT"),
    TELEMETRY("TELEMETRY")
}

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
    var deckOpen by rememberSaveable { mutableStateOf(false) }
    var activeDeckTab by rememberSaveable { mutableStateOf(DeckTab.CONTROLS) }
    var liveClock by remember { mutableStateOf(formatHudClock()) }

    LaunchedEffect(Unit) {
        while (true) {
            liveClock = formatHudClock()
            delay(1000L)
        }
    }

    val openDeckTo: (DeckTab) -> Unit = { tab ->
        activeDeckTab = tab
        deckOpen = true
    }

    BackHandler(enabled = deckOpen) {
        deckOpen = false
    }

    uiState.pendingConfirmation?.let { pending ->
        SensitiveActionDialog(
            pending = pending,
            onConfirm = onConfirmPendingAction,
            onDismiss = onDismissPendingAction,
            onDisableConfirmAll = onDisableConfirmAllAndRun
        )
    }

    val infiniteScan = rememberInfiniteTransition(label = "hud_bg_scan")
    val scanY by infiniteScan.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hud_scan_y"
    )
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) }

    val systemStatusLabel = when {
        uiState.sensitiveAppActive -> "SHIELD ACTIVE"
        !uiState.micPermissionGranted -> "MIC NEEDED"
        uiState.isListening && uiState.isHearingSpeech -> "HEARING VOICE"
        uiState.isListening -> "LISTENING"
        uiState.isProcessing -> "THINKING"
        uiState.screenCastEnabled -> "CAST LIVE"
        else -> "OPERATIONAL"
    }
    val systemStatusColor = when {
        uiState.sensitiveAppActive -> StarkCrimson
        !uiState.micPermissionGranted -> StarkMarkGold
        uiState.isListening -> StarkEmerald
        uiState.isProcessing -> StarkMarkGold
        else -> Color(0xFF6EF5FF)
    }
    val stabilityPercent = if (uiState.batteryPercent in 0..100) {
        uiState.batteryPercent.toFloat()
    } else {
        98.4f
    }
    val stabilityLabel = if (uiState.batteryPercent in 0..100) {
        "${uiState.batteryPercent}.0%"
    } else {
        "98.4%"
    }
    val energyGw = when {
        uiState.isHearingSpeech -> "5.4 GW"
        uiState.isProcessing -> "4.8 GW"
        uiState.isListening -> "4.2 GW"
        uiState.screenCastEnabled -> "3.9 GW"
        else -> "3.5 GW"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        StarkBgDeep,
                        Color(0xFF041122),
                        Color(0xFF051528),
                        StarkBgDeep
                    )
                )
            )
    ) {
        // Subtle technical cyan blueprint grid + sweeping scan line
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 34.dp.toPx()
            val gridCol = StarkNeonCyan.copy(alpha = 0.032f)
            var x = 0f
            while (x <= size.width) {
                drawLine(gridCol, Offset(x, 0f), Offset(x, size.height), 0.7f)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(gridCol, Offset(0f, y), Offset(size.width, y), 0.7f)
                y += step
            }
            val ly = scanY * size.height
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        StarkNeonCyan.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    startY = ly - 24.dp.toPx(),
                    endY = ly + 24.dp.toPx()
                ),
                topLeft = Offset(0f, (ly - 24.dp.toPx()).coerceAtLeast(0f)),
                size = Size(size.width, 48.dp.toPx())
            )
        }

        // MAIN FULL-SCREEN J.A.R.V.I.S. ARC REACTOR HUD
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // ROW 1 — Header: SYSTEM STATUS + J.A.R.V.I.S. Live Clock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { openDeckTo(DeckTab.CONTROLS) }
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SYSTEM STATUS: ",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = StarkNeonCyan,
                            maxLines = 1
                        )
                        Text(
                            text = systemStatusLabel,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            color = systemStatusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Dual-tone cyan + champagne gold status bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(StarkBorderCyan.copy(alpha = 0.35f))
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.56f)
                                .fillMaxHeight()
                                .background(StarkNeonCyan)
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.28f)
                                .fillMaxHeight()
                                .background(StarkMarkGold)
                        )
                        Spacer(modifier = Modifier.weight(0.16f))
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.clickable { onOpenSettings() }
                ) {
                    Text(
                        text = "J.A.R.V.I.S.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp,
                        color = Color(0xFF7AF4FF),
                        maxLines = 1
                    )
                    Text(
                        text = liveClock,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.8.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        color = StarkTextSecondary.copy(alpha = 0.90f),
                        maxLines = 1
                    )
                }
            }

            // ROW 2 — Top Twin HUD Modules + Center Power Spine
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(102.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Top-left module: Voice Link Radar + Spectrum Graph
                HudCornerBracketBox(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = { openDeckTo(DeckTab.CONTROLS) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "VOICE LINK",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = StarkNeonCyan
                            )
                            Text(
                                text = uiState.selectedLocale.tag,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 6.8.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StarkMarkGold
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            MiniUserRadarCanvas(
                                isListening = uiState.isListening,
                                voiceRmsLevel = uiState.voiceRmsLevel,
                                modifier = Modifier.size(60.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                MiniWaveformCanvas(
                                    voiceRmsLevel = uiState.voiceRmsLevel,
                                    isListening = uiState.isListening,
                                    accentColor = if (uiState.isListening) StarkEmerald else StarkNeonCyan,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(28.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    // Tiny circular audio gauge
                                    Canvas(modifier = Modifier.size(16.dp)) {
                                        drawCircle(
                                            color = StarkBorderCyan.copy(alpha = 0.5f),
                                            style = Stroke(width = 1.6.dp.toPx())
                                        )
                                        drawArc(
                                            color = if (uiState.isMuted) StarkCrimson else StarkMarkGold,
                                            startAngle = -90f,
                                            sweepAngle = if (uiState.isMuted) 60f else 240f,
                                            useCenter = false,
                                            style = Stroke(width = 1.8.dp.toPx())
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (uiState.micPermissionGranted) "MIC: OK" else "MIC: OFF",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 6.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (uiState.micPermissionGranted) StarkNeonCyan else StarkMarkGold,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (uiState.isMuted) "TTS: MUTE" else "TTS: ON",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 6.sp,
                                            color = StarkTextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Tiny cyan + gold micro-bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(StarkBorderCyan.copy(alpha = 0.30f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(0.42f)
                                    .fillMaxHeight()
                                    .background(StarkMarkGold)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(0.40f)
                                    .fillMaxHeight()
                                    .background(StarkNeonCyan)
                            )
                            Spacer(modifier = Modifier.weight(0.18f))
                        }
                    }
                }

                // Center dotted vertical spine + Emergency Stop Power Icon
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .fillMaxHeight()
                        .clickable { onKillSwitchClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawLine(
                            color = StarkNeonCyan.copy(alpha = 0.40f),
                            start = Offset(size.width * 0.5f, 4.dp.toPx()),
                            end = Offset(size.width * 0.5f, size.height - 4.dp.toPx()),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }
                    HudPowerIconCanvas(
                        isDanger = uiState.isListening || uiState.isProcessing || uiState.sensitiveAppActive,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Top-right module: Mini Triangular Vision Core (Tap toggles Live Screen Cast)
                HudCornerBracketBox(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    bracketColor = if (uiState.screenCastEnabled) StarkMarkGold else StarkNeonCyan,
                    onClick = onToggleScreenCast
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "VISION CORE",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = StarkNeonCyan
                            )
                            Text(
                                text = "V7.0",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 6.8.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkMarkGold
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            MiniTriangleArcReactor(
                                screenCastEnabled = uiState.screenCastEnabled,
                                overlayRunning = uiState.isOverlayRunning,
                                modifier = Modifier.size(62.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.5.dp)
                            ) {
                                MiniReadoutLine("CAST", if (uiState.screenCastEnabled) "LIVE" else "OFF", uiState.screenCastEnabled)
                                MiniReadoutLine("ORB", if (uiState.isOverlayRunning) "ON" else "OFF", uiState.isOverlayRunning)
                                MiniReadoutLine("AUTO", if (uiState.handsFreeMode) "ON" else "OFF", uiState.handsFreeMode)
                                MiniReadoutLine("AI", if (uiState.apiKeyConfigured) "OK" else "KEY?", uiState.apiKeyConfigured)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(StarkBorderCyan.copy(alpha = 0.30f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(if (uiState.screenCastEnabled) 0.78f else 0.35f)
                                    .fillMaxHeight()
                                    .background(if (uiState.screenCastEnabled) StarkNeonCyan else StarkGoldMid)
                            )
                            Spacer(modifier = Modifier.weight(if (uiState.screenCastEnabled) 0.22f else 0.65f))
                        }
                    }
                }
            }

            // ROW 3 — Centerpiece Giant 10-Layer Gold & Cyan Arc Reactor Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Top-left micro overlay: DIAGNOSTICS LOG (3 tiny live pipeline lines)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .width(122.dp)
                        .clickable { openDeckTo(DeckTab.TELEMETRY) }
                        .padding(start = 2.dp, top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "DIAGNOSTICS LOG",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = StarkNeonCyan
                        )
                        if (uiState.latestAssistantReply.isNotBlank()) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(StarkMarkGold)
                            )
                        }
                    }
                    TinyDiagLine("MIC", uiState.pipeline.recognizedSpeech.ifBlank { "STANDBY" })
                    TinyDiagLine("API", uiState.pipeline.apiStatus.ifBlank { "READY" })
                    TinyDiagLine("EXE", uiState.pipeline.executionResult.ifBlank { "IDLE" })
                }

                // Top-right micro overlay: mini spectrum + crosshair (tap opens Settings)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clickable { onOpenSettings() }
                        .padding(end = 2.dp, top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MiniWaveformCanvas(
                        voiceRmsLevel = uiState.voiceRmsLevel,
                        isListening = uiState.isListening || uiState.isProcessing,
                        accentColor = if (uiState.apiKeyConfigured) StarkNeonCyan else StarkMarkGold,
                        modifier = Modifier.size(width = 38.dp, height = 18.dp)
                    )
                    Canvas(modifier = Modifier.size(20.dp)) {
                        val c = Offset(size.width * 0.5f, size.height * 0.5f)
                        val r = size.minDimension * 0.42f
                        drawCircle(color = StarkNeonCyan.copy(alpha = 0.65f), radius = r, center = c, style = Stroke(1.dp.toPx()))
                        drawCircle(color = StarkMarkGold.copy(alpha = 0.85f), radius = r * 0.25f, center = c)
                        drawLine(StarkNeonCyan.copy(alpha = 0.6f), Offset(0f, c.y), Offset(size.width, c.y), 0.8.dp.toPx())
                        drawLine(StarkNeonCyan.copy(alpha = 0.6f), Offset(c.x, 0f), Offset(c.x, size.height), 0.8.dp.toPx())
                    }
                }

                // Giant Centerpiece Arc Reactor
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val reactorSize = minOf(maxWidth, maxHeight).coerceIn(170.dp, 315.dp)
                    StarkGiantArcReactor(
                        isListening = uiState.isListening,
                        isHearingSpeech = uiState.isHearingSpeech,
                        isProcessing = uiState.isProcessing,
                        micGranted = uiState.micPermissionGranted,
                        screenCastEnabled = uiState.screenCastEnabled,
                        sensitiveAppActive = uiState.sensitiveAppActive,
                        voiceRmsLevel = uiState.voiceRmsLevel,
                        onClick = {
                            if (!uiState.micPermissionGranted) {
                                onRequestMicPermission()
                            } else {
                                onToggleListening()
                            }
                        },
                        modifier = Modifier.size(reactorSize)
                    )
                }

                // Ephemeral compact voice pill ONLY while listening or thinking (idle stays pure!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.isListening || uiState.isProcessing,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    val activeBorder = if (uiState.isListening) StarkEmerald else StarkMarkGold
                    val activeText = when {
                        uiState.isListening && uiState.partialTranscript.isNotBlank() -> "\"${uiState.partialTranscript}\""
                        uiState.isListening && uiState.isHearingSpeech -> "Capturing voice command..."
                        uiState.isListening -> "Listening · Speak Hindi / Eng..."
                        else -> "Analyzing with J.A.R.V.I.S..."
                    }
                    Surface(
                        color = Color(0xDF030D1B),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, activeBorder.copy(alpha = 0.80f)),
                        modifier = Modifier.clickable { openDeckTo(DeckTab.CHAT) }
                    ) {
                        Text(
                            text = activeText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = activeBorder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                // Bottom-left corner: Mini Stark Delta Emblem (toggles Floating Background Orb!) + micro-bars
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .clickable { onToggleOverlay() }
                        .padding(start = 2.dp, bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    MiniStarkEmblemCanvas(
                        active = uiState.isOverlayRunning,
                        modifier = Modifier.size(30.dp)
                    )
                    MicroProgressBar(
                        fill = if (uiState.isOverlayRunning) 0.86f else 0.34f,
                        color = if (uiState.isOverlayRunning) StarkNeonCyan else StarkGoldMid,
                        modifier = Modifier.width(56.dp)
                    )
                    MicroProgressBar(
                        fill = if (uiState.screenCastEnabled) 0.78f else 0.45f,
                        color = StarkMarkGold,
                        modifier = Modifier.width(46.dp)
                    )
                    Text(
                        text = if (uiState.isOverlayRunning) "ORB LIVE" else "TAP ORB",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 6.2.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.isOverlayRunning) StarkNeonCyan else StarkTextSecondary
                    )
                }

                // Bottom-right corner: micro telemetry matrix (tap opens User Guide)
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .clickable { onOpenGuide() }
                        .padding(end = 2.dp, bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    TinyDiagLine("BAT", if (uiState.batteryPercent in 0..100) "${uiState.batteryPercent}%" else "--")
                    TinyDiagLine("CAST", if (uiState.screenCastEnabled) "LIVE" else "OFF")
                    TinyDiagLine("NOTE", "${uiState.savedNotesCount} SAVED")
                    Text(
                        text = "GUIDE ▸",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 6.2.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkMarkGold
                    )
                }
            }

            // ROW 4 — Bottom Two-Column Telemetry Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Left Telemetry Column (Stability Bar, Gold Energy Chart, Twin Mini Cards)
                Column(
                    modifier = Modifier
                        .weight(0.57f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ARC REACTOR CORE STABILITY: ",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.4.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkNeonCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stabilityLabel,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = StarkMarkGold,
                                maxLines = 1
                            )
                        }
                        CoreStabilitySegmentedBar(
                            percent = stabilityPercent,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ENERGY OUTPUT: ",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.4.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkNeonCyan
                            )
                            Text(
                                text = energyGw,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = StarkMarkGold
                            )
                        }
                        EnergyOutputChartCanvas(
                            voiceRmsLevel = uiState.voiceRmsLevel,
                            isListening = uiState.isListening,
                            isProcessing = uiState.isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        val integrity = when {
                            uiState.sensitiveAppActive -> "SHIELD" to StarkCrimson
                            !uiState.micPermissionGranted -> "MIC OFF" to StarkMarkGold
                            else -> "OPTIMAL" to StarkMarkGold
                        }
                        val flow = when {
                            uiState.isCharging -> "CHARGING" to StarkNeonCyan
                            uiState.screenCastEnabled -> "CASTING" to StarkNeonCyan
                            else -> "STABLE" to StarkMarkGold
                        }
                        StatusKeyValueLine("INTEGRITY", integrity.first, integrity.second)
                        StatusKeyValueLine("POWER FLOW", flow.first, flow.second)
                    }

                    // Bottom twin corner-bracketed cards
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        HudCornerBracketBox(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            bracketArm = 6.dp,
                            bracketStroke = 1.1.dp,
                            onClick = { openDeckTo(DeckTab.CONTROLS) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 5.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "SYSTEM MONITOR V.7.0",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 5.8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StarkNeonCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                MicroProgressBar(
                                    fill = if (uiState.accessibilityServiceConnected) 0.90f else 0.35f,
                                    color = StarkNeonCyan,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                MicroProgressBar(
                                    fill = if (uiState.isOverlayRunning) 0.80f else 0.30f,
                                    color = StarkMarkGold,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        HudCornerBracketBox(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            bracketArm = 6.dp,
                            bracketStroke = 1.1.dp,
                            onClick = onOpenSettings
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 5.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "POWER RESERVOIR: $stabilityLabel",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 5.8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StarkMarkGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "AI: ${if (uiState.apiKeyConfigured) "READY" else "ADD KEY"}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 5.8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StarkNeonCyan,
                                    maxLines = 1
                                )
                                Text(
                                    text = "A11Y: ${if (uiState.accessibilityServiceConnected) "ACTIVE" else "OFF"}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 5.5.sp,
                                    color = StarkTextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Right Telemetry Column (Diagnostics Radar + 4 Bottom Readout Lines)
                Column(
                    modifier = Modifier
                        .weight(0.43f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    HudCornerBracketBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(114.dp),
                        onClick = { openDeckTo(DeckTab.TELEMETRY) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "DIAGNOSTICS LOG",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = StarkNeonCyan
                            )
                            MiniDiagnosticsRadarCanvas(
                                micOk = uiState.micPermissionGranted,
                                a11yOk = uiState.accessibilityServiceConnected,
                                castOn = uiState.screenCastEnabled,
                                orbOn = uiState.isOverlayRunning,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(top = 2.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        StatusKeyValueLine(
                            "NETWORK SECURE",
                            if (uiState.sensitiveAppActive) "SHIELD" else "ACTIVE",
                            if (uiState.sensitiveAppActive) StarkCrimson else StarkMarkGold
                        )
                        Box(modifier = Modifier.clickable { onToggleScreenCast() }) {
                            StatusKeyValueLine(
                                "SCREEN CAST",
                                if (uiState.screenCastEnabled) "LIVE" else "OFF",
                                if (uiState.screenCastEnabled) StarkNeonCyan else StarkMarkGold
                            )
                        }
                        Box(modifier = Modifier.clickable { onOpenSettings() }) {
                            StatusKeyValueLine(
                                "LINK",
                                if (uiState.apiKeyConfigured) "ACTIVE" else "KEY?",
                                if (uiState.apiKeyConfigured) StarkMarkGold else StarkCrimson
                            )
                        }
                        StatusKeyValueLine(
                            "ENERGY CYCLES",
                            when {
                                uiState.isListening -> "LISTENING"
                                uiState.isProcessing -> "THINKING"
                                else -> "RUNNING"
                            },
                            StarkMarkGold
                        )
                    }
                }
            }

            // ROW 5 — Ultra-Minimal Bottom Drawer Trigger
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { openDeckTo(DeckTab.CONTROLS) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "▲ COMMAND DECK",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = StarkNeonCyan.copy(alpha = 0.65f)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(StarkNeonCyan, StarkMarkGold, StarkNeonCyan)
                            )
                        )
                )
            }
        }

        // ON-DEMAND MINIMIZED SLIDE-UP COMMAND DECK (Controls | Chat | Telemetry)
        AnimatedVisibility(
            visible = deckOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA601040A))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { deckOpen = false }
            )
        }

        AnimatedVisibility(
            visible = deckOpen,
            enter = slideInVertically(tween(240)) { it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            CommandDeckOverlay(
                uiState = uiState,
                isStark = isStark,
                activeTab = activeDeckTab,
                onSelectTab = { activeDeckTab = it },
                onClose = { deckOpen = false },
                onOpenSettings = {
                    deckOpen = false
                    onOpenSettings()
                },
                onOpenGuide = {
                    deckOpen = false
                    onOpenGuide()
                },
                onToggleOverlay = onToggleOverlay,
                onToggleScreenCast = onToggleScreenCast,
                onToggleTheme = onToggleTheme,
                onMicBadgeClick = onMicBadgeClick,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onRequestBatteryOptimization = onRequestBatteryOptimization,
                onRequestContactsPermission = onRequestContactsPermission,
                onOpenGoogleMicPopup = onOpenGoogleMicPopup,
                onLocaleSelected = onLocaleSelected,
                onToggleHandsFree = onToggleHandsFree,
                onToggleMute = onToggleMute,
                onReplayReply = onReplayReply,
                onTextInputChange = onTextInputChange,
                onSubmitText = onSubmitText,
                onRunQuickCommand = onRunQuickCommand,
                onKillSwitchClick = onKillSwitchClick,
                onClearLogs = onClearLogs
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommandDeckOverlay(
    uiState: AssistantUiState,
    isStark: Boolean,
    activeTab: DeckTab,
    onSelectTab: (DeckTab) -> Unit,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGuide: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleScreenCast: () -> Unit,
    onToggleTheme: () -> Unit,
    onMicBadgeClick: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onOpenGoogleMicPopup: () -> Unit,
    onLocaleSelected: (SpeechLocaleOption) -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onReplayReply: () -> Unit,
    onTextInputChange: (String) -> Unit,
    onSubmitText: () -> Unit,
    onRunQuickCommand: (String) -> Unit,
    onKillSwitchClick: () -> Unit,
    onClearLogs: () -> Unit
) {
    Surface(
        color = Color(0xF5030B18),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.72f)),
        shadowElevation = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.76f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Drawer handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.horizontalGradient(listOf(StarkNeonCyan, StarkMarkGold, StarkNeonCyan))
                    )
            )

            // Header: Title + quick action icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "COMMAND DECK",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                        color = StarkMarkGold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "V7.0",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkNeonCyan
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleOverlay, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.BubbleChart,
                            contentDescription = "Toggle Floating Orb",
                            tint = if (uiState.isOverlayRunning) StarkEmerald else StarkNeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onToggleTheme, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (isStark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Settings/Guide theme",
                            tint = StarkMarkGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onOpenGuide, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "User Guide",
                            tint = StarkNeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = StarkTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Minimize Command Deck",
                            tint = StarkTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Segmented Tabs: CONTROLS | CHAT | TELEMETRY
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StarkSurface)
                    .border(1.dp, StarkBorderCyan.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DeckTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (selected) Color(0xFF0A2A45) else Color.Transparent)
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) StarkNeonCyan.copy(alpha = 0.85f) else Color.Transparent,
                                shape = RoundedCornerShape(7.dp)
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 7.dp)
                    ) {
                        Text(
                            text = tab.label,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            color = if (selected) StarkNeonCyan else StarkTextSecondary
                        )
                    }
                }
            }

            // Tab Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                when (activeTab) {
                    DeckTab.CONTROLS -> {
                        if (!uiState.apiKeyConfigured) {
                            Surface(
                                color = Color(0xFF281D07),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StarkMarkGold.copy(alpha = 0.6f)),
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
                                        tint = StarkMarkGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Add Gemini key in Settings to unlock Direct Audio & Vision.",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = StarkMarkGold
                                    )
                                }
                            }
                        }

                        if (uiState.suggestSystemVoicePopup) {
                            Surface(
                                color = Color(0xFF042638),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StarkBorderCyan),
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
                                        tint = StarkNeonCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Voice engine error — tap for Google Mic popup.",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = StarkNeonCyan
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

                        // Live Screen Cast toggle card
                        val castActive = uiState.screenCastEnabled
                        val castAccent = when {
                            castActive && uiState.sensitiveAppActive -> StarkMarkGold
                            castActive -> StarkNeonCyan
                            else -> StarkTextSecondary
                        }
                        Surface(
                            color = if (castActive) Color(0xFF042236) else StarkSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (castActive) castAccent.copy(alpha = 0.85f) else StarkBorderCyan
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
                                        color = if (castActive) castAccent else StarkTextPrimary
                                    )
                                    Text(
                                        text = when {
                                            castActive && uiState.sensitiveAppActive -> "Paused on banking/UPI app for safety"
                                            castActive && uiState.lastScreenElementCount > 0 ->
                                                "Active · ${uiState.lastScreenElementCount} targets mapped"
                                            castActive -> "Active — open any app & tap Floating Orb"
                                            !uiState.accessibilityServiceConnected -> "Tap to enable Accessibility first"
                                            else -> "See, tap, type & swipe across your screen"
                                        },
                                        fontSize = 11.sp,
                                        color = StarkTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    color = if (castActive) StarkMarkGold else StarkSurfaceElevated,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (castActive) StarkMarkGold else StarkBorderCyan)
                                ) {
                                    Text(
                                        text = if (castActive) "ON" else "OFF",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (castActive) StarkBgDeep else StarkTextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Voice controls row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isHindi = uiState.selectedLocale == SpeechLocaleOption.HINGLISH
                            FilterChip(
                                selected = isHindi,
                                onClick = {
                                    onLocaleSelected(
                                        if (isHindi) SpeechLocaleOption.ENGLISH_IN else SpeechLocaleOption.HINGLISH
                                    )
                                },
                                label = { Text(if (isHindi) "hi-IN" else "en-IN", fontSize = 11.sp) },
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isHindi,
                                    borderColor = StarkBorderCyan,
                                    selectedBorderColor = StarkNeonCyan
                                ),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = StarkSurface,
                                    labelColor = StarkTextSecondary,
                                    selectedContainerColor = Color(0xFF042638),
                                    selectedLabelColor = StarkNeonCyan
                                )
                            )
                            FilterChip(
                                selected = uiState.handsFreeMode,
                                onClick = { onToggleHandsFree(!uiState.handsFreeMode) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Hearing,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = {
                                    Text(if (uiState.handsFreeMode) "Auto ON" else "Auto-Listen", fontSize = 11.sp)
                                },
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = uiState.handsFreeMode,
                                    borderColor = StarkBorderCyan,
                                    selectedBorderColor = StarkEmerald
                                ),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = StarkSurface,
                                    labelColor = StarkTextSecondary,
                                    iconColor = StarkTextSecondary,
                                    selectedContainerColor = Color(0xFF062925),
                                    selectedLabelColor = StarkEmerald,
                                    selectedLeadingIconColor = StarkEmerald
                                )
                            )
                            DeckChip("Google Mic", Icons.Rounded.RecordVoiceOver) { onOpenGoogleMicPopup() }
                            DeckChip(
                                if (uiState.isMuted) "Muted" else "Voice ON",
                                if (uiState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp
                            ) { onToggleMute() }
                            if (uiState.latestAssistantReply.isNotBlank()) {
                                DeckChip("Replay", Icons.Rounded.Replay) { onReplayReply() }
                            }
                        }

                        // Quick commands strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DeckChip("Scan Screen", Icons.Rounded.TouchApp) {
                                onRunQuickCommand("screen par kya dikh raha hai")
                                onClose()
                            }
                            DeckChip("Selfie", Icons.Rounded.CameraAlt) { onRunQuickCommand("selfie lo") }
                            DeckChip("Torch", Icons.Rounded.FlashlightOn) { onRunQuickCommand("torch toggle") }
                            DeckChip("Next Song", Icons.Rounded.SkipNext) { onRunQuickCommand("next song") }
                            DeckChip("YouTube", Icons.Rounded.PlayCircle) { onRunQuickCommand("open youtube") }
                            DeckChip("5m Timer", Icons.Rounded.Timer) { onRunQuickCommand("5 minute timer") }
                            DeckChip("My Notes", Icons.Rounded.NoteAdd) { onRunQuickCommand("mere notes dikhao") }
                            DeckChip("Sys Status", Icons.Rounded.Memory) { onRunQuickCommand("system status") }
                            DeckChip("Maps", Icons.Rounded.Map) { onRunQuickCommand("directions to nearest petrol pump") }
                        }
                    }

                    DeckTab.CHAT -> {
                        ConversationSummaryCard(
                            userText = uiState.latestUserText,
                            replyText = uiState.latestAssistantReply,
                            actionSummary = uiState.latestActionSummary,
                            chatHistory = uiState.chatHistory,
                            isMuted = uiState.isMuted,
                            onToggleMute = onToggleMute,
                            onReplay = onReplayReply
                        )
                    }

                    DeckTab.TELEMETRY -> {
                        DebugConsolePanel(
                            pipeline = uiState.pipeline,
                            logs = uiState.logs,
                            expanded = true,
                            onToggleExpanded = {},
                            onClearLogs = onClearLogs
                        )
                    }
                }
            }

            // Always-accessible Command Input + Send + Kill Switch at bottom of drawer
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
                            color = StarkTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = StarkSurface,
                        unfocusedContainerColor = StarkSurface,
                        focusedBorderColor = StarkNeonCyan,
                        unfocusedBorderColor = StarkBorderCyan,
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
                    shape = RoundedCornerShape(12.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = StarkNeonCyan,
                        contentColor = StarkBgDeep,
                        disabledContainerColor = StarkSurfaceElevated,
                        disabledContentColor = StarkTextSecondary.copy(alpha = 0.5f)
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
                        containerColor = StarkCrimson,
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
        }
    }
}

@Composable
private fun MiniReadoutLine(key: String, value: String, active: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = key,
            fontFamily = FontFamily.Monospace,
            fontSize = 6.2.sp,
            color = StarkTextSecondary,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 6.2.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) StarkMarkGold else StarkNeonCyan.copy(alpha = 0.65f),
            maxLines = 1
        )
    }
}

@Composable
private fun TinyDiagLine(key: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$key: ",
            fontFamily = FontFamily.Monospace,
            fontSize = 6.2.sp,
            fontWeight = FontWeight.Bold,
            color = StarkNeonCyan.copy(alpha = 0.78f),
            maxLines = 1
        )
        Text(
            text = value.take(18),
            fontFamily = FontFamily.Monospace,
            fontSize = 6.2.sp,
            color = StarkTextSecondary.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusKeyValueLine(label: String, value: String, valueColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$label: ",
            fontFamily = FontFamily.Monospace,
            fontSize = 7.4.sp,
            fontWeight = FontWeight.Bold,
            color = StarkNeonCyan,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 7.6.sp,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MicroProgressBar(
    fill: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(2.5.dp)
            .clip(RoundedCornerShape(1.dp))
            .background(StarkBorderCyan.copy(alpha = 0.30f))
    ) {
        val f = fill.coerceIn(0.05f, 1f)
        Box(
            modifier = Modifier
                .weight(f)
                .fillMaxHeight()
                .background(color)
        )
        if (f < 1f) {
            Spacer(modifier = Modifier.weight(1f - f))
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
    var showHistory by rememberSaveable { mutableStateOf(false) }

    Surface(
        color = StarkSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StarkBorderCyan),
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
                            .background(Brush.radialGradient(listOf(StarkCoreWhite, StarkNeonCyan, StarkArcBlue)))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "J.A.R.V.I.S.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = StarkMarkGold
                    )
                    if (actionSummary.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = Color(0xFF042638),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, StarkBorderCyan)
                        ) {
                            Text(
                                text = actionSummary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StarkNeonCyan,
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
                                color = StarkTextSecondary
                            )
                            Icon(
                                imageVector = if (showHistory) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Toggle history",
                                tint = StarkTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (replyText.isNotBlank()) {
                        IconButton(onClick = onReplay, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = "Replay reply",
                                tint = StarkTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(onClick = onToggleMute, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isMuted) "Unmute voice" else "Mute voice",
                            tint = if (isMuted) StarkCrimson else StarkNeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (userText.isBlank() && replyText.isBlank()) {
                Surface(
                    color = StarkBgMid,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "J.A.R.V.I.S. V7.0 standing by, sir. Tap the center Arc Reactor to speak, or type a command below.",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = StarkTextSecondary,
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
                            color = StarkSurfaceElevated,
                            shape = RoundedCornerShape(
                                topStart = 14.dp,
                                topEnd = 4.dp,
                                bottomEnd = 14.dp,
                                bottomStart = 14.dp
                            ),
                            border = BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.65f))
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
                                    color = StarkMarkGold
                                )
                                Text(
                                    text = userText,
                                    fontSize = 12.5.sp,
                                    color = StarkTextPrimary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (replyText.isNotBlank()) {
                    Surface(
                        color = StarkBgMid,
                        shape = RoundedCornerShape(
                            topStart = 4.dp,
                            topEnd = 14.dp,
                            bottomEnd = 14.dp,
                            bottomStart = 14.dp
                        ),
                        border = BorderStroke(1.dp, StarkBorderCyan),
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
                                    .background(Brush.verticalGradient(listOf(StarkNeonCyan, StarkMarkGold)))
                            )
                            Text(
                                text = replyText,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = StarkTextPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (showHistory && chatHistory.size > 1) {
                HorizontalDivider(color = StarkBorderCyan.copy(alpha = 0.45f))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    chatHistory.dropLast(1).takeLast(6).reversed().forEach { turn ->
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
                                color = StarkGoldMid.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckChip(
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
                fontWeight = FontWeight.Medium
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
            borderColor = StarkBorderCyan
        ),
        colors = AssistChipDefaults.assistChipColors(
            containerColor = StarkSurface,
            labelColor = StarkTextPrimary,
            leadingIconContentColor = StarkNeonCyan
        )
    )
}

private fun formatHudClock(): String {
    return SimpleDateFormat("HH:mm:ss | dd MMM yyyy", Locale.US)
        .format(Date())
        .uppercase(Locale.US)
}
