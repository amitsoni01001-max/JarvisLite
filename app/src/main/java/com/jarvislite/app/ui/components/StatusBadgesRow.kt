package com.jarvislite.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.ui.theme.LocalStarkHudTheme
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.StatusWarningAmberBg

@Composable
fun StatusBadgesRow(
    micGranted: Boolean,
    accessibilityActive: Boolean,
    accessibilityEnabledWaitingBind: Boolean,
    overlayRunning: Boolean,
    overlayGranted: Boolean,
    batteryOptimizationIgnored: Boolean,
    contactsGranted: Boolean,
    sensitiveAppActive: Boolean,
    foregroundPackage: String?,
    batteryPercent: Int = -1,
    isCharging: Boolean = false,
    screenCastEnabled: Boolean = false,
    onScreenCastClick: () -> Unit = {},
    onMicClick: () -> Unit,
    onAccessibilityClick: () -> Unit,
    onOverlayClick: () -> Unit,
    onBatteryClick: () -> Unit,
    onContactsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isStark = LocalStarkHudTheme.current

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (batteryPercent in 0..100) {
                val batColor = when {
                    isCharging -> if (isStark) StarkNeonCyan else StatusActiveGreen
                    batteryPercent <= 20 -> if (isStark) StarkMarkGold else StatusWarningAmber
                    else -> if (isStark) StarkEmerald else StatusActiveGreen
                }
                val batBg = when {
                    isCharging -> if (isStark) Color(0xFF042638) else StatusActiveGreenBg
                    batteryPercent <= 20 -> if (isStark) Color(0xFF2D1E06) else StatusWarningAmberBg
                    else -> if (isStark) Color(0xFF062925) else StatusActiveGreenBg
                }
                val batBorder = if (isStark) batColor.copy(alpha = 0.5f) else batColor.copy(alpha = 0.35f)
                Surface(
                    color = batBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, batBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = batColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "BAT $batteryPercent%${if (isCharging) "+" else ""}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = batColor,
                            maxLines = 1
                        )
                    }
                }
            }

            CompactStatusPill(
                label = if (screenCastEnabled) "Cast LIVE" else "Cast Off",
                active = screenCastEnabled,
                icon = if (screenCastEnabled) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                onClick = onScreenCastClick
            )
            CompactStatusPill(
                label = if (micGranted) "Mic On" else "Mic Off",
                active = micGranted,
                icon = Icons.Rounded.Mic,
                onClick = onMicClick
            )
            CompactStatusPill(
                label = when {
                    accessibilityActive -> "A11y On"
                    accessibilityEnabledWaitingBind -> "A11y..."
                    else -> "A11y Off"
                },
                active = accessibilityActive,
                icon = Icons.Rounded.AccessibilityNew,
                onClick = onAccessibilityClick
            )
            CompactStatusPill(
                label = when {
                    overlayRunning -> "Orb Live"
                    overlayGranted -> "Orb Off"
                    else -> "Orb Perm"
                },
                active = overlayRunning,
                icon = Icons.Rounded.BubbleChart,
                onClick = onOverlayClick
            )
            CompactStatusPill(
                label = if (batteryOptimizationIgnored) "BG OK" else "Battery Limit",
                active = batteryOptimizationIgnored,
                icon = Icons.Rounded.BatteryChargingFull,
                onClick = onBatteryClick
            )
            CompactStatusPill(
                label = if (contactsGranted) "Contacts" else "No Contacts",
                active = contactsGranted,
                icon = Icons.Rounded.Contacts,
                onClick = onContactsClick
            )
        }

        if (accessibilityActive) {
            Spacer(modifier = Modifier.height(6.dp))
            val shieldBg = if (sensitiveAppActive) {
                if (isStark) Color(0xFF2D1E06) else StatusWarningAmberBg
            } else {
                if (isStark) Color(0xFF062925) else StatusActiveGreenBg
            }
            val shieldColor = if (sensitiveAppActive) {
                if (isStark) StarkMarkGold else StatusWarningAmber
            } else {
                if (isStark) StarkEmerald else StatusActiveGreen
            }
            val shieldBorder = if (isStark) {
                if (sensitiveAppActive) StarkMarkGold.copy(alpha = 0.55f) else StarkBorderCyan
            } else {
                shieldColor.copy(alpha = 0.25f)
            }
            val shieldText = if (sensitiveAppActive) {
                "Blocklist Shield PAUSED screen control (${foregroundPackage ?: "banking/UPI"})"
            } else {
                "Banking & UPI Blocklist Shield Active"
            }
            Surface(
                color = shieldBg,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, shieldBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = shieldColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = shieldText,
                        color = shieldColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStatusPill(
    label: String,
    active: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val isStark = LocalStarkHudTheme.current
    val dotColor: Color = if (active) {
        if (isStark) StarkEmerald else StatusActiveGreen
    } else {
        if (isStark) StarkMarkGold else StatusWarningAmber
    }
    val bg: Color = if (active) {
        if (isStark) Color(0xFF062925) else StatusActiveGreenBg
    } else {
        if (isStark) Color(0xFF2D1E06) else StatusWarningAmberBg
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, dotColor.copy(alpha = if (isStark) 0.5f else 0.35f)),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = dotColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = dotColor,
                maxLines = 1
            )
        }
    }
}
