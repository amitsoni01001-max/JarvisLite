package com.jarvislite.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.model.DebugLogEntry
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.model.PipelineStageStatus
import com.jarvislite.app.model.PipelineStatus
import com.jarvislite.app.ui.theme.ConsoleAmber
import com.jarvislite.app.ui.theme.ConsoleBackground
import com.jarvislite.app.ui.theme.ConsoleBlue
import com.jarvislite.app.ui.theme.ConsoleBorder
import com.jarvislite.app.ui.theme.ConsoleCyan
import com.jarvislite.app.ui.theme.ConsoleGreen
import com.jarvislite.app.ui.theme.ConsoleHeaderBg
import com.jarvislite.app.ui.theme.ConsoleMuted
import com.jarvislite.app.ui.theme.ConsoleRed
import com.jarvislite.app.ui.theme.ConsoleText
import com.jarvislite.app.ui.theme.LocalStarkHudTheme
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkNeonCyan

@Composable
fun DebugConsolePanel(
    pipeline: PipelineStatus,
    logs: List<DebugLogEntry>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isStark = LocalStarkHudTheme.current
    val panelBg = if (isStark) Color(0xFF020710) else ConsoleBackground
    val headerBg = if (isStark) Color(0xFF071526) else ConsoleHeaderBg
    val borderColor = if (isStark) StarkBorderCyan else ConsoleBorder
    val accentCyan = if (isStark) StarkNeonCyan else ConsoleCyan
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size, expanded) {
        if (expanded && logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        color = panelBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header bar (tap anywhere to expand/collapse logs)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .clickable { onToggleExpanded() }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = accentCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "J.A.R.V.I.S TELEMETRY (${logs.size})",
                        color = if (isStark) accentCyan else ConsoleText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (expanded) {
                        IconButton(
                            onClick = onClearLogs,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear debug logs",
                                tint = ConsoleMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = if (expanded) "Hide logs" else "Logs",
                        color = accentCyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                        contentDescription = null,
                        tint = accentCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Always-visible compact 4-stage pipeline: Speech -> API -> JSON -> Execution
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                PipelineRow("1.SPEECH", pipeline.recognizedSpeech, pipeline.speechStatus)
                PipelineRow("2.BRAIN ", pipeline.apiStatus, pipeline.apiStageStatus)
                PipelineRow(
                    "3.JSON  ",
                    pipeline.parsedJson.replace("\n", " ").replace(Regex("\\s+"), " "),
                    pipeline.jsonStatus
                )
                PipelineRow("4.EXEC  ", pipeline.executionResult, pipeline.executionStatus)
            }

            if (expanded) {
                HorizontalDivider(color = borderColor, thickness = 1.dp)
                if (logs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No events yet.",
                            color = ConsoleMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        items(logs, key = { it.id }) { entry ->
                            LogEntryRow(entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PipelineRow(
    stage: String,
    value: String,
    status: PipelineStageStatus
) {
    val dotColor = when (status) {
        PipelineStageStatus.IDLE -> ConsoleMuted
        PipelineStageStatus.RUNNING -> ConsoleBlue
        PipelineStageStatus.SUCCESS -> ConsoleGreen
        PipelineStageStatus.WARNING -> ConsoleAmber
        PipelineStageStatus.ERROR -> ConsoleRed
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = stage,
            color = dotColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            color = ConsoleText,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun LogEntryRow(entry: DebugLogEntry) {
    val tagColor: Color = when (entry.level) {
        LogLevel.INFO -> ConsoleMuted
        LogLevel.SPEECH -> ConsoleCyan
        LogLevel.LOCAL -> ConsoleGreen
        LogLevel.API -> ConsoleBlue
        LogLevel.JSON -> ConsoleGreen
        LogLevel.SAFETY -> ConsoleAmber
        LogLevel.EXEC -> ConsoleGreen
        LogLevel.TTS -> ConsoleCyan
        LogLevel.ERROR -> ConsoleRed
        LogLevel.KILL -> ConsoleRed
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "${entry.timestamp} ",
            color = ConsoleMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp
        )
        Text(
            text = "[${entry.level.name}] ",
            color = tagColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = entry.message,
            color = if (entry.level == LogLevel.ERROR || entry.level == LogLevel.KILL) {
                ConsoleRed
            } else {
                ConsoleText
            },
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            lineHeight = 12.5.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
