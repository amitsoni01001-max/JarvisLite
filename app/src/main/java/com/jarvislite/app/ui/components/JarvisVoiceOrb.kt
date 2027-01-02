package com.jarvislite.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.ui.theme.JarvisCyan
import com.jarvislite.app.ui.theme.JarvisDeepCore
import com.jarvislite.app.ui.theme.JarvisElectricBlue
import com.jarvislite.app.ui.theme.JarvisHeroBorder
import com.jarvislite.app.ui.theme.JarvisHeroTint
import com.jarvislite.app.ui.theme.JarvisIndigo
import com.jarvislite.app.ui.theme.LocalStarkHudTheme
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.PrimaryCobaltContainer
import com.jarvislite.app.ui.theme.StarkArcBlue
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkBgMid
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkSurfaceElevated
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.StatusWarningAmberBg
import com.jarvislite.app.ui.theme.TextPrimary
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisVoiceOrb(
    isListening: Boolean,
    isHearingSpeech: Boolean,
    isProcessing: Boolean,
    micGranted: Boolean,
    voiceRmsLevel: Float,
    partialTranscript: String,
    activeEngineLabel: String,
    selectedLocale: SpeechLocaleOption,
    handsFreeMode: Boolean,
    modelName: String = "",
    batteryPercent: Int = -1,
    isCharging: Boolean = false,
    savedNotesCount: Int = 0,
    onLocaleSelected: (SpeechLocaleOption) -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onToggleListening: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenGoogleMicPopup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isStark = LocalStarkHudTheme.current
    val haptics = LocalHapticFeedback.current
    val infinite = rememberInfiniteTransition(label = "jarvis_arc_reactor")

    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    isHearingSpeech -> 1800
                    isListening -> 2600
                    isProcessing -> 2100
                    else -> 8500
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )
    val eqPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_eq_phase"
    )
    val idleBreath by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )
    val rmsAnim by animateFloatAsState(
        targetValue = if (isListening) voiceRmsLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "orb_rms"
    )

    val targetCoreDeep = when {
        !micGranted -> Color(0xFF475569)
        isListening -> Color(0xFF064E3B)
        isProcessing -> Color(0xFF78350F)
        isStark -> Color(0xFF0A2E52)
        else -> JarvisDeepCore
    }
    val targetCoreMid = when {
        !micGranted -> Color(0xFF64748B)
        isListening -> if (isStark) StarkEmerald else StatusActiveGreen
        isProcessing -> if (isStark) StarkMarkGold else StatusWarningAmber
        isStark -> Color(0xFF0284C7)
        else -> JarvisElectricBlue
    }
    val targetAccent = when {
        !micGranted -> Color(0xFF94A3B8)
        isHearingSpeech -> Color(0xFF6EE7B7)
        isListening -> Color(0xFF34D399)
        isProcessing -> Color(0xFFFBBF24)
        isStark -> StarkNeonCyan
        else -> JarvisCyan
    }
    val targetSecondary = when {
        !micGranted -> Color(0xFFCBD5E1)
        isListening -> Color(0xFF10B981)
        isProcessing -> Color(0xFFF59E0B)
        isStark -> StarkArcBlue
        else -> JarvisIndigo
    }

    val coreDeep by animateColorAsState(targetCoreDeep, tween(320), label = "core_deep")
    val coreMid by animateColorAsState(targetCoreMid, tween(320), label = "core_mid")
    val accent by animateColorAsState(targetAccent, tween(280), label = "core_accent")
    val secondary by animateColorAsState(targetSecondary, tween(320), label = "core_secondary")

    val heroBorderColor = when {
        isListening -> (if (isStark) StarkEmerald else StatusActiveGreen).copy(alpha = if (isStark) 0.72f else 0.45f)
        isProcessing -> (if (isStark) StarkMarkGold else StatusWarningAmber).copy(alpha = if (isStark) 0.72f else 0.45f)
        isStark -> StarkBorderCyan
        else -> JarvisHeroBorder
    }
    val bracketColor = when {
        isListening -> if (isStark) StarkEmerald else StatusActiveGreen
        isProcessing -> if (isStark) StarkMarkGold else StatusWarningAmber
        isStark -> StarkNeonCyan
        else -> PrimaryCobalt.copy(alpha = 0.55f)
    }

    val statusPillLabel = when {
        !micGranted -> "MIC NEEDED"
        isListening && isHearingSpeech -> "HEARING VOICE"
        isListening -> "LISTENING"
        isProcessing -> "THINKING"
        handsFreeMode -> "AUTO-LISTEN"
        else -> "ONLINE · READY"
    }
    val statusPillBg = when {
        !micGranted -> if (isStark) StarkSurfaceElevated else Color(0xFFF1F5F9)
        isListening -> if (isStark) Color(0xFF062925) else StatusActiveGreenBg
        isProcessing -> if (isStark) Color(0xFF2D1E06) else StatusWarningAmberBg
        handsFreeMode -> if (isStark) Color(0xFF042638) else Color(0xFFECFEFF)
        else -> if (isStark) Color(0xFF052236) else PrimaryCobaltContainer.copy(alpha = 0.72f)
    }
    val statusPillFg = when {
        !micGranted -> if (isStark) StarkTextSecondary else Color(0xFF475569)
        isListening -> if (isStark) StarkEmerald else StatusActiveGreen
        isProcessing -> if (isStark) StarkMarkGold else StatusWarningAmber
        handsFreeMode -> if (isStark) StarkNeonCyan else Color(0xFF0E7490)
        else -> if (isStark) StarkNeonCyan else PrimaryCobalt
    }

    val captionText = when {
        !micGranted -> "Tap Arc Reactor to grant microphone permission"
        isListening && isHearingSpeech && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
        isListening && isHearingSpeech -> "Capturing your command..."
        isListening && partialTranscript.isNotBlank() -> partialTranscript
        isListening -> "Speak Hindi, Hinglish, or English..."
        isProcessing -> "Analyzing with J.A.R.V.I.S neural core..."
        handsFreeMode -> "$activeEngineLabel · Hands-Free ON"
        else -> "$activeEngineLabel · Tap core to engage"
    }

    val shortModel = remember(modelName) {
        modelName
            .removePrefix("gemini-")
            .replace("flash-lite", "FL")
            .replace("flash", "F")
            .uppercase()
            .take(10)
    }

    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, heroBorderColor),
        shadowElevation = if (isStark) 8.dp else 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = if (isStark) {
                            listOf(StarkBgMid, StarkBgDeep)
                        } else {
                            listOf(Color.White, JarvisHeroTint)
                        }
                    )
                )
        ) {
            // Iron Man corner targeting brackets (┌ ┐ └ ┘)
            Canvas(modifier = Modifier.matchParentSize()) {
                val inset = 8.dp.toPx()
                val arm = 14.dp.toPx()
                val strokeW = (if (isStark) 2.dp else 1.5.dp).toPx()
                val bColor = bracketColor.copy(alpha = if (isStark) 0.85f else 0.55f)
                // Top-left
                drawLine(bColor, Offset(inset, inset), Offset(inset + arm, inset), strokeW, StrokeCap.Round)
                drawLine(bColor, Offset(inset, inset), Offset(inset, inset + arm), strokeW, StrokeCap.Round)
                // Top-right
                drawLine(bColor, Offset(size.width - inset, inset), Offset(size.width - inset - arm, inset), strokeW, StrokeCap.Round)
                drawLine(bColor, Offset(size.width - inset, inset), Offset(size.width - inset, inset + arm), strokeW, StrokeCap.Round)
                // Bottom-left
                drawLine(bColor, Offset(inset, size.height - inset), Offset(inset + arm, size.height - inset), strokeW, StrokeCap.Round)
                drawLine(bColor, Offset(inset, size.height - inset), Offset(inset, size.height - inset - arm), strokeW, StrokeCap.Round)
                // Bottom-right
                drawLine(bColor, Offset(size.width - inset, size.height - inset), Offset(size.width - inset - arm, size.height - inset), strokeW, StrokeCap.Round)
                drawLine(bColor, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - arm), strokeW, StrokeCap.Round)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Micro-telemetry header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mr.Amit · ARC CORE",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = if (isStark) StarkNeonCyan.copy(alpha = 0.8f) else PrimaryCobalt.copy(alpha = 0.78f)
                    )
                    val telemetryRight = buildString {
                        if (shortModel.isNotBlank()) append(shortModel)
                        if (batteryPercent in 0..100) {
                            if (isNotEmpty()) append(" · ")
                            append("BAT $batteryPercent%")
                            if (isCharging) append("+")
                        }
                        if (savedNotesCount > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("${savedNotesCount}N")
                        }
                    }
                    if (telemetryRight.isNotEmpty()) {
                        Text(
                            text = telemetryRight,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            color = if (isStark) StarkTextSecondary else PrimaryCobalt.copy(alpha = 0.68f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // 172dp Iron Man Mark-85 Arc-Reactor Holographic Core
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(172.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (!micGranted) {
                                onRequestMicPermission()
                            } else {
                                onToggleListening()
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val minDim = size.minDimension
                        val coreR = minDim * 0.228f
                        val eqBaseR = minDim * 0.278f
                        val coilR = minDim * 0.356f
                        val dashedR = minDim * 0.398f
                        val plasmaR = minDim * 0.432f
                        val tickR = minDim * 0.468f

                        // Multi-stop pulsing ambient plasma halo
                        val haloR = minDim * (0.495f + rmsAnim * 0.05f) * idleBreath.coerceAtMost(1.03f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (isStark) (if (isListening) 0.42f else 0.28f) else (if (isListening) 0.30f else 0.18f)),
                                    secondary.copy(alpha = if (isStark) 0.14f else 0.08f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = haloR
                            ),
                            radius = haloR,
                            center = center
                        )

                        // 72-tick rotating holographic compass dial with 4 elongated cardinal crosshairs
                        rotate(degrees = spinAngle * 0.24f, pivot = center) {
                            for (i in 0 until 72) {
                                val rad = Math.toRadians((i * 5).toDouble())
                                val isCardinal = i % 18 == 0
                                val isMajor = i % 6 == 0
                                val len = when {
                                    isCardinal -> 8.5.dp.toPx()
                                    isMajor -> 4.5.dp.toPx()
                                    else -> 2.2.dp.toPx()
                                }
                                val inner = tickR - len * 0.5f
                                val outer = tickR + len * 0.5f
                                val sx = center.x + (cos(rad) * inner).toFloat()
                                val sy = center.y + (sin(rad) * inner).toFloat()
                                val ex = center.x + (cos(rad) * outer).toFloat()
                                val ey = center.y + (sin(rad) * outer).toFloat()
                                drawLine(
                                    color = when {
                                        isCardinal -> accent.copy(alpha = 0.95f)
                                        isMajor -> secondary.copy(alpha = if (isStark) 0.65f else 0.45f)
                                        else -> coreMid.copy(alpha = if (isStark) 0.30f else 0.18f)
                                    },
                                    start = Offset(sx, sy),
                                    end = Offset(ex, ey),
                                    strokeWidth = if (isCardinal) 2.2.dp.toPx() else if (isMajor) 1.3.dp.toPx() else 0.9.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        // Outer SweepGradient plasma comet arcs
                        val plasmaTopLeft = Offset(center.x - plasmaR, center.y - plasmaR)
                        val plasmaSize = Size(plasmaR * 2f, plasmaR * 2f)
                        val plasmaBrush = Brush.sweepGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.08f),
                                accent,
                                secondary,
                                accent.copy(alpha = 0.25f),
                                accent.copy(alpha = 0.08f)
                            ),
                            center = center
                        )
                        rotate(degrees = spinAngle, pivot = center) {
                            drawArc(
                                brush = plasmaBrush,
                                startAngle = 0f,
                                sweepAngle = 150f,
                                useCenter = false,
                                topLeft = plasmaTopLeft,
                                size = plasmaSize,
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = accent.copy(alpha = if (isListening || isProcessing) 0.9f else 0.58f),
                                startAngle = 195f,
                                sweepAngle = 90f,
                                useCenter = false,
                                topLeft = plasmaTopLeft,
                                size = plasmaSize,
                                style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        // Counter-rotating dashed inner targeting ring
                        rotate(degrees = -spinAngle * 0.65f, pivot = center) {
                            drawCircle(
                                color = accent.copy(alpha = if (isStark) 0.45f else 0.30f),
                                radius = dashedR,
                                center = center,
                                style = Stroke(
                                    width = 1.3.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                            )
                        }

                        // 6 Mechanical Iron Man Arc-Reactor coil blocks (counter-rotating)
                        val coilTopLeft = Offset(center.x - coilR, center.y - coilR)
                        val coilSize = Size(coilR * 2f, coilR * 2f)
                        rotate(degrees = -spinAngle * 0.38f, pivot = center) {
                            for (c in 0 until 6) {
                                val startDeg = c * 60f + 7f
                                // Dark metallic coil casing
                                drawArc(
                                    color = if (isStark) Color(0xFF0A1F38) else coreDeep.copy(alpha = 0.24f),
                                    startAngle = startDeg,
                                    sweepAngle = 46f,
                                    useCenter = false,
                                    topLeft = coilTopLeft,
                                    size = coilSize,
                                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Butt)
                                )
                                // Glowing energy coil segment inside casing
                                drawArc(
                                    color = accent.copy(alpha = if (isListening || isProcessing) 0.92f else 0.66f),
                                    startAngle = startDeg + 4f,
                                    sweepAngle = 38f,
                                    useCenter = false,
                                    topLeft = coilTopLeft,
                                    size = coilSize,
                                    style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Butt)
                                )
                            }
                        }

                        // 32-bar 360-degree RMS-reactive equalizer ring
                        val barCount = 32
                        for (i in 0 until barCount) {
                            val angleDeg = i * (360f / barCount)
                            val rad = Math.toRadians(angleDeg.toDouble())
                            val wave = (sin(eqPhase + i * 0.55f) * 0.5f + 0.5f)
                            val barLen = when {
                                isHearingSpeech -> (3.8f + rmsAnim * 12f + wave * 4.5f).dp.toPx()
                                isListening -> (3.2f + rmsAnim * 8.5f + wave * 3f).dp.toPx()
                                isProcessing -> (2.5f + wave * 4.2f).dp.toPx()
                                else -> (2.0f + wave * 1.8f).dp.toPx()
                            }
                            val sx = center.x + (cos(rad) * eqBaseR).toFloat()
                            val sy = center.y + (sin(rad) * eqBaseR).toFloat()
                            val ex = center.x + (cos(rad) * (eqBaseR + barLen)).toFloat()
                            val ey = center.y + (sin(rad) * (eqBaseR + barLen)).toFloat()
                            drawLine(
                                color = if (isListening) accent.copy(alpha = 0.9f) else secondary.copy(alpha = if (isStark) 0.52f else 0.36f),
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = 2.0.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // Luminous Palladium Glass Core Sphere
                        val scaledCoreR = coreR * (1f + rmsAnim * 0.085f) * if (isListening) 1.03f else 1f
                        drawCircle(
                            color = accent.copy(alpha = if (isStark) 0.25f else 0.16f),
                            radius = scaledCoreR + 5.dp.toPx(),
                            center = center
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.96f),
                                    accent,
                                    coreMid,
                                    coreDeep
                                ),
                                center = Offset(
                                    center.x - scaledCoreR * 0.22f,
                                    center.y - scaledCoreR * 0.26f
                                ),
                                radius = scaledCoreR * 1.48f
                            ),
                            radius = scaledCoreR,
                            center = center
                        )

                        // Subtle geometric Mark-85 hexagon & inverted triangle reactor frame
                        val hexR = scaledCoreR * 0.80f
                        val hexPath = Path()
                        for (i in 0 until 6) {
                            val rad = Math.toRadians((i * 60 - 90).toDouble())
                            val px = center.x + (cos(rad) * hexR).toFloat()
                            val py = center.y + (sin(rad) * hexR).toFloat()
                            if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                        }
                        hexPath.close()
                        drawPath(
                            path = hexPath,
                            color = Color.White.copy(alpha = 0.34f),
                            style = Stroke(width = 1.2.dp.toPx())
                        )

                        val triR = scaledCoreR * 0.68f
                        val triPath = Path()
                        for (i in 0 until 3) {
                            val rad = Math.toRadians((i * 120 + 90).toDouble())
                            val px = center.x + (cos(rad) * triR).toFloat()
                            val py = center.y + (sin(rad) * triR).toFloat()
                            if (i == 0) triPath.moveTo(px, py) else triPath.lineTo(px, py)
                        }
                        triPath.close()
                        drawPath(
                            path = triPath,
                            color = Color.White.copy(alpha = 0.40f),
                            style = Stroke(width = 1.3.dp.toPx())
                        )

                        // Crisp inner rim highlight + top-left specular glass sheen
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = scaledCoreR - 1.dp.toPx(),
                            center = center,
                            style = Stroke(width = 1.3.dp.toPx())
                        )
                        val sheenR = scaledCoreR * 0.72f
                        drawArc(
                            color = Color.White.copy(alpha = 0.52f),
                            startAngle = 205f,
                            sweepAngle = 72f,
                            useCenter = false,
                            topLeft = Offset(center.x - sheenR, center.y - sheenR),
                            size = Size(sheenR * 2f, sheenR * 2f),
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Center Icon / Spinner
                    if (isProcessing && !isListening) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(30.dp)
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                !micGranted -> Icons.Rounded.MicOff
                                isListening -> Icons.Rounded.GraphicEq
                                else -> Icons.Rounded.Mic
                            },
                            contentDescription = if (isListening) "Stop listening" else "Tap to talk",
                            tint = Color.White,
                            modifier = Modifier.size((32f + rmsAnim * 5f).dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                // Glowing Status Pill Badge
                Surface(
                    color = statusPillBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, statusPillFg.copy(alpha = if (isStark) 0.55f else 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusPillFg.copy(alpha = if (isListening || isProcessing) 1f else 0.85f))
                        )
                        Text(
                            text = statusPillLabel,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp,
                            color = statusPillFg
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                // Live transcript / engine caption
                Text(
                    text = captionText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        isListening -> if (isStark) StarkEmerald else StatusActiveGreen
                        isStark -> StarkTextPrimary.copy(alpha = 0.85f)
                        else -> TextPrimary.copy(alpha = 0.78f)
                    },
                    fontWeight = if (isListening && isHearingSpeech) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(9.dp))

                // Tactile Stark Controls Row: Locale | Auto-Listen | Google Mic
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isHindi = selectedLocale == SpeechLocaleOption.HINGLISH
                    val chipIdleBorder = if (isStark) StarkBorderCyan else JarvisHeroBorder
                    val chipIdleLabel = if (isStark) StarkTextSecondary else PrimaryCobalt
                    FilterChip(
                        selected = isHindi,
                        onClick = {
                            onLocaleSelected(
                                if (isHindi) SpeechLocaleOption.ENGLISH_IN else SpeechLocaleOption.HINGLISH
                            )
                        },
                        label = {
                            Text(
                                text = if (isHindi) "hi-IN" else "en-IN",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isHindi,
                            borderColor = chipIdleBorder,
                            selectedBorderColor = if (isStark) StarkNeonCyan.copy(alpha = 0.7f) else PrimaryCobalt.copy(alpha = 0.4f)
                        ),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = if (isStark) StarkBgMid else Color.Transparent,
                            labelColor = chipIdleLabel,
                            selectedContainerColor = if (isStark) Color(0xFF042638) else PrimaryCobaltContainer,
                            selectedLabelColor = if (isStark) StarkNeonCyan else PrimaryCobalt
                        )
                    )

                    FilterChip(
                        selected = handsFreeMode,
                        onClick = { onToggleHandsFree(!handsFreeMode) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Hearing,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (handsFreeMode) "Auto ON" else "Auto-Listen",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = handsFreeMode,
                            borderColor = chipIdleBorder,
                            selectedBorderColor = (if (isStark) StarkEmerald else StatusActiveGreen).copy(alpha = 0.65f)
                        ),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = if (isStark) StarkBgMid else Color.Transparent,
                            labelColor = chipIdleLabel,
                            iconColor = chipIdleLabel,
                            selectedContainerColor = if (isStark) Color(0xFF062925) else StatusActiveGreenBg,
                            selectedLabelColor = if (isStark) StarkEmerald else StatusActiveGreen,
                            selectedLeadingIconColor = if (isStark) StarkEmerald else StatusActiveGreen
                        )
                    )

                    Surface(
                        color = if (isStark) Color(0xFF042638) else PrimaryCobaltContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isStark) StarkNeonCyan.copy(alpha = 0.45f) else PrimaryCobalt.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.clickable { onOpenGoogleMicPopup() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = if (isStark) StarkNeonCyan else PrimaryCobalt,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Google Mic",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isStark) StarkNeonCyan else PrimaryCobalt
                            )
                        }
                    }
                }
            }
        }
    }
}
