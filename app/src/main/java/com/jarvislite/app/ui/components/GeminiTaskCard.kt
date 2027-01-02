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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.model.ActiveTaskPlan
import com.jarvislite.app.model.TaskRunStatus
import com.jarvislite.app.model.TaskStepItem
import com.jarvislite.app.model.TaskStepStatus
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary

private val GeminiViolet = Color(0xFFA855F7)
private val GeminiBlue = Color(0xFF3B82F6)
private val TaskCardBg = Color(0xEE0A111F)
private val RunningRowBg = Color(0xFF132238)

/**
 * Animated 4-pointed curved Google Gemini sparkle emblem drawn with quadraticBezierTo.
 */
@Composable
fun GeminiSparkleGlyph(
    isAnimating: Boolean,
    status: TaskRunStatus,
    phaseColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "gemini_sparkle")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isAnimating) 2800 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkle_spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparkle_pulse"
    )
    val path = remember { Path() }
    val primaryTint = when (status) {
        TaskRunStatus.COMPLETED -> StarkEmerald
        TaskRunStatus.FAILED, TaskRunStatus.BLOCKED -> StarkCrimson
        TaskRunStatus.CANCELLED -> StarkTextSecondary
        TaskRunStatus.AWAITING_CONFIRMATION -> StarkMarkGold
        else -> phaseColor
    }
    val secondaryTint = when (status) {
        TaskRunStatus.COMPLETED -> Color(0xFF7CFFB2)
        TaskRunStatus.FAILED, TaskRunStatus.BLOCKED -> Color(0xFFFF808B)
        TaskRunStatus.CANCELLED -> StarkTextSecondary.copy(alpha = 0.65f)
        TaskRunStatus.AWAITING_CONFIRMATION -> Color(0xFFFFE6A3)
        else -> GeminiViolet
    }

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        if (minDim <= 1f) return@Canvas
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val scale = if (isAnimating) pulse else 1f
        val r = (minDim * 0.44f * scale).coerceAtLeast(1f)
        val inner = r * 0.24f

        // Soft halo behind star
        val haloR = (minDim * 0.50f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryTint.copy(alpha = (if (isAnimating) 0.42f else 0.24f).coerceIn(0f, 1f)),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = haloR
            ),
            radius = haloR,
            center = Offset(cx, cy)
        )

        rotate(degrees = if (isAnimating) spin * 0.25f else 0f, pivot = Offset(cx, cy)) {
            path.reset()
            path.moveTo(cx, cy - r)
            path.quadraticBezierTo(cx + inner * 0.45f, cy - inner * 0.45f, cx + r, cy)
            path.quadraticBezierTo(cx + inner * 0.45f, cy + inner * 0.45f, cx, cy + r)
            path.quadraticBezierTo(cx - inner * 0.45f, cy + inner * 0.45f, cx - r, cy)
            path.quadraticBezierTo(cx - inner * 0.45f, cy - inner * 0.45f, cx, cy - r)
            path.close()

            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(primaryTint, accentColor, secondaryTint),
                    start = Offset(cx - r, cy - r),
                    end = Offset(cx + r, cy + r)
                )
            )
            // Tiny crisp white glint at center
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = (r * 0.16f).coerceAtLeast(0.8f),
                center = Offset(cx, cy)
            )
        }
    }
}

/**
 * Google Gemini-inspired expandable step-by-step ("चरण-दर-चरण") task progress card.
 */
@Composable
fun GeminiTaskProgressCard(
    plan: ActiveTaskPlan,
    phaseColor: Color,
    accentColor: Color,
    showCancelButton: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onRerun: () -> Unit,
    modifier: Modifier = Modifier,
    canRetryFailedStep: Boolean = false,
    canSkipFailedStep: Boolean = false,
    onRetryFailedStep: () -> Unit = {},
    onSkipFailedStep: () -> Unit = {}
) {
    val infinite = rememberInfiniteTransition(label = "gemini_task_card")
    val shimmerPos by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "task_shimmer"
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "running_step_pulse"
    )
    val progressAnim by animateFloatAsState(
        targetValue = when (plan.status) {
            TaskRunStatus.COMPLETED -> 1f
            TaskRunStatus.PLANNING -> 0.08f
            else -> plan.progressFraction
        },
        animationSpec = tween(durationMillis = 360),
        label = "task_progress_bar"
    )

    val borderBrush = when (plan.status) {
        TaskRunStatus.COMPLETED -> Brush.linearGradient(
            listOf(StarkEmerald.copy(alpha = 0.85f), Color(0xFF7CFFB2).copy(alpha = 0.55f))
        )
        TaskRunStatus.FAILED, TaskRunStatus.BLOCKED -> Brush.linearGradient(
            listOf(StarkCrimson.copy(alpha = 0.88f), Color(0xFFFF808B).copy(alpha = 0.50f))
        )
        TaskRunStatus.CANCELLED -> Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.14f))
        )
        else -> Brush.linearGradient(
            listOf(
                phaseColor.copy(alpha = (0.72f + 0.22f * shimmerPos).coerceIn(0f, 1f)),
                StarkMarkGold.copy(alpha = 0.78f),
                GeminiViolet.copy(alpha = 0.78f)
            )
        )
    }

    val statusSubtitle = when (plan.status) {
        TaskRunStatus.PLANNING -> "चरण-दर-चरण योजना बना रही हूँ, सर..."
        TaskRunStatus.AWAITING_CONFIRMATION ->
            "चरण ${plan.currentStepNumber}/${plan.totalCount} · पुष्टि आवश्यक है, सर"
        TaskRunStatus.RUNNING -> {
            val activeTitle = plan.activeStep?.title.orEmpty()
            val cur = plan.currentStepNumber.coerceAtLeast(1)
            if (activeTitle.isNotBlank()) "चरण $cur/${plan.totalCount} · $activeTitle"
            else "चरण $cur/${plan.totalCount} जारी है..."
        }
        TaskRunStatus.COMPLETED -> "✓ Sabhi ${plan.totalCount} charan poore hue"
        TaskRunStatus.FAILED -> plan.summary.ifBlank { "Task poora nahi ho paya" }
        TaskRunStatus.BLOCKED -> plan.summary.ifBlank { "Suraksha ke liye roka gaya" }
        TaskRunStatus.CANCELLED -> "Task roka gaya"
    }

    val badgeText = when (plan.status) {
        TaskRunStatus.PLANNING -> "PLAN"
        TaskRunStatus.COMPLETED -> "✓ ${plan.totalCount}/${plan.totalCount}"
        else -> "${plan.completedCount}/${plan.totalCount}"
    }
    val badgeColor by animateColorAsState(
        targetValue = when (plan.status) {
            TaskRunStatus.COMPLETED -> StarkEmerald
            TaskRunStatus.FAILED, TaskRunStatus.BLOCKED -> StarkCrimson
            TaskRunStatus.CANCELLED -> StarkTextSecondary
            TaskRunStatus.AWAITING_CONFIRMATION -> StarkMarkGold
            else -> phaseColor
        },
        animationSpec = tween(260),
        label = "task_badge_color"
    )

    Surface(
        color = TaskCardBg,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.2.dp, borderBrush),
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row (clickable to expand/collapse)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GeminiSparkleGlyph(
                    isAnimating = plan.isActive,
                    status = plan.status,
                    phaseColor = phaseColor,
                    accentColor = accentColor,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StarkTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statusSubtitle,
                        fontSize = 11.5.sp,
                        color = when (plan.status) {
                            TaskRunStatus.COMPLETED -> StarkEmerald
                            TaskRunStatus.FAILED, TaskRunStatus.BLOCKED -> Color(0xFFFFA3AC)
                            TaskRunStatus.AWAITING_CONFIRMATION -> StarkMarkGold
                            else -> accentColor.copy(alpha = 0.90f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = badgeColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.7.dp, badgeColor.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse task" else "Expand task",
                    tint = StarkTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                if ((plan.isActive && showCancelButton) || !plan.isActive) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                if (plan.isActive) onCancel() else onDismiss()
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (plan.isActive) "Stop task" else "Dismiss task",
                            tint = if (plan.isActive) Color(0xFFFFB4BC) else StarkTextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Smooth 3.5.dp gradient linear progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.09f))
            ) {
                if (plan.status == TaskRunStatus.PLANNING) {
                    val slideStart = (shimmerPos * 0.65f).coerceIn(0f, 0.65f)
                    Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                        if (slideStart > 0f) {
                            Spacer(modifier = Modifier.weight(slideStart))
                        }
                        Box(
                            modifier = Modifier
                                .weight(0.35f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(StarkNeonCyan, GeminiBlue, GeminiViolet, StarkMarkGold)
                                    )
                                )
                        )
                        val trail = (1f - slideStart - 0.35f).coerceAtLeast(0.001f)
                        Spacer(modifier = Modifier.weight(trail))
                    }
                } else {
                    val barFill = progressAnim.coerceIn(0f, 1f)
                    if (barFill > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(barFill)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(
                                    when (plan.status) {
                                        TaskRunStatus.COMPLETED -> Brush.horizontalGradient(
                                            listOf(StarkEmerald, Color(0xFF7CFFB2))
                                        )
                                        TaskRunStatus.FAILED, TaskRunStatus.BLOCKED -> Brush.horizontalGradient(
                                            listOf(StarkCrimson, Color(0xFFFF808B))
                                        )
                                        else -> Brush.horizontalGradient(
                                            listOf(phaseColor, StarkMarkGold, GeminiViolet)
                                        )
                                    }
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Expandable Gemini vertical step-by-step timeline
            androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                ) {
                    if (plan.steps.isEmpty()) {
                        Text(
                            text = if (plan.status == TaskRunStatus.PLANNING) {
                                "आपके टास्क को चरण-दर-चरण बाँट रही हूँ, सर..."
                            } else {
                                plan.summary.ifBlank { "Koi step available nahi hai." }
                            },
                            fontSize = 11.5.sp,
                            color = StarkTextSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 188.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            plan.steps.forEachIndexed { idx, step ->
                                TaskTimelineRow(
                                    step = step,
                                    isLast = idx == plan.steps.lastIndex,
                                    phaseColor = phaseColor,
                                    accentColor = accentColor,
                                    pulseAlpha = pulseAlpha
                                )
                            }
                        }
                    }

                    if (!plan.isActive) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (plan.status == TaskRunStatus.FAILED && canRetryFailedStep) {
                                Surface(
                                    color = Color(0xFF0A4D46),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(0.8.dp, Color(0xFF2BF5CE)),
                                    modifier = Modifier.clickable { onRetryFailedStep() }
                                ) {
                                    Text(
                                        text = "↻ Retry Step",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDCFFF7),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                if (canSkipFailedStep) {
                                    Surface(
                                        color = Color(0xFF142A3E),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(0.8.dp, StarkMarkGold),
                                        modifier = Modifier.clickable { onSkipFailedStep() }
                                    ) {
                                        Text(
                                            text = "Skip ▸",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFFF0C2),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier.clickable { onRerun() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Run again",
                                        tint = StarkNeonCyan,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Dobara Chalao",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = StarkTextPrimary
                                    )
                                }
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable { onDismiss() }
                            ) {
                                Text(
                                    text = "Band Karein",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = StarkTextSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskTimelineRow(
    step: TaskStepItem,
    isLast: Boolean,
    phaseColor: Color,
    accentColor: Color,
    pulseAlpha: Float
) {
    val isRunning = step.status == TaskStepStatus.RUNNING
    val rowBg = if (isRunning) RunningRowBg else Color.Transparent
    val nodeBorderColor = when (step.status) {
        TaskStepStatus.COMPLETED -> StarkEmerald
        TaskStepStatus.RUNNING -> phaseColor.copy(alpha = pulseAlpha.coerceIn(0f, 1f))
        TaskStepStatus.AWAITING_CONFIRMATION -> StarkMarkGold.copy(alpha = pulseAlpha.coerceIn(0f, 1f))
        TaskStepStatus.FAILED, TaskStepStatus.BLOCKED -> StarkCrimson
        TaskStepStatus.SKIPPED -> Color.White.copy(alpha = 0.16f)
        TaskStepStatus.PENDING -> Color.White.copy(alpha = 0.28f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left timeline node + vertical connector rail
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(22.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        when (step.status) {
                            TaskStepStatus.COMPLETED -> StarkEmerald.copy(alpha = 0.22f)
                            TaskStepStatus.RUNNING -> phaseColor.copy(alpha = 0.20f)
                            TaskStepStatus.AWAITING_CONFIRMATION -> StarkMarkGold.copy(alpha = 0.22f)
                            TaskStepStatus.FAILED, TaskStepStatus.BLOCKED -> StarkCrimson.copy(alpha = 0.22f)
                            else -> Color.White.copy(alpha = 0.04f)
                        }
                    )
                    .border(
                        width = if (isRunning || step.status == TaskStepStatus.AWAITING_CONFIRMATION) 1.6.dp else 1.1.dp,
                        color = nodeBorderColor,
                        shape = CircleShape
                    )
            ) {
                when (step.status) {
                    TaskStepStatus.COMPLETED -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Done",
                        tint = StarkEmerald,
                        modifier = Modifier.size(12.dp)
                    )
                    TaskStepStatus.FAILED -> Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Failed",
                        tint = StarkCrimson,
                        modifier = Modifier.size(12.dp)
                    )
                    TaskStepStatus.BLOCKED -> Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = "Blocked",
                        tint = StarkCrimson,
                        modifier = Modifier.size(11.dp)
                    )
                    TaskStepStatus.RUNNING -> Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(phaseColor.copy(alpha = pulseAlpha.coerceIn(0f, 1f)))
                    )
                    TaskStepStatus.AWAITING_CONFIRMATION -> Text(
                        text = "?",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkMarkGold
                    )
                    TaskStepStatus.PENDING, TaskStepStatus.SKIPPED -> Text(
                        text = step.index.toString(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StarkTextSecondary.copy(
                            alpha = if (step.status == TaskStepStatus.SKIPPED) 0.45f else 0.85f
                        )
                    )
                }
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.4.dp)
                        .height(14.dp)
                        .background(
                            when (step.status) {
                                TaskStepStatus.COMPLETED -> StarkEmerald.copy(alpha = 0.55f)
                                TaskStepStatus.RUNNING -> accentColor.copy(alpha = 0.45f)
                                else -> Color.White.copy(alpha = 0.14f)
                            }
                        )
                )
            }
        }

        // Right content
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${step.index}. ${step.title}",
                    fontSize = 12.sp,
                    fontWeight = if (isRunning) FontWeight.SemiBold else FontWeight.Medium,
                    color = when (step.status) {
                        TaskStepStatus.COMPLETED -> StarkTextPrimary.copy(alpha = 0.88f)
                        TaskStepStatus.RUNNING -> StarkTextPrimary
                        TaskStepStatus.AWAITING_CONFIRMATION -> StarkMarkGold
                        TaskStepStatus.FAILED, TaskStepStatus.BLOCKED -> Color(0xFFFFA3AC)
                        TaskStepStatus.SKIPPED -> StarkTextSecondary.copy(alpha = 0.50f)
                        TaskStepStatus.PENDING -> StarkTextSecondary.copy(alpha = 0.85f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (step.isAdaptiveVisionStep) {
                    Surface(
                        color = GeminiBlue.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.6.dp, StarkNeonCyan.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = "Adaptive Vision",
                                tint = StarkNeonCyan,
                                modifier = Modifier.size(9.dp)
                            )
                            Text(
                                text = "Vision",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkNeonCyan
                            )
                        }
                    }
                }
            }
            if (step.detail.isNotBlank()) {
                Text(
                    text = step.detail,
                    fontSize = 10.5.sp,
                    color = when (step.status) {
                        TaskStepStatus.FAILED, TaskStepStatus.BLOCKED -> Color(0xFFFF8F99)
                        TaskStepStatus.AWAITING_CONFIRMATION -> StarkMarkGold.copy(alpha = 0.90f)
                        else -> StarkTextSecondary.copy(alpha = 0.78f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
