package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.jarvislite.app.ui.theme.CompactSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AppLockTimeout
import com.jarvislite.app.model.NoiseCancellationLevel
import com.jarvislite.app.model.SpeechPauseMode
import com.jarvislite.app.model.VoiceLockSensitivity
import com.jarvislite.app.security.AppLockManager
import com.jarvislite.app.security.BiometricHardwareStatus
import com.jarvislite.app.ui.theme.AppleInfoIconButton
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
import kotlinx.coroutines.flow.StateFlow

/**
 * Apple-grouped 3-tab security & intelligence control screen:
 * 1. App Lock (Fingerprint + Owner & Allowed People Passcodes)
 * 2. Voice Lock & Noise Cancellation (Multi-Speaker 3-Sample Enrollment + DSP Filter + Wake-Word Guard)
 * 3. Patterns & Speed (Learned Command Patterns + Turbo Speed Mode)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceSecurityScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    voiceRmsFlow: StateFlow<Float>? = null,
    // App Lock
    onSetAppLockEnabled: (Boolean) -> Pair<Boolean, String>,
    onSetFingerprintUnlockEnabled: (Boolean) -> Unit,
    onSetAppLockTimeout: (AppLockTimeout) -> Unit,
    onSetOwnerPasscode: (pin: String, ownerName: String) -> Pair<Boolean, String>,
    onAddAllowedPasscodeUser: (name: String, pin: String) -> Pair<Boolean, String>,
    onToggleAllowedPasscodeUser: (String) -> Unit,
    onDeleteAllowedPasscodeUser: (String) -> Unit,
    onLockAppNow: () -> Unit,
    onVerifyOwnerPasscode: (String) -> Boolean,
    onTriggerOwnerFingerprint: () -> Unit,
    onOpenBiometricSettings: () -> Unit,
    // Voice Lock & NC
    onSetVoiceLockEnabled: (Boolean) -> Unit,
    onSetVoiceLockSensitivity: (VoiceLockSensitivity) -> Unit,
    onStartVoiceEnrollment: (name: String, isOwner: Boolean) -> Unit,
    onRecordNextEnrollmentSample: () -> Unit,
    onStopVoiceRecording: () -> Unit,
    onCancelVoiceEnrollment: () -> Unit,
    onToggleVoiceProfile: (String) -> Unit,
    onDeleteVoiceProfile: (String) -> Unit,
    onSetNoiseCancellationLevel: (NoiseCancellationLevel) -> Unit,
    onSetWakeWordAutoListenOnly: (Boolean) -> Unit,
    onSetWakeWordAlwaysOn: (Boolean) -> Unit,
    onSetSpeechPauseMode: (SpeechPauseMode) -> Unit,
    onRequestMicPermission: () -> Unit,
    // Patterns & Speed
    onSetPatternLearningEnabled: (Boolean) -> Unit,
    onSetTurboSpeedMode: (Boolean) -> Unit,
    onTeachCustomPattern: (phrase: String, action: ActionType, target: String) -> Unit,
    onTogglePinPattern: (String) -> Unit,
    onDeleteLearnedPattern: (String) -> Unit,
    onClearLearnedPatterns: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var statusBanner by remember { mutableStateOf("") }
    var statusIsError by remember { mutableStateOf(false) }

    // Dialog states
    var showOwnerPinDialog by remember { mutableStateOf(false) }
    var ownerNameDraft by remember { mutableStateOf("Owner") }
    var ownerPinDraft by remember { mutableStateOf("") }

    var showAddPersonDialog by remember { mutableStateOf(false) }
    var personNameDraft by remember { mutableStateOf("") }
    var personPinDraft by remember { mutableStateOf("") }

    var ownerGatePinDraft by remember { mutableStateOf("") }
    var speakerNameDraft by rememberSaveable { mutableStateOf("My Voice") }
    var speakerIsOwnerDraft by rememberSaveable { mutableStateOf(true) }

    var teachPhraseDraft by rememberSaveable { mutableStateOf("") }
    var teachTargetDraft by rememberSaveable { mutableStateOf("") }
    var teachActionDraft by remember { mutableStateOf(ActionType.OPEN_APP) }

    val needsOwnerGate = uiState.appLockEnabled && !uiState.activeUnlockedIsOwner && selectedTab < 2

    if (showOwnerPinDialog) {
        AlertDialog(
            onDismissRequest = { showOwnerPinDialog = false },
            containerColor = StarkSurface,
            title = {
                Text("Set Owner Passcode", color = StarkMarkGold, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(
                        value = ownerNameDraft,
                        onValueChange = { ownerNameDraft = it.take(30) },
                        label = { Text("Your Name") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ownerPinDraft,
                        onValueChange = { raw ->
                            ownerPinDraft = raw.filter { it.isDigit() }.take(AppLockManager.MAX_PIN_LENGTH)
                        },
                        label = { Text("4–8 Digit Passcode") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val (ok, msg) = onSetOwnerPasscode(ownerPinDraft, ownerNameDraft)
                        statusBanner = msg
                        statusIsError = !ok
                        if (ok) {
                            ownerPinDraft = ""
                            showOwnerPinDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOwnerPinDialog = false }) {
                    Text("Cancel", color = StarkTextSecondary)
                }
            }
        )
    }

    if (showAddPersonDialog) {
        AlertDialog(
            onDismissRequest = { showAddPersonDialog = false },
            containerColor = StarkSurface,
            title = {
                Text("Allow Person (Passcode)", color = StarkMarkGold, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "Is vyakti ka alag 4–8 digit passcode banayein. Aap kabhi bhi toggle ya delete kar sakte hain.",
                        fontSize = 11.5.sp,
                        color = StarkTextSecondary
                    )
                    OutlinedTextField(
                        value = personNameDraft,
                        onValueChange = { personNameDraft = it.take(30) },
                        label = { Text("Name (e.g., Brother, Wife)") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = personPinDraft,
                        onValueChange = { raw ->
                            personPinDraft = raw.filter { it.isDigit() }.take(AppLockManager.MAX_PIN_LENGTH)
                        },
                        label = { Text("Unique 4–8 Digit Passcode") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val (ok, msg) = onAddAllowedPasscodeUser(personNameDraft, personPinDraft)
                        statusBanner = msg
                        statusIsError = !ok
                        if (ok) {
                            personNameDraft = ""
                            personPinDraft = ""
                            showAddPersonDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep)
                ) {
                    Text("Add Person", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPersonDialog = false }) {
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
                    IconButton(onClick = {
                        if (uiState.isEnrollingVoice) onCancelVoiceEnrollment()
                        onNavigateBack()
                    }) {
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
                            text = "Security, Voice & Speed",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkMarkGold
                        )
                        Text(
                            text = "App Lock · Voice · Speed",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = StarkTextSecondary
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Apple-style 3-tab segmented control
            Surface(
                color = Color(0xFF0D1829),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("App Lock", "Voice Lock", "Patterns & Speed").forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) StarkNeonCyan.copy(alpha = 0.20f) else Color.Transparent
                                )
                                .clickable { selectedTab = idx }
                                .padding(vertical = 9.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) StarkNeonCyan else StarkTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (statusBanner.isNotBlank()) {
                Surface(
                    color = if (statusIsError) Color(0xFF3B0D14) else Color(0xFF062925),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (statusIsError) StarkCrimson.copy(alpha = 0.55f) else StarkEmerald.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusBanner,
                        fontSize = 12.sp,
                        color = if (statusIsError) Color(0xFFFCA5A5) else StarkEmerald,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (needsOwnerGate) {
                    SecurityCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = StarkMarkGold)
                            Text("Owner Verification Required", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StarkMarkGold)
                        }
                        Text(
                            text = "App abhi allowed guest ('${uiState.activeUnlockedUserName ?: "Guest"}') se khula hai. Security settings badalne ke liye Owner Fingerprint ya Owner Passcode verify karein.",
                            fontSize = 12.sp,
                            color = StarkTextSecondary
                        )
                        if (uiState.fingerprintUnlockEnabled && uiState.biometricStatus == BiometricHardwareStatus.READY) {
                            Button(
                                onClick = onTriggerOwnerFingerprint,
                                colors = ButtonDefaults.buttonColors(containerColor = StarkEmerald, contentColor = StarkBgDeep),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify with Fingerprint", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedTextField(
                            value = ownerGatePinDraft,
                            onValueChange = { raw ->
                                ownerGatePinDraft = raw.filter { it.isDigit() }.take(AppLockManager.MAX_PIN_LENGTH)
                            },
                            label = { Text("Owner Passcode") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = fieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val ok = onVerifyOwnerPasscode(ownerGatePinDraft)
                                statusBanner = if (ok) "Owner verified!" else "Wrong Owner passcode."
                                statusIsError = !ok
                                ownerGatePinDraft = ""
                            },
                            enabled = ownerGatePinDraft.length >= AppLockManager.MIN_PIN_LENGTH,
                            colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Verify Owner Passcode", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    when (selectedTab) {
                        0 -> AppLockTabContent(
                            uiState = uiState,
                            onToggleAppLock = { desired ->
                                val (ok, msg) = onSetAppLockEnabled(desired)
                                statusBanner = msg
                                statusIsError = !ok
                            },
                            onSetFingerprintUnlockEnabled = onSetFingerprintUnlockEnabled,
                            onSetAppLockTimeout = onSetAppLockTimeout,
                            onOpenOwnerPinDialog = {
                                ownerNameDraft = uiState.allowedPasscodeUsers.firstOrNull { it.isOwner }?.name ?: "Owner"
                                ownerPinDraft = ""
                                showOwnerPinDialog = true
                            },
                            onOpenAddPersonDialog = {
                                personNameDraft = ""
                                personPinDraft = ""
                                showAddPersonDialog = true
                            },
                            onToggleAllowedUser = onToggleAllowedPasscodeUser,
                            onDeleteAllowedUser = onDeleteAllowedPasscodeUser,
                            onLockAppNow = onLockAppNow,
                            onOpenBiometricSettings = onOpenBiometricSettings
                        )

                        1 -> VoiceLockTabContent(
                            uiState = uiState,
                            voiceRmsFlow = voiceRmsFlow,
                            speakerNameDraft = speakerNameDraft,
                            onSpeakerNameChange = { speakerNameDraft = it.take(30) },
                            speakerIsOwnerDraft = speakerIsOwnerDraft,
                            onSpeakerIsOwnerChange = { speakerIsOwnerDraft = it },
                            onSetVoiceLockEnabled = onSetVoiceLockEnabled,
                            onSetVoiceLockSensitivity = onSetVoiceLockSensitivity,
                            onStartVoiceEnrollment = onStartVoiceEnrollment,
                            onRecordNextEnrollmentSample = onRecordNextEnrollmentSample,
                            onStopVoiceRecording = onStopVoiceRecording,
                            onCancelVoiceEnrollment = onCancelVoiceEnrollment,
                            onToggleVoiceProfile = onToggleVoiceProfile,
                            onDeleteVoiceProfile = onDeleteVoiceProfile,
                            onSetNoiseCancellationLevel = onSetNoiseCancellationLevel,
                            onSetWakeWordAutoListenOnly = onSetWakeWordAutoListenOnly,
                            onSetWakeWordAlwaysOn = onSetWakeWordAlwaysOn,
                            onSetSpeechPauseMode = onSetSpeechPauseMode,
                            onRequestMicPermission = onRequestMicPermission
                        )

                        2 -> PatternsAndSpeedTabContent(
                            uiState = uiState,
                            teachPhraseDraft = teachPhraseDraft,
                            onTeachPhraseChange = { teachPhraseDraft = it.take(80) },
                            teachTargetDraft = teachTargetDraft,
                            onTeachTargetChange = { teachTargetDraft = it.take(64) },
                            teachActionDraft = teachActionDraft,
                            onTeachActionChange = { teachActionDraft = it },
                            onSetPatternLearningEnabled = onSetPatternLearningEnabled,
                            onSetTurboSpeedMode = onSetTurboSpeedMode,
                            onTeachSave = {
                                if (teachPhraseDraft.isNotBlank()) {
                                    onTeachCustomPattern(teachPhraseDraft, teachActionDraft, teachTargetDraft)
                                    statusBanner = "Saved pinned pattern: '$teachPhraseDraft'"
                                    statusIsError = false
                                    teachPhraseDraft = ""
                                    teachTargetDraft = ""
                                }
                            },
                            onTogglePinPattern = onTogglePinPattern,
                            onDeleteLearnedPattern = onDeleteLearnedPattern,
                            onClearLearnedPatterns = onClearLearnedPatterns
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppLockTabContent(
    uiState: AssistantUiState,
    onToggleAppLock: (Boolean) -> Unit,
    onSetFingerprintUnlockEnabled: (Boolean) -> Unit,
    onSetAppLockTimeout: (AppLockTimeout) -> Unit,
    onOpenOwnerPinDialog: () -> Unit,
    onOpenAddPersonDialog: () -> Unit,
    onToggleAllowedUser: (String) -> Unit,
    onDeleteAllowedUser: (String) -> Unit,
    onLockAppNow: () -> Unit,
    onOpenBiometricSettings: () -> Unit
) {
    val owner = uiState.allowedPasscodeUsers.firstOrNull { it.isOwner }
    val guests = uiState.allowedPasscodeUsers.filterNot { it.isOwner }

    SecurityCard {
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
                Text("App Lock (Fingerprint & Passcode)", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = StarkTextPrimary)
                AppleInfoIconButton(
                    title = "App Lock",
                    infoText = "Sirf aapka Fingerprint ya allowed logo ke Passcode se app khulega.",
                    tint = StarkNeonCyan
                )
            }
            CompactSwitch(checked = uiState.appLockEnabled, onCheckedChange = onToggleAppLock)
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = StarkEmerald, modifier = Modifier.size(22.dp))
                Column {
                    Text("Fingerprint Unlock", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = StarkTextPrimary)
                    Text(
                        when (uiState.biometricStatus) {
                            BiometricHardwareStatus.READY -> "Ready"
                            BiometricHardwareStatus.NOT_ENROLLED -> "Add fingerprint in phone settings"
                            BiometricHardwareStatus.UNAVAILABLE -> "Passcode mode active"
                        },
                        fontSize = 11.sp,
                        color = if (uiState.biometricStatus == BiometricHardwareStatus.READY) StarkEmerald else StarkMarkGold
                    )
                }
            }
            CompactSwitch(checked = uiState.fingerprintUnlockEnabled, onCheckedChange = onSetFingerprintUnlockEnabled)
        }

        OutlinedButton(
            onClick = onOpenBiometricSettings,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, StarkBorderCyan),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Manage Device Fingerprints (Add Family)", fontSize = 12.sp, color = StarkNeonCyan)
        }

        Text("Auto-Lock Delay", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StarkTextPrimary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLockTimeout.entries.forEach { t ->
                FilterChip(
                    selected = uiState.appLockTimeout == t,
                    onClick = { onSetAppLockTimeout(t) },
                    label = { Text(t.label, fontSize = 11.sp) }
                )
            }
        }

        if (uiState.appLockEnabled) {
            Button(
                onClick = onLockAppNow,
                colors = ButtonDefaults.buttonColors(containerColor = StarkMarkGold, contentColor = StarkBgDeep),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Lock App Now", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            }
        }
    }

    SecurityCard {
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
                Text("Owner Passcode", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StarkMarkGold)
                AppleInfoIconButton(
                    title = "Owner Passcode",
                    infoText = if (owner != null) {
                        "Configured for ${owner.name} (Encrypted SHA-256 backup to Fingerprint)."
                    } else {
                        "Not set yet — recommended encrypted SHA-256 backup to Fingerprint."
                    },
                    tint = StarkNeonCyan
                )
            }
            Button(
                onClick = onOpenOwnerPinDialog,
                colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (owner != null) "Change" else "Set PIN", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    SecurityCard {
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
                Text("Allowed People (${guests.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StarkTextPrimary)
                AppleInfoIconButton(
                    title = "Allowed People",
                    infoText = "Apne family ya dost ko unka alag passcode allow karein.",
                    tint = StarkNeonCyan
                )
            }
            Button(
                onClick = onOpenAddPersonDialog,
                colors = ButtonDefaults.buttonColors(containerColor = StarkEmerald, contentColor = StarkBgDeep),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (guests.isEmpty()) {
            Text(
                "Abhi koi extra person add nahi hai. '+ Add' dabakar family member ka alag passcode jodein.",
                fontSize = 11.5.sp,
                color = StarkTextSecondary
            )
        } else {
            guests.forEach { user ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactSwitch(checked = user.enabled, onCheckedChange = { onToggleAllowedUser(user.id) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = StarkTextPrimary)
                        Text(
                            if (user.enabled) "Passcode allowed" else "Paused",
                            fontSize = 10.5.sp,
                            color = if (user.enabled) StarkEmerald else StarkTextSecondary
                        )
                    }
                    IconButton(onClick = { onDeleteAllowedUser(user.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete person", tint = StarkCrimson)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceLockTabContent(
    uiState: AssistantUiState,
    voiceRmsFlow: StateFlow<Float>? = null,
    speakerNameDraft: String,
    onSpeakerNameChange: (String) -> Unit,
    speakerIsOwnerDraft: Boolean,
    onSpeakerIsOwnerChange: (Boolean) -> Unit,
    onSetVoiceLockEnabled: (Boolean) -> Unit,
    onSetVoiceLockSensitivity: (VoiceLockSensitivity) -> Unit,
    onStartVoiceEnrollment: (String, Boolean) -> Unit,
    onRecordNextEnrollmentSample: () -> Unit,
    onStopVoiceRecording: () -> Unit,
    onCancelVoiceEnrollment: () -> Unit,
    onToggleVoiceProfile: (String) -> Unit,
    onDeleteVoiceProfile: (String) -> Unit,
    onSetNoiseCancellationLevel: (NoiseCancellationLevel) -> Unit,
    onSetWakeWordAutoListenOnly: (Boolean) -> Unit,
    onSetWakeWordAlwaysOn: (Boolean) -> Unit,
    onSetSpeechPauseMode: (SpeechPauseMode) -> Unit,
    onRequestMicPermission: () -> Unit
) {
    // 1. Voice Lock Master + Sensitivity
    SecurityCard {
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
                Text("Voice Lock (Sirf Meri / Allowed Aawaz)", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = StarkTextPrimary)
                AppleInfoIconButton(
                    title = "Voice Lock",
                    infoText = "On-device voiceprint match hone par hi command Gemini ko jayega.",
                    tint = StarkNeonCyan
                )
            }
            CompactSwitch(
                checked = uiState.voiceLockEnabled,
                onCheckedChange = onSetVoiceLockEnabled,
                enabled = uiState.voiceProfiles.isNotEmpty() || uiState.voiceLockEnabled
            )
        }
        Text("Match Sensitivity", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StarkTextPrimary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VoiceLockSensitivity.entries.forEach { s ->
                FilterChip(
                    selected = uiState.voiceLockSensitivity == s,
                    onClick = { onSetVoiceLockSensitivity(s) },
                    label = { Text("${s.label} (${(s.threshold * 100).toInt()}%)", fontSize = 11.sp) }
                )
            }
        }
    }

    // 2. 3-Sample Interactive Voice Enrollment
    SecurityCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = StarkNeonCyan)
            Text("Enroll Approved Voice (3 Samples)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StarkNeonCyan)
        }

        if (!uiState.micPermissionGranted) {
            Button(
                onClick = onRequestMicPermission,
                colors = ButtonDefaults.buttonColors(containerColor = StarkMarkGold, contentColor = StarkBgDeep),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Grant Microphone Permission First", fontWeight = FontWeight.Bold)
            }
        } else if (uiState.isEnrollingVoice) {
            Text(
                text = "Enrolling: ${uiState.enrollmentSpeakerName} (${uiState.enrollmentSamplesCollected}/3)",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = StarkMarkGold
            )
            LinearProgressIndicator(
                progress = { (uiState.enrollmentSamplesCollected / 3f).coerceIn(0f, 1f) },
                color = StarkEmerald,
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
            )
            if (uiState.isListening) {
                EnrollmentRmsBar(voiceRmsFlow = voiceRmsFlow)
            }
            Text(uiState.enrollmentStatusMessage, fontSize = 12.sp, color = StarkTextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { if (uiState.isListening) onStopVoiceRecording() else onRecordNextEnrollmentSample() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.isListening) StarkCrimson else StarkNeonCyan,
                        contentColor = if (uiState.isListening) Color.White else StarkBgDeep
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (uiState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (uiState.isListening) "Stop" else "Record ${uiState.enrollmentSamplesCollected + 1}/3",
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(onClick = onCancelVoiceEnrollment, border = BorderStroke(1.dp, StarkBorderCyan)) {
                    Text("Cancel", color = StarkTextSecondary)
                }
            }
        } else {
            OutlinedTextField(
                value = speakerNameDraft,
                onValueChange = onSpeakerNameChange,
                label = { Text("Speaker Name (e.g., My Voice, Brother)") },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = speakerIsOwnerDraft,
                    onClick = { onSpeakerIsOwnerChange(true) },
                    label = { Text("My Voice (Owner)", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = !speakerIsOwnerDraft,
                    onClick = { onSpeakerIsOwnerChange(false) },
                    label = { Text("Allowed Speaker", fontSize = 11.sp) }
                )
            }
            if (uiState.enrollmentStatusMessage.isNotBlank()) {
                Text(uiState.enrollmentStatusMessage, fontSize = 11.5.sp, color = StarkEmerald)
            }
            Button(
                onClick = { onStartVoiceEnrollment(speakerNameDraft, speakerIsOwnerDraft) },
                colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start 3-Sample Voice Enrollment", fontWeight = FontWeight.Bold)
            }
        }
    }

    // 3. Enrolled Profiles List
    SecurityCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Enrolled Voices (${uiState.voiceProfiles.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StarkTextPrimary)
            AppleInfoIconButton(
                title = "Enrolled Voices",
                infoText = "Voice profiles encrypted on-device store hote hain. Upar se 3 voice samples record karke apni aawaz enroll karein.",
                tint = StarkNeonCyan
            )
        }
        if (uiState.voiceProfiles.isEmpty()) {
            Text(
                "Abhi koi voice enrolled nahi hai. Upar apni 3 voice samples record karein.",
                fontSize = 11.5.sp,
                color = StarkTextSecondary
            )
        } else {
            uiState.voiceProfiles.forEach { vp ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactSwitch(checked = vp.enabled, onCheckedChange = { onToggleVoiceProfile(vp.id) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (vp.isOwner) "${vp.name} · Owner" else vp.name,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = StarkTextPrimary
                        )
                        Text("${vp.sampleCount} samples · Encrypted locally", fontSize = 10.5.sp, color = StarkTextSecondary)
                    }
                    IconButton(onClick = { onDeleteVoiceProfile(vp.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete voice", tint = StarkCrimson)
                    }
                }
            }
        }
    }

    // 4. Noise Cancellation + Wake-Word Guard
    SecurityCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = StarkMarkGold)
            Text(
                "Noise Cancellation & Stray-Voice Filter",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = StarkMarkGold,
                modifier = Modifier.weight(1f)
            )
            AppleInfoIconButton(
                title = "Noise Cancellation DSP",
                infoText = "Safe Software DSP (120Hz High-Pass + FFT Spectral Subtraction — zero hardware HAL crash risk) fan/TV/background noise kaat deta hai.",
                tint = StarkNeonCyan
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NoiseCancellationLevel.entries.forEach { lvl ->
                FilterChip(
                    selected = uiState.noiseCancellationLevel == lvl,
                    onClick = { onSetNoiseCancellationLevel(lvl) },
                    label = { Text(lvl.label, fontSize = 11.5.sp) }
                )
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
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
                Text("Wake-Word Guard (Auto-Listen)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = StarkTextPrimary)
                AppleInfoIconButton(
                    title = "Wake-Word Guard",
                    infoText = "ON hone par background Auto-Listen sirf 'Jarvis' bolne par hi command lega.",
                    tint = StarkNeonCyan
                )
            }
            CompactSwitch(checked = uiState.wakeWordAutoListenOnly, onCheckedChange = onSetWakeWordAutoListenOnly)
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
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
                Text("\"Hey Jarvis\" Always-Ready Wake Word", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = StarkTextPrimary)
                AppleInfoIconButton(
                    title = "Hey Jarvis Wake Word",
                    infoText = "ON hone par 'Jarvis' / 'Hey Jarvis' bolte hi listening chalu ho jayegi (Voice Lock active hone par PCM verify karega).",
                    tint = StarkNeonCyan
                )
            }
            CompactSwitch(checked = uiState.wakeWordAlwaysOn, onCheckedChange = onSetWakeWordAlwaysOn)
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Speech Pause Patience (Long Commands)", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = StarkTextPrimary)
            AppleInfoIconButton(
                title = "Speech Pause Patience",
                infoText = "Lambi baat ya multi-step command bolte waqt rukne ke liye extra time deta hai.",
                tint = StarkNeonCyan
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpeechPauseMode.entries.forEach { mode ->
                FilterChip(
                    selected = uiState.speechPauseMode == mode,
                    onClick = { onSetSpeechPauseMode(mode) },
                    label = { Text(mode.label, fontSize = 11.sp) }
                )
            }
        }
    }
}

@Composable
private fun PatternsAndSpeedTabContent(
    uiState: AssistantUiState,
    teachPhraseDraft: String,
    onTeachPhraseChange: (String) -> Unit,
    teachTargetDraft: String,
    onTeachTargetChange: (String) -> Unit,
    teachActionDraft: ActionType,
    onTeachActionChange: (ActionType) -> Unit,
    onSetPatternLearningEnabled: (Boolean) -> Unit,
    onSetTurboSpeedMode: (Boolean) -> Unit,
    onTeachSave: () -> Unit,
    onTogglePinPattern: (String) -> Unit,
    onDeleteLearnedPattern: (String) -> Unit,
    onClearLearnedPatterns: () -> Unit
) {
    // 1. Speed & Learning toggles
    SecurityCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = StarkNeonCyan)
                Text("Turbo Speed Mode", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StarkTextPrimary)
                AppleInfoIconButton(
                    title = "Turbo Speed Mode",
                    infoText = "Fast smart Screen Cast skip, keep-alive HTTP & instant pattern recall.",
                    tint = StarkNeonCyan
                )
            }
            CompactSwitch(checked = uiState.turboSpeedMode, onCheckedChange = onSetTurboSpeedMode)
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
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
                Text("Personal Command Pattern Learning", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = StarkTextPrimary)
                AppleInfoIconButton(
                    title = "Pattern Learning",
                    infoText = "Baar-baar bole gaye commands ko yaad rakh kar <10 ms me chalaata hai (Safety check active rahta hai).",
                    tint = StarkNeonCyan
                )
            }
            CompactSwitch(checked = uiState.patternLearningEnabled, onCheckedChange = onSetPatternLearningEnabled)
        }
    }

    // 2. Teach a custom shortcut pattern
    SecurityCard {
        Text("Teach Custom Pattern (Instant Pin)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StarkMarkGold)
        OutlinedTextField(
            value = teachPhraseDraft,
            onValueChange = onTeachPhraseChange,
            label = { Text("Your phrase (e.g., 'gaana lagao')") },
            singleLine = true,
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                ActionType.OPEN_APP to "Open App",
                ActionType.TOGGLE_FLASHLIGHT to "Torch",
                ActionType.ADJUST_VOLUME to "Volume",
                ActionType.PLAY_YOUTUBE to "YouTube",
                ActionType.SET_TIMER to "Timer",
                ActionType.OPEN_SETTINGS to "Settings",
                ActionType.TAKE_SCREENSHOT to "Screenshot",
                ActionType.SCREEN_RECORD to "Screen Rec"
            ).forEach { (act, lbl) ->
                FilterChip(
                    selected = teachActionDraft == act,
                    onClick = { onTeachActionChange(act) },
                    label = { Text(lbl, fontSize = 11.sp) }
                )
            }
        }
        OutlinedTextField(
            value = teachTargetDraft,
            onValueChange = onTeachTargetChange,
            label = { Text("Target (e.g., Spotify, on, 300)") },
            singleLine = true,
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = onTeachSave,
            enabled = teachPhraseDraft.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save Pinned Pattern", fontWeight = FontWeight.Bold)
        }
    }

    // 3. Learned Patterns List
    SecurityCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Learned Habits (${uiState.learnedPatterns.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StarkTextPrimary)
                AppleInfoIconButton(
                    title = "Learned Habits & Safety",
                    infoText = "Jaise-jaise aap commands denge, Jarvis aapke bolne ka pattern seekhta jayega.\n\nSafety: Learned patterns aur Voice Lock se Banking/UPI blocklist ya confirmation dialogs kabhi bypass nahi hote.",
                    tint = StarkEmerald
                )
            }
            if (uiState.learnedPatterns.isNotEmpty()) {
                TextButton(onClick = onClearLearnedPatterns) {
                    Text("Clear All", color = StarkCrimson, fontSize = 12.sp)
                }
            }
        }
        if (uiState.learnedPatterns.isEmpty()) {
            Text(
                "Abhi koi pattern learned nahi hai.",
                fontSize = 11.5.sp,
                color = StarkTextSecondary
            )
        } else {
            uiState.learnedPatterns.forEach { p ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "\"${p.samplePhrase}\"",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = StarkTextPrimary
                        )
                        Text(
                            text = "${p.action.wireName}: ${p.target.ifBlank { "default" }} · ${p.hitCount}x${if (p.pinned) " · Pinned" else ""}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = if (p.pinned) StarkMarkGold else StarkNeonCyan
                        )
                    }
                    IconButton(onClick = { onTogglePinPattern(p.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pin pattern",
                            tint = if (p.pinned) StarkMarkGold else StarkTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { onDeleteLearnedPattern(p.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete pattern",
                            tint = StarkCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityCard(content: @Composable () -> Unit) {
    Surface(
        color = Color(0xFF101B2D),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = StarkBgDeep,
    unfocusedContainerColor = StarkBgDeep,
    focusedBorderColor = StarkNeonCyan,
    unfocusedBorderColor = StarkBorderCyan,
    focusedTextColor = StarkTextPrimary,
    unfocusedTextColor = StarkTextPrimary,
    cursorColor = StarkNeonCyan
)

@Composable
private fun EnrollmentRmsBar(voiceRmsFlow: StateFlow<Float>?) {
    val rms = if (voiceRmsFlow != null) voiceRmsFlow.collectAsState().value else 0f
    LinearProgressIndicator(
        progress = { rms.coerceIn(0f, 1f) },
        color = StarkNeonCyan,
        trackColor = Color.White.copy(alpha = 0.08f),
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
    )
}

