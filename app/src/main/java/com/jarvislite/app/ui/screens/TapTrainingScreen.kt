package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.TapTrainingMatcher
import com.jarvislite.app.model.TrainedTapMacro
import com.jarvislite.app.ui.theme.AppleInfoIconButton
import com.jarvislite.app.ui.theme.AppleSectionHeader
import com.jarvislite.app.ui.theme.CompactButtonPadding
import com.jarvislite.app.ui.theme.CompactSwitch
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkBorderCyan
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkSurface
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary
import com.jarvislite.app.ui.theme.rememberApplePalette

/**
 * Ultra-compact Tap Training Studio (`v10.0.6`):
 * Record 4-5+ screen tap sequences once across any non-banking app, then replay them anytime by voice.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TapTrainingScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onLoadInstalledApps: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onStartRecording: (name: String, voiceTrigger: String, startPkg: String, startAppLabel: String) -> Unit,
    onStopAndSave: () -> Pair<Boolean, String>,
    onCancelRecording: () -> Unit,
    onAddManualStep: (actionKind: String, xNorm: Int, yNorm: Int, label: String, inputText: String) -> Unit,
    onUndoStep: () -> Unit,
    onRemoveStepAt: (Int) -> Unit,
    onUpdateStepDelay: (index: Int, delayMs: Long) -> Unit,
    onRunMacro: (String) -> Unit,
    onToggleMacro: (String) -> Unit,
    onDeleteMacro: (String) -> Unit,
    onUpdateMacro: (TrainedTapMacro) -> Unit
) {
    LaunchedEffect(Unit) {
        if (uiState.installedAppCandidates.isEmpty()) {
            onLoadInstalledApps()
        }
    }

    val palette = rememberApplePalette(isDark = true)
    val session = uiState.tapTrainingSession
    var macroName by rememberSaveable { mutableStateOf("") }
    var voiceTrigger by rememberSaveable { mutableStateOf("") }
    var selectedPkg by rememberSaveable { mutableStateOf("") }
    var selectedAppLabel by rememberSaveable { mutableStateOf("") }
    var feedbackMsg by remember { mutableStateOf("") }
    var showTypeDialog by remember { mutableStateOf(false) }
    var typeTextDraft by remember { mutableStateOf("") }

    val safeApps = remember(uiState.linkedApps, uiState.installedAppCandidates) {
        val fromLinked = uiState.linkedApps
            .filter { it.enabled && !it.isWebSource && TapTrainingMatcher.isSafeToRecordPackage(it.packageName) }
            .map { it.packageName to it.displayLabel }
        val fromInstalled = uiState.installedAppCandidates
            .filter { !it.isBlockedSensitive }
            .take(18)
            .map { it.packageName to it.appName }
        (fromLinked + fromInstalled).distinctBy { it.first }
    }

    if (showTypeDialog) {
        AlertDialog(
            onDismissRequest = { showTypeDialog = false },
            containerColor = StarkSurface,
            title = { Text("Add Type-Text Step", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StarkMarkGold) },
            text = {
                OutlinedTextField(
                    value = typeTextDraft,
                    onValueChange = { typeTextDraft = it.take(120) },
                    placeholder = { Text("Text to type + Enter...", fontSize = 11.sp, color = StarkTextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (typeTextDraft.isNotBlank()) {
                            onAddManualStep("type_text", 500, 500, "Type", typeTextDraft.trim())
                            typeTextDraft = ""
                        }
                        showTypeDialog = false
                    },
                    contentPadding = CompactButtonPadding,
                    colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep)
                ) {
                    Text("Add Step", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTypeDialog = false }) { Text("Cancel", fontSize = 11.sp, color = StarkTextSecondary) }
            }
        )
    }

    Scaffold(
        containerColor = StarkBgDeep,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF040D1C),
                    titleContentColor = StarkMarkGold
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = StarkTextPrimary)
                    }
                },
                title = {
                    Column {
                        Text("Tap Training Studio", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = StarkMarkGold)
                        Text(
                            text = "${uiState.trainedTapMacros.size} trained · 4-5+ screen voice macros",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = StarkNeonCyan
                        )
                    }
                },
                actions = {
                    AppleInfoIconButton(
                        title = "Tap Training Kaise Karein",
                        infoText = "1) Name aur Voice Command likhein.\n2) 'Start Live Tap Recording' dabayein.\n3) App minimize ho jayegi aur Orb ke upar REC bar aa jayega.\n4) 4-5 screens par normally tap karein (ya '+ Point' crosshair drag karke Lock karein).\n5) 'Save' dabayein. Ab bas wahi voice command bol kar sab steps auto-follow karwayein!",
                        tint = StarkNeonCyan,
                        modifier = Modifier.padding(end = 6.dp)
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
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (!uiState.accessibilityServiceConnected) {
                Surface(
                    color = Color(0xFF28130E),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(0.8.dp, StarkCrimson.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Accessibility OFF — recording/replay ke liye ON karein",
                            fontSize = 10.sp,
                            color = Color(0xFFFFD6DC),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onOpenAccessibilitySettings,
                            contentPadding = CompactButtonPadding,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StarkCrimson, contentColor = Color.White),
                            modifier = Modifier.height(27.dp)
                        ) {
                            Text("Enable", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (feedbackMsg.isNotBlank()) {
                Surface(
                    color = StarkEmerald.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(0.8.dp, StarkEmerald.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { feedbackMsg = "" }
                ) {
                    Text(
                        text = feedbackMsg,
                        fontSize = 10.5.sp,
                        color = StarkEmerald,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            // Category 1 — Record Multi-Screen Tap Sequence
            AppleSectionHeader(title = "Record New Sequence (4–5+ Screens)", palette = palette)
            Surface(
                color = StarkSurface,
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(0.8.dp, StarkMarkGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = macroName,
                            onValueChange = { macroName = it.take(36) },
                            placeholder = { Text("Name (e.g. Morning News)", fontSize = 10.5.sp, color = StarkTextSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(9.dp),
                            colors = tapFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = voiceTrigger,
                            onValueChange = { voiceTrigger = it.take(48) },
                            placeholder = { Text("Voice Trigger", fontSize = 10.5.sp, color = StarkTextSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(9.dp),
                            colors = tapFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Starting App (Optional):", fontSize = 9.8.sp, color = StarkTextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppPickerChip(
                            label = "Current Screen",
                            selected = selectedPkg.isBlank()
                        ) {
                            selectedPkg = ""
                            selectedAppLabel = ""
                        }
                        safeApps.forEach { (pkg, label) ->
                            AppPickerChip(
                                label = label,
                                selected = selectedPkg == pkg
                            ) {
                                selectedPkg = pkg
                                selectedAppLabel = label
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val name = macroName.trim().ifBlank { voiceTrigger.trim() }.ifBlank { "My Tap Flow" }
                            val trig = voiceTrigger.trim().ifBlank { name }
                            onStartRecording(name, trig, selectedPkg, selectedAppLabel)
                        },
                        enabled = uiState.accessibilityServiceConnected && !session.isRecording,
                        contentPadding = CompactButtonPadding,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StarkCrimson,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0x44FF453A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                    ) {
                        Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (session.isRecording) "Recording Active on Orb..." else "Start Live Tap Recording",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Category 2 — Live Session / Step Editor
            if (session.isRecording || session.recordedSteps.isNotEmpty()) {
                AppleSectionHeader(title = "Active Session (${session.recordedSteps.size} Steps)", palette = palette)
                Surface(
                    color = Color(0xFF170D14),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(0.9.dp, StarkCrimson.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = session.statusMessage.ifBlank { "Tap 4-5 screens in target app..." },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.8.sp,
                            color = StarkMarkGold
                        )

                        if (session.recordedSteps.isNotEmpty()) {
                            session.recordedSteps.forEachIndexed { idx, step ->
                                val secText = String.format(java.util.Locale.US, "%.1fs", step.delayAfterMs / 1000f)
                                Surface(
                                    color = StarkBgDeep,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(0.6.dp, StarkBorderCyan.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}.",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StarkNeonCyan
                                        )
                                        Text(
                                            text = step.displayLabel,
                                            fontSize = 10.5.sp,
                                            color = StarkTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = StarkMarkGold.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.clickable {
                                                val nextDelay = when {
                                                    step.delayAfterMs < 1100L -> 1400L
                                                    step.delayAfterMs < 2000L -> 2400L
                                                    else -> 800L
                                                }
                                                onUpdateStepDelay(idx, nextDelay)
                                            }
                                        ) {
                                            Text(
                                                text = secText,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = StarkMarkGold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                        IconButton(onClick = { onRemoveStepAt(idx) }, modifier = Modifier.size(20.dp)) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = StarkCrimson, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { onAddManualStep("scroll_down", 500, 500, "Scroll", "") },
                                contentPadding = CompactButtonPadding,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(28.dp)
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(12.dp))
                                Text("Scroll", fontSize = 9.5.sp)
                            }
                            OutlinedButton(
                                onClick = { onAddManualStep("go_back", 500, 500, "Back", "") },
                                contentPadding = CompactButtonPadding,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(28.dp)
                            ) {
                                Text("← Back", fontSize = 9.5.sp)
                            }
                            OutlinedButton(
                                onClick = { showTypeDialog = true },
                                contentPadding = CompactButtonPadding,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(28.dp)
                            ) {
                                Icon(Icons.Rounded.Keyboard, contentDescription = null, modifier = Modifier.size(12.dp))
                                Text("Type", fontSize = 9.5.sp)
                            }
                            OutlinedButton(
                                onClick = onUndoStep,
                                contentPadding = CompactButtonPadding,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(0.9f).height(28.dp)
                            ) {
                                Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(12.dp))
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Button(
                                onClick = {
                                    val (ok, msg) = onStopAndSave()
                                    feedbackMsg = if (ok) "✓ $msg" else "⚠ $msg"
                                    if (ok) {
                                        macroName = ""
                                        voiceTrigger = ""
                                    }
                                },
                                contentPadding = CompactButtonPadding,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StarkEmerald, contentColor = StarkBgDeep),
                                modifier = Modifier.weight(1.4f).height(30.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Save Trained Command", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onCancelRecording,
                                contentPadding = CompactButtonPadding,
                                border = BorderStroke(0.8.dp, StarkCrimson.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(0.6f).height(30.dp)
                            ) {
                                Text("Cancel", fontSize = 10.sp, color = StarkCrimson)
                            }
                        }
                    }
                }
            }

            // Category 3 — Saved Trained Voice Commands
            AppleSectionHeader(title = "Saved Trained Voice Commands (${uiState.trainedTapMacros.size})", palette = palette)
            if (uiState.trainedTapMacros.isEmpty()) {
                Surface(
                    color = StarkSurface,
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(0.7.dp, StarkBorderCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = StarkNeonCyan, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Abhi koi trained tap flow nahi hai. Upar se 4-5 screens tap karke save karein!",
                            fontSize = 10.5.sp,
                            color = StarkTextSecondary
                        )
                    }
                }
            } else {
                uiState.trainedTapMacros.forEach { macro ->
                    Surface(
                        color = StarkSurface,
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(0.8.dp, if (macro.enabled) StarkNeonCyan.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = macro.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StarkTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "🎙 Say: \"${macro.voiceTrigger}\"",
                                        fontSize = 10.sp,
                                        color = StarkMarkGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CompactSwitch(checked = macro.enabled, onCheckedChange = { onToggleMacro(macro.id) })
                                    IconButton(onClick = { onDeleteMacro(macro.id) }, modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = StarkCrimson, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                            Text(
                                text = macro.stepChainPreview,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.8.sp,
                                color = StarkTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = StarkNeonCyan.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "${macro.steps.size} taps",
                                        fontSize = 9.sp,
                                        color = StarkNeonCyan,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (macro.useCount > 0) {
                                    Surface(
                                        color = StarkEmerald.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Used ${macro.useCount}x",
                                            fontSize = 9.sp,
                                            color = StarkEmerald,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onRunMacro(macro.id) },
                                    enabled = macro.enabled,
                                    contentPadding = CompactButtonPadding,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A4D46), contentColor = Color(0xFF9DFDF1)),
                                    modifier = Modifier.height(25.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text("Run Now", fontSize = 9.8.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AppPickerChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) StarkNeonCyan.copy(alpha = 0.22f) else StarkBgDeep,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.8.dp, if (selected) StarkNeonCyan else StarkBorderCyan.copy(alpha = 0.35f)),
        modifier = Modifier
            .height(25.dp)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 7.dp)) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) StarkNeonCyan else StarkTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun tapFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = StarkBgDeep,
    unfocusedContainerColor = StarkBgDeep,
    focusedBorderColor = StarkNeonCyan,
    unfocusedBorderColor = StarkBorderCyan.copy(alpha = 0.55f),
    focusedTextColor = StarkTextPrimary,
    unfocusedTextColor = StarkTextPrimary
)
