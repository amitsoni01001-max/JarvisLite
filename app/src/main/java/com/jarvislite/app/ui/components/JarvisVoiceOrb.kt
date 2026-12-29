package com.jarvislite.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.PrimaryCobaltContainer
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisVoiceOrb(
    isListening: Boolean,
    isProcessing: Boolean,
    micGranted: Boolean,
    voiceRmsLevel: Float,
    partialTranscript: String,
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
    val infinite = rememberInfiniteTransition(label = "jarvis_orb")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening || isProcessing) 2600 else 9000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )
    val idleBreath by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )
    val rmsAnim by animateFloatAsState(
        targetValue = if (isListening) voiceRmsLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "orb_rms"
    )

    val coreColor = when {
        !micGranted -> Color(0xFF64748B)
        isListening -> StatusActiveGreen
        isProcessing -> StatusWarningAmber
        else -> PrimaryCobalt
    }
    val accentColor = when {
        !micGranted -> Color(0xFF94A3B8)
        isListening -> Color(0xFF34D399)
        isProcessing -> Color(0xFFFBBF24)
        else -> Color(0xFF38BDF8)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Animated Jarvis Holographic Orb (134dp compact footprint)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(134.dp)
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
            Canvas(modifier = Modifier.size(134.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = size.minDimension * 0.34f
                val haloRadius = baseRadius * (1.18f + rmsAnim * 0.32f) * idleBreath

                // Reactive outer glow halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.28f + rmsAnim * 0.22f), Color.Transparent),
                        center = center,
                        radius = haloRadius * 1.15f
                    ),
                    radius = haloRadius * 1.15f,
                    center = center
                )

                // Outer rotating segmented orbital ring
                val outerR = baseRadius * 1.28f
                val outerTopLeft = Offset(center.x - outerR, center.y - outerR)
                val outerSize = Size(outerR * 2f, outerR * 2f)
                drawArc(
                    color = accentColor.copy(alpha = if (isListening || isProcessing) 0.9f else 0.55f),
                    startAngle = spinAngle,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = coreColor.copy(alpha = 0.45f),
                    startAngle = spinAngle + 180f,
                    sweepAngle = 95f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Counter-rotating inner precision ring
                val innerR = baseRadius * 1.11f
                val innerTopLeft = Offset(center.x - innerR, center.y - innerR)
                val innerSize = Size(innerR * 2f, innerR * 2f)
                drawArc(
                    color = coreColor.copy(alpha = 0.35f),
                    startAngle = -spinAngle * 1.2f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Main orb sphere
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor, coreColor),
                        center = Offset(center.x - baseRadius * 0.28f, center.y - baseRadius * 0.28f),
                        radius = baseRadius * 1.4f
                    ),
                    radius = baseRadius * (1f + rmsAnim * 0.08f),
                    center = center
                )
            }

            if (isProcessing && !isListening) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.8.dp,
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
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        // Concise live status line
        val statusText = when {
            !micGranted -> "Tap orb to grant microphone permission"
            isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
            isListening -> "Listening (${selectedLocale.tag})... Speak now"
            isProcessing -> "Thinking with Gemini..."
            handsFreeMode -> "Auto-Listen ON · Tap orb to talk"
            else -> "Tap orb to speak Hindi, Hinglish or English"
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isListening) StatusActiveGreen else TextSecondary,
            fontWeight = if (isListening) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Compact single row: Locale | Auto-Listen | Google Mic Popup Fallback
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
                        text = "Auto-Listen",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StatusActiveGreenBg,
                    selectedLabelColor = StatusActiveGreen,
                    selectedLeadingIconColor = StatusActiveGreen
                )
            )

            Surface(
                color = PrimaryCobaltContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable { onOpenGoogleMicPopup() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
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
