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
import com.jarvislite.app.model.JarvisCoreColorConfig
import com.jarvislite.app.model.JarvisVisualPhase
import com.jarvislite.app.model.computeSafeStardustTwinkle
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
 * 3D Holographic Jarvis Neural Sphere & Dual-Track Tilted Atomic Orbital Rings (v9.4).
 * Faithfully matches the attached golden-amber neural web sphere + coral-red orbital rings in READY
 * and shifts smoothly across 8 unmistakable phase colors (all customizable in Core Color Studio).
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
    colorConfig: JarvisCoreColorConfig = JarvisCoreColorConfig(),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val resolvedPhase = visualPhase ?: JarvisVisualPhase.resolve(
        sensitiveAppActive = sensitiveAppActive,
        isStopped = isStopped,
        isListening = isListening,
        isHearingSpeech = isHearingSpeech,
        isProcessing = isProcessing,
        isSpeaking = isSpeaking
    )
    val targetPair = colorConfig.colorsFor(resolvedPhase)
    val coreColor by animateColorAsState(
        targetValue = Color(targetPair.coreArgb),
        animationSpec = tween(durationMillis = 380),
        label = "neural_core_color"
    )
    val orbitColor by animateColorAsState(
        targetValue = Color(targetPair.orbitArgb),
        animationSpec = tween(durationMillis = 380),
        label = "neural_orbit_color"
    )
    val coreHighlight = remember(coreColor) { lerp(coreColor, Color.White, 0.62f) }
    val coreDeep = remember(coreColor) { lerp(coreColor, Color(0xFF0A0400), 0.72f) }
    val orbitHighlight = remember(orbitColor) { lerp(orbitColor, Color.White, 0.58f) }

    val spinDurationMs = when (resolvedPhase) {
        JarvisVisualPhase.READY -> 18_000
        JarvisVisualPhase.LISTENING -> 7_000
        JarvisVisualPhase.VOICE_UPLOAD -> 5_200
        JarvisVisualPhase.AI_THINKING -> 4_400
        JarvisVisualPhase.SCREEN_VISION -> 4_800
        JarvisVisualPhase.EXECUTING -> 3_200
        JarvisVisualPhase.SPEAKING -> 7_500
        JarvisVisualPhase.SHIELD_ALERT -> 20_000
    }
    val orbitDurationMs = when (resolvedPhase) {
        JarvisVisualPhase.READY -> 12_000
        JarvisVisualPhase.LISTENING -> 5_500
        JarvisVisualPhase.VOICE_UPLOAD -> 4_000
        JarvisVisualPhase.AI_THINKING -> 3_400
        JarvisVisualPhase.SCREEN_VISION -> 3_200
        JarvisVisualPhase.EXECUTING -> 2_300
        JarvisVisualPhase.SPEAKING -> 5_000
        JarvisVisualPhase.SHIELD_ALERT -> 14_000
    }

    val infinite = rememberInfiniteTransition(label = "jarvis_neural_core_3d")
    val rotYRad by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = spinDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "neural_rot_y"
    )
    val orbitPhaseRad by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = orbitDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "neural_orbit_phase"
    )
    val synapseWave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (resolvedPhase == JarvisVisualPhase.AI_THINKING || resolvedPhase == JarvisVisualPhase.EXECUTING) 1250 else 2200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "neural_synapse_wave"
    )
    val coreBreath by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = when (resolvedPhase) {
            JarvisVisualPhase.SPEAKING -> 1.12f
            JarvisVisualPhase.LISTENING -> 1.09f
            JarvisVisualPhase.AI_THINKING, JarvisVisualPhase.EXECUTING -> 1.10f
            else -> 1.05f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (resolvedPhase == JarvisVisualPhase.SPEAKING || resolvedPhase == JarvisVisualPhase.EXECUTING) 750 else 1700,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "neural_core_breath"
    )
    val rmsAnim by animateFloatAsState(
        targetValue = when {
            resolvedPhase == JarvisVisualPhase.LISTENING -> voiceRmsLevel.coerceIn(0f, 1f)
            resolvedPhase == JarvisVisualPhase.SPEAKING -> 0.45f
            resolvedPhase == JarvisVisualPhase.AI_THINKING -> 0.25f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 85),
        label = "neural_rms"
    )

    val mesh = remember { NeuralSphereGeometry.build() }
    val projBuffers = remember(mesh) { NeuralProjectionBuffers(mesh.outerNodes.size, mesh.innerNodes.size) }
    val reusablePath = remember { Path() }
    val orbitSpecs = remember {
        listOf(
            AtomicOrbitSpec(tiltDeg = -34f, majorOuter = 0.486f, majorInner = 0.432f, squash = 0.37f, speedMul = 1.0f, phaseOffset = 0.2f),
            AtomicOrbitSpec(tiltDeg = 28f, majorOuter = 0.478f, majorInner = 0.422f, squash = 0.38f, speedMul = -0.85f, phaseOffset = 2.1f),
            AtomicOrbitSpec(tiltDeg = 78f, majorOuter = 0.464f, majorInner = 0.412f, squash = 0.36f, speedMul = 0.70f, phaseOffset = 4.2f)
        )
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
            val sphereR = minDim * 0.305f
            val innerR = sphereR * 0.375f
            val rotXRad = 0.28f + sin(rotYRad * 0.5f) * 0.14f

            val cosY = cos(rotYRad)
            val sinY = sin(rotYRad)
            val cosX = cos(rotXRad)
            val sinX = sin(rotXRad)

            // Project outer Fibonacci sphere vertices
            for (i in mesh.outerNodes.indices) {
                val p = mesh.outerNodes[i]
                val x1 = p.x * cosY + p.z * sinY
                val z1 = -p.x * sinY + p.z * cosY
                val y2 = p.y * cosX - z1 * sinX
                val z2 = p.y * sinX + z1 * cosX
                projBuffers.ox[i] = cx + x1 * sphereR
                projBuffers.oy[i] = cy + y2 * sphereR
                projBuffers.oz[i] = z2
            }

            // Project inner concentric shell vertices (counter-rotating slightly)
            val innerCosY = cos(-rotYRad * 1.25f)
            val innerSinY = sin(-rotYRad * 1.25f)
            for (i in mesh.innerNodes.indices) {
                val p = mesh.innerNodes[i]
                val x1 = p.x * innerCosY + p.z * innerSinY
                val z1 = -p.x * innerSinY + p.z * innerCosY
                val y2 = p.y * cosX - z1 * sinX
                val z2 = p.y * sinX + z1 * cosX
                projBuffers.ix[i] = cx + x1 * innerR
                projBuffers.iy[i] = cy + y2 * innerR
                projBuffers.iz[i] = z2
            }

            // 1. Deep radial cosmic ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = if (resolvedPhase == JarvisVisualPhase.READY) 0.28f else 0.36f),
                        orbitColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = (minDim * 0.50f).coerceAtLeast(1f)
                ),
                radius = (minDim * 0.50f).coerceAtLeast(1f),
                center = center
            )

            // 2. Back halves of the 3 dual-track tilted atomic orbital rings + back photon beads
            for (spec in orbitSpecs) {
                drawAtomicOrbitHalf(
                    cx = cx,
                    cy = cy,
                    minDim = minDim,
                    spec = spec,
                    isFrontHalf = false,
                    orbitPhaseRad = orbitPhaseRad,
                    orbitColor = orbitColor,
                    orbitHighlight = orbitHighlight,
                    path = reusablePath
                )
            }

            // 3. Translucent volumetric glowing outer sphere body + luminous rim + subtle meridian arcs
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.26f),
                        coreDeep.copy(alpha = 0.42f),
                        coreColor.copy(alpha = 0.24f),
                        coreHighlight.copy(alpha = 0.34f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = (sphereR * 1.04f).coerceAtLeast(1f)
                ),
                radius = (sphereR * 1.04f).coerceAtLeast(1f),
                center = center
            )
            // Outer atmospheric rim bloom
            drawCircle(
                color = coreColor.copy(alpha = 0.40f),
                radius = sphereR,
                center = center,
                style = Stroke(width = 4.2.dp.toPx())
            )
            drawCircle(
                color = coreHighlight.copy(alpha = 0.72f),
                radius = sphereR,
                center = center,
                style = Stroke(width = 1.25.dp.toPx())
            )
            // Subtle sweeping latitude/longitude plasma arcs
            drawSphereEnergyArcs(
                cx = cx,
                cy = cy,
                sphereR = sphereR,
                rotYRad = rotYRad,
                coreColor = coreColor,
                coreHighlight = coreHighlight,
                path = reusablePath
            )

            // 4. Back-hemisphere 3D neural web (curved quadratic Bézier fibers) + dim back nodes + stardust
            for (edge in mesh.outerEdges) {
                val za = projBuffers.oz[edge.a]
                val zb = projBuffers.oz[edge.b]
                val avgZ = (za + zb) * 0.5f
                if (avgZ >= 0f) continue
                drawCurvedNeuralFiber(
                    cx = cx,
                    cy = cy,
                    x1 = projBuffers.ox[edge.a],
                    y1 = projBuffers.oy[edge.a],
                    x2 = projBuffers.ox[edge.b],
                    y2 = projBuffers.oy[edge.b],
                    color = coreColor.copy(alpha = (0.14f + (avgZ + 1f) * 0.14f).coerceIn(0.08f, 0.28f)),
                    strokeWidth = 0.85.dp.toPx(),
                    bowFactor = 0.10f,
                    path = reusablePath
                )
            }
            for (i in mesh.outerNodes.indices) {
                val z = projBuffers.oz[i]
                if (z >= 0f) continue
                val depthFactor = ((z + 1f) * 0.5f).coerceIn(0f, 1f)
                val pt = Offset(projBuffers.ox[i], projBuffers.oy[i])
                drawCircle(
                    color = coreColor.copy(alpha = (0.16f + depthFactor * 0.20f).coerceIn(0f, 1f)),
                    radius = (2.2f + depthFactor * 2.0f).dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = coreHighlight.copy(alpha = (0.30f + depthFactor * 0.25f).coerceIn(0f, 1f)),
                    radius = (0.8f + depthFactor * 0.7f).dp.toPx(),
                    center = pt
                )
            }
            for (dust in mesh.stardust) {
                val x1 = dust.x * cosY + dust.z * sinY
                val z1 = -dust.x * sinY + dust.z * cosY
                val y2 = dust.y * cosX - z1 * sinX
                val z2 = dust.y * sinX + z1 * cosX
                if (z2 >= 0f) continue
                val twinkle = computeSafeStardustTwinkle(synapseWave, dust.phase)
                drawCircle(
                    color = coreHighlight.copy(alpha = (0.18f * twinkle).coerceIn(0f, 1f)),
                    radius = dust.sizeDp.dp.toPx(),
                    center = Offset(cx + x1 * sphereR, cy + y2 * sphereR)
                )
            }

            // 5. Inner concentric luminous shell + inner web filaments
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreHighlight.copy(alpha = 0.35f),
                        coreColor.copy(alpha = 0.18f),
                        coreDeep.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = (innerR * 1.15f).coerceAtLeast(1f)
                ),
                radius = (innerR * 1.15f).coerceAtLeast(1f),
                center = center
            )
            drawCircle(
                color = coreHighlight.copy(alpha = 0.62f),
                radius = innerR,
                center = center,
                style = Stroke(width = 1.1.dp.toPx())
            )
            for (edge in mesh.innerEdges) {
                drawLine(
                    color = coreHighlight.copy(alpha = 0.42f),
                    start = Offset(projBuffers.ix[edge.a], projBuffers.iy[edge.a]),
                    end = Offset(projBuffers.ix[edge.b], projBuffers.iy[edge.b]),
                    strokeWidth = 0.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 6. Blinding white-hot singularity core + phase-specific kinetic cues
            val coreR = sphereR * 0.22f * coreBreath * (1f + rmsAnim * 0.22f)
            if (resolvedPhase == JarvisVisualPhase.LISTENING || resolvedPhase == JarvisVisualPhase.SPEAKING) {
                for (rIdx in 0..1) {
                    val p = ((synapseWave + rIdx * 0.5f) % 1f)
                    val ripR = innerR * 0.7f + p * (sphereR * 0.92f + rmsAnim * sphereR * 0.28f)
                    drawCircle(
                        color = coreHighlight.copy(alpha = ((1f - p) * (0.48f + rmsAnim * 0.28f)).coerceIn(0f, 1f)),
                        radius = ripR,
                        center = center,
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }
            }
            if (resolvedPhase == JarvisVisualPhase.SCREEN_VISION) {
                val scanY = cy - sphereR * 0.86f + (sin(synapseWave * PI.toFloat() * 2f) * 0.5f + 0.5f) * (sphereR * 1.72f)
                val dyNorm = ((scanY - cy) / sphereR).coerceIn(-0.98f, 0.98f)
                val halfSpan = sphereR * sqrt((1f - dyNorm * dyNorm).coerceAtLeast(0f))
                drawLine(
                    color = coreHighlight.copy(alpha = 0.30f),
                    start = Offset(cx - halfSpan, scanY),
                    end = Offset(cx + halfSpan, scanY),
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.90f),
                    start = Offset(cx - halfSpan, scanY),
                    end = Offset(cx + halfSpan, scanY),
                    strokeWidth = 1.7.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        coreHighlight.copy(alpha = 0.96f),
                        coreColor.copy(alpha = 0.88f),
                        coreColor.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = (coreR * 2.4f).coerceAtLeast(1f)
                ),
                radius = (coreR * 2.4f).coerceAtLeast(1f),
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = coreR * 0.62f,
                center = center
            )

            // 7. Front-hemisphere 3D neural web + starburst synapse nodes + front stardust
            val isSynapseActive = resolvedPhase == JarvisVisualPhase.AI_THINKING ||
                resolvedPhase == JarvisVisualPhase.VOICE_UPLOAD ||
                resolvedPhase == JarvisVisualPhase.EXECUTING
            for ((edgeIdx, edge) in mesh.outerEdges.withIndex()) {
                val za = projBuffers.oz[edge.a]
                val zb = projBuffers.oz[edge.b]
                val avgZ = (za + zb) * 0.5f
                if (avgZ < 0f) continue
                val waveHit = if (isSynapseActive) {
                    val dist = kotlin.math.abs(((edgeIdx.toFloat() / mesh.outerEdges.size) - synapseWave + 1.5f) % 1f - 0.5f)
                    (1f - (dist / 0.14f)).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val baseAlpha = (0.34f + avgZ * 0.48f).coerceIn(0.28f, 0.88f)
                // Soft outer filament bloom
                drawCurvedNeuralFiber(
                    cx = cx,
                    cy = cy,
                    x1 = projBuffers.ox[edge.a],
                    y1 = projBuffers.oy[edge.a],
                    x2 = projBuffers.ox[edge.b],
                    y2 = projBuffers.oy[edge.b],
                    color = coreColor.copy(alpha = (baseAlpha * 0.42f + waveHit * 0.35f).coerceIn(0f, 1f)),
                    strokeWidth = (2.8f + waveHit * 2.0f).dp.toPx(),
                    bowFactor = 0.11f,
                    path = reusablePath
                )
                // Crisp bright neural fiber
                drawCurvedNeuralFiber(
                    cx = cx,
                    cy = cy,
                    x1 = projBuffers.ox[edge.a],
                    y1 = projBuffers.oy[edge.a],
                    x2 = projBuffers.ox[edge.b],
                    y2 = projBuffers.oy[edge.b],
                    color = if (waveHit > 0.25f) Color.White.copy(alpha = (0.6f + waveHit * 0.38f).coerceIn(0f, 1f)) else coreHighlight.copy(alpha = baseAlpha.coerceIn(0f, 1f)),
                    strokeWidth = (1.05f + waveHit * 0.65f).dp.toPx(),
                    bowFactor = 0.11f,
                    path = reusablePath
                )
            }
            for (i in mesh.outerNodes.indices) {
                val z = projBuffers.oz[i]
                if (z < 0f) continue
                val pt = Offset(projBuffers.ox[i], projBuffers.oy[i])
                val nodeGlowR = (4.8f + z * 6.5f).dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f),
                            coreHighlight.copy(alpha = 0.72f),
                            coreColor.copy(alpha = 0.30f),
                            Color.Transparent
                        ),
                        center = pt,
                        radius = nodeGlowR.coerceAtLeast(1f)
                    ),
                    radius = nodeGlowR.coerceAtLeast(1f),
                    center = pt
                )
                drawCircle(
                    color = Color.White,
                    radius = (1.25f + z * 1.1f).dp.toPx(),
                    center = pt
                )
                // Delicate 4-point starburst sparkle on brightest front synapse nodes
                if (z > 0.56f) {
                    val spark = (3.4f + z * 3.8f).dp.toPx()
                    val sparkColor = Color.White.copy(alpha = (z - 0.40f).coerceIn(0.2f, 0.78f))
                    drawLine(sparkColor, Offset(pt.x - spark, pt.y), Offset(pt.x + spark, pt.y), 0.75.dp.toPx(), StrokeCap.Round)
                    drawLine(sparkColor, Offset(pt.x, pt.y - spark), Offset(pt.x, pt.y + spark), 0.75.dp.toPx(), StrokeCap.Round)
                }
            }
            for (dust in mesh.stardust) {
                val x1 = dust.x * cosY + dust.z * sinY
                val z1 = -dust.x * sinY + dust.z * cosY
                val y2 = dust.y * cosX - z1 * sinX
                val z2 = dust.y * sinX + z1 * cosX
                if (z2 < 0f) continue
                val twinkle = computeSafeStardustTwinkle(synapseWave, dust.phase)
                drawCircle(
                    color = Color.White.copy(alpha = ((0.30f + z2 * 0.45f) * twinkle).coerceIn(0f, 1f)),
                    radius = (dust.sizeDp * (0.9f + z2 * 0.45f)).dp.toPx(),
                    center = Offset(cx + x1 * sphereR, cy + y2 * sphereR)
                )
            }

            // 8. Front halves of the 3 dual-track atomic orbital rings crossing IN FRONT of the sphere
            for (spec in orbitSpecs) {
                drawAtomicOrbitHalf(
                    cx = cx,
                    cy = cy,
                    minDim = minDim,
                    spec = spec,
                    isFrontHalf = true,
                    orbitPhaseRad = orbitPhaseRad,
                    orbitColor = orbitColor,
                    orbitHighlight = orbitHighlight,
                    path = reusablePath
                )
            }

            // Extra subtle orbiting accent halo when Screen Cast Vision is LIVE
            if (screenCastEnabled && resolvedPhase != JarvisVisualPhase.SHIELD_ALERT) {
                drawCircle(
                    color = orbitHighlight.copy(alpha = 0.25f),
                    radius = minDim * 0.492f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        // Only show a minimal icon when microphone permission is missing; keep core pure plasma otherwise.
        if (!micGranted) {
            Icon(
                imageVector = Icons.Rounded.MicOff,
                contentDescription = "Grant microphone permission",
                tint = Color(0xFF0A0500).copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private data class Vec3(val x: Float, val y: Float, val z: Float)
private data class MeshEdge(val a: Int, val b: Int)
private data class StardustSpec(val x: Float, val y: Float, val z: Float, val sizeDp: Float, val phase: Float)
private data class AtomicOrbitSpec(
    val tiltDeg: Float,
    val majorOuter: Float,
    val majorInner: Float,
    val squash: Float,
    val speedMul: Float,
    val phaseOffset: Float
)

private class NeuralSphereGeometry(
    val outerNodes: List<Vec3>,
    val outerEdges: List<MeshEdge>,
    val innerNodes: List<Vec3>,
    val innerEdges: List<MeshEdge>,
    val stardust: List<StardustSpec>
) {
    companion object {
        fun build(): NeuralSphereGeometry {
            val outer = buildFibonacciSphere(30)
            val outerEdges = connectNear(outer, maxChord = 0.78f)
            val inner = buildFibonacciSphere(14)
            val innerEdges = connectNear(inner, maxChord = 0.96f)
            val dust = mutableListOf<StardustSpec>()
            val goldenAngle = 2.39996323f
            for (i in 0 until 72) {
                val t = (i + 0.5f) / 72f
                val y = 1f - 2f * t
                val r = sqrt((1f - y * y).coerceAtLeast(0f))
                val theta = i * goldenAngle * 1.7f
                val radiusScale = 0.30f + ((i * 37) % 68) / 100f
                dust.add(
                    StardustSpec(
                        x = cos(theta) * r * radiusScale,
                        y = y * radiusScale,
                        z = sin(theta) * r * radiusScale,
                        sizeDp = 0.7f + ((i * 19) % 10) * 0.08f,
                        phase = (i * 0.63f) % (PI.toFloat() * 2f)
                    )
                )
            }
            return NeuralSphereGeometry(outer, outerEdges, inner, innerEdges, dust)
        }

        private fun buildFibonacciSphere(count: Int): List<Vec3> {
            val list = ArrayList<Vec3>(count)
            val goldenAngle = PI * (3.0 - sqrt(5.0))
            for (i in 0 until count) {
                val y = 1.0 - (i.toDouble() / (count - 1).coerceAtLeast(1)) * 2.0
                val radius = sqrt((1.0 - y * y).coerceAtLeast(0.0))
                val theta = goldenAngle * i
                list.add(Vec3((cos(theta) * radius).toFloat(), y.toFloat(), (sin(theta) * radius).toFloat()))
            }
            return list
        }

        private fun connectNear(nodes: List<Vec3>, maxChord: Float): List<MeshEdge> {
            val edges = mutableListOf<MeshEdge>()
            val maxSq = maxChord * maxChord
            for (i in nodes.indices) {
                for (j in i + 1 until nodes.size) {
                    val dx = nodes[i].x - nodes[j].x
                    val dy = nodes[i].y - nodes[j].y
                    val dz = nodes[i].z - nodes[j].z
                    if (dx * dx + dy * dy + dz * dz <= maxSq) {
                        edges.add(MeshEdge(i, j))
                    }
                }
            }
            return edges
        }
    }
}

private class NeuralProjectionBuffers(outerCount: Int, innerCount: Int) {
    val ox = FloatArray(outerCount)
    val oy = FloatArray(outerCount)
    val oz = FloatArray(outerCount)
    val ix = FloatArray(innerCount)
    val iy = FloatArray(innerCount)
    val iz = FloatArray(innerCount)
}

private fun DrawScope.drawCurvedNeuralFiber(
    cx: Float,
    cy: Float,
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    color: Color,
    strokeWidth: Float,
    bowFactor: Float,
    path: Path
) {
    val mx = (x1 + x2) * 0.5f
    val my = (y1 + y2) * 0.5f
    val ctrlX = mx + (mx - cx) * bowFactor
    val ctrlY = my + (my - cy) * bowFactor
    path.reset()
    path.moveTo(x1, y1)
    path.quadraticBezierTo(ctrlX, ctrlY, x2, y2)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawSphereEnergyArcs(
    cx: Float,
    cy: Float,
    sphereR: Float,
    rotYRad: Float,
    coreColor: Color,
    coreHighlight: Color,
    path: Path
) {
    val tilts = floatArrayOf(-26f, 22f, 68f)
    for (idx in tilts.indices) {
        val tiltRad = Math.toRadians(tilts[idx].toDouble()).toFloat()
        val ct = cos(tiltRad)
        val st = sin(tiltRad)
        val a = sphereR * 0.96f
        val b = sphereR * (0.34f + idx * 0.08f)
        val start = rotYRad + idx * 1.1f
        path.reset()
        val steps = 28
        for (s in 0..steps) {
            val t = start + (s.toFloat() / steps) * (PI.toFloat() * 1.35f)
            val lx = cos(t) * a
            val ly = sin(t) * b
            val px = cx + lx * ct - ly * st
            val py = cy + lx * st + ly * ct
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path = path,
            color = coreColor.copy(alpha = 0.24f),
            style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = path,
            color = coreHighlight.copy(alpha = 0.22f),
            style = Stroke(width = 0.65.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawAtomicOrbitHalf(
    cx: Float,
    cy: Float,
    minDim: Float,
    spec: AtomicOrbitSpec,
    isFrontHalf: Boolean,
    orbitPhaseRad: Float,
    orbitColor: Color,
    orbitHighlight: Color,
    path: Path
) {
    val tiltRad = Math.toRadians(spec.tiltDeg.toDouble()).toFloat()
    val ct = cos(tiltRad)
    val st = sin(tiltRad)
    val startT = if (isFrontHalf) 0f else PI.toFloat()
    val endT = if (isFrontHalf) PI.toFloat() else (PI.toFloat() * 2f)
    val steps = 40

    // Outer primary track + inner concentric twin track matching the reference image
    val tracks = floatArrayOf(spec.majorOuter, spec.majorInner)
    for ((trackIdx, majorFrac) in tracks.withIndex()) {
        val a = minDim * majorFrac
        val b = a * spec.squash
        path.reset()
        for (s in 0..steps) {
            val t = startT + (s.toFloat() / steps) * (endT - startT)
            val lx = cos(t) * a
            val ly = sin(t) * b
            val px = cx + lx * ct - ly * st
            val py = cy + lx * st + ly * ct
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        val depthAlpha = if (isFrontHalf) 1f else 0.42f
        val isOuterTrack = trackIdx == 0
        // Soft orbital bloom
        drawPath(
            path = path,
            color = orbitColor.copy(alpha = ((if (isOuterTrack) 0.34f else 0.20f) * depthAlpha).coerceIn(0f, 1f)),
            style = Stroke(width = (if (isOuterTrack) 5.2f else 3.0f).dp.toPx(), cap = StrokeCap.Round)
        )
        // Vivid main orbital ring
        drawPath(
            path = path,
            color = orbitColor.copy(alpha = ((if (isOuterTrack) 0.92f else 0.62f) * depthAlpha).coerceIn(0f, 1f)),
            style = Stroke(width = (if (isOuterTrack) 1.75f else 0.95f).dp.toPx(), cap = StrokeCap.Round)
        )
        // Razor-thin luminous highlight filament on front half
        if (isFrontHalf && isOuterTrack) {
            drawPath(
                path = path,
                color = orbitHighlight.copy(alpha = 0.72f),
                style = Stroke(width = 0.75.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Orbiting bright photon star beads
        val beadCount = if (isOuterTrack) 3 else 2
        for (bi in 0 until beadCount) {
            val rawAngle = orbitPhaseRad * spec.speedMul + spec.phaseOffset + bi * (PI.toFloat() * 2f / beadCount)
            var t = rawAngle % (PI.toFloat() * 2f)
            if (t < 0f) t += PI.toFloat() * 2f
            val beadFront = t < PI.toFloat()
            if (beadFront != isFrontHalf) continue

            val lx = cos(t) * a
            val ly = sin(t) * b
            val bx = cx + lx * ct - ly * st
            val by = cy + lx * st + ly * ct
            val bCenter = Offset(bx, by)
            val glowR = (if (isFrontHalf) (if (isOuterTrack) 8.5f else 5.5f) else 4.2f).dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isFrontHalf) 0.98f else 0.55f),
                        orbitHighlight.copy(alpha = if (isFrontHalf) 0.72f else 0.35f),
                        orbitColor.copy(alpha = if (isFrontHalf) 0.28f else 0.14f),
                        Color.Transparent
                    ),
                    center = bCenter,
                    radius = glowR.coerceAtLeast(1f)
                ),
                radius = glowR.coerceAtLeast(1f),
                center = bCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = if (isFrontHalf) 0.98f else 0.60f),
                radius = (if (isOuterTrack) 1.85f else 1.25f).dp.toPx(),
                center = bCenter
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
