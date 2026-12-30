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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * Full-fidelity 10-layer Gold & Ice-Cyan Mark-85 Arc Reactor inspired by the reference HUD.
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val infinite = rememberInfiniteTransition(label = "stark_giant_reactor")

    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    isHearingSpeech -> 2600
                    isListening -> 3800
                    isProcessing -> 2400
                    isSpeaking -> 3400
                    isStopped -> 26000
                    else -> 14000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "giant_spin"
    )
    val counterAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    isProcessing -> 3600
                    isSpeaking -> 4800
                    isListening -> 6200
                    isStopped -> 32000
                    else -> 22000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "giant_counter"
    )
    val pulsePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isSpeaking) 900 else 1500,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "giant_pulse"
    )
    val idleBreath by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = if (isSpeaking) 1.07f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSpeaking) 850 else 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "giant_breath"
    )
    val rmsAnim by animateFloatAsState(
        targetValue = if (isListening) voiceRmsLevel.coerceIn(0f, 1f) else if (isSpeaking) 0.42f else 0f,
        animationSpec = tween(durationMillis = 80),
        label = "giant_rms"
    )

    val targetCyan = when {
        sensitiveAppActive || isStopped -> Color(0xFFFF3B30)
        isHearingSpeech -> Color(0xFF5CFFE0)
        isListening -> Color(0xFF10F088)
        isProcessing -> Color(0xFFFF9F1C)
        isSpeaking -> Color(0xFFC084FC)
        else -> StarkNeonCyan
    }
    val targetGold = when {
        sensitiveAppActive || isStopped -> Color(0xFFFCA5A5)
        isProcessing -> Color(0xFFFFE294)
        isSpeaking -> Color(0xFFE9D5FF)
        else -> StarkMarkGold
    }
    val cyanAccent by animateColorAsState(targetCyan, tween(300), label = "reactor_cyan")
    val goldAccent by animateColorAsState(targetGold, tween(300), label = "reactor_gold")
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(9f, 6f), 0f) }
    val bezelAngles = remember { listOf(0.0, 45.0, 135.0, 180.0, 225.0, 315.0) }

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
            val rBezel = minDim * 0.452f
            val rOuterCyan = minDim * 0.398f
            val rFiligreeOuter = minDim * 0.376f
            val rFiligreeInner = minDim * 0.244f
            val rMidOuter = minDim * 0.322f
            val rMidDash = minDim * 0.292f
            val rMidInner = minDim * 0.258f
            val rEqBase = minDim * 0.214f
            val rLatticeInner = minDim * 0.145f
            val rInnerRing = minDim * 0.118f
            val rCore = minDim * 0.098f * idleBreath * (1f + rmsAnim * 0.14f)

            // 1. Deep ambient radial plasma bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        cyanAccent.copy(alpha = if (isListening) 0.42f else if (screenCastEnabled) 0.34f else 0.28f),
                        StarkArcBlue.copy(alpha = 0.15f),
                        StarkGoldDeep.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.52f
                ),
                radius = minDim * 0.52f,
                center = center
            )

            // 2. Outer technical hairlines, cardinal crosshairs & 72 compass ticks
            val hairCol = cyanAccent.copy(alpha = 0.28f)
            drawLine(hairCol, Offset(cx - minDim * 0.50f, cy), Offset(cx - rBezel - 4.dp.toPx(), cy), 1.dp.toPx())
            drawLine(hairCol, Offset(cx + rBezel + 4.dp.toPx(), cy), Offset(cx + minDim * 0.50f, cy), 1.dp.toPx())
            drawLine(hairCol, Offset(cx, cy - minDim * 0.50f), Offset(cx, cy - rBezel - 4.dp.toPx()), 1.dp.toPx())
            drawLine(hairCol, Offset(cx, cy + rBezel + 4.dp.toPx()), Offset(cx, cy + minDim * 0.50f), 1.dp.toPx())

            val tickR = minDim * 0.486f
            for (i in 0 until 72) {
                val rad = Math.toRadians((i * 5).toDouble())
                val isMajor = i % 9 == 0
                val isGold = i % 18 == 0
                val len = if (isMajor) 5.5.dp.toPx() else 2.4.dp.toPx()
                val inner = tickR - len * 0.5f
                val outer = tickR + len * 0.5f
                drawLine(
                    color = if (isGold) goldAccent.copy(alpha = 0.72f) else cyanAccent.copy(alpha = if (isMajor) 0.55f else 0.24f),
                    start = Offset(cx + (cos(rad) * inner).toFloat(), cy + (sin(rad) * inner).toFloat()),
                    end = Offset(cx + (cos(rad) * outer).toFloat(), cy + (sin(rad) * outer).toFloat()),
                    strokeWidth = if (isMajor) 1.3.dp.toPx() else 0.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 3. Signature scalloped champagne-gold notched armor bezel (6 lugs)
            val bezelPath = buildNotchedBezelPath(
                cx = cx,
                cy = cy,
                baseR = rBezel,
                notchAnglesDeg = bezelAngles,
                notchHalfDeg = 7.5,
                notchOut = minDim * 0.028f
            )
            // Warm gold armor outer bloom
            drawPath(
                path = bezelPath,
                color = StarkGoldMid.copy(alpha = 0.30f),
                style = Stroke(width = 5.5.dp.toPx(), join = StrokeJoin.Round)
            )
            // Crisp champagne-gold main bevel
            drawPath(
                path = bezelPath,
                color = goldAccent.copy(alpha = 0.94f),
                style = Stroke(width = 2.0.dp.toPx(), join = StrokeJoin.Round)
            )
            // Parallel inner cyan bezel hairline
            val innerBezelPath = buildNotchedBezelPath(
                cx = cx,
                cy = cy,
                baseR = rBezel - 4.dp.toPx(),
                notchAnglesDeg = bezelAngles,
                notchHalfDeg = 6.0,
                notchOut = minDim * 0.021f
            )
            drawPath(
                path = innerBezelPath,
                color = cyanAccent.copy(alpha = 0.52f),
                style = Stroke(width = 0.9.dp.toPx(), join = StrokeJoin.Round)
            )

            // 4. Outer thick glowing ice-cyan segmented energy ring (8 rotating curved blocks)
            val outerCyanTL = Offset(cx - rOuterCyan, cy - rOuterCyan)
            val outerCyanSz = Size(rOuterCyan * 2f, rOuterCyan * 2f)
            rotate(degrees = spinAngle, pivot = center) {
                for (i in 0 until 8) {
                    val startDeg = i * 45f + 4.5f
                    // Soft cyan halo
                    drawArc(
                        color = cyanAccent.copy(alpha = if (isListening || screenCastEnabled) 0.40f else 0.28f),
                        startAngle = startDeg,
                        sweepAngle = 36f,
                        useCenter = false,
                        topLeft = outerCyanTL,
                        size = outerCyanSz,
                        style = Stroke(width = 10.5.dp.toPx(), cap = StrokeCap.Butt)
                    )
                    // Main electric cyan segment
                    drawArc(
                        color = cyanAccent.copy(alpha = 0.92f),
                        startAngle = startDeg + 1f,
                        sweepAngle = 34f,
                        useCenter = false,
                        topLeft = outerCyanTL,
                        size = outerCyanSz,
                        style = Stroke(width = 4.8.dp.toPx(), cap = StrokeCap.Butt)
                    )
                    // White-cyan bright filament core
                    drawArc(
                        color = StarkCoreWhite.copy(alpha = 0.85f),
                        startAngle = startDeg + 2.5f,
                        sweepAngle = 31f,
                        useCenter = false,
                        topLeft = outerCyanTL,
                        size = outerCyanSz,
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Butt)
                    )
                }
            }

            // 5. 8 Sculpted radial gold-and-cyan mechanical filigree coil assemblies
            rotate(degrees = counterAngle * 0.45f, pivot = center) {
                for (i in 0 until 8) {
                    val angleDeg = i * 45f
                    rotate(degrees = angleDeg, pivot = center) {
                        val wOut = minDim * 0.044f
                        val wIn = minDim * 0.026f
                        val yOut = cy - rFiligreeOuter
                        val yIn = cy - rFiligreeInner

                        // Dark metallic housing
                        val housing = Path().apply {
                            moveTo(cx - wOut, yOut)
                            lineTo(cx + wOut, yOut)
                            lineTo(cx + wIn, yIn)
                            lineTo(cx - wIn, yIn)
                            close()
                        }
                        drawPath(housing, color = Color(0xCC06172A))
                        drawPath(
                            housing,
                            color = goldAccent.copy(alpha = 0.80f),
                            style = Stroke(width = 1.15.dp.toPx(), join = StrokeJoin.Round)
                        )

                        // Internal twin parallel gold/cyan ribs
                        val ribSpan = 0.56f
                        drawLine(
                            color = goldAccent.copy(alpha = 0.55f),
                            start = Offset(cx - wOut * ribSpan, yOut + 3.dp.toPx()),
                            end = Offset(cx - wIn * ribSpan, yIn - 3.dp.toPx()),
                            strokeWidth = 0.9.dp.toPx()
                        )
                        drawLine(
                            color = goldAccent.copy(alpha = 0.55f),
                            start = Offset(cx + wOut * ribSpan, yOut + 3.dp.toPx()),
                            end = Offset(cx + wIn * ribSpan, yIn - 3.dp.toPx()),
                            strokeWidth = 0.9.dp.toPx()
                        )
                        // Center cyan energy conduit & glowing node
                        drawLine(
                            color = cyanAccent.copy(alpha = 0.85f),
                            start = Offset(cx, yOut + 2.dp.toPx()),
                            end = Offset(cx, yIn - 2.dp.toPx()),
                            strokeWidth = 1.2.dp.toPx()
                        )
                        drawCircle(
                            color = StarkCoreWhite.copy(alpha = 0.90f),
                            radius = 1.8.dp.toPx(),
                            center = Offset(cx, (yOut + yIn) * 0.5f)
                        )
                    }
                }
            }

            // 6. Mid precision containment rings (dashed gold + twin cyan + 36 micro ticks)
            drawCircle(
                color = cyanAccent.copy(alpha = 0.65f),
                radius = rMidOuter,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
            rotate(degrees = counterAngle, pivot = center) {
                drawCircle(
                    color = goldAccent.copy(alpha = 0.72f),
                    radius = rMidDash,
                    center = center,
                    style = Stroke(width = 1.3.dp.toPx(), pathEffect = dashEffect)
                )
            }
            drawCircle(
                color = cyanAccent.copy(alpha = 0.82f),
                radius = rMidInner,
                center = center,
                style = Stroke(width = 2.0.dp.toPx())
            )
            drawCircle(
                color = StarkCoreWhite.copy(alpha = 0.55f),
                radius = rMidInner - 2.2.dp.toPx(),
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )

            rotate(degrees = spinAngle * 0.3f, pivot = center) {
                for (t in 0 until 36) {
                    val rad = Math.toRadians((t * 10).toDouble())
                    val r0 = rMidInner - 4.5.dp.toPx()
                    val r1 = rMidInner - if (t % 3 == 0) 9.dp.toPx() else 6.5.dp.toPx()
                    drawLine(
                        color = if (t % 3 == 0) goldAccent.copy(alpha = 0.65f) else cyanAccent.copy(alpha = 0.42f),
                        start = Offset(cx + (cos(rad) * r0).toFloat(), cy + (sin(rad) * r0).toFloat()),
                        end = Offset(cx + (cos(rad) * r1).toFloat(), cy + (sin(rad) * r1).toFloat()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            // 7. 48-bar voice-RMS reactive plasma ring
            val bars = 48
            for (b in 0 until bars) {
                val rad = Math.toRadians((b * (360f / bars)).toDouble())
                val wave = (sin(pulsePhase + b * 0.65f) * 0.5f + 0.5f)
                val barLen = when {
                    isHearingSpeech -> (3.5f + rmsAnim * 16f + wave * 5.0f).dp.toPx()
                    isListening -> (3.0f + rmsAnim * 11f + wave * 3.5f).dp.toPx()
                    isProcessing -> (2.8f + wave * 4.5f).dp.toPx()
                    else -> (1.8f + wave * 2.2f).dp.toPx()
                }
                val isGoldTip = b % 6 == 0
                drawLine(
                    color = when {
                        isListening -> cyanAccent.copy(alpha = 0.95f)
                        isGoldTip -> goldAccent.copy(alpha = 0.72f)
                        else -> cyanAccent.copy(alpha = 0.55f)
                    },
                    start = Offset(cx + (cos(rad) * rEqBase).toFloat(), cy + (sin(rad) * rEqBase).toFloat()),
                    end = Offset(cx + (cos(rad) * (rEqBase + barLen)).toFloat(), cy + (sin(rad) * (rEqBase + barLen)).toFloat()),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 8. Inner 8-spoke energy lattice (fine cyan & gold converging filigree)
            rotate(degrees = -spinAngle * 0.5f, pivot = center) {
                for (k in 0 until 8) {
                    val rad = Math.toRadians((k * 45).toDouble())
                    val cosR = cos(rad).toFloat()
                    val sinR = sin(rad).toFloat()
                    drawLine(
                        color = if (k % 2 == 0) goldAccent.copy(alpha = 0.58f) else cyanAccent.copy(alpha = 0.65f),
                        start = Offset(cx + cosR * rLatticeInner, cy + sinR * rLatticeInner),
                        end = Offset(cx + cosR * rEqBase, cy + sinR * rEqBase),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    // Delicate side strut
                    val rad2 = Math.toRadians((k * 45 + 22.5))
                    drawLine(
                        color = cyanAccent.copy(alpha = 0.30f),
                        start = Offset(cx + cos(rad2).toFloat() * (rLatticeInner + 2.dp.toPx()), cy + sin(rad2).toFloat() * (rLatticeInner + 2.dp.toPx())),
                        end = Offset(cx + cosR * rEqBase, cy + sinR * rEqBase),
                        strokeWidth = 0.75.dp.toPx()
                    )
                }
            }

            // 9. Concentric inner plasma containment rings
            drawCircle(
                color = cyanAccent.copy(alpha = 0.85f),
                radius = rLatticeInner,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )
            drawCircle(
                color = Color(0xFFB8FAFF).copy(alpha = 0.88f),
                radius = rInnerRing,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )

            // Subtle gold arc flashes when Screen Cast Vision is LIVE
            if (screenCastEnabled && !sensitiveAppActive) {
                val visionR = minDim * 0.474f
                val visionTL = Offset(cx - visionR, cy - visionR)
                val visionSz = Size(visionR * 2f, visionR * 2f)
                rotate(degrees = spinAngle * 1.4f, pivot = center) {
                    drawArc(
                        color = cyanAccent.copy(alpha = 0.85f),
                        startAngle = 0f,
                        sweepAngle = 60f,
                        useCenter = false,
                        topLeft = visionTL,
                        size = visionSz,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = goldAccent.copy(alpha = 0.75f),
                        startAngle = 180f,
                        sweepAngle = 60f,
                        useCenter = false,
                        topLeft = visionTL,
                        size = visionSz,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 10. Blinding pure white-cyan plasma core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        Color(0xFFD8FDFF),
                        cyanAccent.copy(alpha = 0.92f),
                        Color(0xFF0088CC).copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = rCore * 1.85f
                ),
                radius = rCore * 1.85f,
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = rCore * 0.58f,
                center = center
            )
        }

        // Only show a minimal icon when microphone permission is missing; keep core pure plasma otherwise!
        if (!micGranted) {
            Icon(
                imageVector = Icons.Rounded.MicOff,
                contentDescription = "Grant microphone permission",
                tint = StarkBgDeep.copy(alpha = 0.82f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun buildNotchedBezelPath(
    cx: Float,
    cy: Float,
    baseR: Float,
    notchAnglesDeg: List<Double>,
    notchHalfDeg: Double,
    notchOut: Float
): Path {
    val path = Path()
    val steps = 180
    for (i in 0..steps) {
        val deg = (i * 360.0) / steps
        var r = baseR
        for (na in notchAnglesDeg) {
            var diff = kotlin.math.abs(deg - na)
            if (diff > 180.0) diff = 360.0 - diff
            if (diff <= notchHalfDeg) {
                // Trapezoid beveled lug profile
                val edge = notchHalfDeg * 0.65
                val factor = if (diff <= edge) 1f else ((notchHalfDeg - diff) / (notchHalfDeg - edge)).toFloat()
                r = baseR + notchOut * factor.coerceIn(0f, 1f)
                break
            }
        }
        val rad = Math.toRadians(deg)
        val x = cx + (cos(rad) * r).toFloat()
        val y = cy + (sin(rad) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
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
                radius = minDim * 0.50f
            ),
            radius = minDim * 0.50f,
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
                color = StarkEmerald.copy(alpha = (1f - sweep) * 0.65f),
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
