package com.jarvislite.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.ChatReplyMode
import com.jarvislite.app.ui.theme.CompactButtonPadding
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary

object GeminiModalMode {
    const val TASK = "task"
    const val ASK_SCREEN = "ask_screen"
    const val CHAT = "chat"
}

/**
 * Compact shared 3-tab Gemini modal (`Task | Ask Screen | Chat`) rendered BOTH inside the main App
 * (`HomeScreen.kt`) AND in the Floating Orb dialog (`OrbTaskInputActivity.kt`) with zero duplication.
 */
@Composable
fun GeminiTaskAndAskScreenModal(
    uiState: AssistantUiState,
    initialMode: String = GeminiModalMode.ASK_SCREEN,
    onDismiss: () -> Unit,
    onStartTask: (String) -> Unit,
    onStartVoiceTask: () -> Unit,
    onAskScreen: (question: String, useGoogleSearch: Boolean) -> Unit,
    onSendChat: (String) -> Unit,
    onSelectReplyMode: (ChatReplyMode) -> Unit,
    onReadLinkedApp: (String) -> Unit,
    onRerunTask: (String) -> Unit
) {
    var mode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var goal by rememberSaveable { mutableStateOf("") }
    var useSearchGrounding by rememberSaveable { mutableStateOf(true) }
    val linkedEnabled = uiState.linkedApps.filter { it.enabled && it.allowReadInfo }

    val taskPresets = remember {
        listOf(
            "Torch on karo aur volume 50% karo",
            "YouTube khol kar Arijit search karo",
            "Settings khol kar screenshot lo"
        )
    }
    val screenPresets = remember {
        listOf(
            "Is screen ko detail me samjhao",
            "Saara text nikalo (OCR)",
            "Hindi me translate karo",
            "Is par Google search karo"
        )
    }
    val chatPresets = remember {
        listOf(
            "Mujhe ek detailed plan bana kar do",
            "Mere sabhi linked apps ka update do",
            "Aaj ka productive schedule banao"
        )
    }

    val isAskScreen = mode == GeminiModalMode.ASK_SCREEN
    val isChat = mode == GeminiModalMode.CHAT
    val borderAccent = when (mode) {
        GeminiModalMode.ASK_SCREEN -> StarkMarkGold
        GeminiModalMode.CHAT -> Color(0xFF38BDF8)
        else -> Color(0xCC4CF4FF)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6000810))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Surface(
            color = Color(0xE8041822),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, borderAccent),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(
                modifier = Modifier.padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = StarkMarkGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = "J.A.R.V.I.S. · Mr.Amit",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkMarkGold,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = when (mode) {
                                    GeminiModalMode.ASK_SCREEN -> "Gemini Live Screen Cast Q&A"
                                    GeminiModalMode.CHAT -> "Gemini Long Chat & Follow-Up"
                                    else -> "Step-by-Step Task Launcher"
                                },
                                fontSize = 9.5.sp,
                                color = StarkNeonCyan
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = StarkNeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Compact 3-tab pill switcher: Task | Ask Screen | Chat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ModalModePill(
                        label = "✦ Task",
                        selected = mode == GeminiModalMode.TASK,
                        activeColor = StarkNeonCyan,
                        modifier = Modifier.weight(1f)
                    ) { mode = GeminiModalMode.TASK }
                    ModalModePill(
                        label = "✦ Ask Screen",
                        selected = isAskScreen,
                        activeColor = StarkMarkGold,
                        modifier = Modifier.weight(1.15f)
                    ) { mode = GeminiModalMode.ASK_SCREEN }
                    ModalModePill(
                        label = "💬 Chat",
                        selected = isChat,
                        activeColor = Color(0xFF38BDF8),
                        modifier = Modifier.weight(0.95f)
                    ) { mode = GeminiModalMode.CHAT }
                }

                OutlinedTextField(
                    value = goal,
                    onValueChange = { goal = it.take(if (isChat) 800 else 320) },
                    placeholder = {
                        Text(
                            text = when (mode) {
                                GeminiModalMode.ASK_SCREEN -> "e.g., Is screen par kya likha hai? Explain karo..."
                                GeminiModalMode.CHAT -> "Koi bhi lamba sawal, plan ya follow-up likhein..."
                                else -> "e.g., YouTube khol kar Arijit search karo..."
                            },
                            fontSize = 11.sp,
                            color = StarkTextSecondary
                        )
                    },
                    minLines = 2,
                    maxLines = if (isChat) 5 else 3,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0x9903121C),
                        unfocusedContainerColor = Color(0x8803121C),
                        focusedBorderColor = borderAccent,
                        unfocusedBorderColor = Color(0x664CF4FF),
                        focusedTextColor = StarkTextPrimary,
                        unfocusedTextColor = StarkTextPrimary,
                        cursorColor = StarkNeonCyan
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (isAskScreen) {
                    Surface(
                        color = if (useSearchGrounding) Color(0xAA0A2A4A) else Color(0x66062430),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.9.dp, if (useSearchGrounding) StarkNeonCyan else Color(0x444CF4FF)),
                        modifier = Modifier.clickable { useSearchGrounding = !useSearchGrounding }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Language,
                                contentDescription = null,
                                tint = if (useSearchGrounding) StarkNeonCyan else StarkTextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (useSearchGrounding) "Google Search Grounding: ON" else "Google Search Grounding: OFF",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (useSearchGrounding) StarkNeonCyan else StarkTextSecondary
                            )
                        }
                    }
                } else if (isChat) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ChatReplyMode.entries.forEach { m ->
                            ModalModePill(
                                label = m.shortTag,
                                selected = uiState.chatReplyMode == m,
                                activeColor = StarkMarkGold,
                                modifier = Modifier.weight(1f)
                            ) { onSelectReplyMode(m) }
                        }
                    }
                } else if (linkedEnabled.isNotEmpty()) {
                    Text(
                        text = "Linked Apps (Zero-Open Read)",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StarkMarkGold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        linkedEnabled.forEach { app ->
                            CompactModalChip(
                                label = "Read ${app.displayLabel}",
                                textColor = Color(0xFF9DFDF1),
                                borderColor = Color(0x992AF5CE),
                                bgColor = Color(0xAA063834)
                            ) {
                                onReadLinkedApp(app.packageName)
                                onDismiss()
                            }
                        }
                    }
                }

                // Quick Preset Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val presets = when (mode) {
                        GeminiModalMode.ASK_SCREEN -> screenPresets
                        GeminiModalMode.CHAT -> chatPresets
                        else -> taskPresets
                    }
                    presets.forEach { sample ->
                        CompactModalChip(
                            label = sample,
                            textColor = StarkTextPrimary,
                            borderColor = Color(0x664CF4FF),
                            bgColor = Color(0x99062430)
                        ) {
                            if (isAskScreen) {
                                onAskScreen(sample, useSearchGrounding)
                                onDismiss()
                            } else {
                                goal = sample
                            }
                        }
                    }
                }

                if (mode == GeminiModalMode.TASK && uiState.recentTasks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        uiState.recentTasks.take(4).forEach { task ->
                            CompactModalChip(
                                label = "↻ ${task.title}",
                                textColor = StarkMarkGold,
                                borderColor = Color(0x88F3CE7A),
                                bgColor = Color(0x990A1F2C)
                            ) {
                                onRerunTask(task.goal)
                                onDismiss()
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (mode == GeminiModalMode.TASK) {
                        OutlinedButton(
                            onClick = {
                                onStartVoiceTask()
                                onDismiss()
                            },
                            contentPadding = CompactButtonPadding,
                            border = BorderStroke(0.9.dp, StarkNeonCyan),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(33.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = StarkNeonCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Voice Task",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkNeonCyan,
                                maxLines = 1
                            )
                        }
                    }
                    Button(
                        onClick = {
                            when (mode) {
                                GeminiModalMode.ASK_SCREEN -> {
                                    onAskScreen(goal.trim(), useSearchGrounding)
                                    onDismiss()
                                }
                                GeminiModalMode.CHAT -> {
                                    if (goal.isNotBlank()) {
                                        onSendChat(goal.trim())
                                        onDismiss()
                                    }
                                }
                                else -> {
                                    if (goal.isNotBlank()) {
                                        onStartTask(goal.trim())
                                        onDismiss()
                                    }
                                }
                            }
                        },
                        enabled = isAskScreen || goal.isNotBlank(),
                        contentPadding = CompactButtonPadding,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when (mode) {
                                GeminiModalMode.ASK_SCREEN -> StarkMarkGold
                                GeminiModalMode.CHAT -> Color(0xFF38BDF8)
                                else -> Color(0xFF18D9B8)
                            },
                            contentColor = StarkBgDeep,
                            disabledContainerColor = Color(0x4418D9B8),
                            disabledContentColor = Color(0x88FFFFFF)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(33.dp)
                    ) {
                        Text(
                            text = when (mode) {
                                GeminiModalMode.ASK_SCREEN -> "✦ Ask Gemini"
                                GeminiModalMode.CHAT -> "💬 Send to Gemini"
                                else -> "✦ Start Task"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalModePill(
    label: String,
    selected: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) activeColor.copy(alpha = 0.22f) else Color(0x66062430),
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.9.dp, if (selected) activeColor else activeColor.copy(alpha = 0.30f)),
        modifier = modifier
            .height(27.dp)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) activeColor else StarkTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactModalChip(
    label: String,
    textColor: Color,
    borderColor: Color,
    bgColor: Color,
    onClick: () -> Unit
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.8.dp, borderColor),
        modifier = Modifier
            .height(26.dp)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                fontSize = 9.8.sp,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
