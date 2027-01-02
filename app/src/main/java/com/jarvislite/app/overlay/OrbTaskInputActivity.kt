package com.jarvislite.app.overlay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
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
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.ui.theme.JarvisLiteTheme
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary

/**
 * Lightweight translucent dialog Activity launched directly from the Floating Orb HUD
 * with 2 modes:
 * 1. Step-by-Step Task Launcher (`MODE_TASK`)
 * 2. Gemini Live Screen Cast Q&A (`MODE_ASK_SCREEN`)
 */
class OrbTaskInputActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = JarvisEngine.getInstance(applicationContext)
        val initialMode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_TASK

        setContent {
            val state by engine.state.collectAsState()
            var mode by rememberSaveable { mutableStateOf(initialMode) }
            var goal by rememberSaveable { mutableStateOf("") }
            var useSearchGrounding by rememberSaveable { mutableStateOf(true) }
            val linkedEnabled = state.linkedApps.filter { it.enabled }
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

            val isAskScreen = mode == MODE_ASK_SCREEN

            JarvisLiteTheme(starkHud = true) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x99000A12))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finish() }
                        .padding(horizontal = 18.dp, vertical = 24.dp)
                ) {
                    Surface(
                        color = Color(0xD9041822),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, if (isAskScreen) StarkMarkGold else Color(0xCC4CF4FF)),
                        shadowElevation = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = StarkMarkGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "J.A.R.V.I.S. · Mr.Amit",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StarkMarkGold,
                                            letterSpacing = 0.8.sp
                                        )
                                        Text(
                                            text = if (isAskScreen) "Gemini Live Screen Cast Q&A" else "Step-by-Step Task Launcher",
                                            fontSize = 10.5.sp,
                                            color = StarkNeonCyan
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { finish() },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close",
                                        tint = StarkNeonCyan
                                    )
                                }
                            }

                            // 2-tab pill switcher: Task | Ask Screen
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = if (!isAskScreen) StarkNeonCyan.copy(alpha = 0.22f) else Color(0x66062430),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (!isAskScreen) StarkNeonCyan else Color(0x444CF4FF)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { mode = MODE_TASK }
                                ) {
                                    Text(
                                        text = "✦ Task",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (!isAskScreen) StarkNeonCyan else StarkTextSecondary,
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 12.dp)
                                    )
                                }
                                Surface(
                                    color = if (isAskScreen) StarkMarkGold.copy(alpha = 0.22f) else Color(0x66062430),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (isAskScreen) StarkMarkGold else Color(0x44F3CE7A)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { mode = MODE_ASK_SCREEN }
                                ) {
                                    Text(
                                        text = "✦ Ask Screen",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAskScreen) StarkMarkGold else StarkTextSecondary,
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 12.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = goal,
                                onValueChange = { goal = it.take(320) },
                                placeholder = {
                                    Text(
                                        text = if (isAskScreen) {
                                            "e.g., Is screen par kya likha hai? Explain karo..."
                                        } else {
                                            "e.g., YouTube khol kar Arijit search karo..."
                                        },
                                        fontSize = 12.5.sp,
                                        color = StarkTextSecondary
                                    )
                                },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color(0x9903121C),
                                    unfocusedContainerColor = Color(0x8803121C),
                                    focusedBorderColor = if (isAskScreen) StarkMarkGold else StarkNeonCyan,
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
                                    border = BorderStroke(1.dp, if (useSearchGrounding) StarkNeonCyan else Color(0x444CF4FF)),
                                    modifier = Modifier.clickable { useSearchGrounding = !useSearchGrounding }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Language,
                                            contentDescription = null,
                                            tint = if (useSearchGrounding) StarkNeonCyan else StarkTextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (useSearchGrounding) "Google Search Grounding: ON" else "Google Search Grounding: OFF",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (useSearchGrounding) StarkNeonCyan else StarkTextSecondary
                                        )
                                    }
                                }
                            } else if (linkedEnabled.isNotEmpty()) {
                                Text(
                                    text = "Linked Apps (1-Tap Read Info)",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StarkMarkGold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    linkedEnabled.filter { it.allowReadInfo }.forEach { app ->
                                        AssistChip(
                                            onClick = {
                                                engine.readLinkedAppInfo(app.packageName)
                                                finish()
                                            },
                                            label = {
                                                Text(
                                                    text = "Read ${app.displayLabel}",
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = Color(0xFF9DFDF1)
                                                )
                                            },
                                            border = AssistChipDefaults.assistChipBorder(
                                                enabled = true,
                                                borderColor = Color(0x992AF5CE)
                                            ),
                                            colors = AssistChipDefaults.assistChipColors(
                                                containerColor = Color(0xAA063834)
                                            )
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val presets = if (isAskScreen) screenPresets else taskPresets
                                presets.forEach { sample ->
                                    AssistChip(
                                        onClick = {
                                            if (isAskScreen) {
                                                engine.askAboutLiveScreen(sample, useSearchGrounding, speakSummary = true)
                                                finish()
                                            } else {
                                                goal = sample
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = sample,
                                                fontSize = 10.5.sp,
                                                color = StarkTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        border = AssistChipDefaults.assistChipBorder(
                                            enabled = true,
                                            borderColor = Color(0x664CF4FF)
                                        ),
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = Color(0x99062430)
                                        )
                                    )
                                }
                            }

                            if (!isAskScreen && state.recentTasks.isNotEmpty()) {
                                Text(
                                    text = "Recent Tasks",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StarkTextSecondary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.recentTasks.take(4).forEach { task ->
                                        AssistChip(
                                            onClick = {
                                                engine.rerunTaskPlan(task.goal)
                                                finish()
                                            },
                                            label = {
                                                Text(
                                                    text = "↻ ${task.title}",
                                                    fontSize = 10.5.sp,
                                                    color = StarkMarkGold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            border = AssistChipDefaults.assistChipBorder(
                                                enabled = true,
                                                borderColor = Color(0x88F3CE7A)
                                            ),
                                            colors = AssistChipDefaults.assistChipColors(
                                                containerColor = Color(0x990A1F2C)
                                            )
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!isAskScreen) {
                                    OutlinedButton(
                                        onClick = {
                                            engine.startVoiceGuidedTask()
                                            finish()
                                        },
                                        border = BorderStroke(1.dp, StarkNeonCyan),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = null,
                                            tint = StarkNeonCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Voice Task",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StarkNeonCyan
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (isAskScreen) {
                                            engine.askAboutLiveScreen(goal.trim(), useSearchGrounding, speakSummary = true)
                                            finish()
                                        } else if (goal.isNotBlank()) {
                                            engine.startGuidedTask(goal.trim())
                                            finish()
                                        }
                                    },
                                    enabled = isAskScreen || goal.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isAskScreen) StarkMarkGold else Color(0xFF18D9B8),
                                        contentColor = StarkBgDeep,
                                        disabledContainerColor = Color(0x4418D9B8),
                                        disabledContentColor = Color(0x88FFFFFF)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (isAskScreen) "✦ Ask Gemini" else "✦ Start Task",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "extra_orb_input_mode"
        const val MODE_TASK = "task"
        const val MODE_ASK_SCREEN = "ask_screen"
    }
}
