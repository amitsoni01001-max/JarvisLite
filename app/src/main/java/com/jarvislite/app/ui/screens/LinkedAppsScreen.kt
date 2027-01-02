package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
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
import com.jarvislite.app.model.LinkedAppDataVaultHelper
import com.jarvislite.app.model.LinkedAppItem
import com.jarvislite.app.model.LinkedAppMatcher
import com.jarvislite.app.model.LinkedAppVaultSummary
import com.jarvislite.app.ui.theme.AppleInfoIconButton
import com.jarvislite.app.ui.theme.CompactButtonPadding
import com.jarvislite.app.ui.theme.CompactSwitch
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
 * Compact Zero-Open Voice-First Personal Linked Apps Screen:
 * Links Android apps and public HTTPS JSON/API data endpoints so J.A.R.V.I.S. can answer
 * voice queries STRICTLY WITHOUT opening the app via Notification Bridge, Passive Screen Cache,
 * and Live HTTPS Fetch (with optional explicit open & step-by-step control).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LinkedAppsScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onLoadInstalledApps: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onLinkApp: (
        packageName: String,
        appName: String,
        alias: String,
        allowReadInfo: Boolean,
        allowControl: Boolean,
        usageNotes: String,
        pinnedToOrb: Boolean,
        syncNotifications: Boolean,
        autoCacheOnVisit: Boolean,
        dataEndpointUrl: String,
        dataEndpointHeader: String
    ) -> Pair<Boolean, String>,
    onLinkWebSource: (
        name: String,
        alias: String,
        endpointUrl: String,
        endpointHeader: String,
        usageNotes: String,
        pinnedToOrb: Boolean
    ) -> Pair<Boolean, String>,
    onUpdateLinkedApp: (LinkedAppItem) -> Unit,
    onUnlinkApp: (String) -> Unit,
    onOpenLinkedApp: (String) -> Unit,
    onReadLinkedAppInfo: (String) -> Unit,
    onAskAllBriefing: () -> Unit,
    onClearVaultData: (String) -> Unit
) {
    LaunchedEffect(Unit) {
        onLoadInstalledApps()
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dialogTarget by remember { mutableStateOf<LinkedAppDialogDraft?>(null) }
    var showWebDialog by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    val enabledCount = uiState.linkedApps.count { it.enabled }
    val notifConnected = uiState.notificationListenerEnabled
    val cachedCount = uiState.linkedAppVaultSummaries.values.count { it.hasScreenCache || it.recentNotifCount > 0 || it.hasEndpoint }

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
            onSave = { alias, notes, readInfo, control, pinned, syncNotif, autoCache, endpointUrl, endpointHeader ->
                if (draft.isEditing && draft.existingItem != null) {
                    onUpdateLinkedApp(
                        draft.existingItem.copy(
                            alias = LinkedAppMatcher.sanitizeAlias(alias),
                            usageNotes = LinkedAppMatcher.sanitizeNotes(notes),
                            allowReadInfo = readInfo,
                            allowControl = control,
                            pinnedToOrb = pinned,
                            syncNotifications = syncNotif,
                            autoCacheOnVisit = autoCache,
                            dataEndpointUrl = LinkedAppMatcher.sanitizeEndpointUrl(endpointUrl),
                            dataEndpointHeader = LinkedAppMatcher.sanitizeEndpointHeader(endpointHeader)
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
                        pinned,
                        syncNotif,
                        autoCache,
                        endpointUrl,
                        endpointHeader
                    )
                    feedbackBanner = msg
                }
                dialogTarget = null
            }
        )
    }

    if (showWebDialog) {
        WebDataSourceDialog(
            onDismiss = { showWebDialog = false },
            onSave = { name, alias, url, header, notes, pinned ->
                val (_, msg) = onLinkWebSource(name, alias, url, header, notes, pinned)
                feedbackBanner = msg
                showWebDialog = false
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
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkMarkGold
                        )
                        Text(
                            text = "$enabledCount linked · $cachedCount ready (zero-open voice)",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.2.sp,
                            color = StarkEmerald
                        )
                    }
                },
                actions = {
                    AppleInfoIconButton(
                        title = "Zero-Open Voice Bridge",
                        infoText = "Ab bina app khole voice se data pooch sakte hain! 'WhatsApp par naye message batao', 'Swiggy ka order status', ya 'mere sabhi linked apps ka update do'. Notification Bridge + Passive Visit Cache + HTTPS API URL milkar OTP/card/PIN ko automatically mask karke data batate hain.",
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
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Zero-Open Voice Bridge Status & Quick Actions Card
            Surface(
                color = Color(0xFF071625),
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(0.9.dp, StarkMarkGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = StarkMarkGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Zero-Open Voice Bridge",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkMarkGold
                            )
                        }
                        Text(
                            text = if (notifConnected) "LIVE ✓" else "SETUP",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (notifConnected) StarkEmerald else StarkCrimson
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BridgeBadge(
                            label = if (notifConnected) "Notif Bridge ON ✓" else "Notif Bridge OFF !",
                            active = notifConnected
                        )
                        BridgeBadge(
                            label = if (uiState.accessibilityServiceConnected) "Screen Cache ON ✓" else "Cache Needs A11y",
                            active = uiState.accessibilityServiceConnected
                        )
                        BridgeBadge(
                            label = "OTP/Card Shield ✓",
                            active = true
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!notifConnected) {
                            Button(
                                onClick = onOpenNotificationListenerSettings,
                                contentPadding = CompactButtonPadding,
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StarkMarkGold,
                                    contentColor = StarkBgDeep
                                ),
                                modifier = Modifier.weight(1f).height(33.dp)
                            ) {
                                Text("Enable Notif Access", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onAskAllBriefing,
                                enabled = enabledCount > 0,
                                contentPadding = CompactButtonPadding,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(0.9.dp, StarkEmerald.copy(alpha = 0.7f)),
                                modifier = Modifier.weight(1f).height(33.dp)
                            ) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = StarkEmerald, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("All Apps Summary", fontSize = 10.5.sp, color = StarkEmerald, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        OutlinedButton(
                            onClick = { showWebDialog = true },
                            contentPadding = CompactButtonPadding,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(0.9.dp, StarkNeonCyan.copy(alpha = 0.65f)),
                            modifier = Modifier.weight(1f).height(33.dp)
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, tint = StarkNeonCyan, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ Live API Source", fontSize = 10.5.sp, color = StarkNeonCyan, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (!notifConnected && enabledCount > 0) {
                        OutlinedButton(
                            onClick = onAskAllBriefing,
                            contentPadding = CompactButtonPadding,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(0.9.dp, StarkEmerald.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth().height(32.dp)
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = StarkEmerald, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("All Apps Voice Briefing (API / Cache)", fontSize = 10.5.sp, color = StarkEmerald, maxLines = 1)
                        }
                    }
                }
            }

            feedbackBanner?.let { banner ->
                Surface(
                    color = StarkEmerald.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.9.dp, StarkEmerald.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { feedbackBanner = null }
                ) {
                    Text(
                        text = "✓ $banner",
                        fontSize = 11.sp,
                        color = StarkEmerald,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Linked Apps list
            Text(
                text = "Linked Apps (${uiState.linkedApps.size})",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = StarkTextPrimary
            )

            if (uiState.linkedApps.isEmpty()) {
                Surface(
                    color = StarkSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, StarkBorderCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Koi app link nahi hai. Neeche '+ Link' tap karein ya upar '+ Live API Source' add karein.",
                        fontSize = 11.sp,
                        color = StarkTextSecondary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                uiState.linkedApps.forEach { app ->
                    LinkedAppCard(
                        app = app,
                        summary = uiState.linkedAppVaultSummaries[app.packageName],
                        onToggleNotif = { onUpdateLinkedApp(app.copy(syncNotifications = it)) },
                        onToggleCache = { onUpdateLinkedApp(app.copy(autoCacheOnVisit = it)) },
                        onTogglePinned = { onUpdateLinkedApp(app.copy(pinnedToOrb = it)) },
                        onReadInfo = { onReadLinkedAppInfo(app.packageName) },
                        onOpen = { onOpenLinkedApp(app.packageName) },
                        onClearData = {
                            onClearVaultData(app.packageName)
                            feedbackBanner = "Cleared cached data for ${app.displayLabel}."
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
                                syncNotifications = app.syncNotifications,
                                autoCacheOnVisit = app.autoCacheOnVisit,
                                dataEndpointUrl = app.dataEndpointUrl,
                                dataEndpointHeader = app.dataEndpointHeader,
                                isEditing = true,
                                existingItem = app
                            )
                        },
                        onUnlink = { onUnlinkApp(app.packageName) }
                    )
                }
            }

            Text(
                text = "Installed Apps on Phone",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = StarkTextPrimary
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search apps by name or package...", fontSize = 11.5.sp, color = StarkTextSecondary) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = StarkNeonCyan, modifier = Modifier.size(18.dp))
                },
                singleLine = true,
                shape = RoundedCornerShape(11.dp),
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
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = StarkNeonCyan, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scanning installed apps...", fontSize = 11.5.sp, color = StarkTextSecondary)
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
                                syncNotifications = true,
                                autoCacheOnVisit = true,
                                dataEndpointUrl = "",
                                dataEndpointHeader = "",
                                isEditing = false,
                                existingItem = null
                            )
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun BridgeBadge(label: String, active: Boolean) {
    val fg = if (active) StarkEmerald else StarkMarkGold
    val bg = if (active) StarkEmerald.copy(alpha = 0.14f) else StarkMarkGold.copy(alpha = 0.12f)
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.7.dp, fg.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            fontSize = 9.3.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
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
    val syncNotifications: Boolean,
    val autoCacheOnVisit: Boolean,
    val dataEndpointUrl: String,
    val dataEndpointHeader: String,
    val isEditing: Boolean,
    val existingItem: LinkedAppItem?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkedAppCard(
    app: LinkedAppItem,
    summary: LinkedAppVaultSummary?,
    onToggleNotif: (Boolean) -> Unit,
    onToggleCache: (Boolean) -> Unit,
    onTogglePinned: (Boolean) -> Unit,
    onReadInfo: () -> Unit,
    onOpen: () -> Unit,
    onClearData: () -> Unit,
    onEdit: () -> Unit,
    onUnlink: () -> Unit
) {
    val hasApi = LinkedAppDataVaultHelper.isSafeDataEndpointUrl(app.dataEndpointUrl)
    val notifCount = summary?.recentNotifCount ?: 0
    val hasCache = summary?.hasScreenCache == true

    Surface(
        color = Color(0xFF0C1E2E),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(0.9.dp, StarkNeonCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (app.isWebSource) "🌐 ${app.appName}" else app.appName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (app.alias.isNotBlank()) "Alias: \"${app.alias}\" · ${app.packageName}" else app.packageName,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = StarkNeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row {
                    if (notifCount > 0 || hasCache) {
                        IconButton(onClick = onClearData, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = "Clear cache", tint = StarkTextSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = StarkMarkGold, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onUnlink, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Unlink", tint = StarkCrimson, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Live Zero-Open Data Badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                BridgeBadge(label = "🔔 $notifCount", active = notifCount > 0)
                if (hasApi) BridgeBadge(label = "🌐 API", active = true)
                BridgeBadge(label = if (hasCache) "💾 Cached" else "No Cache", active = hasCache)
            }

            val preview = summary?.lastNotifPreview.orEmpty()
            if (preview.isNotBlank()) {
                val age = LinkedAppDataVaultHelper.formatRelativeAge(summary?.lastNotifAtMs ?: 0L, System.currentTimeMillis())
                Text(
                    text = "Latest ($age): $preview",
                    fontSize = 10.sp,
                    color = StarkEmerald.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (app.usageNotes.isNotBlank()) {
                Text(
                    text = app.usageNotes,
                    fontSize = 10.5.sp,
                    color = StarkTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!app.isWebSource) {
                    MiniSwitchLabel("Notif", app.syncNotifications, onToggleNotif)
                    MiniSwitchLabel("Cache", app.autoCacheOnVisit, onToggleCache)
                } else {
                    Text("Live HTTPS Source", fontSize = 10.sp, color = StarkMarkGold)
                }
                MiniSwitchLabel("Orb", app.pinnedToOrb, onTogglePinned)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onReadInfo,
                    enabled = app.allowReadInfo,
                    contentPadding = CompactButtonPadding,
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0A4D46),
                        contentColor = Color(0xFF9DFDF1)
                    ),
                    modifier = Modifier.weight(1.3f).height(33.dp)
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Get Data (No Open)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!app.isWebSource) {
                    OutlinedButton(
                        onClick = onOpen,
                        contentPadding = CompactButtonPadding,
                        border = BorderStroke(0.9.dp, StarkNeonCyan.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.weight(0.7f).height(33.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = StarkNeonCyan, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Open", fontSize = 10.5.sp, color = StarkNeonCyan, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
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
        Text(text = label, fontSize = 10.sp, color = StarkTextSecondary)
        CompactSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InstalledAppRow(
    candidate: InstalledAppCandidate,
    onLinkClick: () -> Unit
) {
    Surface(
        color = if (candidate.isBlockedSensitive) Color(0xFF1A1014) else StarkSurface,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(
            0.8.dp,
            if (candidate.isBlockedSensitive) StarkCrimson.copy(alpha = 0.4f) else StarkBorderCyan.copy(alpha = 0.3f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (candidate.isBlockedSensitive) Icons.Rounded.Shield else Icons.Rounded.Apps,
                contentDescription = null,
                tint = if (candidate.isBlockedSensitive) StarkCrimson else StarkNeonCyan,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.appName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (candidate.isBlockedSensitive) StarkTextSecondary else StarkTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = candidate.packageName,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.8.sp,
                    color = StarkTextSecondary.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            when {
                candidate.isBlockedSensitive -> Text(
                    text = "SHIELD",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = StarkCrimson
                )
                candidate.isAlreadyLinked -> Text(
                    text = "LINKED",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = StarkEmerald
                )
                else -> Button(
                    onClick = onLinkClick,
                    contentPadding = CompactButtonPadding,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StarkNeonCyan,
                        contentColor = StarkBgDeep
                    ),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text("+ Link", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LinkAppConfigDialog(
    draft: LinkedAppDialogDraft,
    onDismiss: () -> Unit,
    onSave: (
        alias: String,
        notes: String,
        readInfo: Boolean,
        control: Boolean,
        pinned: Boolean,
        syncNotif: Boolean,
        autoCache: Boolean,
        endpointUrl: String,
        endpointHeader: String
    ) -> Unit
) {
    var alias by remember { mutableStateOf(draft.alias) }
    var notes by remember { mutableStateOf(draft.usageNotes) }
    var endpointUrl by remember { mutableStateOf(draft.dataEndpointUrl) }
    var endpointHeader by remember { mutableStateOf(draft.dataEndpointHeader) }
    var readInfo by remember { mutableStateOf(draft.allowReadInfo) }
    var control by remember { mutableStateOf(draft.allowControl) }
    var pinned by remember { mutableStateOf(draft.pinnedToOrb) }
    var syncNotif by remember { mutableStateOf(draft.syncNotifications) }
    var autoCache by remember { mutableStateOf(draft.autoCacheOnVisit) }
    val urlInvalid = endpointUrl.isNotBlank() && !LinkedAppDataVaultHelper.isSafeDataEndpointUrl(endpointUrl)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StarkSurface,
        title = {
            Text(
                text = if (draft.isEditing) "Edit ${draft.appName}" else "Link ${draft.appName}",
                color = StarkMarkGold,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it.take(LinkedAppMatcher.MAX_ALIAS_CHARS) },
                    label = { Text("Voice Alias (e.g., Mera App, Office)", fontSize = 11.sp) },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it.take(LinkedAppMatcher.MAX_ENDPOINT_URL_CHARS) },
                    label = { Text("Live HTTPS Data URL (Optional JSON/API)", fontSize = 10.5.sp) },
                    singleLine = true,
                    isError = urlInvalid,
                    supportingText = if (urlInvalid) {
                        { Text("Only safe public https:// URLs allowed", fontSize = 9.5.sp, color = StarkCrimson) }
                    } else null,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (endpointUrl.isNotBlank()) {
                    OutlinedTextField(
                        value = endpointHeader,
                        onValueChange = { endpointHeader = it.take(LinkedAppMatcher.MAX_ENDPOINT_HEADER_CHARS) },
                        label = { Text("Auth Header (Optional, Name: Value)", fontSize = 10.5.sp) },
                        singleLine = true,
                        colors = dialogFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(LinkedAppMatcher.MAX_NOTES_CHARS) },
                    label = { Text("Notes / Hints (kya data chahiye?)", fontSize = 11.sp) },
                    maxLines = 2,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                DialogSwitchRow("Allow Read Info (Voice)", readInfo) { readInfo = it }
                if (!draft.packageName.startsWith("web:", ignoreCase = true)) {
                    DialogSwitchRow("Sync Notifications (No Open)", syncNotif) { syncNotif = it }
                    DialogSwitchRow("Passive Screen Cache", autoCache) { autoCache = it }
                    DialogSwitchRow("Allow Step Control", control) { control = it }
                }
                DialogSwitchRow("Pin to Floating Orb HUD", pinned) { pinned = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(alias, notes, readInfo, control, pinned, syncNotif, autoCache, endpointUrl, endpointHeader) },
                enabled = !urlInvalid,
                contentPadding = CompactButtonPadding,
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

@Composable
private fun WebDataSourceDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, alias: String, url: String, header: String, notes: String, pinned: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var alias by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var header by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    val urlInvalid = url.isNotBlank() && !LinkedAppDataVaultHelper.isSafeDataEndpointUrl(url)
    val canSave = name.isNotBlank() && url.isNotBlank() && !urlInvalid

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StarkSurface,
        title = {
            Text(
                text = "Add Live API / Web Source",
                color = StarkMarkGold,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(36) },
                    label = { Text("Source Name (e.g., Shop Stock, Weather)", fontSize = 11.sp) },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it.take(LinkedAppMatcher.MAX_ALIAS_CHARS) },
                    label = { Text("Voice Alias (e.g., Dukaan Data)", fontSize = 11.sp) },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.take(LinkedAppMatcher.MAX_ENDPOINT_URL_CHARS) },
                    label = { Text("Public HTTPS JSON/Text URL", fontSize = 11.sp) },
                    singleLine = true,
                    isError = urlInvalid,
                    supportingText = if (urlInvalid) {
                        { Text("Only safe public https:// URLs allowed", fontSize = 9.5.sp, color = StarkCrimson) }
                    } else null,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = header,
                    onValueChange = { header = it.take(LinkedAppMatcher.MAX_ENDPOINT_HEADER_CHARS) },
                    label = { Text("Optional Header (e.g., Authorization: Bearer ...)", fontSize = 10.sp) },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(LinkedAppMatcher.MAX_NOTES_CHARS) },
                    label = { Text("Notes / Hints", fontSize = 11.sp) },
                    maxLines = 2,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                DialogSwitchRow("Pin to Floating Orb HUD", pinned) { pinned = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), alias.trim(), url.trim(), header.trim(), notes.trim(), pinned) },
                enabled = canSave,
                contentPadding = CompactButtonPadding,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StarkNeonCyan,
                    contentColor = StarkBgDeep,
                    disabledContainerColor = StarkSurfaceElevated
                )
            ) {
                Text("Add Source", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = StarkTextSecondary)
            }
        }
    )
}

@Composable
private fun DialogSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.5.sp, color = StarkTextPrimary)
        CompactSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = StarkBgDeep,
    unfocusedContainerColor = StarkBgDeep,
    focusedBorderColor = StarkNeonCyan,
    unfocusedBorderColor = StarkBorderCyan,
    focusedTextColor = StarkTextPrimary,
    unfocusedTextColor = StarkTextPrimary
)
