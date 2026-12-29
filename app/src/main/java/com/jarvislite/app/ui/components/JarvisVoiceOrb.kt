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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.PrimaryCobaltContainer
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.StatusWarningAmberBg
import com.jarvislite.app.ui.theme.TextPrimary
import com.jarvislite.app.ui.theme.TextSecondary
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
    onLocaleSelected: (SpeechLocaleOption) -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onToggleListening: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenGoogleMicPopup: () -> Unit,
    modifier: Modifier = Modifier
) {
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
        isListening -> Color(0xFF065F46)
        isProcessing -> Color(0xFF92400E)
        else -> JarvisDeepCore
    }
    val targetCoreMid = when {
        !micGranted -> Color(0xFF64748B)
        isListening -> StatusActiveGreen
        isProcessing -> StatusWarningAmber
        else -> JarvisElectricBlue
    }
    val targetAccent = when {
        !micGranted -> Color(0xFF94A3B8)
        isHearingSpeech -> Color(0xFF6EE7B7)
        isListening -> Color(0xFF34D399)
        isProcessing -> Color(0xFFFBBF24)
        else -> JarvisCyan
    }
    val targetSecondary = when {
        !micGranted -> Color(0xFFCBD5E1)
        isListening -> Color(0xFF10B981)
        isProcessing -> Color(0xFFF59E0B)
        else -> JarvisIndigo
    }

    val coreDeep by animateColorAsState(targetCoreDeep, tween(320), label = "core_deep")
    val coreMid by animateColorAsState(targetCoreMid, tween(320), label = "core_mid")
    val accent by animateColorAsState(targetAccent, tween(280), label = "core_accent")
    val secondary by animateColorAsState(targetSecondary, tween(320), label = "core_secondary")

    val heroBorderColor = when {
        isListening -> StatusActiveGreen.copy(alpha = 0.45f)
        isProcessing -> StatusWarningAmber.copy(alpha = 0.45f)
        else -> JarvisHeroBorder
    }

    val statusPillLabel = when {
        !micGranted -> "MIC NEEDED"
        isListening && isHearingSpeech -> "HEARING VOICE"
        isListening -> "LISTENING"
        isProcessing -> "THINKING"
        handsFreeMode -> "AUTO-LISTEN"
        else -> "READY"
    }
    val statusPillBg = when {
        !micGranted -> Color(0xFFF1F5F9)
        isListening -> StatusActiveGreenBg
        isProcessing -> StatusWarningAmberBg
        handsFreeMode -> Color(0xFFECFEFF)
        else -> PrimaryCobaltContainer.copy(alpha = 0.72f)
    }
    val statusPillFg = when {
        !micGranted -> Color(0xFF475569)
        isListening -> StatusActiveGreen
        isProcessing -> StatusWarningAmber
        handsFreeMode -> Color(0xFF0E7490)
        else -> PrimaryCobalt
    }

    val captionText = when {
        !micGranted -> "Tap orb to grant microphone permission"
        isListening && isHearingSpeech && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
        isListening && isHearingSpeech -> "Capturing your command..."
        isListening && partialTranscript.isNotBlank() -> partialTranscript
        isListening -> "Speak Hindi, Hinglish, or English..."
        isProcessing -> "Processing with Gemini..."
        handsFreeMode -> "$activeEngineLabel · Hands-Free ON"
        else -> "$activeEngineLabel · Tap orb to talk"
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, heroBorderColor),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White, JarvisHeroTint)
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Cinematic 152dp Arc-Reactor Holographic Orb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(152.dp)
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
                    Canvas(modifier = Modifier.size(152.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val minDim = size.minDimension
                        val coreR = minDim * 0.255f
                        val eqBaseR = minDim * 0.305f
                        val innerArcR = minDim * 0.382f
                        val tickR = minDim * 0.435f
                        val plasmaR = minDim * 0.455f

                        // Multi-stop pulsing ambient halo
                        val haloR = minDim * (0.485f + rmsAnim * 0.06f) * idleBreath.coerceAtMost(1.03f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (isListening) 0.34f else 0.22f),
                                    secondary.copy(alpha = 0.09f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = haloR
                            ),
                            radius = haloR,
                            center = center
                        )

                        // Subtle precision blueprint guide ring
                        drawCircle(
                            color = coreMid.copy(alpha = 0.14f),
                            radius = plasmaR * 1.04f,
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // 36-tick rotating HUD dial (4 bright cardinal ticks)
                        rotate(degrees = spinAngle * 0.32f, pivot = center) {
                            for (i in 0 until 36) {
                                val rad = Math.toRadians((i * 10).toDouble())
                                val isCardinal = i % 9 == 0
                                val isMajor = i % 3 == 0
                                val len = when {
                                    isCardinal -> 7.5.dp.toPx()
                                    isMajor -> 4.8.dp.toPx()
                                    else -> 2.8.dp.toPx()
                                }
                                val inner = tickR - len * 0.5f
                                val outer = tickR + len * 0.5f
                                val sx = center.x + (cos(rad) * inner).toFloat()
                                val sy = center.y + (sin(rad) * inner).toFloat()
                                val ex = center.x + (cos(rad) * outer).toFloat()
                                val ey = center.y + (sin(rad) * outer).toFloat()
                                drawLine(
                                    color = when {
                                        isCardinal -> accent.copy(alpha = 0.9f)
                                        isMajor -> coreMid.copy(alpha = 0.45f)
                                        else -> coreMid.copy(alpha = 0.22f)
                                    },
                                    start = Offset(sx, sy),
                                    end = Offset(ex, ey),
                                    strokeWidth = if (isCardinal) 2.2.dp.toPx() else 1.2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        // Outer plasma SweepGradient comet ring
                        val plasmaTopLeft = Offset(center.x - plasmaR, center.y - plasmaR)
                        val plasmaSize = Size(plasmaR * 2f, plasmaR * 2f)
                        val plasmaBrush = Brush.sweepGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.1f),
                                accent,
                                coreMid,
                                secondary.copy(alpha = 0.85f),
                                accent.copy(alpha = 0.1f)
                            ),
                            center = center
                        )
                        rotate(degrees = spinAngle, pivot = center) {
                            drawArc(
                                brush = plasmaBrush,
                                startAngle = 0f,
                                sweepAngle = 145f,
                                useCenter = false,
                                topLeft = plasmaTopLeft,
                                size = plasmaSize,
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = accent.copy(alpha = if (isListening || isProcessing) 0.82f else 0.52f),
                                startAngle = 190f,
                                sweepAngle = 82f,
                                useCenter = false,
                                topLeft = plasmaTopLeft,
                                size = plasmaSize,
                                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        // Counter-rotating inner triple-segment arc
                        val innerTopLeft = Offset(center.x - innerArcR, center.y - innerArcR)
                        val innerSize = Size(innerArcR * 2f, innerArcR * 2f)
                        rotate(degrees = -spinAngle * 1.35f, pivot = center) {
                            for (k in 0..2) {
                                drawArc(
                                    color = (if (k == 0) accent else coreMid).copy(
                                        alpha = if (isListening || isProcessing) 0.72f else 0.42f
                                    ),
                                    startAngle = k * 120f,
                                    sweepAngle = 66f,
                                    useCenter = false,
                                    topLeft = innerTopLeft,
                                    size = innerSize,
                                    style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }

                        // 24-bar 360-degree reactive audio equalizer ring
                        val barCount = 24
                        for (i in 0 until barCount) {
                            val angleDeg = i * (360f / barCount)
                            val rad = Math.toRadians(angleDeg.toDouble())
                            val wave = (sin(eqPhase + i * 0.65f) * 0.5f + 0.5f)
                            val barLen = when {
                                isHearingSpeech -> (4f + rmsAnim * 13f + wave * 5f).dp.toPx()
                                isListening -> (3.5f + rmsAnim * 9f + wave * 3.5f).dp.toPx()
                                isProcessing -> (2.8f + wave * 4.5f).dp.toPx()
                                else -> (2.4f + wave * 2.0f).dp.toPx()
                            }
                            val sx = center.x + (cos(rad) * eqBaseR).toFloat()
                            val sy = center.y + (sin(rad) * eqBaseR).toFloat()
                            val ex = center.x + (cos(rad) * (eqBaseR + barLen)).toFloat()
                            val ey = center.y + (sin(rad) * (eqBaseR + barLen)).toFloat()
                            drawLine(
                                color = if (isListening) accent.copy(alpha = 0.85f) else coreMid.copy(alpha = 0.42f),
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = 2.3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // 3D Glass Sphere Core
                        val scaledCoreR = coreR * (1f + rmsAnim * 0.085f) * if (isListening) 1.02f else 1f
                        drawCircle(
                            color = coreDeep.copy(alpha = 0.16f),
                            radius = scaledCoreR + 4.dp.toPx(),
                            center = center
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFFFFF).copy(alpha = 0.92f),
                                    accent,
                                    coreMid,
                                    coreDeep
                                ),
                                center = Offset(
                                    center.x - scaledCoreR * 0.30f,
                                    center.y - scaledCoreR * 0.32f
                                ),
                                radius = scaledCoreR * 1.48f
                            ),
                            radius = scaledCoreR,
                            center = center
                        )

                        // Crisp inner rim highlight
                        drawCircle(
                            color = Color.White.copy(alpha = 0.42f),
                            radius = scaledCoreR - 1.dp.toPx(),
                            center = center,
                            style = Stroke(width = 1.2.dp.toPx())
                        )

                        // Top-left specular glass sheen arc
                        val sheenR = scaledCoreR * 0.72f
                        drawArc(
                            color = Color.White.copy(alpha = 0.48f),
                            startAngle = 205f,
                            sweepAngle = 72f,
                            useCenter = false,
                            topLeft = Offset(center.x - sheenR, center.y - sheenR),
                            size = Size(sheenR * 2f, sheenR * 2f),
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Center Icon / Spinner
                    if (isProcessing && !isListening) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(32.dp)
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
                            modifier = Modifier.size((34f + rmsAnim * 5f).dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Glowing Status Pill Badge
                Surface(
                    color = statusPillBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, statusPillFg.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusPillFg.copy(alpha = if (isListening || isProcessing) 1f else 0.75f))
                        )
                        Text(
                            text = statusPillLabel,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            color = statusPillFg
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                // Concise live transcript / engine caption
                Text(
                    text = captionText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isListening) StatusActiveGreen else TextPrimary.copy(alpha = 0.78f),
                    fontWeight = if (isListening && isHearingSpeech) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Compact Tactile Controls Row: Locale | Auto-Listen | Google Mic
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isHindi = selectedLocale == SpeechLocaleOption.HINGLISH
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
                            borderColor = JarvisHeroBorder,
                            selectedBorderColor = PrimaryCobalt.copy(alpha = 0.4f)
                        ),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryCobaltContainer,
                            selectedLabelColor = PrimaryCobalt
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
                            borderColor = JarvisHeroBorder,
                            selectedBorderColor = StatusActiveGreen.copy(alpha = 0.45f)
                        ),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StatusActiveGreenBg,
                            selectedLabelColor = StatusActiveGreen,
                            selectedLeadingIconColor = StatusActiveGreen
                        )
                    )

                    Surface(
                        color = PrimaryCobaltContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, PrimaryCobalt.copy(alpha = 0.25f)),
                        modifier = Modifier.clickable { onOpenGoogleMicPopup() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = PrimaryCobalt,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Google Mic",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrimaryCobalt
                            )
                        }
                    }
                }
            }
        }
    }
}
