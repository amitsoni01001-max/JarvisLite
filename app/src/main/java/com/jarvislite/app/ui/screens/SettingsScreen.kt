package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.JarvisApplication
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.ApiTestResult
import com.jarvislite.app.model.SpeechPauseMode
import com.jarvislite.app.model.VoiceCaptureMode
import com.jarvislite.app.safety.SensitiveAppBlocklist
import com.jarvislite.app.ui.theme.AppleColors
import com.jarvislite.app.ui.theme.AppleInfoIconButton
import com.jarvislite.app.ui.theme.AppleSectionHeader
import com.jarvislite.app.ui.theme.KillSwitchCrimson
import com.jarvislite.app.ui.theme.KillSwitchCrimsonBg
import com.jarvislite.app.ui.theme.LocalStarkHudTheme
import com.jarvislite.app.ui.theme.StarkCrimson
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.StatusWarningAmberBg
import com.jarvislite.app.ui.theme.rememberApplePalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenNotes: () -> Unit = {},
    onOpenInstructions: () -> Unit,
    onOpenOperatingManual: () -> Unit,
    onToggleOperatingManual: (Boolean) -> Unit,
    onOpenLinkedApps: () -> Unit = {},
    onOpenOrbCustomizer: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenScanner: () -> Unit = {},
    onOpenVoiceSecurity: () -> Unit,
    onSaveSettings: (apiKey: String, modelName: String, confirmAll: Boolean) -> Unit,
    onClearApiKey: () -> Unit,
    onTestConnection: (apiKey: String, modelName: String) -> Unit,
    onResetTestResult: () -> Unit,
    onFetchAvailableModels: () -> Unit = {},
    onChatReplyModeSelected: (com.jarvislite.app.model.ChatReplyMode) -> Unit = {},
    onVoiceModeSelected: (VoiceCaptureMode) -> Unit,
    onToggleFastLocalMode: (Boolean) -> Unit,
    onToggleHandsFreeMode: (Boolean) -> Unit,
    onToggleWakeWordAlwaysOn: (Boolean) -> Unit,
    onToggleShowCancelButton: (Boolean) -> Unit,
    onSpeechPauseModeSelected: (SpeechPauseMode) -> Unit,
    onToggleScreenCast: () -> Unit,
    onToggleStarkHudTheme: (Boolean) -> Unit,
    onToggleOverlay: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onOpenOemBgPermissions: () -> Unit,
    onClearConversationMemory: () -> Unit,
    onClearSavedNotes: () -> Unit,
    onTestJarvisVoice: () -> Unit,
    onCycleFemaleVoice: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val isStark = LocalStarkHudTheme.current
    val applePalette = rememberApplePalette(isStark)
    val colors = MaterialTheme.colorScheme
    val okFg = AppleColors.Green
    val okBg = if (isStark) Color(0xFF0A2A16) else StatusActiveGreenBg
    val warnFg = AppleColors.Orange
    val warnBg = if (isStark) Color(0xFF2D1E06) else StatusWarningAmberBg
    val errFg = AppleColors.Red
    val errBg = if (isStark) Color(0xFF3B0D14) else KillSwitchCrimsonBg

    var apiKeyInput by rememberSaveable(uiState.savedApiKey) { mutableStateOf(uiState.savedApiKey) }
    var modelInput by rememberSaveable(uiState.modelName) { mutableStateOf(uiState.modelName) }
    var confirmAll by rememberSaveable(uiState.confirmAllActions) { mutableStateOf(uiState.confirmAllActions) }
    var showApiKey by remember { mutableStateOf(false) }
    var savedToastVisible by remember { mutableStateOf(false) }
    var showBlocklist by remember { mutableStateOf(false) }
    var lastCrashSummary by remember { mutableStateOf(JarvisApplication.getLastCrashSummary(context)) }

    val curatedModels = remember { com.jarvislite.app.ai.GeminiModelCatalog.CURATED_MODELS }
    val blockedApps = remember { SensitiveAppBlocklist.displayList() }

    Scaffold(
        containerColor = applePalette.canvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isStark) Color(0xFF0A0A0D) else applePalette.groupedCard,
                    titleContentColor = applePalette.labelPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = {
                        onResetTestResult()
                        onNavigateBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = AppleColors.Blue
                        )
                    }
                },
                title = {
                    Text(
                        text = "Settings · v10.0.2",
                        style = MaterialTheme.typography.titleLarge,
                        color = applePalette.labelPrimary
                    )
                },
                actions = {
                    TextButton(onClick = onOpenGuide) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = AppleColors.Blue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Guide", color = AppleColors.Blue, fontSize = 12.sp)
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (lastCrashSummary.isNotBlank()) {
                Surface(
                    color = errBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, errFg.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = errFg, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Last Crash Diagnostic",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = errFg
                            )
                        }
                        Text(
                            text = lastCrashSummary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = applePalette.labelPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(lastCrashSummary))
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, errFg.copy(alpha = 0.5f))
                            ) {
                                Text("Copy Log", fontSize = 11.5.sp, color = errFg)
                            }
                            TextButton(
                                onClick = {
                                    JarvisApplication.clearLastCrashSummary(context)
                                    lastCrashSummary = ""
                                }
                            ) {
                                Text("Dismiss", fontSize = 11.5.sp, color = applePalette.labelSecondary)
                            }
                        }
                    }
                }
            }

            AppleSectionHeader(title = "Intelligence & Manual", palette = applePalette)
            // Jarvis Operating Manual (with inline ON/OFF Switch)
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (uiState.operatingManualEnabled) okFg.copy(alpha = 0.55f)
                    else if (isStark) Color.White.copy(alpha = 0.14f) else colors.outline.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenOperatingManual() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = if (uiState.operatingManualEnabled) okFg else colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Jarvis Operating Manual",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (uiState.operatingManualEnabled) {
                                "ON · Full Control (12 steps) · Money/Payment Sites Excluded"
                            } else {
                                "OFF · Tap to view/edit playbook"
                            },
                            fontSize = 12.sp,
                            color = if (uiState.operatingManualEnabled) okFg else colors.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.operatingManualEnabled,
                        onCheckedChange = onToggleOperatingManual
                    )
                }
            }

            // Custom Instructions (Gemini Style)
            val activeRulesCount = if (uiState.customInstructionsEnabled) {
                uiState.customInstructions.count { it.enabled }
            } else {
                0
            }
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (isStark) Color.White.copy(alpha = 0.14f) else colors.outline.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenInstructions() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = warnFg,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Custom Instructions (Gemini Style)",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (!uiState.customInstructionsEnabled) {
                                "Paused globally · Tap to edit saved rules"
                            } else if (activeRulesCount > 0) {
                                "$activeRulesCount active rules · Guides every J.A.R.V.I.S. reply"
                            } else {
                                "Save personal rules (name, tone, language, preferred apps)"
                            },
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open Custom Instructions",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Voice Lock, App Lock & Patterns (v9.0)
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (isStark) Color.White.copy(alpha = 0.14f) else colors.outline.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenVoiceSecurity() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        tint = okFg,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Voice Lock, App Lock & Patterns",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        val lockTag = if (uiState.appLockEnabled) "App Lock ON" else "App Lock OFF"
                        val voiceTag = if (uiState.voiceLockEnabled) "Voice Lock ON (${uiState.voiceProfiles.count { it.enabled }})" else "Voice Lock OFF"
                        Text(
                            text = "$lockTag · $voiceTag · ${uiState.learnedPatterns.size} patterns",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open Voice Lock and App Lock",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Appearance, Live Screen Cast & Notes Vault Card (v8.0)
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = if (isStark) 0.85f else 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CastConnected,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Screen Cast, HUD & Notes",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Live Screen Cast (Vision + Direct Tap)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface
                            )
                            AppleInfoIconButton(
                                title = "Live Screen Cast",
                                infoText = "Captures UI map + Android 11+ screenshot so J.A.R.V.I.S can see & tap any app on voice command. Banking/UPI apps remain hard-blocked; sensitive buttons always confirm.",
                                palette = applePalette
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.screenCastEnabled,
                            onCheckedChange = { onToggleScreenCast() }
                        )
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Iron Man Stark HUD Theme (Mr.Amit)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface
                            )
                            AppleInfoIconButton(
                                title = "Stark HUD Theme",
                                infoText = "Dark holographic Arc-Reactor UI. Turn OFF for Clean Light mode.",
                                palette = applePalette
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.starkHudTheme,
                            onCheckedChange = onToggleStarkHudTheme
                        )
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenLinkedApps,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Linked Apps (${uiState.linkedApps.count { it.enabled }})",
                                fontSize = 11.5.sp,
                                color = colors.primary,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenOrbCustomizer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Orb HUD",
                                fontSize = 11.5.sp,
                                color = colors.primary,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenNotes,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AppleColors.Yellow.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "📝 Notes (${uiState.appleNotes.size})",
                                fontSize = 11.5.sp,
                                color = applePalette.notesAccent,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenReminders,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AppleColors.Orange.copy(alpha = 0.65f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "⏰ Reminders (${uiState.reminders.count { it.enabled && !it.completed }})",
                                fontSize = 11.5.sp,
                                color = AppleColors.Orange,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenScanner,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AppleColors.Teal.copy(alpha = 0.65f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "📷 3D LiDAR & Scan",
                                fontSize = 11.5.sp,
                                color = AppleColors.Teal,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onClearSavedNotes,
                            enabled = uiState.savedNotesCount > 0 || uiState.appleNotes.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, applePalette.separator),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Clear Notes (${uiState.appleNotes.size})",
                                fontSize = 11.5.sp,
                                color = if (uiState.appleNotes.isNotEmpty()) AppleColors.Red else applePalette.labelSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            AppleSectionHeader(title = "Voice, Wake Word & Automation", palette = applePalette)
            // Voice & Background Engine Card
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = if (isStark) 0.85f else 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Voice & Background Engine",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                    }

                    Text(
                        text = "Background Health",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HealthChip("Mic FGS", uiState.overlayMicFgsActive, okFg, okBg, warnFg, warnBg)
                        HealthChip("Battery", uiState.batteryOptimizationIgnored, okFg, okBg, warnFg, warnBg)
                        HealthChip("Notifications", uiState.notificationsPermissionGranted, okFg, okBg, warnFg, warnBg)
                        HealthChip("Overlay", uiState.overlayPermissionGranted, okFg, okBg, warnFg, warnBg)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Voice Recognition Engine",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        AppleInfoIconButton(
                            title = "Voice Recognition Engine",
                            infoText = "Gemini Direct Audio records 16kHz WAV via AudioRecord (MIC source + RMS VAD + auto-gain + AudioFocus) — best for Hindi/Hinglish and background Floating HUD.",
                            palette = applePalette
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VoiceCaptureMode.entries.forEach { mode ->
                            val shortLabel = when (mode) {
                                VoiceCaptureMode.AUTO -> "Auto (Recommended)"
                                VoiceCaptureMode.GEMINI_AUDIO -> "Gemini Direct Audio"
                                VoiceCaptureMode.ANDROID_SPEECH -> "Android Speech"
                            }
                            FilterChip(
                                selected = uiState.voiceCaptureMode == mode,
                                onClick = { onVoiceModeSelected(mode) },
                                label = { Text(shortLabel, fontSize = 11.sp) }
                            )
                        }
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "J.A.R.V.I.S. Female Voice",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                                AppleInfoIconButton(
                                    title = "J.A.R.V.I.S. Female Voice",
                                    infoText = "Prioritizes installed female Hindi/English TTS voices with calm, poised Iron Man phrasing ('जी सर', 'बिल्कुल सर').",
                                    palette = applePalette
                                )
                            }
                            Surface(
                                color = colors.primary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.8.dp, colors.primary.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = uiState.activeTtsVoiceLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.primary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onTestJarvisVoice,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Voice", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onCycleFemaleVoice,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.outline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Switch Female Voice",
                                    fontSize = 11.sp,
                                    color = colors.onSurface
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Instant Local Fast-Path",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface
                            )
                            AppleInfoIconButton(
                                title = "Instant Local Fast-Path",
                                infoText = "Execute typed/Android-speech commands (<20ms) before calling Gemini.",
                                palette = applePalette
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.fastLocalMode,
                            onCheckedChange = onToggleFastLocalMode
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Hands-Free Auto-Listen",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface
                            )
                            AppleInfoIconButton(
                                title = "Hands-Free Auto-Listen",
                                infoText = "Continuous hands-free listening with auto-recovery & background Orb support (no 5-try cutoff).",
                                palette = applePalette
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.handsFreeMode,
                            onCheckedChange = onToggleHandsFreeMode
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "\"Hey Jarvis\" Wake-Word Standby",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface
                            )
                            AppleInfoIconButton(
                                title = "Hey Jarvis Standby",
                                infoText = "Sirf 'Jarvis' / 'Hey Jarvis' bolne par listening chalu karega.",
                                palette = applePalette
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.wakeWordAlwaysOn,
                            onCheckedChange = onToggleWakeWordAlwaysOn
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Speech Pause Patience (Long Commands)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SpeechPauseMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.speechPauseMode == mode,
                                    onClick = { onSpeechPauseModeSelected(mode) },
                                    label = { Text(mode.label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Show \"Cancel Command\" Button",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface
                            )
                            AppleInfoIconButton(
                                title = "Cancel Command Button",
                                infoText = "OFF karne par Cancel Command button kahin bhi show nahi hoga (Home, Orb, HUD, Notification).",
                                palette = applePalette
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.showCancelCommandButton,
                            onCheckedChange = onToggleShowCancelButton
                        )
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    OutlinedButton(
                        onClick = onRequestBatteryExemption,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = if (uiState.batteryOptimizationIgnored) okFg else warnFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.batteryOptimizationIgnored) {
                                "Unrestricted Background Enabled ✓"
                            } else {
                                "Allow Unrestricted Background (Battery)"
                            },
                            color = colors.onSurface,
                            fontSize = 12.sp
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenOemBgPermissions,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "OEM Pop-up & Autostart Permissions",
                            color = colors.onSurface,
                            fontSize = 12.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onToggleOverlay,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isOverlayRunning) errFg else colors.primary,
                                contentColor = if (uiState.isOverlayRunning) Color.White else colors.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BubbleChart,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.isOverlayRunning) "Stop Orb" else "Start Orb",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onClearConversationMemory,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Clear Memory (${uiState.chatHistory.size})",
                                color = colors.onSurface,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Gemini API Configuration Card
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = if (isStark) 0.85f else 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Gemini REST API",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (uiState.storageEncrypted) okFg else warnFg,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = uiState.storageModeLabel,
                            fontSize = 11.sp,
                            color = if (uiState.storageEncrypted) okFg else warnFg,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            savedToastVisible = false
                        },
                        label = { Text("Gemini API Key") },
                        placeholder = { Text("Paste your AI Studio API key") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            Row {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (showApiKey) "Hide key" else "Show key"
                                    )
                                }
                                if (apiKeyInput.isNotEmpty()) {
                                    IconButton(onClick = {
                                        apiKeyInput = ""
                                        savedToastVisible = false
                                        onClearApiKey()
                                    }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Clear API key",
                                            tint = errFg
                                        )
                                    }
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outline,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface,
                            cursorColor = colors.primary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = {
                            modelInput = it
                            savedToastVisible = false
                        },
                        label = { Text("Gemini Model Name") },
                        placeholder = { Text("gemini-helium") },
                        singleLine = true,
                        supportingText = {
                            Text(
                                text = "Gemini 4 & Helium ready. Auto-fails over cleanly on busy/retired errors.",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outline,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface,
                            cursorColor = colors.primary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        curatedModels.forEach { opt ->
                            FilterChip(
                                selected = modelInput.trim().equals(opt.id, ignoreCase = true),
                                onClick = {
                                    modelInput = opt.id
                                    savedToastVisible = false
                                },
                                label = {
                                    Text(
                                        text = "${opt.displayName} · ${opt.badge}",
                                        fontSize = 10.5.sp
                                    )
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveSettings(apiKeyInput, modelInput, confirmAll)
                                onFetchAvailableModels()
                            },
                            enabled = !uiState.isFetchingModels,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f))
                        ) {
                            if (uiState.isFetchingModels) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = colors.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Auto-Fetch Models", fontSize = 11.5.sp, color = colors.primary)
                        }
                        if (uiState.fetchModelsStatus.isNotBlank()) {
                            Text(
                                text = uiState.fetchModelsStatus,
                                fontSize = 10.5.sp,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (uiState.availableModels.isNotEmpty()) {
                        val curatedIds = remember(curatedModels) { curatedModels.map { it.id.lowercase() }.toSet() }
                        val extraLive = uiState.availableModels.filterNot { it.lowercase() in curatedIds }.take(12)
                        if (extraLive.isNotEmpty()) {
                            Text(
                                text = "Live from Google AI Studio:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                extraLive.forEach { liveId ->
                                    FilterChip(
                                        selected = modelInput.trim().equals(liveId, ignoreCase = true),
                                        onClick = {
                                            modelInput = liveId
                                            savedToastVisible = false
                                        },
                                        label = { Text(liveId, fontSize = 10.5.sp) }
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Chat Reply Length",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            com.jarvislite.app.model.ChatReplyMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.chatReplyMode == mode,
                                    onClick = { onChatReplyModeSelected(mode) },
                                    label = { Text(mode.label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveSettings(apiKeyInput, modelInput, confirmAll)
                                savedToastVisible = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Settings", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                onSaveSettings(apiKeyInput, modelInput, confirmAll)
                                onTestConnection(apiKeyInput, modelInput)
                            },
                            enabled = uiState.apiTestResult !is ApiTestResult.Testing,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (uiState.apiTestResult is ApiTestResult.Testing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = colors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.WifiTethering,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test API", maxLines = 1, color = colors.onSurface)
                        }
                    }

                    if (savedToastVisible) {
                        Text(
                            text = "Settings saved locally.",
                            fontSize = 12.sp,
                            color = okFg,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    when (val test = uiState.apiTestResult) {
                        is ApiTestResult.Success -> {
                            Surface(
                                color = okBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, okFg.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = okFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Connected to ${test.model} (${test.latencyMs} ms)",
                                            color = okFg,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = test.reply,
                                            color = colors.onSurface,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        is ApiTestResult.Failure -> {
                            Surface(
                                color = errBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, errFg.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = errFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = test.errorMessage,
                                        color = errFg,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }

            // Safety Guardrails Card
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = if (isStark) 0.85f else 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = okFg,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Safety Guardrails",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Strict mode: Confirm EVERY action",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface
                            )
                            AppleInfoIconButton(
                                title = "Strict Confirmation Mode",
                                infoText = "Keep OFF (recommended). Smart Confirmation only asks when voice is unclear or for sensitive actions (calls, WhatsApp, clicks, banking/UPI apps).",
                                palette = applePalette
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = confirmAll,
                            onCheckedChange = {
                                confirmAll = it
                                onSaveSettings(apiKeyInput, modelInput, it)
                            }
                        )
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Sensitive App Blocklist (${blockedApps.size} apps)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                            AppleInfoIconButton(
                                title = "Banking & Payment Blocklist",
                                infoText = "PhonePe, Google Pay, Paytm, BHIM, Indian banking/trading apps AND payment/checkout/netbanking websites (Razorpay, PayU, BillDesk, CCAvenue, Cashfree, Stripe, PayPal, UPI PIN, Card/CVV pages) are hardcoded as blocked in AccessibilityService. Screen reading, screenshots, recording, and taps immediately abort whenever one is open.",
                                palette = applePalette
                            )
                        }
                        TextButton(onClick = { showBlocklist = !showBlocklist }) {
                            Text(
                                text = if (showBlocklist) "Hide" else "View List",
                                color = colors.primary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    if (showBlocklist) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            blockedApps.forEach { (appName, pkg) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = appName,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = pkg,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HealthChip(
    label: String,
    active: Boolean,
    okFg: Color,
    okBg: Color,
    warnFg: Color,
    warnBg: Color
) {
    val tint = if (active) okFg else warnFg
    val bg = if (active) okBg else warnBg
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Text(
            text = if (active) "$label ✓" else "$label !",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
