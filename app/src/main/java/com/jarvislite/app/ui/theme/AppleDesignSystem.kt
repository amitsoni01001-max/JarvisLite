package com.jarvislite.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val CompactButtonPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp)

/**
 * Compact scaled Material3 Switch to eliminate excessive row height across dense Apple/Stark cards.
 */
@Composable
fun CompactSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier
            .scale(0.78f)
            .height(26.dp)
    )
}

/**
 * Authentic Apple iOS Human Interface Guidelines palette & grouped Settings components
 * supporting both Stark Dark Mode and Clean Light Mode.
 */
object AppleColors {
    val Blue = Color(0xFF0A84FF)
    val Yellow = Color(0xFFFFD60A)
    val YellowDarkText = Color(0xFFB58900)
    val Orange = Color(0xFFFF9F0A)
    val Green = Color(0xFF30D158)
    val Teal = Color(0xFF64D2FF)
    val Indigo = Color(0xFF5E5CE6)
    val Purple = Color(0xFFBF5AF2)
    val Pink = Color(0xFFFF375F)
    val Red = Color(0xFFFF453A)
    val Gray = Color(0xFF8E8E93)
}

data class ApplePalette(
    val isDark: Boolean,
    val canvas: Color,
    val groupedCard: Color,
    val elevatedCard: Color,
    val sheetBg: Color,
    val separator: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val notesAccent: Color
)

@Composable
fun rememberApplePalette(isDark: Boolean = LocalStarkHudTheme.current): ApplePalette {
    return if (isDark) {
        ApplePalette(
            isDark = true,
            canvas = Color(0xFF000000),
            groupedCard = Color(0xFF1C1C1E),
            elevatedCard = Color(0xFF2C2C2E),
            sheetBg = Color(0xF50B0B0F),
            separator = Color(0xFF38383A),
            labelPrimary = Color(0xFFFFFFFF),
            labelSecondary = Color(0xFF98989F),
            labelTertiary = Color(0xFF636366),
            notesAccent = AppleColors.Yellow
        )
    } else {
        ApplePalette(
            isDark = false,
            canvas = Color(0xFFF2F2F7),
            groupedCard = Color(0xFFFFFFFF),
            elevatedCard = Color(0xFFF9F9FB),
            sheetBg = Color(0xFAF2F2F7),
            separator = Color(0xFFC6C6C8),
            labelPrimary = Color(0xFF000000),
            labelSecondary = Color(0xFF6C6C70),
            labelTertiary = Color(0xFF8E8E93),
            notesAccent = AppleColors.YellowDarkText
        )
    }
}

/**
 * Compact circular Apple-style `ⓘ` info button that reveals explanatory text in a clean dialog
 * instead of cluttering the main screen body.
 */
@Composable
fun AppleInfoIconButton(
    title: String,
    infoText: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    palette: ApplePalette = rememberApplePalette()
) {
    var showDialog by remember { mutableStateOf(false) }
    val resolvedTint = tint ?: palette.labelSecondary.copy(alpha = 0.85f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(20.dp)
            .clip(CircleShape)
            .clickable { showDialog = true }
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = "Info: $title",
            tint = resolvedTint,
            modifier = Modifier.size(13.5.dp)
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = palette.groupedCard,
            title = {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.labelPrimary
                )
            },
            text = {
                Text(
                    text = infoText,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = palette.labelSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(
                        text = "OK",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppleColors.Blue
                    )
                }
            }
        )
    }
}

@Composable
fun AppleSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    palette: ApplePalette = rememberApplePalette()
) {
    Text(
        text = title.uppercase(),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = palette.labelSecondary,
        modifier = modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 1.dp)
    )
}

@Composable
fun AppleGroupedCard(
    modifier: Modifier = Modifier,
    palette: ApplePalette = rememberApplePalette(),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = palette.groupedCard,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(0.6.dp, palette.separator.copy(alpha = if (palette.isDark) 0.72f else 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun AppleIconBadge(
    icon: ImageVector,
    backgroundColor: Color,
    iconTint: Color = Color.White,
    size: Dp = 25.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(6.5.dp))
            .background(backgroundColor)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(size * 0.60f)
        )
    }
}

@Composable
fun AppleInsetDivider(
    palette: ApplePalette = rememberApplePalette(),
    startPadding: Dp = 44.dp
) {
    HorizontalDivider(
        color = palette.separator.copy(alpha = if (palette.isDark) 0.65f else 0.55f),
        thickness = 0.55.dp,
        modifier = Modifier.padding(start = startPadding)
    )
}

@Composable
fun AppleGroupedRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String? = null,
    trailingText: String? = null,
    iconTint: Color = Color.White,
    showChevron: Boolean = true,
    infoText: String? = null,
    palette: ApplePalette = rememberApplePalette(),
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val clickMod = if (onClick != null) Modifier.clickable { onClick() } else Modifier
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickMod)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppleIconBadge(icon = icon, backgroundColor = badgeColor, iconTint = iconTint)
        Spacer(modifier = Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.5.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!infoText.isNullOrBlank()) {
                    AppleInfoIconButton(
                        title = title,
                        infoText = infoText,
                        palette = palette
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    color = palette.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(6.dp))
            trailingContent()
        } else {
            if (!trailingText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = trailingText,
                    fontSize = 11.5.sp,
                    color = palette.labelSecondary,
                    maxLines = 1
                )
            }
            if (showChevron) {
                Spacer(modifier = Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = palette.labelTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
