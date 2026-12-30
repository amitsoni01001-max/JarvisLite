package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkSurface
import com.jarvislite.app.ui.theme.StarkSurfaceElevated
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary

/**
 * Dedicated Gemini-style "Custom Instructions" (Saved Rules) screen.
 * Saved rules persist in EncryptedSharedPreferences and guide every voice, text, and Screen Cast reply.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstructionsScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onAddInstruction: (String) -> Unit,
    onUpdateInstruction: (String, String) -> Unit,
    onToggleInstruction: (String) -> Unit,
    onDeleteInstruction: (String) -> Unit,
    onClearAll: () -> Unit
) {
    var draftRule by rememberSaveable { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<CustomInstructionItem?>(null) }
    var editingText by remember { mutableStateOf("") }

    val starterRules = remember {
        listOf(
            "Mujhe hamesha 'Boss' bol kar address karo",
            "Hamesha short aur simple Hinglish me jawab do",
            "Music ke liye hamesha Spotify kholo",
            "Har jawab polite aur friendly rakho",
            "Reply hamesha 1 chhoti line me do"
        )
    }

    val activeCount = uiState.customInstructions.count { it.enabled }

    editingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { editingItem = null },
            containerColor = StarkSurface,
            title = {
                Text(
                    text = "Edit Instruction",
                    color = StarkMarkGold,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = editingText,
                    onValueChange = { editingText = it.take(CustomInstructionFormatter.MAX_RULE_CHARS) },
                    label = { Text("Saved rule", color = StarkTextSecondary) },
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = StarkBgDeep,
                        unfocusedContainerColor = StarkBgDeep,
                        focusedBorderColor = StarkNeonCyan,
                        unfocusedBorderColor = StarkBorderCyan,
                        focusedTextColor = StarkTextPrimary,
                        unfocusedTextColor = StarkTextPrimary,
                        cursorColor = StarkNeonCyan
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editingText.isNotBlank()) {
                            onUpdateInstruction(item.id, editingText)
                        }
                        editingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StarkNeonCyan,
                        contentColor = StarkBgDeep
                    )
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("Cancel", color = StarkTextSecondary)
                }
            }
        )
    }

    Scaffold(
        containerColor = StarkBgDeep,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF040D1C),
                    titleContentColor = StarkNeonCyan
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = StarkTextPrimary
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Custom Instructions",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkMarkGold
                        )
                        Text(
                            text = if (uiState.customInstructionsEnabled) {
                                "$activeCount active · Gemini-style Saved Rules"
                            } else {
                                "Paused globally"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = if (uiState.customInstructionsEnabled) StarkEmerald else StarkTextSecondary
                        )
                    }
                },
                actions = {
                    Switch(
                        checked = uiState.customInstructionsEnabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Info card
            Surface(
                color = Color(0xFF101B2D),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = StarkMarkGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Yahan apni pasand ke rules save karein (jaise Gemini 'Saved Info'). J.A.R.V.I.S. har voice, text, aur Screen Cast command me in rules ko follow karega.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = StarkTextSecondary
                    )
                }
            }

            // Add new rule card
            Surface(
                color = Color(0xFF101B2D),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Add New Instruction",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkNeonCyan
                    )
                    OutlinedTextField(
                        value = draftRule,
                        onValueChange = { draftRule = it.take(CustomInstructionFormatter.MAX_RULE_CHARS) },
                        placeholder = {
                            Text(
                                text = "e.g., Mujhe hamesha 'Boss' bol kar baat karo...",
                                fontSize = 12.5.sp,
                                color = StarkTextSecondary
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = StarkBgDeep,
                            unfocusedContainerColor = StarkBgDeep,
                            focusedBorderColor = StarkNeonCyan,
                            unfocusedBorderColor = StarkBorderCyan,
                            focusedTextColor = StarkTextPrimary,
                            unfocusedTextColor = StarkTextPrimary,
                            cursorColor = StarkNeonCyan
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${draftRule.length}/${CustomInstructionFormatter.MAX_RULE_CHARS}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = StarkTextSecondary
                        )
                        Button(
                            onClick = {
                                if (draftRule.isNotBlank()) {
                                    onAddInstruction(draftRule)
                                    draftRule = ""
                                }
                            },
                            enabled = draftRule.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StarkNeonCyan,
                                contentColor = StarkBgDeep,
                                disabledContainerColor = StarkSurfaceElevated,
                                disabledContentColor = StarkTextSecondary.copy(alpha = 0.5f)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Instruction", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }

            // 1-Tap Starter Examples
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick Starter Examples (1-Tap Add)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StarkMarkGold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    starterRules.forEach { sample ->
                        AssistChip(
                            onClick = { onAddInstruction(sample) },
                            label = {
                                Text(
                                    text = "+ $sample",
                                    fontSize = 11.sp,
                                    color = StarkTextPrimary
                                )
                            },
                            border = AssistChipDefaults.assistChipBorder(
                                enabled = true,
                                borderColor = StarkBorderCyan
                            ),
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = StarkSurface
                            )
                        )
                    }
                }
            }

            // Saved Rules List
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saved Instructions (${uiState.customInstructions.size})",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = StarkTextPrimary
                )
                if (uiState.customInstructions.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Clear All", color = StarkCrimson, fontSize = 12.sp)
                    }
                }
            }

            if (uiState.customInstructions.isEmpty()) {
                Surface(
                    color = StarkSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Abhi koi custom instruction saved nahi hai. Upar type karein ya starter example chip par tap karein.",
                        fontSize = 12.sp,
                        color = StarkTextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                uiState.customInstructions.forEach { rule ->
                    val effectiveActive = uiState.customInstructionsEnabled && rule.enabled
                    Surface(
                        color = if (effectiveActive) StarkSurfaceElevated else StarkSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (effectiveActive) StarkNeonCyan.copy(alpha = 0.55f)
                            else StarkBorderCyan.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { onToggleInstruction(rule.id) }
                            )
                            Text(
                                text = rule.text,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = if (effectiveActive) StarkTextPrimary else StarkTextSecondary.copy(alpha = 0.65f),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    editingText = rule.text
                                    editingItem = rule
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit instruction",
                                    tint = StarkMarkGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteInstruction(rule.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete instruction",
                                    tint = StarkCrimson,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Mandatory Safety Guardrail Note
            Surface(
                color = Color(0xFF062925),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StarkEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = StarkEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Safety note: Custom Instructions se Banking/UPI blocklist ya mandatory confirmation dialogs bypass nahi honge.",
                        fontSize = 11.sp,
                        color = StarkEmerald
                    )
                }
            }
        }
    }
}
