package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.jarvislite.app.model.InstalledAppCandidate
import com.jarvislite.app.model.LinkedAppItem
import com.jarvislite.app.model.LinkedAppMatcher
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
 * Screen for linking Personal (non-banking/non-UPI) Android apps to J.A.R.V.I.S.
 * so it can open them by alias, read live info aloud, control them step-by-step,
 * and pin 1-tap shortcuts to the translucent Floating Orb HUD.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkedAppsScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onLoadInstalledApps: () -> Unit,
    onLinkApp: (
        packageName: String,
        appName: String,
        alias: String,
        allowReadInfo: Boolean,
        allowControl: Boolean,
        usageNotes: String,
        pinnedToOrb: Boolean
    ) -> Pair<Boolean, String>,
    onUpdateLinkedApp: (LinkedAppItem) -> Unit,
    onUnlinkApp: (String) -> Unit,
    onOpenLinkedApp: (String) -> Unit,
    onReadLinkedAppInfo: (String) -> Unit
) {
    LaunchedEffect(Unit) {
        onLoadInstalledApps()
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dialogTarget by remember { mutableStateOf<LinkedAppDialogDraft?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    val enabledCount = uiState.linkedApps.count { it.enabled }
    val filteredInstalled = remember(uiState.installedAppCandidates, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            uiState.installedAppCandidates
        } else {
            uiState.installedAppCandidates.filter {
                it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }

    dialogTarget?.let { draft ->
        LinkAppConfigDialog(
            draft = draft,
            onDismiss = { dialogTarget = null },
            onSave = { alias, notes, readInfo, control, pinned ->
                if (draft.isEditing && draft.existingItem != null) {
                    onUpdateLinkedApp(
                        draft.existingItem.copy(
                            alias = LinkedAppMatcher.sanitizeAlias(alias),
                            usageNotes = LinkedAppMatcher.sanitizeNotes(notes),
                            allowReadInfo = readInfo,
                            allowControl = control,
                            pinnedToOrb = pinned
                        )
                    )
                    feedbackBanner = "${draft.appName} updated."
                } else {
                    val (_, msg) = onLinkApp(
                        draft.packageName,
                        draft.appName,
                        alias,
                        readInfo,
                        control,
                        notes,
                        pinned
                    )
                    feedbackBanner = msg
                }
                dialogTarget = null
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
                            text = "Personal Linked Apps",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkMarkGold
                        )
                        Text(
                            text = "$enabledCount linked · Read Info & Step Control",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = StarkEmerald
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Info card
            Surface(
                color = Color(0xFF0A1B29),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(13.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddLink,
                        contentDescription = null,
                        tint = StarkNeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Apne personal Android apps ko yahan link karein. Voice se bolein \"<alias> se jankari lo\" ya \"<alias> khol kar ... karo\". Banking/UPI apps Safety Shield se hamesha blocked rahenge.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = StarkTextSecondary
                    )
                }
            }

            feedbackBanner?.let { banner ->
                Surface(
                    color = StarkEmerald.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StarkEmerald.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { feedbackBanner = null }
                ) {
                    Text(
                        text = "✓ $banner",
                        fontSize = 12.sp,
                        color = StarkEmerald,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }

            // Linked Apps list
            Text(
                text = "Linked Apps (${uiState.linkedApps.size})",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = StarkTextPrimary
            )

            if (uiState.linkedApps.isEmpty()) {
                Surface(
                    color = StarkSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StarkBorderCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Abhi koi personal app link nahi hai. Neeche list se '+ Link' tap karein.",
                        fontSize = 12.sp,
                        color = StarkTextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                uiState.linkedApps.forEach { app ->
                    LinkedAppCard(
                        app = app,
                        onToggleRead = { onUpdateLinkedApp(app.copy(allowReadInfo = it)) },
                        onToggleControl = { onUpdateLinkedApp(app.copy(allowControl = it)) },
                        onTogglePinned = { onUpdateLinkedApp(app.copy(pinnedToOrb = it)) },
                        onReadInfo = {
                            onReadLinkedAppInfo(app.packageName)
                            onNavigateBack()
                        },
                        onOpen = {
                            onOpenLinkedApp(app.packageName)
                        },
                        onEdit = {
                            dialogTarget = LinkedAppDialogDraft(
                                packageName = app.packageName,
                                appName = app.appName,
                                alias = app.alias,
                                usageNotes = app.usageNotes,
                                allowReadInfo = app.allowReadInfo,
                                allowControl = app.allowControl,
                                pinnedToOrb = app.pinnedToOrb,
                                isEditing = true,
                                existingItem = app
                            )
                        },
                        onUnlink = { onUnlinkApp(app.packageName) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Installed Apps on Phone",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = StarkTextPrimary
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search apps by name or package...", fontSize = 12.5.sp, color = StarkTextSecondary) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = StarkNeonCyan)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = StarkSurface,
                    unfocusedContainerColor = StarkSurface,
                    focusedBorderColor = StarkNeonCyan,
                    unfocusedBorderColor = StarkBorderCyan.copy(alpha = 0.6f),
                    focusedTextColor = StarkTextPrimary,
                    unfocusedTextColor = StarkTextPrimary,
                    cursorColor = StarkNeonCyan
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (uiState.isLoadingInstalledApps) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = StarkNeonCyan, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Scanning installed apps...", fontSize = 12.sp, color = StarkTextSecondary)
                }
            } else {
                filteredInstalled.take(80).forEach { candidate ->
                    InstalledAppRow(
                        candidate = candidate,
                        onLinkClick = {
                            dialogTarget = LinkedAppDialogDraft(
                                packageName = candidate.packageName,
                                appName = candidate.appName,
                                alias = "",
                                usageNotes = "",
                                allowReadInfo = true,
                                allowControl = true,
                                pinnedToOrb = true,
                                isEditing = false,
                                existingItem = null
                            )
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

private data class LinkedAppDialogDraft(
    val packageName: String,
    val appName: String,
    val alias: String,
    val usageNotes: String,
    val allowReadInfo: Boolean,
    val allowControl: Boolean,
    val pinnedToOrb: Boolean,
    val isEditing: Boolean,
    val existingItem: LinkedAppItem?
)

@Composable
private fun LinkedAppCard(
    app: LinkedAppItem,
    onToggleRead: (Boolean) -> Unit,
    onToggleControl: (Boolean) -> Unit,
    onTogglePinned: (Boolean) -> Unit,
    onReadInfo: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onUnlink: () -> Unit
) {
    Surface(
        color = Color(0xFF0C1E2E),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (app.alias.isNotBlank()) "Alias: \"${app.alias}\" · ${app.packageName}" else app.packageName,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        color = StarkNeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = StarkMarkGold, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onUnlink, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Unlink", tint = StarkCrimson, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (app.usageNotes.isNotBlank()) {
                Text(
                    text = app.usageNotes,
                    fontSize = 11.5.sp,
                    color = StarkTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniSwitchLabel("Read Info", app.allowReadInfo, onToggleRead)
                MiniSwitchLabel("Control", app.allowControl, onToggleControl)
                MiniSwitchLabel("Pin Orb", app.pinnedToOrb, onTogglePinned)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onReadInfo,
                    enabled = app.allowReadInfo,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0A4D46),
                        contentColor = Color(0xFF9DFDF1)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Jankari Lo", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpen,
                    border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = StarkNeonCyan, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Open", fontSize = 11.5.sp, color = StarkNeonCyan, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MiniSwitchLabel(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, fontSize = 10.5.sp, color = StarkTextSecondary)
        Spacer(modifier = Modifier.width(4.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InstalledAppRow(
    candidate: InstalledAppCandidate,
    onLinkClick: () -> Unit
) {
    Surface(
        color = if (candidate.isBlockedSensitive) Color(0xFF1A1014) else StarkSurface,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(
            0.8.dp,
            if (candidate.isBlockedSensitive) StarkCrimson.copy(alpha = 0.4f) else StarkBorderCyan.copy(alpha = 0.3f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (candidate.isBlockedSensitive) Icons.Rounded.Shield else Icons.Rounded.Apps,
                contentDescription = null,
                tint = if (candidate.isBlockedSensitive) StarkCrimson else StarkNeonCyan,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.appName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (candidate.isBlockedSensitive) StarkTextSecondary else StarkTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = candidate.packageName,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = StarkTextSecondary.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            when {
                candidate.isBlockedSensitive -> Text(
                    text = "SHIELD",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = StarkCrimson
                )
                candidate.isAlreadyLinked -> Text(
                    text = "LINKED",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = StarkEmerald
                )
                else -> Button(
                    onClick = onLinkClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StarkNeonCyan,
                        contentColor = StarkBgDeep
                    )
                ) {
                    Text("+ Link", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LinkAppConfigDialog(
    draft: LinkedAppDialogDraft,
    onDismiss: () -> Unit,
    onSave: (alias: String, notes: String, readInfo: Boolean, control: Boolean, pinned: Boolean) -> Unit
) {
    var alias by remember { mutableStateOf(draft.alias) }
    var notes by remember { mutableStateOf(draft.usageNotes) }
    var readInfo by remember { mutableStateOf(draft.allowReadInfo) }
    var control by remember { mutableStateOf(draft.allowControl) }
    var pinned by remember { mutableStateOf(draft.pinnedToOrb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StarkSurface,
        title = {
            Text(
                text = if (draft.isEditing) "Edit ${draft.appName}" else "Link ${draft.appName}",
                color = StarkMarkGold,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it.take(LinkedAppMatcher.MAX_ALIAS_CHARS) },
                    label = { Text("Voice Alias (e.g., Mera App, Office)", fontSize = 11.5.sp) },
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
                    value = notes,
                    onValueChange = { notes = it.take(LinkedAppMatcher.MAX_NOTES_CHARS) },
                    label = { Text("Notes / Hints (kya data dikhta hai?)", fontSize = 11.5.sp) },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Allow Read Info", fontSize = 12.sp, color = StarkTextPrimary)
                    Switch(checked = readInfo, onCheckedChange = { readInfo = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Allow Step Control", fontSize = 12.sp, color = StarkTextPrimary)
                    Switch(checked = control, onCheckedChange = { control = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pin to Floating Orb HUD", fontSize = 12.sp, color = StarkTextPrimary)
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(alias, notes, readInfo, control, pinned) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StarkNeonCyan,
                    contentColor = StarkBgDeep,
                    disabledContainerColor = StarkSurfaceElevated
                )
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = StarkTextSecondary)
            }
        }
    )
}
