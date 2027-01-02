package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.JarvisProcessingStage
import com.jarvislite.app.model.ChatReplyMode
import com.jarvislite.app.model.ChatTurn
import com.jarvislite.app.ui.components.GeminiTaskProgressCard
import com.jarvislite.app.ui.theme.LocalStarkHudTheme
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkSurface
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary

/**
 * Full-screen Gemini-style unified conversation & step-by-step task chat screen.
 * Supports unlimited multi-paragraph answers, long multi-turn memory, voice input,
 * copy/speak per message, reply-depth mode switching, and live task execution cards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onSendMessage: (message: String, forceTask: Boolean) -> Unit,
    onToggleListening: () -> Unit,
    onToggleMute: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onChatReplyModeSelected: (ChatReplyMode) -> Unit,
    onClearChat: () -> Unit,
    onCancelCommand: () -> Unit,
    onDismissTaskPlan: () -> Unit,
    onRerunTaskPlan: (String) -> Unit,
    onRetryFailedTaskStep: () -> Unit,
    onSkipFailedTaskStep: () -> Unit,
    onOpenAskScreen: () -> Unit = {}
) {
    val isStark = LocalStarkHudTheme.current
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var draft by rememberSaveable { mutableStateOf("") }
    var runAsTask by rememberSaveable { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var copiedIndex by remember { mutableStateOf(-1) }
    var taskExpanded by rememberSaveable { mutableStateOf(true) }

    val totalItems = uiState.chatHistory.size +
        (if (uiState.activeTaskPlan != null) 1 else 0) +
        (if (uiState.isProcessing || uiState.isListening) 1 else 0)

    LaunchedEffect(totalItems) {
        if (totalItems > 0) {
            runCatching { listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0)) }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = if (isStark) StarkSurface else colors.surface,
            title = {
                Text(
                    text = "New Chat start karein?",
                    color = if (isStark) StarkMarkGold else colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Current conversation history (${uiState.chatHistory.size} turns) clear ho jayegi. Locked rules aur Linked Apps safe rahenge.",
                    color = if (isStark) StarkTextSecondary else colors.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearChat()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StarkCrimson,
                        contentColor = Color.White
                    )
                ) {
                    Text("Clear Chat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = if (isStark) StarkNeonCyan else colors.primary)
                }
            }
        )
    }

    val cycleReplyMode: () -> Unit = {
        val next = when (uiState.chatReplyMode) {
            ChatReplyMode.AUTO -> ChatReplyMode.DETAILED
            ChatReplyMode.DETAILED -> ChatReplyMode.SHORT
            ChatReplyMode.SHORT -> ChatReplyMode.AUTO
        }
        onChatReplyModeSelected(next)
    }

    Scaffold(
        containerColor = if (isStark) StarkBgDeep else colors.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isStark) Color(0xFF040D1C) else colors.surface,
                    titleContentColor = colors.onSurface
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onSurface
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "J.A.R.V.I.S. · Mr.Amit",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isStark) StarkMarkGold else colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.modelName} · ${uiState.chatHistory.size} turns",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = if (isStark) StarkNeonCyan else colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    Surface(
                        color = if (isStark) Color(0xFF1F1909) else colors.secondaryContainer,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, StarkMarkGold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clickable { onOpenAskScreen() }
                    ) {
                        Text(
                            text = "✦ Screen",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkMarkGold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = if (isStark) Color(0xFF0A2436) else colors.primaryContainer,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (uiState.chatReplyMode == ChatReplyMode.DETAILED) StarkMarkGold else StarkNeonCyan.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .padding(end = 3.dp)
                            .clickable { cycleReplyMode() }
                    ) {
                        Text(
                            text = uiState.chatReplyMode.shortTag,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (uiState.chatReplyMode == ChatReplyMode.DETAILED) StarkMarkGold else StarkNeonCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onToggleMute) {
                        Icon(
                            imageVector = if (uiState.isMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = "Mute toggle",
                            tint = if (uiState.isMuted) StarkCrimson else StarkNeonCyan
                        )
                    }
                    IconButton(
                        onClick = {
                            if (uiState.chatHistory.isNotEmpty()) {
                                showClearConfirm = true
                            }
                        },
                        enabled = uiState.chatHistory.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddComment,
                            contentDescription = "New Chat",
                            tint = if (uiState.chatHistory.isNotEmpty()) StarkMarkGold else colors.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            // Stop speaking banner when reading a long response aloud
            androidx.compose.animation.AnimatedVisibility(visible = uiState.isSpeaking) {
                Surface(
                    color = Color(0xFF1E1338),
                    border = BorderStroke(1.dp, Color(0xFFC084FC)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .clickable { onStopSpeaking() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = Color(0xFFD8B4FE),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "J.A.R.V.I.S. bol rahi hai...",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFF3E8FF)
                            )
                        }
                        Text(
                            text = "■ Stop",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFF808B)
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (uiState.chatHistory.isEmpty() && uiState.activeTaskPlan == null) {
                    item(key = "welcome") {
                        ChatWelcomeCard(
                            isStark = isStark,
                            modelName = uiState.modelName,
                            onPickPrompt = { prompt, isTask ->
                                onSendMessage(prompt, isTask)
                            }
                        )
                    }
                }

                itemsIndexed(
                    items = uiState.chatHistory,
                    key = { index, turn -> "${index}_${turn.timestamp}_${turn.userText.hashCode()}" }
                ) { index, turn ->
                    ChatTurnItem(
                        turn = turn,
                        isStark = isStark,
                        copied = copiedIndex == index,
                        onCopy = {
                            clipboard.setText(AnnotatedString(turn.assistantReply))
                            copiedIndex = index
                        },
                        onSpeak = { onSpeakText(turn.assistantReply) }
                    )
                }

                if (uiState.activeTaskPlan != null) {
                    item(key = "active_task_${uiState.activeTaskPlan.id}") {
                        GeminiTaskProgressCard(
                            plan = uiState.activeTaskPlan,
                            phaseColor = StarkNeonCyan,
                            accentColor = StarkMarkGold,
                            showCancelButton = uiState.showCancelCommandButton,
                            expanded = taskExpanded,
                            canRetryFailedStep = uiState.canRetryFailedTask,
                            canSkipFailedStep = uiState.canSkipFailedTask,
                            onToggleExpand = { taskExpanded = !taskExpanded },
                            onCancel = onCancelCommand,
                            onDismiss = onDismissTaskPlan,
                            onRerun = { onRerunTaskPlan(uiState.activeTaskPlan.goal) },
                            onRetryFailedStep = onRetryFailedTaskStep,
                            onSkipFailedStep = onSkipFailedTaskStep
                        )
                    }
                }

                if (uiState.isProcessing || uiState.isListening) {
                    item(key = "live_status") {
                        Surface(
                            color = if (isStark) Color(0xFF0A1B2E) else colors.surfaceVariant,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(0.82f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = StarkNeonCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when {
                                        uiState.isListening -> uiState.partialTranscript.ifBlank { "Sun rahi hoon, boliye..." }
                                        uiState.processingStage == JarvisProcessingStage.SCREEN_SCANNING -> "Screen dekh rahi hoon..."
                                        uiState.processingStage == JarvisProcessingStage.AUDIO_DECODING -> "Awaaz samajh rahi hoon..."
                                        else -> "J.A.R.V.I.S. soch rahi hai..."
                                    },
                                    fontSize = 12.5.sp,
                                    color = if (isStark) StarkTextPrimary else colors.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Composer — Mode chips + Multi-line Input + Mic + Send
            Surface(
                color = if (isStark) Color(0xFF051120) else colors.surface,
                border = BorderStroke(1.dp, if (isStark) StarkNeonCyan.copy(alpha = 0.25f) else colors.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChatReplyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.chatReplyMode == mode,
                                onClick = { onChatReplyModeSelected(mode) },
                                label = { Text(mode.label, fontSize = 10.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StarkNeonCyan.copy(alpha = 0.18f),
                                    selectedLabelColor = StarkNeonCyan
                                )
                            )
                        }
                        FilterChip(
                            selected = runAsTask,
                            onClick = { runAsTask = !runAsTask },
                            label = { Text("✦ Run as Task", fontSize = 10.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StarkMarkGold.copy(alpha = 0.22f),
                                selectedLabelColor = StarkMarkGold
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it.take(3000) },
                            placeholder = {
                                Text(
                                    text = if (runAsTask) {
                                        "Step-by-step task likho..."
                                    } else {
                                        "Lambi baat karo ya task do, Mr. Amit..."
                                    },
                                    fontSize = 13.sp,
                                    color = if (isStark) StarkTextSecondary else colors.onSurfaceVariant
                                )
                            },
                            minLines = 1,
                            maxLines = 5,
                            shape = RoundedCornerShape(11.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (runAsTask) StarkMarkGold else StarkNeonCyan,
                                unfocusedBorderColor = if (isStark) Color.White.copy(alpha = 0.2f) else colors.outline,
                                focusedContainerColor = if (isStark) Color(0xFF0A1728) else colors.surfaceVariant.copy(alpha = 0.4f),
                                unfocusedContainerColor = if (isStark) Color(0xFF081424) else colors.surfaceVariant.copy(alpha = 0.3f),
                                focusedTextColor = if (isStark) StarkTextPrimary else colors.onSurface,
                                unfocusedTextColor = if (isStark) StarkTextPrimary else colors.onSurface,
                                cursorColor = StarkNeonCyan
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        FilledIconButton(
                            onClick = onToggleListening,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (uiState.isListening) StarkCrimson else Color(0xFF0D2B3E),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (uiState.isListening) "Stop voice" else "Voice input",
                                tint = if (uiState.isListening) Color.White else StarkNeonCyan
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                val text = draft.trim()
                                if (text.isNotEmpty()) {
                                    onSendMessage(text, runAsTask)
                                    draft = ""
                                }
                            },
                            enabled = draft.isNotBlank(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (runAsTask) StarkMarkGold else StarkEmerald,
                                contentColor = StarkBgDeep,
                                disabledContainerColor = Color.White.copy(alpha = 0.12f),
                                disabledContentColor = Color.White.copy(alpha = 0.38f)
                            ),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatWelcomeCard(
    isStark: Boolean,
    modelName: String,
    onPickPrompt: (prompt: String, isTask: Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (isStark) Color(0xFF09172A) else colors.surface,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, StarkMarkGold.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(StarkMarkGold.copy(alpha = 0.18f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = StarkMarkGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "J.A.R.V.I.S. Unified Chat & Tasks",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isStark) StarkTextPrimary else colors.onSurface
                    )
                    Text(
                        text = "Powered by $modelName · Long chat + Short device tasks",
                        fontSize = 11.sp,
                        color = if (isStark) StarkNeonCyan else colors.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "Yahan lambi baat-cheet (detail answers, planning, stories, coding) aur step-by-step phone tasks — dono ek hi chat me chalte hain.",
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = if (isStark) StarkTextSecondary else colors.onSurfaceVariant
            )

            Text(
                text = "Long Chat try karein:",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = StarkNeonCyan
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StarterPromptChip("Mujhe subah se raat tak ka best productivity plan detail me banao") {
                    onPickPrompt("Mujhe subah se raat tak ka best productivity plan detail me banao", false)
                }
                StarterPromptChip("AI kaise kaam karta hai asaan Hindi me detail me samjhao") {
                    onPickPrompt("AI kaise kaam karta hai asaan Hindi me detail me samjhao", false)
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Step-by-Step Task try karein:",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = StarkMarkGold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onPickPrompt("YouTube khol kar Arijit search karo", true) },
                    label = { Text("✦ YouTube Arijit", fontSize = 11.sp) },
                    border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = StarkMarkGold.copy(alpha = 0.55f))
                )
                AssistChip(
                    onClick = { onPickPrompt("Settings khol kar screenshot lo", true) },
                    label = { Text("✦ Settings Screenshot", fontSize = 11.sp) },
                    border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = StarkMarkGold.copy(alpha = 0.55f))
                )
            }
        }
    }
}

@Composable
private fun StarterPromptChip(text: String, onClick: () -> Unit) {
    Surface(
        color = Color(0xFF0C2236),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            color = StarkTextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ChatTurnItem(
    turn: ChatTurn,
    isStark: Boolean,
    copied: Boolean,
    onCopy: () -> Unit,
    onSpeak: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (turn.userText.isNotBlank()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                Surface(
                    color = if (isStark) Color(0xFF0E3446) else colors.primaryContainer,
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                    border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.widthIn(max = 310.dp)
                ) {
                    Text(
                        text = turn.userText,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = if (isStark) StarkTextPrimary else colors.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (turn.assistantReply.isNotBlank()) {
            Surface(
                color = if (isStark) Color(0xFF091627) else colors.surface,
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                border = BorderStroke(
                    1.dp,
                    if (turn.isTaskOrAction) StarkMarkGold.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.14f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "J.A.R.V.I.S.",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkMarkGold
                            )
                            if (turn.isTaskOrAction && turn.actionSummary.isNotBlank()) {
                                Surface(
                                    color = StarkMarkGold.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = turn.actionSummary,
                                        fontSize = 9.5.sp,
                                        color = StarkMarkGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = buildString {
                                if (turn.modelUsed.isNotBlank()) append(turn.modelUsed).append(" · ")
                                append(turn.timestamp)
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = if (isStark) StarkTextSecondary else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    SelectionContainer {
                        Text(
                            text = turn.assistantReply,
                            fontSize = 13.5.sp,
                            lineHeight = 20.5.sp,
                            color = if (isStark) StarkTextPrimary else colors.onSurface
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onCopy() }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy",
                                tint = if (copied) StarkEmerald else StarkNeonCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (copied) "Copied" else "Copy",
                                fontSize = 10.5.sp,
                                color = if (copied) StarkEmerald else StarkNeonCyan
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSpeak() }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Speak",
                                tint = StarkMarkGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Read",
                                fontSize = 10.5.sp,
                                color = StarkMarkGold
                            )
                        }
                    }
                }
            }
        }
    }
}
