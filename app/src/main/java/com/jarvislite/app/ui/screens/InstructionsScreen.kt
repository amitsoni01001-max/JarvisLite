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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.foundation.clickable
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.ai.JarvisOperatingManual
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.ui.theme.AppleColors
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
import com.jarvislite.app.ui.theme.rememberApplePalette
import kotlinx.coroutines.delay

/**
 * Dedicated Gemini-style "Custom Instructions" (Saved Rules) AND actionable
 * "Jarvis Operating Manual" screen with independent ON/OFF switches.
 * Includes 2 permanently locked built-in rules (Boss/Sir/Mr. Amit + Female Persona & Strict Rule Obedience).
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
    onClearAll: () -> Unit,
    initialTab: Int = 0,
    onToggleOperatingManual: (Boolean) -> Unit = {},
    onSaveOperatingManualNotes: (String) -> Unit = {},
    onTogglePermanentHumor: (Boolean) -> Unit = {}
) {
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var draftRule by rememberSaveable { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<CustomInstructionItem?>(null) }
    var editingText by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showSavedBanner by remember { mutableStateOf(false) }
    var manualIsHinglish by rememberSaveable { mutableStateOf(true) }
    var manualNotesDraft by rememberSaveable(uiState.operatingManualCustomText) {
        mutableStateOf(uiState.operatingManualCustomText)
    }
    var manualNotesSavedVisible by remember { mutableStateOf(false) }

    LaunchedEffect(showSavedBanner) {
        if (showSavedBanner) {
            delay(2500L)
            showSavedBanner = false
        }
    }

    val starterRules = remember {
        listOf(
            "Hamesha saral Hindi me baat karo",
            "Music ke liye hamesha Spotify kholo",
            "Jab main office mode bolun to volume mute karo aur WhatsApp kholo",
            "Har jawab polite aur chhota rakho"
        )
    }

    val lockedRules = uiState.customInstructions.filter { it.locked }
    val userRules = uiState.customInstructions.filterNot { it.locked }
    val activeCount = lockedRules.size +
        (if (uiState.permanentHumorEnabled) 1 else 0) +
        (if (uiState.customInstructionsEnabled) userRules.count { it.enabled } else 0)

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = StarkSurface,
            title = { Text("Clear My Instructions?", color = StarkMarkGold, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Sirf aapki add ki hui custom instructions hatengi. 2 permanently locked built-in rules (Boss/Sir/Mr. Amit aur Persona/Rule Follow) safe rahenge.",
                    color = StarkTextSecondary,
                    fontSize = 12.5.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAll()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StarkCrimson, contentColor = Color.White)
                ) {
                    Text("Clear", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = StarkTextSecondary)
                }
            }
        )
    }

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
                            text = if (selectedTab == 0) "Custom Instructions" else "Jarvis Operating Manual",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkMarkGold
                        )
                        Text(
                            text = if (selectedTab == 0) {
                                if (uiState.customInstructionsEnabled) {
                                    "$activeCount active · Top-Priority Saved Rules"
                                } else {
                                    "Saved Rules paused globally"
                                }
                            } else {
                                if (uiState.operatingManualEnabled) {
                                    "ACTIVE · Full Non-Money Control (12 steps)"
                                } else {
                                    "OFF · Conservative Mode"
                                }
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = if ((selectedTab == 0 && uiState.customInstructionsEnabled) ||
                                (selectedTab == 1 && uiState.operatingManualEnabled)
                            ) StarkEmerald else StarkTextSecondary
                        )
                    }
                },
                actions = {
                    Switch(
                        checked = if (selectedTab == 0) uiState.customInstructionsEnabled else uiState.operatingManualEnabled,
                        onCheckedChange = { checked ->
                            if (selectedTab == 0) onToggleEnabled(checked)
                            else onToggleOperatingManual(checked)
                        },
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
            // Apple-style 2-tab segmented switcher
            Surface(
                color = Color(0xFF0A1424),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isRules = selectedTab == 0
                    Surface(
                        color = if (isRules) StarkNeonCyan.copy(alpha = 0.18f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = if (isRules) BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.55f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTab = 0 }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (isRules) StarkMarkGold else StarkTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Saved Rules ($activeCount)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isRules) StarkTextPrimary else StarkTextSecondary
                            )
                        }
                    }

                    val isManual = selectedTab == 1
                    Surface(
                        color = if (isManual) StarkEmerald.copy(alpha = 0.18f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = if (isManual) BorderStroke(1.dp, StarkEmerald.copy(alpha = 0.55f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTab = 1 }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = if (isManual) StarkEmerald else StarkTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Operating Manual",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isManual) StarkTextPrimary else StarkTextSecondary
                            )
                        }
                    }
                }
            }

            if (selectedTab == 0) {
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
                            text = "Aapke saved rules AES-256 + durable backup me save hote hain (kabhi apne aap delete nahi honge). Upar ke 2 rules permanently LOCKED hain (Boss / Sir / Mr. Amit + Female J.A.R.V.I.S. persona & strict rule obedience).",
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
                                    text = "e.g., Hamesha saral Hindi me jawab do ya Music ke liye Spotify kholo...",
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
                                text = if (showSavedBanner) "✓ Saved permanently!" else "${draftRule.length}/${CustomInstructionFormatter.MAX_RULE_CHARS}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = if (showSavedBanner) StarkEmerald else StarkTextSecondary,
                                fontWeight = if (showSavedBanner) FontWeight.Bold else FontWeight.Normal
                            )
                            Button(
                                onClick = {
                                    if (draftRule.isNotBlank()) {
                                        onAddInstruction(draftRule)
                                        draftRule = ""
                                        showSavedBanner = true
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
                                onClick = {
                                    onAddInstruction(sample)
                                    showSavedBanner = true
                                },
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

                // Permanently Locked Built-in Rules + Permanent Toggleable Humor Rule
                if (lockedRules.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = AppleColors.Yellow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Permanent Built-in Rules (${lockedRules.size + 1})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleColors.Yellow
                        )
                    }
                    lockedRules.forEach { rule ->
                        Surface(
                            color = Color(0xFF1C1C1E),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(0.9.dp, AppleColors.Yellow.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Locked",
                                        tint = AppleColors.Yellow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "LOCKED · PERMANENT · ALWAYS ON",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppleColors.Yellow
                                    )
                                }
                                Text(
                                    text = rule.text,
                                    fontSize = 12.2.sp,
                                    lineHeight = 17.5.sp,
                                    color = StarkTextPrimary
                                )
                            }
                        }
                    }

                    // Permanent Humor / Hansi-Majak Instruction with dedicated ON/OFF Switch
                    Surface(
                        color = if (uiState.permanentHumorEnabled) Color(0xFF28131A) else Color(0xFF1C1C1E),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            0.9.dp,
                            if (uiState.permanentHumorEnabled) AppleColors.Pink.copy(alpha = 0.72f)
                            else Color(0xFF38383A)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Permanent Humor Mode",
                                        tint = if (uiState.permanentHumorEnabled) AppleColors.Pink else StarkTextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "PERMANENT · ON/OFF TOGGLE",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (uiState.permanentHumorEnabled) AppleColors.Pink else StarkTextSecondary
                                    )
                                    Surface(
                                        color = if (uiState.permanentHumorEnabled) AppleColors.Green.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = if (uiState.permanentHumorEnabled) "ON · Hansi-Majak" else "OFF · Serious",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (uiState.permanentHumorEnabled) AppleColors.Green else StarkTextSecondary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Switch(
                                    checked = uiState.permanentHumorEnabled,
                                    onCheckedChange = onTogglePermanentHumor
                                )
                            }
                            Text(
                                text = "Command & Topic Hansi-Majak Mode (Witty Banter)",
                                fontSize = 12.6.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StarkTextPrimary
                            )
                            Text(
                                text = CustomInstructionFormatter.PERMANENT_HUMOR_RULE_TEXT,
                                fontSize = 11.8.sp,
                                lineHeight = 17.sp,
                                color = StarkTextSecondary
                            )
                        }
                    }
                }

                // My Saved Unlocked Instructions List
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My Custom Instructions (${userRules.size})",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkTextPrimary
                    )
                    if (userRules.isNotEmpty()) {
                        TextButton(onClick = { showClearConfirm = true }) {
                            Text("Clear All", color = StarkCrimson, fontSize = 12.sp)
                        }
                    }
                }

                if (userRules.isEmpty()) {
                    Surface(
                        color = StarkSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Abhi koi custom instruction saved nahi hai. Upar type karein ya starter example chip par tap karein. (2 locked rules hamesha active rehte hain.)",
                            fontSize = 12.sp,
                            color = StarkTextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    userRules.forEach { rule ->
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
            } else {
                // TAB 1: Actionable Jarvis Operating Manual
                Surface(
                    color = if (uiState.operatingManualEnabled) Color(0xFF072628) else Color(0xFF101B2D),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.operatingManualEnabled) StarkEmerald.copy(alpha = 0.6f)
                        else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.operatingManualEnabled) {
                                    "Operating Manual: ACTIVE"
                                } else {
                                    "Operating Manual: OFF"
                                },
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.operatingManualEnabled) StarkEmerald else StarkTextPrimary
                            )
                            Text(
                                text = if (uiState.operatingManualEnabled) {
                                    "Full device & screen control (up to 12 steps) · Money/Payment apps & websites hard-excluded."
                                } else {
                                    "Paused — manual rules are NOT sent to Gemini and UI taps ask confirmation unless Screen Cast is ON."
                                },
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = StarkTextSecondary
                            )
                        }
                        Switch(
                            checked = uiState.operatingManualEnabled,
                            onCheckedChange = onToggleOperatingManual
                        )
                    }
                }

                // Mandatory Money & Payment Site Exclusion Shield Banner
                Surface(
                    color = Color(0xFF062925),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StarkEmerald.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = StarkEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Money/Payment Apps & Sites Excluded: PhonePe, GPay, Paytm, BHIM, banking/trading apps AUR Razorpay, PayU, BillDesk, CCAvenue, Cashfree, Stripe, PayPal, NetBanking, UPI PIN, Card/CVV checkout pages hamesha hard-blocked rahengi.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = StarkEmerald
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Operating Playbook (5 Chapters)",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkMarkGold
                    )
                    FilterChip(
                        selected = manualIsHinglish,
                        onClick = { manualIsHinglish = !manualIsHinglish },
                        label = {
                            Text(
                                text = if (manualIsHinglish) "Hinglish" else "English",
                                fontSize = 11.sp
                            )
                        }
                    )
                }

                JarvisOperatingManual.CHAPTERS.forEach { chapter ->
                    Surface(
                        color = Color(0xFF101B2D),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = if (manualIsHinglish) chapter.titleHinglish else chapter.titleEnglish,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkNeonCyan
                            )
                            Text(
                                text = if (manualIsHinglish) chapter.summaryHinglish else chapter.summaryEnglish,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = StarkTextSecondary
                            )
                        }
                    }
                }

                // Custom Operating Manual Notes Editor
                Surface(
                    color = Color(0xFF101B2D),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Custom Manual Add-On Notes",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkMarkGold
                        )
                        Text(
                            text = "Apne extra operating rules yahan likhein — jab Manual ON hoga, Jarvis inhe bhi playbook ke saath follow karega.",
                            fontSize = 11.5.sp,
                            color = StarkTextSecondary
                        )
                        OutlinedTextField(
                            value = manualNotesDraft,
                            onValueChange = {
                                manualNotesDraft = it.take(JarvisOperatingManual.MAX_CUSTOM_NOTES_CHARS)
                                manualNotesSavedVisible = false
                            },
                            placeholder = {
                                Text(
                                    text = "e.g., Video open hone ke baad mute rakho. Subah alarm ke saath weather bhi batao...",
                                    fontSize = 12.sp,
                                    color = StarkTextSecondary
                                )
                            },
                            minLines = 3,
                            maxLines = 6,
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
                                text = "${manualNotesDraft.length}/${JarvisOperatingManual.MAX_CUSTOM_NOTES_CHARS}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = StarkTextSecondary
                            )
                            Button(
                                onClick = {
                                    onSaveOperatingManualNotes(manualNotesDraft)
                                    manualNotesSavedVisible = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StarkEmerald,
                                    contentColor = StarkBgDeep
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Manual Notes", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        if (manualNotesSavedVisible) {
                            Text(
                                text = "Manual notes saved securely.",
                                fontSize = 11.5.sp,
                                color = StarkEmerald,
                                fontWeight = FontWeight.Medium
                            )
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
                        text = "Safety note: Custom Instructions ya Operating Manual se Banking/UPI apps, Payment websites, ya mandatory confirmation dialogs bypass nahi honge.",
                        fontSize = 11.sp,
                        color = StarkEmerald
                    )
                }
            }
        }
    }
}
