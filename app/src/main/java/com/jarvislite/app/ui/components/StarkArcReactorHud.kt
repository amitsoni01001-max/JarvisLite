package com.jarvislite.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.model.JarvisVisualPhase
import com.jarvislite.app.model.computeLightningLateralOffset
import com.jarvislite.app.model.computeSafeArcEnergyPulse
import com.jarvislite.app.ui.theme.StarkArcBlue
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkCoreWhite
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkGoldDeep
import com.jarvislite.app.ui.theme.StarkGoldMid
import com.jarvislite.app.ui.theme.StarkHudPanelBg
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkMarkGoldGlow
import com.jarvislite.app.ui.theme.StarkNeonCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Translucent dark-navy HUD panel with glowing cyan hairline border and corner L-brackets.
 */
@Composable
fun HudCornerBracketBox(
    modifier: Modifier = Modifier,
    bracketColor: Color = StarkNeonCyan,
    borderColor: Color = StarkBorderCyan.copy(alpha = 0.38f),
    backgroundColor: Color = StarkHudPanelBg,
    bracketArm: Dp = 9.dp,
    bracketStroke: Dp = 1.4.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val clickModifier = if (onClick != null) {
        Modifier.clickable { onClick() }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(backgroundColor)
            .border(0.6.dp, borderColor, RoundedCornerShape(4.dp))
            .then(clickModifier)
    ) {
        content()
        Canvas(modifier = Modifier.matchParentSize()) {
            val arm = bracketArm.toPx()
            val sw = bracketStroke.toPx()
            val pad = sw * 0.5f
            val w = size.width
            val h = size.height
            val col = bracketColor.copy(alpha = 0.90f)
            // Top-left
            drawLine(col, Offset(pad, pad), Offset(pad + arm, pad), sw, StrokeCap.Square)
            drawLine(col, Offset(pad, pad), Offset(pad, pad + arm), sw, StrokeCap.Square)
            // Top-right
            drawLine(col, Offset(w - pad, pad), Offset(w - pad - arm, pad), sw, StrokeCap.Square)
            drawLine(col, Offset(w - pad, pad), Offset(w - pad, pad + arm), sw, StrokeCap.Square)
            // Bottom-left
            drawLine(col, Offset(pad, h - pad), Offset(pad + arm, h - pad), sw, StrokeCap.Square)
            drawLine(col, Offset(pad, h - pad), Offset(pad, h - pad - arm), sw, StrokeCap.Square)
            // Bottom-right
            drawLine(col, Offset(w - pad, h - pad), Offset(w - pad - arm, h - pad), sw, StrokeCap.Square)
            drawLine(col, Offset(w - pad, h - pad), Offset(w - pad, h - pad - arm), sw, StrokeCap.Square)
        }
    }
}

/**
 * Enhanced 3D Electric Arc Plasma HUD Reactor (v9.6).
 * Matches the user's reference photo with concentric precision circuit/tech rings,
 * 4 stepped diagonal caliper brackets, double-walled inner plasma containment ring,
 * 8 half-length crackling electric lightning bolts docked cleanly to the mid ring,
 * brushed Stark Gold coil plates, tilted 3D gyro halo, rotating liquid-plasma shimmer,
 * glass sphere specular depth, 36-bar voice equalizer, 4-point starburst lens flare,
 * 24 micro-sparks, and an outer Gemini Task Progress Halo Arc.
 */
@Composable
fun StarkGiantArcReactor(
    isListening: Boolean,
    isHearingSpeech: Boolean,
    isProcessing: Boolean,
    micGranted: Boolean,
    screenCastEnabled: Boolean,
    sensitiveAppActive: Boolean,
    voiceRmsLevel: Float,
    isSpeaking: Boolean = false,
    isStopped: Boolean = false,
    visualPhase: JarvisVisualPhase? = null,
    taskProgress: Float = 0f,
    isTaskActive: Boolean = false,
    paused: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedPhase = visualPhase ?: JarvisVisualPhase.resolve(
        sensitiveAppActive = sensitiveAppActive,
        isStopped = isStopped,
        isListening = isListening,
        isHearingSpeech = isHearingSpeech,
        isProcessing = isProcessing,
        isSpeaking = isSpeaking
    )
    if (paused) {
        StarkArcReactorCore(
            resolvedPhase = resolvedPhase,
            micGranted = micGranted,
            screenCastEnabled = screenCastEnabled,
            voiceRmsLevel = 0f,
            taskProgress = taskProgress,
            isTaskActive = isTaskActive,
            dialSpinDeg = 0f,
            outerSpinDeg = 0f,
            boltAnimRad = 0f,
            pulseWave01 = 0.5f,
            coreBreath = 1.0f,
            onClick = onClick,
            modifier = modifier
        )
    } else {
        AnimatedStarkArcReactor(
            resolvedPhase = resolvedPhase,
            micGranted = micGranted,
            screenCastEnabled = screenCastEnabled,
            voiceRmsLevel = voiceRmsLevel,
            taskProgress = taskProgress,
            isTaskActive = isTaskActive,
            onClick = onClick,
            modifier = modifier
        )
    }
}

@Composable
private fun AnimatedStarkArcReactor(
    resolvedPhase: JarvisVisualPhase,
    micGranted: Boolean,
    screenCastEnabled: Boolean,
    voiceRmsLevel: Float,
    taskProgress: Float,
    isTaskActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val dialDurationMs = when (resolvedPhase) {
        JarvisVisualPhase.READY -> 26_000
        JarvisVisualPhase.LISTENING -> 9_000
        JarvisVisualPhase.VOICE_UPLOAD -> 6_500
        JarvisVisualPhase.AI_THINKING -> 5_500
        JarvisVisualPhase.SCREEN_VISION -> 6_000
        JarvisVisualPhase.EXECUTING -> 4_000
        JarvisVisualPhase.SPEAKING -> 9_500
        JarvisVisualPhase.SHIELD_ALERT -> 24_000
    }
    val outerDurationMs = when (resolvedPhase) {
        JarvisVisualPhase.READY -> 38_000
        JarvisVisualPhase.LISTENING -> 14_000
        JarvisVisualPhase.VOICE_UPLOAD -> 10_000
        JarvisVisualPhase.AI_THINKING -> 8_500
        JarvisVisualPhase.SCREEN_VISION -> 9_000
        JarvisVisualPhase.EXECUTING -> 6_500
        JarvisVisualPhase.SPEAKING -> 14_500
        JarvisVisualPhase.SHIELD_ALERT -> 34_000
    }
    val boltDurationMs = when (resolvedPhase) {
        JarvisVisualPhase.READY -> 3_600
        JarvisVisualPhase.LISTENING, JarvisVisualPhase.SPEAKING -> 2_000
        JarvisVisualPhase.AI_THINKING,
        JarvisVisualPhase.EXECUTING,
        JarvisVisualPhase.VOICE_UPLOAD,
        JarvisVisualPhase.SCREEN_VISION -> 1_500
        JarvisVisualPhase.SHIELD_ALERT -> 4_200
    }

    val infinite = rememberInfiniteTransition(label = "jarvis_arc_plasma_hud")
    val dialSpinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = dialDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc_dial_spin"
    )
    val outerSpinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = outerDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc_outer_spin"
    )
    val boltAnimRad by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = boltDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc_bolt_phase"
    )
    val pulseWave01 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (resolvedPhase == JarvisVisualPhase.AI_THINKING || resolvedPhase == JarvisVisualPhase.EXECUTING) 1_300 else 2_200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc_pulse_wave"
    )
    val coreBreath by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = when (resolvedPhase) {
            JarvisVisualPhase.SPEAKING -> 1.14f
            JarvisVisualPhase.LISTENING -> 1.10f
            JarvisVisualPhase.AI_THINKING, JarvisVisualPhase.EXECUTING -> 1.12f
            else -> 1.06f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (resolvedPhase == JarvisVisualPhase.SPEAKING || resolvedPhase == JarvisVisualPhase.EXECUTING) 720 else 1_650,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arc_core_breath"
    )
    val rmsAnim by animateFloatAsState(
        targetValue = when {
            resolvedPhase == JarvisVisualPhase.LISTENING -> voiceRmsLevel.coerceIn(0f, 1f)
            resolvedPhase == JarvisVisualPhase.SPEAKING -> 0.45f
            resolvedPhase == JarvisVisualPhase.AI_THINKING -> 0.25f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 85),
        label = "arc_rms"
    )

    StarkArcReactorCore(
        resolvedPhase = resolvedPhase,
        micGranted = micGranted,
        screenCastEnabled = screenCastEnabled,
        voiceRmsLevel = rmsAnim,
        taskProgress = taskProgress,
        isTaskActive = isTaskActive,
        dialSpinDeg = dialSpinDeg,
        outerSpinDeg = outerSpinDeg,
        boltAnimRad = boltAnimRad,
        pulseWave01 = pulseWave01,
        coreBreath = coreBreath,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun StarkArcReactorCore(
    resolvedPhase: JarvisVisualPhase,
    micGranted: Boolean,
    screenCastEnabled: Boolean,
    voiceRmsLevel: Float,
    taskProgress: Float,
    isTaskActive: Boolean,
    dialSpinDeg: Float,
    outerSpinDeg: Float,
    boltAnimRad: Float,
    pulseWave01: Float,
    coreBreath: Float,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val haptics = LocalHapticFeedback.current
    val targetPair = resolvedPhase.colors
    val coreColor by animateColorAsState(
        targetValue = Color(targetPair.coreArgb),
        animationSpec = tween(durationMillis = 340),
        label = "arc_core_color"
    )
    val accentColor by animateColorAsState(
        targetValue = Color(targetPair.accentArgb),
        animationSpec = tween(durationMillis = 340),
        label = "arc_accent_color"
    )
    val whiteHot = remember(accentColor) { lerp(accentColor, Color.White, 0.70f) }
    val deepGlow = remember(coreColor) { lerp(coreColor, Color(0xFF00060D), 0.78f) }
    val rmsAnim = voiceRmsLevel.coerceIn(0f, 1f)
    val goldScale = if (resolvedPhase == JarvisVisualPhase.SHIELD_ALERT) 0.42f else 1.0f
    val geminiViolet = remember { Color(0xFFA78BFA) }
    val useGeminiSweep = resolvedPhase == JarvisVisualPhase.AI_THINKING ||
        resolvedPhase == JarvisVisualPhase.EXECUTING ||
        isTaskActive
    val cachedSweepColors = remember(coreColor, accentColor, useGeminiSweep, goldScale) {
        if (useGeminiSweep) {
            listOf(
                Color.Transparent,
                coreColor.copy(alpha = 0.55f),
                geminiViolet.copy(alpha = 0.72f),
                StarkMarkGoldGlow.copy(alpha = (0.72f * goldScale).coerceIn(0f, 1f)),
                Color.White.copy(alpha = 0.65f),
                Color.Transparent
            )
        } else {
            listOf(
                Color.Transparent,
                coreColor.copy(alpha = 0.42f),
                accentColor.copy(alpha = 0.68f),
                StarkMarkGold.copy(alpha = (0.50f * goldScale).coerceIn(0f, 1f)),
                Color.Transparent
            )
        }
    }

    val taskProgressAnim by animateFloatAsState(
        targetValue = taskProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360),
        label = "arc_task_progress"
    )

    val mainBoltPath = remember { Path() }
    val auxPath = remember { Path() }
    val gyroPath = remember { Path() }
    val microSparks = remember {
        Array(24) { idx ->
            val angleDeg = idx * 15.0 + if (idx % 2 == 0) 4.0 else -5.0
            val distFrac = if (idx % 2 == 0) 0.40f else 0.73f
            Triple(Math.toRadians(angleDeg).toFloat(), distFrac, idx % 3 == 0)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val center = Offset(cx, cy)
            val minDim = size.minDimension
            if (minDim <= 1f) return@Canvas

            val radius = minDim * 0.455f
            val energyPulse = computeSafeArcEnergyPulse(pulseWave01, 0f)

            // 1. Ambient radial halo + 3D volumetric glass sphere shading
            val ambientRadius = (minDim * 0.50f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = (if (resolvedPhase == JarvisVisualPhase.READY) 0.28f else 0.36f).coerceIn(0f, 1f)),
                        deepGlow.copy(alpha = 0.20f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = ambientRadius
                ),
                radius = ambientRadius,
                center = center
            )

            // Dark volumetric glass lens body for crisp 3D depth
            val glassR = (radius * 0.845f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        deepGlow.copy(alpha = 0.40f),
                        Color(0xFF040A14).copy(alpha = 0.72f),
                        Color(0xFF010308).copy(alpha = 0.90f),
                        Color.Transparent
                    ),
                    center = Offset(cx - radius * 0.14f, cy - radius * 0.16f),
                    radius = glassR
                ),
                radius = glassR,
                center = center
            )

            // Back half of 3D tilted golden-plasma gyroscope halo (-18 deg)
            val gyroMajor = radius * 0.95f
            val gyroMinor = radius * 0.24f
            rotate(degrees = -18f, pivot = center) {
                gyroPath.reset()
                val segs = 36
                for (s in 0..segs) {
                    val t = PI.toFloat() + (s.toFloat() / segs) * PI.toFloat()
                    val gx = cx + cos(t) * gyroMajor
                    val gy = cy + sin(t) * gyroMinor
                    if (s == 0) gyroPath.moveTo(gx, gy) else gyroPath.lineTo(gx, gy)
                }
                drawPath(
                    path = gyroPath,
                    color = StarkMarkGold.copy(alpha = (0.28f * goldScale).coerceIn(0f, 1f)),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 2. Outer graduation ruler & 4 stepped diagonal caliper brackets
            rotate(degrees = outerSpinDeg * 0.25f, pivot = center) {
                val rBase = radius * 0.845f
                val rTickInner = radius * 0.87f
                drawCircle(
                    color = coreColor.copy(alpha = 0.50f),
                    radius = rBase,
                    center = center,
                    style = Stroke(width = 1.0.dp.toPx())
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.36f),
                    radius = rTickInner,
                    center = center,
                    style = Stroke(width = 0.75.dp.toPx())
                )

                // 72 crisp graduation ticks every 5.0 degrees (major every 15 degrees in Stark Gold)
                for (i in 0 until 72) {
                    val deg = i * 5.0
                    val isMajor = i % 3 == 0
                    val rad = Math.toRadians(deg)
                    val ca = cos(rad).toFloat()
                    val sa = sin(rad).toFloat()
                    val tickOuter = if (isMajor) radius * 0.928f else radius * 0.908f
                    drawLine(
                        color = if (isMajor) {
                            StarkMarkGold.copy(alpha = (0.85f * goldScale).coerceIn(0f, 1f))
                        } else {
                            coreColor.copy(alpha = 0.42f)
                        },
                        start = Offset(cx + ca * rTickInner, cy + sa * rTickInner),
                        end = Offset(cx + ca * tickOuter, cy + sa * tickOuter),
                        strokeWidth = (if (isMajor) 1.3f else 0.75f).dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // 4 stepped outer caliper brackets centered at 45, 135, 225, 315 degrees (Stark Gold + Plasma two-tone)
                val rOuterArc = radius * 0.962f
                val rInnerArc = radius * 0.925f
                val outerArcTL = Offset(cx - rOuterArc, cy - rOuterArc)
                val outerArcSz = Size(rOuterArc * 2f, rOuterArc * 2f)
                val innerArcTL = Offset(cx - rInnerArc, cy - rInnerArc)
                val innerArcSz = Size(rInnerArc * 2f, rInnerArc * 2f)
                val diagCenters = floatArrayOf(45f, 135f, 225f, 315f)
                for (diag in diagCenters) {
                    val startAngle = diag - 25f
                    val sweepAngle = 50f
                    // Subtle phase aura underneath + metallic Stark Gold outer caliper rim
                    drawArc(
                        color = coreColor.copy(alpha = 0.24f),
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = outerArcTL,
                        size = outerArcSz,
                        style = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Square)
                    )
                    drawArc(
                        color = StarkMarkGold.copy(alpha = (0.34f * goldScale).coerceIn(0f, 1f)),
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = outerArcTL,
                        size = outerArcSz,
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Square)
                    )
                    drawArc(
                        color = StarkMarkGoldGlow.copy(alpha = (0.90f * goldScale).coerceIn(0f, 1f)),
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = outerArcTL,
                        size = outerArcSz,
                        style = Stroke(width = 1.45.dp.toPx(), cap = StrokeCap.Square)
                    )
                    // Inner stepped accent arc in active phase color for crisp gold + plasma contrast
                    drawArc(
                        color = accentColor.copy(alpha = 0.68f),
                        startAngle = diag - 19f,
                        sweepAngle = 38f,
                        useCenter = false,
                        topLeft = innerArcTL,
                        size = innerArcSz,
                        style = Stroke(width = 0.95.dp.toPx(), cap = StrokeCap.Square)
                    )
                    // Radial elbow walls dropping straight inward to the base ring (0.845*R) in metallic Stark Gold
                    val endAngles = floatArrayOf(diag - 25f, diag + 25f)
                    for (edgeDeg in endAngles) {
                        val edgeRad = Math.toRadians(edgeDeg.toDouble())
                        val ca = cos(edgeRad).toFloat()
                        val sa = sin(edgeRad).toFloat()
                        drawLine(
                            color = StarkMarkGold.copy(alpha = (0.34f * goldScale).coerceIn(0f, 1f)),
                            start = Offset(cx + ca * rOuterArc, cy + sa * rOuterArc),
                            end = Offset(cx + ca * rBase, cy + sa * rBase),
                            strokeWidth = 3.0.dp.toPx(),
                            cap = StrokeCap.Square
                        )
                        drawLine(
                            color = StarkMarkGoldGlow.copy(alpha = (0.90f * goldScale).coerceIn(0f, 1f)),
                            start = Offset(cx + ca * rOuterArc, cy + sa * rOuterArc),
                            end = Offset(cx + ca * rBase, cy + sa * rBase),
                            strokeWidth = 1.45.dp.toPx(),
                            cap = StrokeCap.Square
                        )
                    }
                }
            }

            // 3. Concentric multi-ring HUD tech dial + gold bezel + circuit traces + 16 struts + 16 nodes
            val rBandMid = radius * 0.76f
            drawCircle(
                color = coreColor.copy(alpha = 0.08f),
                radius = rBandMid,
                center = center,
                style = Stroke(width = (0.10f * radius).coerceAtLeast(1f))
            )

            // Crisp concentric HUD dial rings with brushed Stark Gold precision bezel at 0.76*R
            drawCircle(coreColor.copy(alpha = 0.76f), radius * 0.81f, center, style = Stroke(width = 1.25.dp.toPx()))
            drawCircle(StarkMarkGold.copy(alpha = (0.58f * goldScale).coerceIn(0f, 1f)), radius * 0.76f, center, style = Stroke(width = 1.0.dp.toPx()))
            drawCircle(coreColor.copy(alpha = 0.62f), radius * 0.71f, center, style = Stroke(width = 1.1.dp.toPx()))
            drawCircle(coreColor.copy(alpha = 0.38f), radius * 0.62f, center, style = Stroke(width = 0.8.dp.toPx()))
            // Prominent glowing double ring at 0.555*R
            drawCircle(coreColor.copy(alpha = 0.28f), radius * 0.555f, center, style = Stroke(width = 4.8.dp.toPx()))
            drawCircle(accentColor.copy(alpha = 0.90f), radius * 0.555f, center, style = Stroke(width = 1.7.dp.toPx()))
            drawCircle(coreColor.copy(alpha = 0.52f), radius * 0.52f, center, style = Stroke(width = 0.9.dp.toPx()))
            drawCircle(coreColor.copy(alpha = 0.44f), radius * 0.42f, center, style = Stroke(width = 0.95.dp.toPx()))
            drawCircle(accentColor.copy(alpha = 0.36f), radius * 0.365f, center, style = Stroke(width = 0.8.dp.toPx()))

            // Rotating inner circuit/PCB arc traces (alternating gold-plated) + 32 inner ticks + 16 connectors
            rotate(degrees = dialSpinDeg * 0.45f, pivot = center) {
                val rPcbOuter = radius * 0.665f
                val rPcbInner = radius * 0.465f
                val pcbOuterTL = Offset(cx - rPcbOuter, cy - rPcbOuter)
                val pcbOuterSz = Size(rPcbOuter * 2f, rPcbOuter * 2f)
                val pcbInnerTL = Offset(cx - rPcbInner, cy - rPcbInner)
                val pcbInnerSz = Size(rPcbInner * 2f, rPcbInner * 2f)

                for (i in 0 until 8) {
                    val base = i * 45f
                    val isGoldTrace = i % 2 == 1
                    drawArc(
                        color = if (isGoldTrace) {
                            StarkMarkGold.copy(alpha = (0.76f * goldScale).coerceIn(0f, 1f))
                        } else {
                            coreColor.copy(alpha = 0.52f)
                        },
                        startAngle = base + 8f,
                        sweepAngle = 22f,
                        useCenter = false,
                        topLeft = pcbOuterTL,
                        size = pcbOuterSz,
                        style = Stroke(width = (if (isGoldTrace) 1.3f else 1.15f).dp.toPx(), cap = StrokeCap.Square)
                    )
                    // Gold-plated via node dot at start of each circuit arc
                    val dotRad = Math.toRadians((base + 8f).toDouble())
                    drawCircle(
                        color = StarkMarkGoldGlow.copy(alpha = (0.85f * goldScale).coerceIn(0f, 1f)),
                        radius = 1.45.dp.toPx(),
                        center = Offset(
                            cx + cos(dotRad).toFloat() * rPcbOuter,
                            cy + sin(dotRad).toFloat() * rPcbOuter
                        )
                    )
                }
                for (i in 0 until 12) {
                    val base = i * 30f
                    if (i % 3 == 1) continue
                    val isGoldArc = i % 2 == 1
                    drawArc(
                        color = if (isGoldArc) {
                            StarkMarkGold.copy(alpha = (0.68f * goldScale).coerceIn(0f, 1f))
                        } else {
                            accentColor.copy(alpha = 0.48f)
                        },
                        startAngle = base + 5f,
                        sweepAngle = 14f,
                        useCenter = false,
                        topLeft = pcbInnerTL,
                        size = pcbInnerSz,
                        style = Stroke(width = (if (isGoldArc) 1.15f else 1.0f).dp.toPx(), cap = StrokeCap.Square)
                    )
                }
                // 32 inner ticks at 0.485*R..0.52*R (every 4th tick in metallic Stark Gold)
                for (i in 0 until 32) {
                    val rad = Math.toRadians(i * 11.25)
                    val ca = cos(rad).toFloat()
                    val sa = sin(rad).toFloat()
                    val isGoldTick = i % 4 == 0
                    drawLine(
                        color = when {
                            isGoldTick -> StarkMarkGold.copy(alpha = (0.72f * goldScale).coerceIn(0f, 1f))
                            i % 2 == 0 -> coreColor.copy(alpha = 0.62f)
                            else -> coreColor.copy(alpha = 0.34f)
                        },
                        start = Offset(cx + ca * (radius * 0.485f), cy + sa * (radius * 0.485f)),
                        end = Offset(cx + ca * (radius * 0.52f), cy + sa * (radius * 0.52f)),
                        strokeWidth = (if (isGoldTick) 1.25f else 0.75f).dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                // 16 inner radial connectors at 0.328*R..0.42*R
                for (i in 0 until 16) {
                    val rad = Math.toRadians(i * 22.5)
                    val ca = cos(rad).toFloat()
                    val sa = sin(rad).toFloat()
                    drawLine(
                        color = coreColor.copy(alpha = if (i % 2 == 0) 0.48f else 0.26f),
                        start = Offset(cx + ca * (radius * 0.328f), cy + sa * (radius * 0.328f)),
                        end = Offset(cx + ca * (radius * 0.42f), cy + sa * (radius * 0.42f)),
                        strokeWidth = 0.85.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Fixed 16 structural struts (0.555*R -> 0.845*R) + 8 plasma & 8 golden pin nodes on 0.81*R
            val rNodeRing = radius * 0.81f
            for (i in 0 until 16) {
                val deg = i * 22.5
                val isMainAxis = i % 2 == 0
                val rad = Math.toRadians(deg)
                val ca = cos(rad).toFloat()
                val sa = sin(rad).toFloat()
                drawLine(
                    color = if (isMainAxis) accentColor.copy(alpha = 0.48f) else StarkMarkGold.copy(alpha = (0.34f * goldScale).coerceIn(0f, 1f)),
                    start = Offset(cx + ca * (radius * 0.555f), cy + sa * (radius * 0.555f)),
                    end = Offset(cx + ca * (radius * 0.845f), cy + sa * (radius * 0.845f)),
                    strokeWidth = (if (isMainAxis) 1.0f else 0.75f).dp.toPx(),
                    cap = StrokeCap.Round
                )

                val nodeCenter = Offset(cx + ca * rNodeRing, cy + sa * rNodeRing)
                val nodePulse = computeSafeArcEnergyPulse(pulseWave01, i * 0.42f)
                if (isMainAxis) {
                    val nodeGlowR = (7.2f * (0.85f + 0.25f * nodePulse)).dp.toPx().coerceAtLeast(1f)
                    drawCircle(
                        color = coreColor.copy(alpha = (0.20f * nodePulse).coerceIn(0f, 1f)),
                        radius = nodeGlowR,
                        center = nodeCenter
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = (0.52f * nodePulse).coerceIn(0f, 1f)),
                        radius = nodeGlowR * 0.56f,
                        center = nodeCenter
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.96f),
                        radius = 1.7.dp.toPx(),
                        center = nodeCenter
                    )
                } else {
                    // Warm golden energy pin nodes at intermediate 22.5-degree angles
                    val goldGlowR = (5.4f * (0.85f + 0.25f * nodePulse)).dp.toPx().coerceAtLeast(1f)
                    drawCircle(
                        color = StarkGoldMid.copy(alpha = (0.24f * nodePulse * goldScale).coerceIn(0f, 1f)),
                        radius = goldGlowR,
                        center = nodeCenter
                    )
                    drawCircle(
                        color = StarkMarkGold.copy(alpha = (0.58f * nodePulse * goldScale).coerceIn(0f, 1f)),
                        radius = goldGlowR * 0.56f,
                        center = nodeCenter
                    )
                    drawCircle(
                        color = StarkMarkGoldGlow.copy(alpha = (0.94f * goldScale).coerceIn(0f, 1f)),
                        radius = 1.35.dp.toPx(),
                        center = nodeCenter
                    )
                }
            }

            // 4. Bright glowing inner plasma containment ring (0.29*R) + brushed Stark Gold collar (0.328*R)
            val rPlasma = radius * 0.29f
            val poolRadius = (radius * 0.315f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.24f),
                        coreColor.copy(alpha = 0.16f),
                        deepGlow.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = poolRadius
                ),
                radius = poolRadius,
                center = center
            )
            drawCircle(
                color = StarkMarkGold.copy(alpha = (0.68f * goldScale).coerceIn(0f, 1f)),
                radius = radius * 0.328f,
                center = center,
                style = Stroke(width = 1.15.dp.toPx())
            )
            // 8 delicate golden micro-coupling dashes at 22.5-degree mid-angles around the plasma collar
            for (cIdx in 0 until 8) {
                val cRad = Math.toRadians(22.5 + cIdx * 45.0)
                val ca = cos(cRad).toFloat()
                val sa = sin(cRad).toFloat()
                drawLine(
                    color = StarkMarkGoldGlow.copy(alpha = (0.75f * goldScale).coerceIn(0f, 1f)),
                    start = Offset(cx + ca * (radius * 0.315f), cy + sa * (radius * 0.315f)),
                    end = Offset(cx + ca * (radius * 0.355f), cy + sa * (radius * 0.355f)),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            // 3 stacked plasma containment strokes
            drawCircle(
                color = coreColor.copy(alpha = (0.34f * energyPulse).coerceIn(0f, 1f)),
                radius = rPlasma,
                center = center,
                style = Stroke(width = 8.0.dp.toPx())
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.88f),
                radius = rPlasma,
                center = center,
                style = Stroke(width = 3.2.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.95f),
                radius = rPlasma,
                center = center,
                style = Stroke(width = 1.3.dp.toPx())
            )
            // 4 subtle jagged plasma wisps curving along 0.255*R..0.282*R inside the containment wall
            for (wIdx in 0 until 4) {
                val baseAngle = boltAnimRad * 0.5f + wIdx * (PI.toFloat() * 0.5f)
                auxPath.reset()
                val wSteps = 10
                for (s in 0..wSteps) {
                    val f = s.toFloat() / wSteps
                    val ang = baseAngle + f * 0.95f
                    val jitter = computeLightningLateralOffset(
                        segmentFrac = f,
                        boltIndex = wIdx + 20,
                        segIndex = s,
                        animRad = boltAnimRad,
                        amplitude = radius * 0.018f
                    )
                    val wr = radius * 0.268f + jitter
                    val px = cx + cos(ang) * wr
                    val py = cy + sin(ang) * wr
                    if (s == 0) auxPath.moveTo(px, py) else auxPath.lineTo(px, py)
                }
                drawPath(
                    path = auxPath,
                    color = accentColor.copy(alpha = 0.52f),
                    style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // 5a. Rotating liquid-plasma sweep shimmer on 0.81*R and 0.555*R (cached colors)
            rotate(degrees = dialSpinDeg * 1.15f, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(colors = cachedSweepColors, center = center),
                    radius = radius * 0.81f,
                    center = center,
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }
            rotate(degrees = -dialSpinDeg * 1.45f, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(colors = cachedSweepColors, center = center),
                    radius = radius * 0.555f,
                    center = center,
                    style = Stroke(width = 2.8.dp.toPx())
                )
            }

            // 5b. 8 Segmented brushed Stark Gold turbine coil plates around 0.365*R..0.42*R
            val rCoilMid = radius * 0.392f
            val coilTL = Offset(cx - rCoilMid, cy - rCoilMid)
            val coilSz = Size(rCoilMid * 2f, rCoilMid * 2f)
            val coilStroke = (radius * 0.052f).coerceAtLeast(2f)
            for (c in 0 until 8) {
                val startDeg = c * 45f + 7f
                drawArc(
                    color = StarkGoldMid.copy(alpha = (0.28f * goldScale).coerceIn(0f, 1f)),
                    startAngle = startDeg,
                    sweepAngle = 31f,
                    useCenter = false,
                    topLeft = coilTL,
                    size = coilSz,
                    style = Stroke(width = coilStroke, cap = StrokeCap.Butt)
                )
                drawArc(
                    color = StarkMarkGoldGlow.copy(alpha = (0.62f * goldScale).coerceIn(0f, 1f)),
                    startAngle = startDeg + 3f,
                    sweepAngle = 25f,
                    useCenter = false,
                    topLeft = Offset(cx - radius * 0.415f, cy - radius * 0.415f),
                    size = Size(radius * 0.83f, radius * 0.83f),
                    style = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 5c. 24 Deterministic twinkling ambient micro-sparks (alternating gold & plasma)
            for (idx in microSparks.indices) {
                val (ang, distFrac, isGold) = microSparks[idx]
                val spPulse = computeSafeArcEnergyPulse(pulseWave01, idx * 0.58f)
                val rotAng = ang + if (isGold) outerSpinDeg * 0.008f else dialSpinDeg * 0.011f
                val sr = radius * distFrac
                val spCenter = Offset(cx + cos(rotAng) * sr, cy + sin(rotAng) * sr)
                val sparkColor = if (isGold) {
                    StarkMarkGoldGlow.copy(alpha = ((0.38f + 0.52f * spPulse) * goldScale).coerceIn(0f, 1f))
                } else {
                    accentColor.copy(alpha = (0.35f + 0.50f * spPulse).coerceIn(0f, 1f))
                }
                drawCircle(
                    color = sparkColor,
                    radius = (if (isGold) 1.45f else 1.2f).dp.toPx() * (0.75f + 0.35f * spPulse),
                    center = spCenter
                )
            }

            // 5d. Phase-specific kinetic cues + 36-bar reactive voice equalizer ring
            if (resolvedPhase == JarvisVisualPhase.LISTENING || resolvedPhase == JarvisVisualPhase.SPEAKING) {
                for (rIdx in 0..1) {
                    val p = (pulseWave01 + rIdx * 0.5f) % 1f
                    val ripR = radius * (0.30f + p * 0.66f + rmsAnim * 0.04f)
                    drawCircle(
                        color = accentColor.copy(alpha = ((1f - p) * (0.48f + rmsAnim * 0.28f)).coerceIn(0f, 1f)),
                        radius = ripR,
                        center = center,
                        style = Stroke(width = 1.7.dp.toPx())
                    )
                }
                // 36-bar reactive voice equalizer orbiting 0.555*R
                val eqBaseR = radius * 0.562f
                for (b in 0 until 36) {
                    val bRad = Math.toRadians(b * 10.0).toFloat()
                    val bWave = sin(pulseWave01 * PI.toFloat() * 4f + b * 0.62f) * 0.5f + 0.5f
                    val barLen = radius * (0.018f + (0.048f * rmsAnim + 0.022f) * bWave)
                    val ca = cos(bRad)
                    val sa = sin(bRad)
                    drawLine(
                        color = if (b % 3 == 0) {
                            StarkMarkGoldGlow.copy(alpha = (0.72f * goldScale).coerceIn(0f, 1f))
                        } else {
                            accentColor.copy(alpha = (0.58f + 0.32f * bWave).coerceIn(0f, 1f))
                        },
                        start = Offset(cx + ca * eqBaseR, cy + sa * eqBaseR),
                        end = Offset(cx + ca * (eqBaseR + barLen), cy + sa * (eqBaseR + barLen)),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            if (resolvedPhase == JarvisVisualPhase.SCREEN_VISION) {
                val scanSpan = radius * 0.84f
                val scanY = cy - scanSpan + (sin(pulseWave01 * PI.toFloat() * 2f) * 0.5f + 0.5f) * (scanSpan * 2f)
                val dyNorm = ((scanY - cy) / scanSpan).coerceIn(-0.98f, 0.98f)
                val halfSpan = scanSpan * sqrt((1f - dyNorm * dyNorm).coerceAtLeast(0f))
                drawLine(
                    color = coreColor.copy(alpha = 0.34f),
                    start = Offset(cx - halfSpan, scanY),
                    end = Offset(cx + halfSpan, scanY),
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.92f),
                    start = Offset(cx - halfSpan, scanY),
                    end = Offset(cx + halfSpan, scanY),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            if (resolvedPhase == JarvisVisualPhase.AI_THINKING ||
                resolvedPhase == JarvisVisualPhase.VOICE_UPLOAD ||
                resolvedPhase == JarvisVisualPhase.EXECUTING
            ) {
                val rMidSweep = radius * 0.555f
                val rOutSweep = radius * 0.81f
                val midTL = Offset(cx - rMidSweep, cy - rMidSweep)
                val midSz = Size(rMidSweep * 2f, rMidSweep * 2f)
                val outTL = Offset(cx - rOutSweep, cy - rOutSweep)
                val outSz = Size(rOutSweep * 2f, rOutSweep * 2f)
                val sweepStart = pulseWave01 * 360f
                for (arcIdx in 0 until 2) {
                    val sAng = sweepStart + arcIdx * 180f
                    drawArc(
                        color = Color.White.copy(alpha = 0.82f),
                        startAngle = sAng,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = midTL,
                        size = midSz,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = whiteHot.copy(alpha = 0.72f),
                        startAngle = -sAng + 40f,
                        sweepAngle = 44f,
                        useCenter = false,
                        topLeft = outTL,
                        size = outSz,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 6. 8 Half-Length radiating electric lightning bolts (docking cleanly on mid double-ring)
            for (boltIdx in 0 until 8) {
                val isCardinal = boltIdx % 2 == 0
                val angleDeg = boltIdx * 45.0
                val angleRad = Math.toRadians(angleDeg).toFloat()
                val dirX = cos(angleRad)
                val dirY = sin(angleRad)
                val perpX = -dirY
                val perpY = dirX

                val boltLen = if (isCardinal) {
                    radius * (0.555f + rmsAnim * 0.025f)
                } else {
                    radius * (0.485f + rmsAnim * 0.02f)
                }
                val segCount = if (isCardinal) 14 else 12
                val boltAmp = if (isCardinal) {
                    radius * (0.028f + rmsAnim * 0.014f)
                } else {
                    radius * (0.022f + rmsAnim * 0.011f)
                }

                drawElectricLightningBolt(
                    cx = cx,
                    cy = cy,
                    dirX = dirX,
                    dirY = dirY,
                    perpX = perpX,
                    perpY = perpY,
                    boltIndex = boltIdx,
                    length = boltLen,
                    segments = segCount,
                    amplitude = boltAmp,
                    animRad = boltAnimRad,
                    isCardinal = isCardinal,
                    coreColor = coreColor,
                    accentColor = accentColor,
                    mainPath = mainBoltPath,
                    auxPath = auxPath
                )

                // Fast concentric starburst flares at the inner plasma ring and bolt docking tip
                val flareRadii = floatArrayOf(rPlasma, boltLen)
                for ((fIdx, fDist) in flareRadii.withIndex()) {
                    val fx = cx + dirX * fDist
                    val fy = cy + dirY * fDist
                    val fCenter = Offset(fx, fy)
                    val flarePulse = computeSafeArcEnergyPulse(pulseWave01, boltIdx * 0.7f + fIdx * 1.4f)
                    val flareGlowR = ((if (isCardinal) 8.5f else 6.8f) * (0.85f + 0.25f * flarePulse)).dp.toPx().coerceAtLeast(1f)
                    drawCircle(
                        color = coreColor.copy(alpha = (0.22f * flarePulse).coerceIn(0f, 1f)),
                        radius = flareGlowR,
                        center = fCenter
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = (0.56f * flarePulse).coerceIn(0f, 1f)),
                        radius = flareGlowR * 0.56f,
                        center = fCenter
                    )
                    drawCircle(
                        color = Color.White,
                        radius = (if (isCardinal) 1.95f else 1.5f).dp.toPx(),
                        center = fCenter
                    )
                }
            }

            // Front half of 3D tilted golden-plasma gyroscope halo (-18 deg) + 2 orbiting photon beads
            rotate(degrees = -18f, pivot = center) {
                gyroPath.reset()
                val segs = 36
                for (s in 0..segs) {
                    val t = (s.toFloat() / segs) * PI.toFloat()
                    val gx = cx + cos(t) * gyroMajor
                    val gy = cy + sin(t) * gyroMinor
                    if (s == 0) gyroPath.moveTo(gx, gy) else gyroPath.lineTo(gx, gy)
                }
                drawPath(
                    path = gyroPath,
                    color = StarkMarkGold.copy(alpha = (0.36f * goldScale).coerceIn(0f, 1f)),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = gyroPath,
                    color = StarkMarkGoldGlow.copy(alpha = (0.88f * goldScale).coerceIn(0f, 1f)),
                    style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round)
                )
                for (beadIdx in 0..1) {
                    val bt = (pulseWave01 * PI.toFloat() * 2f + beadIdx * PI.toFloat())
                    val bx = cx + cos(bt) * gyroMajor
                    val by = cy + sin(bt) * gyroMinor
                    val beadCenter = Offset(bx, by)
                    val beadGlowR = 6.2.dp.toPx().coerceAtLeast(1f)
                    drawCircle(
                        color = coreColor.copy(alpha = 0.24f),
                        radius = beadGlowR,
                        center = beadCenter
                    )
                    drawCircle(
                        color = StarkMarkGoldGlow.copy(alpha = (0.68f * goldScale).coerceIn(0f, 1f)),
                        radius = beadGlowR * 0.56f,
                        center = beadCenter
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 1.8.dp.toPx(),
                        center = beadCenter
                    )
                }
            }

            // Crisp top-left glass specular crescent (208..252 deg at 0.79*R)
            val rSpec = radius * 0.79f
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = 208f,
                sweepAngle = 44f,
                useCenter = false,
                topLeft = Offset(cx - rSpec, cy - rSpec),
                size = Size(rSpec * 2f, rSpec * 2f),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor.copy(alpha = 0.30f),
                startAngle = 216f,
                sweepAngle = 28f,
                useCenter = false,
                topLeft = Offset(cx - rSpec * 0.96f, cy - rSpec * 0.96f),
                size = Size(rSpec * 1.92f, rSpec * 1.92f),
                style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
            )

            // Extra outer halo when Screen Cast Vision is LIVE
            if (screenCastEnabled && resolvedPhase != JarvisVisualPhase.SHIELD_ALERT) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.26f),
                    radius = minDim * 0.492f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Outer Gemini Task Progress Halo Arc (visible during active step-by-step tasks)
            if (isTaskActive || taskProgressAnim > 0.01f) {
                val rProg = minDim * 0.488f
                val progTL = Offset(cx - rProg, cy - rProg)
                val progSz = Size(rProg * 2f, rProg * 2f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = rProg,
                    center = center,
                    style = Stroke(width = 2.8.dp.toPx())
                )
                val sweepDeg = (360f * taskProgressAnim.coerceIn(0f, 1f)).coerceAtLeast(if (isTaskActive) 18f else 0f)
                val progBrush = Brush.sweepGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.92f),
                        geminiViolet.copy(alpha = 0.95f),
                        StarkMarkGoldGlow.copy(alpha = 0.96f),
                        coreColor.copy(alpha = 0.92f)
                    ),
                    center = center
                )
                drawArc(
                    brush = progBrush,
                    startAngle = -90f,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = progTL,
                    size = progSz,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                val tipRad = Math.toRadians((-90f + sweepDeg).toDouble()).toFloat()
                val tipCenter = Offset(cx + cos(tipRad) * rProg, cy + sin(tipRad) * rProg)
                val tipGlowR = 7.dp.toPx().coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White,
                            StarkMarkGoldGlow.copy(alpha = 0.90f),
                            Color.Transparent
                        ),
                        center = tipCenter,
                        radius = tipGlowR
                    ),
                    radius = tipGlowR,
                    center = tipCenter
                )
            }

            // 7. Blinding white-hot singularity star core + 4-point optical starburst lens flare
            drawCircle(
                color = accentColor.copy(alpha = 0.56f),
                radius = radius * 0.135f,
                center = center,
                style = Stroke(width = 0.9.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.78f),
                radius = radius * 0.095f,
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )
            val coreR = radius * 0.115f * coreBreath * (1f + rmsAnim * 0.24f)
            val coreGlowR = (coreR * 2.85f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        whiteHot.copy(alpha = 0.96f),
                        accentColor.copy(alpha = 0.88f),
                        coreColor.copy(alpha = 0.34f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreGlowR
                ),
                radius = coreGlowR,
                center = center
            )
            // 4-point optical lens flare spikes at center
            val spikeMain = radius * 0.21f * coreBreath
            val spikeCross = radius * 0.15f * coreBreath
            drawLine(
                color = Color.White.copy(alpha = 0.82f),
                start = Offset(cx - spikeMain, cy),
                end = Offset(cx + spikeMain, cy),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.82f),
                start = Offset(cx, cy - spikeMain),
                end = Offset(cx, cy + spikeMain),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            val diagSpike = spikeCross * 0.707f
            drawLine(
                color = StarkMarkGoldGlow.copy(alpha = (0.55f * goldScale).coerceIn(0f, 1f)),
                start = Offset(cx - diagSpike, cy - diagSpike),
                end = Offset(cx + diagSpike, cy + diagSpike),
                strokeWidth = 1.05.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = StarkMarkGoldGlow.copy(alpha = (0.55f * goldScale).coerceIn(0f, 1f)),
                start = Offset(cx - diagSpike, cy + diagSpike),
                end = Offset(cx + diagSpike, cy - diagSpike),
                strokeWidth = 1.05.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White,
                radius = (coreR * 0.60f).coerceAtLeast(1f),
                center = center
            )
        }

        // Only show a minimal icon when microphone permission is missing; keep core pure plasma otherwise.
        if (!micGranted) {
            Icon(
                imageVector = Icons.Rounded.MicOff,
                contentDescription = "Grant microphone permission",
                tint = Color(0xFF00131A).copy(alpha = 0.88f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun DrawScope.drawElectricLightningBolt(
    cx: Float,
    cy: Float,
    dirX: Float,
    dirY: Float,
    perpX: Float,
    perpY: Float,
    boltIndex: Int,
    length: Float,
    segments: Int,
    amplitude: Float,
    animRad: Float,
    isCardinal: Boolean,
    coreColor: Color,
    accentColor: Color,
    mainPath: Path,
    auxPath: Path
) {
    // Primary jagged bolt path (half-length, docking crisply on mid double-ring)
    mainPath.reset()
    val branchFracs = floatArrayOf(0.42f, 0.74f)
    val branchX = FloatArray(branchFracs.size)
    val branchY = FloatArray(branchFracs.size)
    val branchCaptured = BooleanArray(branchFracs.size)

    for (s in 0..segments) {
        val frac = s.toFloat() / segments.coerceAtLeast(1)
        val dist = length * frac
        val offset = computeLightningLateralOffset(
            segmentFrac = frac,
            boltIndex = boltIndex,
            segIndex = s,
            animRad = animRad,
            amplitude = amplitude
        )
        val px = cx + dirX * dist + perpX * offset
        val py = cy + dirY * dist + perpY * offset
        if (s == 0) mainPath.moveTo(px, py) else mainPath.lineTo(px, py)

        for (b in branchFracs.indices) {
            if (!branchCaptured[b] && frac >= branchFracs[b]) {
                branchCaptured[b] = true
                branchX[b] = px
                branchY[b] = py
            }
        }
    }

    // 3 stacked plasma strokes scaled cleanly for the tighter half-length arc
    drawPath(
        path = mainPath,
        color = coreColor.copy(alpha = if (isCardinal) 0.36f else 0.28f),
        style = Stroke(
            width = (if (isCardinal) 5.2f else 4.0f).dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    drawPath(
        path = mainPath,
        color = accentColor.copy(alpha = if (isCardinal) 0.90f else 0.80f),
        style = Stroke(
            width = (if (isCardinal) 2.1f else 1.7f).dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    drawPath(
        path = mainPath,
        color = Color.White.copy(alpha = if (isCardinal) 0.96f else 0.90f),
        style = Stroke(
            width = (if (isCardinal) 1.0f else 0.85f).dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // Delicate intertwined twin filament for cardinal bolts
    if (isCardinal) {
        auxPath.reset()
        for (s in 0..segments) {
            val frac = s.toFloat() / segments.coerceAtLeast(1)
            val dist = length * frac
            val offset = computeLightningLateralOffset(
                segmentFrac = frac,
                boltIndex = boltIndex + 9,
                segIndex = s,
                animRad = -animRad,
                amplitude = amplitude * 0.72f
            )
            val px = cx + dirX * dist + perpX * offset
            val py = cy + dirY * dist + perpY * offset
            if (s == 0) auxPath.moveTo(px, py) else auxPath.lineTo(px, py)
        }
        drawPath(
            path = auxPath,
            color = accentColor.copy(alpha = 0.62f),
            style = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = auxPath,
            color = Color.White.copy(alpha = 0.78f),
            style = Stroke(width = 0.42.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 2 tight forked micro-tendrils branching at alternating ±24 degrees
    val baseAngle = kotlin.math.atan2(dirY.toDouble(), dirX.toDouble())
    val tendrilLen = length * (if (isCardinal) 0.16f else 0.135f)
    for (b in branchFracs.indices) {
        if (!branchCaptured[b]) continue
        val sign = if ((b + boltIndex) % 2 == 0) 1.0 else -1.0
        val forkRad = (baseAngle + Math.toRadians(24.0 * sign)).toFloat()
        val fdx = cos(forkRad)
        val fdy = sin(forkRad)
        val fpx = -fdy
        val fpy = fdx
        val startX = branchX[b]
        val startY = branchY[b]

        auxPath.reset()
        auxPath.moveTo(startX, startY)
        val tSegs = 4
        for (ts in 1..tSegs) {
            val tf = ts.toFloat() / tSegs
            val td = tendrilLen * tf
            val tJitter = computeLightningLateralOffset(
                segmentFrac = tf,
                boltIndex = boltIndex * 3 + b + 30,
                segIndex = ts,
                animRad = animRad,
                amplitude = amplitude * 0.42f
            )
            auxPath.lineTo(startX + fdx * td + fpx * tJitter, startY + fdy * td + fpy * tJitter)
        }
        drawPath(
            path = auxPath,
            color = accentColor.copy(alpha = 0.62f),
            style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = auxPath,
            color = Color.White.copy(alpha = 0.72f),
            style = Stroke(width = 0.45.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}


/**
 * Top-right mini triangular Arc Reactor replicating the reference photo's secondary core.
 */
@Composable
fun MiniTriangleArcReactor(
    screenCastEnabled: Boolean,
    overlayRunning: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "mini_tri_reactor")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (screenCastEnabled) 4500 else 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tri_spin"
    )
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val center = Offset(cx, cy)
        val minDim = size.minDimension
        if (minDim <= 1f) return@Canvas
        val outerR = minDim * 0.44f
        val coilR = minDim * 0.34f
        val triR = minDim * 0.28f

        // Subtle outer glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    StarkNeonCyan.copy(alpha = if (screenCastEnabled) 0.42f else 0.20f),
                    Color.Transparent
                ),
                center = center,
                radius = (minDim * 0.50f).coerceAtLeast(1f)
            ),
            radius = (minDim * 0.50f).coerceAtLeast(1f),
            center = center
        )

        // Outer ring
        drawCircle(
            color = StarkBorderCyan.copy(alpha = 0.85f),
            radius = outerR,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        // Alternating cyan & champagne-gold segmented coils (10 blocks)
        val coilTL = Offset(cx - coilR, cy - coilR)
        val coilSz = Size(coilR * 2f, coilR * 2f)
        rotate(degrees = spin, pivot = center) {
            for (i in 0 until 10) {
                val isGold = i % 2 == 1
                drawArc(
                    color = when {
                        isGold -> StarkMarkGold.copy(alpha = if (screenCastEnabled || overlayRunning) 0.92f else 0.65f)
                        else -> StarkNeonCyan.copy(alpha = if (screenCastEnabled) 0.98f else 0.72f)
                    },
                    startAngle = i * 36f + 4f,
                    sweepAngle = 28f,
                    useCenter = false,
                    topLeft = coilTL,
                    size = coilSz,
                    style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Butt)
                )
            }
        }

        // Inverted electric-cyan triangle frame (outer + inner bevel)
        val outerTri = Path()
        val innerTri = Path()
        for (i in 0 until 3) {
            val rad = Math.toRadians((i * 120 + 90).toDouble())
            val ox = cx + (cos(rad) * triR).toFloat()
            val oy = cy + (sin(rad) * triR).toFloat()
            val ix = cx + (cos(rad) * (triR * 0.62f)).toFloat()
            val iy = cy + (sin(rad) * (triR * 0.62f)).toFloat()
            if (i == 0) {
                outerTri.moveTo(ox, oy)
                innerTri.moveTo(ix, iy)
            } else {
                outerTri.lineTo(ox, oy)
                innerTri.lineTo(ix, iy)
            }
        }
        outerTri.close()
        innerTri.close()

        drawPath(outerTri, color = StarkNeonCyan.copy(alpha = 0.25f))
        drawPath(
            outerTri,
            color = StarkNeonCyan.copy(alpha = 0.95f),
            style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
        )
        drawPath(
            innerTri,
            color = StarkCoreWhite.copy(alpha = 0.92f),
            style = Stroke(width = 1.1.dp.toPx(), join = StrokeJoin.Round)
        )
        drawCircle(color = Color.White, radius = minDim * 0.06f, center = center)
    }
}

/**
 * Top-left concentric circular user radar with center glowing silhouette.
 */
@Composable
fun MiniUserRadarCanvas(
    isListening: Boolean,
    voiceRmsLevel: Float,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "user_radar")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 1400 else 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_pulse"
    )
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val center = Offset(cx, cy)
        val rMax = size.minDimension * 0.45f
        val ringCol = StarkNeonCyan

        // Concentric thin cyan circles
        listOf(0.45f, 0.72f, 1.0f).forEachIndexed { idx, frac ->
            drawCircle(
                color = ringCol.copy(alpha = if (idx == 2) 0.55f else 0.30f),
                radius = rMax * frac,
                center = center,
                style = Stroke(width = if (idx == 2) 1.dp.toPx() else 0.7.dp.toPx())
            )
        }
        // Subtle crosshair
        drawLine(ringCol.copy(alpha = 0.18f), Offset(cx - rMax, cy), Offset(cx + rMax, cy), 0.7.dp.toPx())
        drawLine(ringCol.copy(alpha = 0.18f), Offset(cx, cy - rMax), Offset(cx, cy + rMax), 0.7.dp.toPx())

        // Expanding radar pulse when listening
        if (isListening) {
            val pr = rMax * (0.28f + sweep * (0.72f + voiceRmsLevel * 0.15f)).coerceAtMost(1.05f)
            drawCircle(
                color = StarkEmerald.copy(alpha = ((1f - sweep) * 0.65f).coerceIn(0f, 1f)),
                radius = pr,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        // Glowing central user silhouette disc
        val discR = rMax * 0.38f
        drawCircle(
            color = Color(0xFF0A2A42),
            radius = discR,
            center = center
        )
        drawCircle(
            color = if (isListening) StarkEmerald else StarkNeonCyan,
            radius = discR,
            center = center,
            style = Stroke(width = 1.4.dp.toPx())
        )
        // Head + shoulders icon
        val headR = discR * 0.28f
        drawCircle(
            color = StarkCoreWhite.copy(alpha = 0.90f),
            radius = headR,
            center = Offset(cx, cy - discR * 0.20f)
        )
        drawArc(
            color = StarkCoreWhite.copy(alpha = 0.90f),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = true,
            topLeft = Offset(cx - discR * 0.56f, cy + discR * 0.08f),
            size = Size(discR * 1.12f, discR * 0.90f)
        )
    }
}

/**
 * Bottom-right Diagnostics Log concentric radar with 4 callout status nodes (MIC, A11Y, CAST, ORB).
 */
@Composable
fun MiniDiagnosticsRadarCanvas(
    micOk: Boolean,
    a11yOk: Boolean,
    castOn: Boolean,
    orbOn: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val center = Offset(cx, cy)
            val rMax = size.minDimension * 0.36f

            // Concentric radar circles
            listOf(0.45f, 0.72f, 1.0f).forEachIndexed { idx, frac ->
                drawCircle(
                    color = StarkNeonCyan.copy(alpha = if (idx == 0) 0.50f else 0.26f),
                    radius = rMax * frac,
                    center = center,
                    style = Stroke(width = 0.85.dp.toPx())
                )
            }
            // Faint diagonal leader lines + live dots
            val nodes = listOf(
                Triple(-1f, -1f, micOk),
                Triple(1f, -1f, a11yOk),
                Triple(-1f, 1f, castOn),
                Triple(1f, 1f, orbOn)
            )
            nodes.forEach { (dx, dy, active) ->
                val sx = cx + dx * rMax * 0.62f
                val sy = cy + dy * rMax * 0.62f
                val ex = cx + dx * rMax * 1.12f
                val ey = cy + dy * rMax * 0.92f
                drawLine(
                    color = (if (active) StarkNeonCyan else StarkBorderCyan).copy(alpha = 0.52f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 0.8.dp.toPx()
                )
                drawCircle(
                    color = if (active) StarkNeonCyan else StarkMarkGold.copy(alpha = 0.65f),
                    radius = 2.2.dp.toPx(),
                    center = Offset(ex, ey)
                )
            }

            // Center disc
            val discR = rMax * 0.36f
            drawCircle(color = Color(0xFF0A2A42), radius = discR, center = center)
            drawCircle(
                color = StarkNeonCyan.copy(alpha = 0.9f),
                radius = discR,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = StarkCoreWhite.copy(alpha = 0.9f),
                radius = discR * 0.30f,
                center = Offset(cx, cy - discR * 0.16f)
            )
            drawArc(
                color = StarkCoreWhite.copy(alpha = 0.9f),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = true,
                topLeft = Offset(cx - discR * 0.52f, cy + discR * 0.12f),
                size = Size(discR * 1.04f, discR * 0.78f)
            )
        }

        // Crisp corner status labels outside radar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TinyRadarLabel("MIC", micOk)
            TinyRadarLabel("A11Y", a11yOk)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TinyRadarLabel("CAST", castOn)
            TinyRadarLabel("ORB", orbOn)
        }
    }
}

@Composable
private fun TinyRadarLabel(text: String, active: Boolean) {
    Text(
        text = text,
        fontFamily = FontFamily.Monospace,
        fontSize = 6.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
        color = if (active) StarkNeonCyan else StarkMarkGold.copy(alpha = 0.72f)
    )
}

/**
 * Small animated cyan spectrum area chart for top-left Voice Link module.
 */
@Composable
fun MiniWaveformCanvas(
    voiceRmsLevel: Float,
    isListening: Boolean,
    accentColor: Color = StarkNeonCyan,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "mini_wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 900 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val count = 18
        val stepX = w / (count - 1).coerceAtLeast(1)
        val fillPath = Path().apply { moveTo(0f, h) }
        val strokePath = Path()

        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1).coerceAtLeast(1)
            val baseEnv = 0.25f + 0.65f * t
            val wave = (sin(phase + i * 0.85f) * 0.5f + 0.5f)
            val amp = if (isListening) {
                (0.28f + voiceRmsLevel.coerceIn(0f, 1f) * 0.68f) * wave + 0.08f
            } else {
                0.15f + baseEnv * wave * 0.48f
            }
            val x = i * stepX
            val y = h - (amp.coerceIn(0.08f, 0.96f) * h)
            fillPath.lineTo(x, y)
            if (i == 0) strokePath.moveTo(x, y) else strokePath.lineTo(x, y)
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawLine(StarkBorderCyan.copy(alpha = 0.35f), Offset(0f, h), Offset(w, h), 0.7.dp.toPx())
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.55f), accentColor.copy(alpha = 0.04f))
            )
        )
        drawPath(
            path = strokePath,
            color = accentColor.copy(alpha = 0.95f),
            style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Warm champagne-gold area line chart over faint cyan grid matching bottom-left ENERGY OUTPUT graph.
 */
@Composable
fun EnergyOutputChartCanvas(
    voiceRmsLevel: Float,
    isListening: Boolean,
    isProcessing: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "energy_chart")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening || isProcessing) 1400 else 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "energy_phase"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padBottom = 2.dp.toPx()
        val usableH = h - padBottom

        // Faint cyan grid
        val gridCol = StarkBorderCyan.copy(alpha = 0.25f)
        for (row in 0..3) {
            val gy = usableH * (row / 3f)
            drawLine(gridCol, Offset(0f, gy), Offset(w, gy), 0.6.dp.toPx())
        }
        for (col in 0..8) {
            val gx = w * (col / 8f)
            drawLine(gridCol, Offset(gx, 0f), Offset(gx, usableH), 0.6.dp.toPx())
        }

        // Gold rising waveform with live gentle ripple
        val points = 24
        val dx = w / (points - 1)
        val fillPath = Path().apply { moveTo(0f, usableH) }
        val linePath = Path()
        for (i in 0 until points) {
            val t = i.toFloat() / (points - 1)
            val slope = 0.14f + t * 0.56f
            val jitter = (sin(phase + i * 0.92f) * 0.08f + sin(phase * 1.4f - i * 1.7f) * 0.05f)
            val boost = when {
                isListening -> 0.12f + voiceRmsLevel.coerceIn(0f, 1f) * 0.24f
                isProcessing -> 0.16f
                else -> 0f
            }
            val v = (slope + jitter + boost * t).coerceIn(0.06f, 0.95f)
            val x = i * dx
            val y = usableH - v * usableH
            fillPath.lineTo(x, y)
            if (i == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }
        fillPath.lineTo(w, usableH)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(StarkGoldMid.copy(alpha = 0.52f), StarkGoldDeep.copy(alpha = 0.06f))
            )
        )
        drawPath(
            path = linePath,
            color = StarkMarkGoldGlow.copy(alpha = 0.92f),
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Gold-framed segmented core stability bar (cyan / cyan / warm gold / cyan / dim-bright) + bolt.
 */
@Composable
fun CoreStabilitySegmentedBar(
    percent: Float,
    modifier: Modifier = Modifier
) {
    val clamped = percent.coerceIn(0f, 100f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
        ) {
            val w = size.width
            val h = size.height
            // Outer champagne-gold frame
            drawRoundRect(
                color = Color(0xCC04101E),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            drawRoundRect(
                color = StarkMarkGold.copy(alpha = 0.85f),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                style = Stroke(width = 1.1.dp.toPx())
            )

            val segments = 5
            val pad = 2.5.dp.toPx()
            val gap = 2.5.dp.toPx()
            val segW = (w - pad * 2f - gap * (segments - 1)) / segments
            val segH = h - pad * 2f
            val activeSegs = (clamped / 100f) * segments

            for (s in 0 until segments) {
                val sx = pad + s * (segW + gap)
                val fill = (activeSegs - s).coerceIn(0f, 1f)
                val isGoldBlock = s == 2
                if (fill > 0f) {
                    val colStart = if (isGoldBlock) StarkMarkGold else StarkNeonCyan
                    val colEnd = if (isGoldBlock) StarkGoldMid else StarkArcBlue
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(colStart.copy(alpha = 0.95f), colEnd.copy(alpha = 0.72f)),
                            startX = sx,
                            endX = sx + segW * fill
                        ),
                        topLeft = Offset(sx, pad),
                        size = Size(segW * fill, segH)
                    )
                }
                if (fill < 1f) {
                    drawRect(
                        color = StarkBorderCyan.copy(alpha = 0.25f),
                        topLeft = Offset(sx + segW * fill, pad),
                        size = Size(segW * (1f - fill), segH)
                    )
                }
            }
        }

        // Tiny gold lightning bolt icon
        Canvas(modifier = Modifier.size(width = 9.dp, height = 13.dp)) {
            val w = size.width
            val h = size.height
            val bolt = Path().apply {
                moveTo(w * 0.62f, 0f)
                lineTo(w * 0.14f, h * 0.56f)
                lineTo(w * 0.50f, h * 0.56f)
                lineTo(w * 0.36f, h)
                lineTo(w * 0.88f, h * 0.42f)
                lineTo(w * 0.52f, h * 0.42f)
                close()
            }
            drawPath(bolt, color = StarkMarkGold)
        }
    }
}

/**
 * Razor-thin circular power icon centered between the two top HUD modules (Kill Switch trigger).
 */
@Composable
fun HudPowerIconCanvas(
    isDanger: Boolean,
    modifier: Modifier = Modifier
) {
    val col = if (isDanger) StarkCrimson else StarkNeonCyan
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.36f
        val sw = 1.5.dp.toPx()
        drawCircle(color = StarkBgDeep, radius = size.minDimension * 0.48f, center = Offset(cx, cy))
        drawArc(
            color = col,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawLine(
            color = col,
            start = Offset(cx, cy - r * 1.15f),
            end = Offset(cx, cy - r * 0.1f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Small bottom-left circular Gold + Cyan Stark delta emblem (toggles Floating Background Orb).
 */
@Composable
fun MiniStarkEmblemCanvas(
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.44f
        drawCircle(color = Color(0xCC041222), radius = r, center = Offset(cx, cy))
        drawCircle(
            color = if (active) StarkNeonCyan else StarkBorderCyan,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx())
        )
        drawArc(
            color = StarkMarkGold.copy(alpha = if (active) 0.95f else 0.72f),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
        )
        // Stylized delta/A emblem
        val dr = r * 0.56f
        val delta = Path().apply {
            moveTo(cx, cy - dr)
            lineTo(cx + dr * 0.78f, cy + dr * 0.68f)
            lineTo(cx, cy + dr * 0.25f)
            lineTo(cx - dr * 0.78f, cy + dr * 0.68f)
            close()
        }
        drawPath(
            delta,
            color = if (active) StarkNeonCyan else StarkTextPrimaryFallback,
            style = Stroke(width = 1.3.dp.toPx(), join = StrokeJoin.Round)
        )
        drawCircle(
            color = if (active) StarkEmerald else StarkMarkGold,
            radius = 2.dp.toPx(),
            center = Offset(cx, cy - dr * 0.05f)
        )
    }
}

private val StarkTextPrimaryFallback = Color(0xFF9BE7F8)
