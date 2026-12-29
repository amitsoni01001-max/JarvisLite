package com.jarvislite.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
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

@Composable
fun DebugConsolePanel(
    pipeline: PipelineStatus,
    logs: List<DebugLogEntry>,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ConsoleBackground,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ConsoleBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ConsoleHeaderBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = ConsoleCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "LIVE DEBUG CONSOLE",
                        color = ConsoleText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }

                IconButton(
                    onClick = onClearLogs,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Clear debug logs",
                        tint = ConsoleMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 4-stage pipeline summary: Speech -> API -> JSON -> Execution
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                PipelineRow("1. SPEECH", pipeline.recognizedSpeech, pipeline.speechStatus)
                PipelineRow("2. API   ", pipeline.apiStatus, pipeline.apiStageStatus)
                PipelineRow(
                    "3. JSON  ",
                    pipeline.parsedJson.replace("\n", " ").replace(Regex("\\s+"), " "),
                    pipeline.jsonStatus
                )
                PipelineRow("4. EXEC  ", pipeline.executionResult, pipeline.executionStatus)
            }

            HorizontalDivider(color = ConsoleBorder, thickness = 1.dp)

            // Scrolling timestamped event log
            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No events yet. Speak or type a command above.",
                        color = ConsoleMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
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
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stage,
            color = dotColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            color = ConsoleText,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            maxLines = 2,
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
            fontSize = 9.5.sp
        )
        Text(
            text = "[${entry.level.name}] ",
            color = tagColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.5.sp,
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
            fontSize = 9.5.sp,
            lineHeight = 13.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
