package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.jarvislite.app.ui.theme.CompactSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkSurface
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary

/**
 * Customizer screen for the translucent sci-fi Floating Orb HUD (J.A.R.V.I.S. · Mr.Amit):
 * adjust glass opacity, toggle/remove built-in buttons, and add custom or Linked App shortcuts.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun OrbCustomizerScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onOpacityChange: (Int) -> Unit,
    onToggleBuiltIn: (OrbHudButtonId) -> Unit,
    onToggleShowLegend: (Boolean) -> Unit,
    onToggleShowTaskChip: (Boolean) -> Unit,
    onAddCustomButton: (label: String, command: String, linkedPackage: String, isTaskMode: Boolean) -> Unit,
    onRemoveCustomButton: (String) -> Unit,
    onResetDefaults: () -> Unit
) {
    val cfg = uiState.orbHudConfig
    var showAddDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val categories = remember { listOf("Primary", "Tasks & Apps", "Controls", "Navigation", "Capture") }

    if (showAddDialog) {
        AddCustomOrbButtonDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { label, command, isTask ->
                onAddCustomButton(label, command, "", isTask)
                showAddDialog = false
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = StarkSurface,
            title = { Text("Reset Orb HUD?", color = StarkMarkGold, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Opacity, buttons aur custom shortcuts default sci-fi preset par reset ho jayenge.",
                    color = StarkTextSecondary,
                    fontSize = 12.5.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetDefaults()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep)
                ) {
                    Text("Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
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
                            text = "Orb HUD Customizer",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkMarkGold
                        )
                        Text(
                            text = "J.A.R.V.I.S. · Mr.Amit · ${cfg.enabledBuiltIns.size} buttons · ${cfg.opacityPercent}% glass",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = StarkNeonCyan
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showResetConfirm = true }) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset defaults",
                            tint = StarkTextSecondary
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Live translucent preview card
            val previewBgAlpha = (cfg.computePanelBgAlpha() / 255f).coerceIn(0.35f, 0.96f)
            val previewBtnAlpha = (cfg.computeButtonBgAlpha() / 255f).coerceIn(0.35f, 0.92f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F2633), RoundedCornerShape(13.dp))
                    .padding(12.dp)
            ) {
                Surface(
                    color = Color(0xFF041822).copy(alpha = previewBgAlpha),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, Color(0xE652F5FF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "J.A.R.V.I.S. · Mr.Amit",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE8FDFF)
                            )
                            Text(
                                text = "${cfg.opacityPercent}% GLASS",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2BF5CE)
                            )
                        }
                        val coreItems = listOf(
                            Triple(OrbHudButtonId.SPEAK, "🎙 Speak", Color(0xFF0A3A44) to Color(0xFF38F2D6)),
                            Triple(OrbHudButtonId.CAST, "✦ Cast", Color(0xFF0C2A4A) to Color(0xFF60A5FA)),
                            Triple(OrbHudButtonId.AUTO, "∞ Auto", Color(0xFF083A2F) to Color(0xFF34D399)),
                            Triple(OrbHudButtonId.KILL, "✕ KILL", Color(0xFF4C1120) to Color(0xFFFF4D6D))
                        )
                        val extraCount = cfg.enabledBuiltIns.count { id ->
                            id != OrbHudButtonId.SPEAK &&
                                id != OrbHudButtonId.CAST &&
                                id != OrbHudButtonId.AUTO &&
                                id != OrbHudButtonId.KILL
                        } + cfg.customButtons.size
                        coreItems.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { (id, label, colors) ->
                                    val enabled = cfg.isBuiltInEnabled(id)
                                    val (fillCol, strokeCol) = colors
                                    Surface(
                                        color = fillCol.copy(alpha = if (enabled) previewBtnAlpha else 0.16f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            strokeCol.copy(alpha = if (enabled) 0.85f else 0.22f)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = (if (id == OrbHudButtonId.KILL) Color(0xFFFFE4E8) else Color(0xFFECFDFF))
                                                .copy(alpha = if (enabled) 1f else 0.35f),
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (extraCount > 0) {
                            Text(
                                text = "+ $extraCount extra customized option(s) enabled",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                color = StarkMarkGold
                            )
                        }
                    }
                }
            }

            // Transparency slider & toggles
            Surface(
                color = StarkSurface,
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Screen Transparency",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkTextPrimary
                        )
                        Text(
                            text = "${cfg.opacityPercent}%",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkNeonCyan
                        )
                    }
                    Slider(
                        value = cfg.opacityPercent.toFloat(),
                        onValueChange = { onOpacityChange(it.toInt()) },
                        valueRange = OrbHudConfig.MIN_OPACITY_PERCENT.toFloat()..OrbHudConfig.MAX_OPACITY_PERCENT.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = StarkNeonCyan,
                            activeTrackColor = StarkNeonCyan,
                            inactiveTrackColor = StarkBorderCyan.copy(alpha = 0.35f)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Clear 55%" to 55, "Balanced 72%" to 72, "Solid 90%" to 90).forEach { (label, pct) ->
                            FilterChip(
                                selected = cfg.opacityPercent == pct,
                                onClick = { onOpacityChange(pct) },
                                label = { Text(label, fontSize = 10.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StarkNeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = StarkNeonCyan
                                )
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Color Dot Legend", fontSize = 12.sp, color = StarkTextPrimary)
                        CompactSwitch(checked = cfg.showLegend, onCheckedChange = onToggleShowLegend)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show ✦ TASK Chip Below Orb", fontSize = 12.sp, color = StarkTextPrimary)
                        CompactSwitch(checked = cfg.showTaskChipOnOrb, onCheckedChange = onToggleShowTaskChip)
                    }
                }
            }

            // Built-in button toggles grouped by category
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Orb HUD Options (Show / Hide / Remove)",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = StarkTextPrimary
                )
                Text(
                    text = "Default: Speak, Cast, Auto & KILL — customize and add more options below anytime.",
                    fontSize = 11.sp,
                    color = StarkTextSecondary
                )
            }
            categories.forEach { category ->
                val items = OrbHudButtonId.entries.filter { it.category == category }
                Surface(
                    color = Color(0xFF0A1726),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.8.dp, StarkBorderCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = category,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkMarkGold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items.forEach { btnId ->
                                val selected = cfg.isBuiltInEnabled(btnId)
                                FilterChip(
                                    selected = selected,
                                    onClick = { onToggleBuiltIn(btnId) },
                                    label = { Text(btnId.defaultLabel, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF0A4D46),
                                        selectedLabelColor = Color(0xFF9DFDF1)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Custom buttons section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Custom Shortcuts (${cfg.customButtons.size}/${OrbHudConfig.MAX_CUSTOM_BUTTONS})",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = StarkTextPrimary
                )
                Button(
                    onClick = { showAddDialog = true },
                    enabled = cfg.customButtons.size < OrbHudConfig.MAX_CUSTOM_BUTTONS,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Button", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            val linkedEnabled = uiState.linkedApps.filter { it.enabled }
            if (linkedEnabled.isNotEmpty()) {
                Text(
                    text = "Quick Add from Personal Linked Apps",
                    fontSize = 11.sp,
                    color = StarkMarkGold,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    linkedEnabled.forEach { app ->
                        AssistChip(
                            onClick = {
                                onAddCustomButton("Open ${app.displayLabel}".take(20), "", app.packageName, false)
                            },
                            label = { Text("+ Open ${app.displayLabel}", fontSize = 11.sp, color = StarkTextPrimary) },
                            border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = StarkNeonCyan),
                            colors = AssistChipDefaults.assistChipColors(containerColor = StarkSurface)
                        )
                        if (app.allowReadInfo) {
                            AssistChip(
                                onClick = {
                                    onAddCustomButton(
                                        "Read ${app.displayLabel}".take(20),
                                        "${app.displayLabel} se jankari lo",
                                        app.packageName,
                                        true
                                    )
                                },
                                label = { Text("+ Read ${app.displayLabel}", fontSize = 11.sp, color = StarkEmerald) },
                                border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = StarkEmerald),
                                colors = AssistChipDefaults.assistChipColors(containerColor = StarkSurface)
                            )
                        }
                    }
                }
            }

            if (cfg.customButtons.isEmpty()) {
                Surface(
                    color = StarkSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, StarkBorderCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Koi custom button nahi hai. '+ Add Button' tap karke koi bhi command ya task button Orb me jodein.",
                        fontSize = 12.sp,
                        color = StarkTextSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                cfg.customButtons.forEach { btn ->
                    Surface(
                        color = Color(0xFF0C1E2E),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, if (btn.isTaskMode) StarkMarkGold.copy(alpha = 0.6f) else StarkNeonCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (btn.isTaskMode) "✦ ${btn.label}" else btn.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StarkTextPrimary
                                )
                                Text(
                                    text = btn.command.ifBlank { "Open ${btn.linkedPackage}" },
                                    fontSize = 10.5.sp,
                                    color = StarkTextSecondary,
                                    maxLines = 1
                                )
                            }
                            IconButton(onClick = { onRemoveCustomButton(btn.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = StarkCrimson)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AddCustomOrbButtonDialog(
    onDismiss: () -> Unit,
    onAdd: (label: String, command: String, isTaskMode: Boolean) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("") }
    var isTask by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StarkSurface,
        title = { Text("Add Orb HUD Button", color = StarkMarkGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(24) },
                    label = { Text("Button Name (e.g., Music Mode)", fontSize = 11.5.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = StarkBgDeep,
                        unfocusedContainerColor = StarkBgDeep,
                        focusedBorderColor = StarkNeonCyan,
                        unfocusedBorderColor = StarkBorderCyan,
                        focusedTextColor = StarkTextPrimary,
                        unfocusedTextColor = StarkTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it.take(220) },
                    label = { Text("Command / Step-by-Step Task", fontSize = 11.5.sp) },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = StarkBgDeep,
                        unfocusedContainerColor = StarkBgDeep,
                        focusedBorderColor = StarkNeonCyan,
                        unfocusedBorderColor = StarkBorderCyan,
                        focusedTextColor = StarkTextPrimary,
                        unfocusedTextColor = StarkTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isTask, onCheckedChange = { isTask = it })
                    Text("Run as ✦ Step-by-Step Task", fontSize = 12.sp, color = StarkTextPrimary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(label.trim(), command.trim(), isTask) },
                enabled = label.isNotBlank() && command.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep)
            ) {
                Text("Add", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = StarkTextSecondary)
            }
        }
    )
}
