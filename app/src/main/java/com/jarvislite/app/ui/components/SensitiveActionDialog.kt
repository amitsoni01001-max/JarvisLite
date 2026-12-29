package com.jarvislite.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.model.PendingConfirmation
import com.jarvislite.app.ui.theme.LocalStarkHudTheme
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkSurface
import com.jarvislite.app.ui.theme.StarkSurfaceElevated
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.StatusWarningAmberBg
import com.jarvislite.app.ui.theme.SurfaceVariantLight
import com.jarvislite.app.ui.theme.TextPrimary
import com.jarvislite.app.ui.theme.TextSecondary

@Composable
fun SensitiveActionDialog(
    pending: PendingConfirmation,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onDisableConfirmAll: (() -> Unit)? = null
) {
    val isStark = LocalStarkHudTheme.current
    val containerBg = if (isStark) StarkSurface else Color.White
    val primaryText = if (isStark) StarkTextPrimary else TextPrimary
    val secondaryText = if (isStark) StarkTextSecondary else TextSecondary
    val warnTint = if (isStark) StarkMarkGold else StatusWarningAmber
    val warnBg = if (isStark) Color(0xFF2D1E06) else StatusWarningAmberBg
    val detailBg = if (isStark) StarkSurfaceElevated else SurfaceVariantLight
    val detailBorder = if (isStark) StarkBorderCyan else Color.Transparent
    val btnBg = if (isStark) StarkNeonCyan else PrimaryCobalt
    val btnFg = if (isStark) StarkBgDeep else Color.White
    val titleText = if (pending.action.isLowConfidence) {
        "Voice Unclear — Confirm?"
    } else {
        "Confirm Action"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = containerBg,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = warnTint,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleLarge,
                color = primaryText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = warnBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, warnTint.copy(alpha = if (isStark) 0.45f else 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = pending.reason,
                        color = warnTint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Surface(
                    color = detailBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, detailBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DetailRow("Action", pending.action.rawActionName, primaryText, secondaryText)
                        DetailRow(
                            "Target",
                            pending.action.target.ifBlank { "(none)" },
                            primaryText,
                            secondaryText
                        )
                        DetailRow("Reply", pending.action.spokenReply, primaryText, secondaryText)
                    }
                }

                if (pending.isStrictModePrompt && onDisableConfirmAll != null) {
                    OutlinedButton(
                        onClick = onDisableConfirmAll,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isStark) StarkNeonCyan.copy(alpha = 0.65f) else PrimaryCobalt),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Allow & Stop Asking for Safe Apps",
                            color = if (isStark) StarkNeonCyan else PrimaryCobalt,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Only confirm if you intended this action.",
                    fontSize = 12.sp,
                    color = secondaryText
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = btnBg,
                    contentColor = btnFg
                )
            ) {
                Text(
                    text = "Confirm & Execute",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = secondaryText)
            }
        }
    )
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    primaryText: Color,
    secondaryText: Color
) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = "$label:",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = secondaryText,
            modifier = Modifier.width(56.dp)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            color = primaryText,
            modifier = Modifier.weight(1f)
        )
    }
}
