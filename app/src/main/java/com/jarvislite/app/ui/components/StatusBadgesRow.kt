package com.jarvislite.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.jarvislite.app.ui.theme.OutlineLight
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.StatusWarningAmberBg
import com.jarvislite.app.ui.theme.SurfaceLight
import com.jarvislite.app.ui.theme.TextPrimary
import com.jarvislite.app.ui.theme.TextSecondary

@Composable
fun StatusBadgesRow(
    micGranted: Boolean,
    accessibilityActive: Boolean,
    accessibilityEnabledWaitingBind: Boolean,
    sensitiveAppActive: Boolean,
    foregroundPackage: String?,
    onOpenMicSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusBadgeCard(
                title = "Microphone",
                statusText = if (micGranted) "Active" else "Inactive",
                active = micGranted,
                icon = Icons.Rounded.Mic,
                buttonLabel = "Settings",
                onActionClick = onOpenMicSettings,
                modifier = Modifier.weight(1f)
            )
            val a11yStatusText = when {
                accessibilityActive -> "Active"
                accessibilityEnabledWaitingBind -> "Connecting"
                else -> "Inactive"
            }
            StatusBadgeCard(
                title = "Accessibility",
                statusText = a11yStatusText,
                active = accessibilityActive,
                icon = Icons.Rounded.AccessibilityNew,
                buttonLabel = "Settings",
                onActionClick = onOpenAccessibilitySettings,
                modifier = Modifier.weight(1f)
            )
        }

        if (accessibilityActive) {
            Spacer(modifier = Modifier.height(8.dp))
            val shieldBg = if (sensitiveAppActive) StatusWarningAmberBg else StatusActiveGreenBg
            val shieldColor = if (sensitiveAppActive) StatusWarningAmber else StatusActiveGreen
            val shieldText = if (sensitiveAppActive) {
                "Shield PAUSED screen actions — sensitive app detected (${foregroundPackage ?: "blocked"})"
            } else {
                "Banking & UPI Blocklist Shield Active"
            }
            Surface(
                color = shieldBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, shieldColor.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = shieldColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = shieldText,
                        color = shieldColor,
                        fontSize = 11.sp,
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
private fun StatusBadgeCard(
    title: String,
    statusText: String,
    active: Boolean,
    icon: ImageVector,
    buttonLabel: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor: Color = if (active) StatusActiveGreen else StatusWarningAmber
    val badgeBg: Color = if (active) StatusActiveGreenBg else StatusWarningAmberBg

    Surface(
        modifier = modifier,
        color = SurfaceLight,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OutlineLight.copy(alpha = 0.7f)),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = dotColor
                    )
                }

                TextButton(
                    onClick = onActionClick,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = buttonLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryCobalt
                    )
                }
            }
        }
    }
}
