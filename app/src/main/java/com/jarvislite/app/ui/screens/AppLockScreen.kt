package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.security.AppLockManager
import com.jarvislite.app.security.BiometricHardwareStatus
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary
import kotlinx.coroutines.delay

/**
 * Full-screen Apple-Passcode + Stark Gold-Cyan Biometric Lock Screen.
 * Supports Fingerprint unlock (Owner) and multi-user salted SHA-256 Passcodes (4–8 digits).
 */
@Composable
fun AppLockScreen(
    uiState: AssistantUiState,
    onUnlockWithPasscode: (String) -> Pair<Boolean, String>,
    onTriggerFingerprint: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    var cooldownSec by remember { mutableStateOf(0) }
    val fingerprintAvailable = uiState.fingerprintUnlockEnabled &&
        uiState.biometricStatus == BiometricHardwareStatus.READY
    val hasAnyPasscode = uiState.allowedPasscodeUsers.any { it.enabled }

    // Auto-trigger native Fingerprint prompt once on entry if available.
    LaunchedEffect(fingerprintAvailable) {
        if (fingerprintAvailable) {
            delay(180L)
            onTriggerFingerprint()
        }
    }

    // Live countdown during lockout cooldown.
    LaunchedEffect(uiState.appLockLockoutUntilMs) {
        while (true) {
            val remaining = uiState.appLockLockoutUntilMs - System.currentTimeMillis()
            if (remaining <= 0L) {
                cooldownSec = 0
                break
            }
            cooldownSec = ((remaining + 999L) / 1000L).toInt()
            delay(250L)
        }
    }

    fun submitPin(pin: String) {
        if (cooldownSec > 0) {
            errorMsg = "Wait ${cooldownSec}s before trying again."
            return
        }
        val (ok, msg) = onUnlockWithPasscode(pin)
        if (!ok) {
            errorMsg = msg
            enteredPin = ""
        } else {
            errorMsg = ""
            enteredPin = ""
        }
    }

    fun onDigit(d: String) {
        if (cooldownSec > 0) return
        if (enteredPin.length >= AppLockManager.MAX_PIN_LENGTH) return
        errorMsg = ""
        val next = enteredPin + d
        enteredPin = next
        // Instant unlock once the entered digits match any allowed user's 4–8 digit PIN.
        if (next.length >= AppLockManager.MIN_PIN_LENGTH) {
            val matched = AppLockManager.matchPasscodeUser(next, uiState.allowedPasscodeUsers)
            if (matched != null) {
                onUnlockWithPasscode(next)
                enteredPin = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF061B33), Color(0xFF030B18), StarkBgDeep),
                    radius = 1200f
                )
            )
            .padding(horizontal = 28.dp, vertical = 32.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Shield + Title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(StarkNeonCyan.copy(alpha = 0.12f))
                        .border(1.5.dp, StarkMarkGold.copy(alpha = 0.72f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = StarkNeonCyan,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    text = "J.A.R.V.I.S. LOCKED",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = StarkTextPrimary
                )
                Text(
                    text = when {
                        fingerprintAvailable && hasAnyPasscode -> "Use Fingerprint or Allowed Passcode"
                        fingerprintAvailable -> "Touch Fingerprint Sensor to Unlock"
                        else -> "Enter Your Allowed Passcode (4–8 digits)"
                    },
                    fontSize = 12.5.sp,
                    color = StarkTextSecondary,
                    textAlign = TextAlign.Center
                )
                if (fingerprintAvailable) {
                    Surface(
                        color = StarkEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, StarkEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable { onTriggerFingerprint() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = "Unlock with Fingerprint",
                                tint = StarkEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Unlock with Fingerprint",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StarkEmerald
                            )
                        }
                    }
                }
            }

            // Center PIN dots + feedback
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hasAnyPasscode) {
                    val dotsCount = maxOf(4, enteredPin.length).coerceAtMost(AppLockManager.MAX_PIN_LENGTH)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(dotsCount) { idx ->
                            val filled = idx < enteredPin.length
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (filled) StarkNeonCyan else Color.White.copy(alpha = 0.10f)
                                    )
                                    .border(
                                        1.2.dp,
                                        if (filled) StarkMarkGold else Color.White.copy(alpha = 0.35f),
                                        CircleShape
                                    )
                            )
                        }
                    }
                }

                if (cooldownSec > 0) {
                    Text(
                        text = "Locked for ${cooldownSec}s due to repeated wrong attempts",
                        fontSize = 12.sp,
                        color = StarkCrimson,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                } else if (errorMsg.isNotBlank()) {
                    Text(
                        text = errorMsg,
                        fontSize = 12.sp,
                        color = StarkCrimson,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                } else if (hasAnyPasscode) {
                    Text(
                        text = if (enteredPin.length >= AppLockManager.MIN_PIN_LENGTH) {
                            "Tap ✓ to verify or keep typing"
                        } else {
                            "Owner & allowed user passcodes accepted"
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = StarkTextSecondary.copy(alpha = 0.72f)
                    )
                }
            }

            // Bottom Circular Apple-Style Keypad
            if (hasAnyPasscode) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9")
                    ).forEach { rowDigits ->
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            rowDigits.forEach { digit ->
                                KeypadCircleButton(label = digit, onClick = { onDigit(digit) })
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (fingerprintAvailable) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(70.dp)
                                    .clip(CircleShape)
                                    .background(StarkEmerald.copy(alpha = 0.14f))
                                    .border(1.dp, StarkEmerald.copy(alpha = 0.45f), CircleShape)
                                    .clickable { onTriggerFingerprint() }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = "Fingerprint",
                                    tint = StarkEmerald,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(70.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = enteredPin.length >= AppLockManager.MIN_PIN_LENGTH) {
                                        submitPin(enteredPin)
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Submit passcode",
                                    tint = if (enteredPin.length >= AppLockManager.MIN_PIN_LENGTH) {
                                        StarkNeonCyan
                                    } else {
                                        Color.White.copy(alpha = 0.18f)
                                    },
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        KeypadCircleButton(label = "0", onClick = { onDigit("0") })

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .clickable(enabled = enteredPin.isNotEmpty()) {
                                    enteredPin = enteredPin.dropLast(1)
                                    errorMsg = ""
                                }
                        ) {
                            Text(
                                text = "⌫",
                                fontSize = 24.sp,
                                color = if (enteredPin.isNotEmpty()) StarkTextPrimary else StarkTextSecondary.copy(alpha = 0.4f)
                            )
                        }
                    }

                    if (fingerprintAvailable && enteredPin.length >= AppLockManager.MIN_PIN_LENGTH) {
                        Surface(
                            color = StarkNeonCyan.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.55f)),
                            modifier = Modifier.clickable { submitPin(enteredPin) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = StarkNeonCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Unlock with Passcode",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StarkNeonCyan
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            } else {
                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }
}

@Composable
private fun KeypadCircleButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(70.dp)
            .clip(CircleShape)
            .background(Color(0xFF101B2D).copy(alpha = 0.82f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            color = StarkTextPrimary
        )
    }
}
