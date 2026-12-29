package com.jarvislite.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.PrimaryCobaltContainer
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.SurfaceLight
import com.jarvislite.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PushToTalkSection(
    isListening: Boolean,
    isProcessing: Boolean,
    micGranted: Boolean,
    partialTranscript: String,
    selectedLocale: SpeechLocaleOption,
    onLocaleSelected: (SpeechLocaleOption) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onRequestMicPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentIsListening by rememberUpdatedState(isListening)
    val currentMicGranted by rememberUpdatedState(micGranted)
    val currentOnStart by rememberUpdatedState(onStartListening)
    val currentOnStop by rememberUpdatedState(onStopListening)
    val currentOnRequestMic by rememberUpdatedState(onRequestMicPermission)

    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Locale selector chips: Hindi/Hinglish (hi-IN) vs English (en-IN)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpeechLocaleOption.entries.forEach { option ->
                val selected = option == selectedLocale
                FilterChip(
                    selected = selected,
                    onClick = { onLocaleSelected(option) },
                    label = {
                        Text(
                            text = if (option == SpeechLocaleOption.HINGLISH) "hi-IN · Hinglish" else "en-IN · English",
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryCobaltContainer,
                        selectedLabelColor = PrimaryCobalt
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Large Push-to-Talk microphone button (supports hold-to-talk AND tap-to-toggle)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(144.dp)
        ) {
            if (isListening) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(StatusActiveGreen.copy(alpha = 0.18f))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .clip(CircleShape)
                        .background(PrimaryCobalt.copy(alpha = 0.08f))
                )
            }

            val buttonColor = when {
                !micGranted -> Color(0xFF64748B)
                isListening -> StatusActiveGreen
                isProcessing -> Color(0xFF2563EB)
                else -> PrimaryCobalt
            }

            Surface(
                shape = CircleShape,
                color = buttonColor,
                shadowElevation = if (isListening) 10.dp else 6.dp,
                border = BorderStroke(
                    width = 3.dp,
                    color = if (isListening) Color.White else Color.White.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .size(106.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isListening) {
                            "Stop listening"
                        } else {
                            "Push to talk microphone"
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                if (!currentMicGranted) {
                                    currentOnRequestMic()
                                    return@detectTapGestures
                                }
                                if (currentIsListening) {
                                    currentOnStop()
                                    return@detectTapGestures
                                }
                                val pressStartedAt = System.currentTimeMillis()
                                currentOnStart()
                                val released = tryAwaitRelease()
                                val heldMs = System.currentTimeMillis() - pressStartedAt
                                // Holding >= 450 ms acts as true Push-to-Talk; quick tap stays open.
                                if (released && heldMs >= 450L) {
                                    currentOnStop()
                                }
                            }
                        )
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isProcessing && !isListening) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(38.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (micGranted) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val statusLabel = when {
            !micGranted -> "Tap microphone to grant permission"
            isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
            isListening -> "Listening (${selectedLocale.tag})... Release or tap to stop"
            isProcessing -> "Thinking with Gemini..."
            else -> "Hold to Talk · or Tap (${selectedLocale.tag})"
        }

        Surface(
            color = if (isListening && partialTranscript.isNotBlank()) SurfaceLight else Color.Transparent,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isListening) StatusActiveGreen else TextSecondary,
                fontWeight = if (isListening) FontWeight.Medium else FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}
