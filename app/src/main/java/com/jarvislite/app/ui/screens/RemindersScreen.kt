package com.jarvislite.app.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import com.jarvislite.app.ui.theme.AppleColors
import com.jarvislite.app.ui.theme.rememberApplePalette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.ReminderAlertStyle
import com.jarvislite.app.model.ReminderCategory
import com.jarvislite.app.model.ReminderDefaults
import com.jarvislite.app.model.ReminderItem
import com.jarvislite.app.model.ReminderRepeatMode
import com.jarvislite.app.model.ReminderScheduleHelper
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val RemBg = Color(0xFF000000)
private val RemCard = Color(0xFF1C1C1E)
private val RemCardBorder = Color(0xFF38383A)

@Composable
fun RemindersScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onSaveReminder: (ReminderItem) -> Unit,
    onToggleEnabled: (String) -> Unit,
    onMarkCompleted: (String) -> Unit,
    onSnoozeNow: (String, Int?) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onSaveDefaults: (ReminderDefaults) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onStartVoiceListening: () -> Unit = {}
) {
    val palette = rememberApplePalette()
    val isHindi = uiState.selectedLocale.tag.startsWith("hi", ignoreCase = true)
    var selectedFilter by rememberSaveable { mutableStateOf("all") }
    var editingItem by remember { mutableStateOf<ReminderItem?>(null) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var showDefaultsDialog by rememberSaveable { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val activeCount = uiState.reminders.count { it.enabled && !it.completed }

    val filtered = remember(uiState.reminders, selectedFilter) {
        when (selectedFilter) {
            "upcoming" -> uiState.reminders.filter { it.enabled && !it.completed }
            "done" -> uiState.reminders.filter { it.completed }
            "health" -> uiState.reminders.filter { it.category == ReminderCategory.HEALTH }
            "work" -> uiState.reminders.filter { it.category == ReminderCategory.WORK }
            "personal" -> uiState.reminders.filter { it.category == ReminderCategory.PERSONAL }
            "urgent" -> uiState.reminders.filter { it.category == ReminderCategory.URGENT }
            else -> uiState.reminders
        }
    }

    if (showCreateDialog || editingItem != null) {
        ReminderEditorDialog(
            initial = editingItem,
            defaults = uiState.reminderDefaults,
            isHindi = isHindi,
            onDismiss = {
                showCreateDialog = false
                editingItem = null
            },
            onSave = { item ->
                onSaveReminder(item)
                showCreateDialog = false
                editingItem = null
            },
            onDelete = editingItem?.let { target ->
                {
                    onDeleteReminder(target.id)
                    showCreateDialog = false
                    editingItem = null
                }
            }
        )
    }

    if (showDefaultsDialog) {
        ReminderDefaultsDialog(
            current = uiState.reminderDefaults,
            onDismiss = { showDefaultsDialog = false },
            onSave = { updated ->
                onSaveDefaults(updated)
                showDefaultsDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        // Apple-style frosted top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = AppleColors.Blue
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Reminders",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.labelPrimary
                    )
                    Surface(
                        color = AppleColors.Orange.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "$activeCount Active",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppleColors.Orange,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "Voice + customizable alerts & repeat schedules",
                    fontSize = 11.5.sp,
                    color = palette.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = if (uiState.isListening) AppleColors.Red else AppleColors.Blue.copy(alpha = 0.16f),
                shape = CircleShape,
                modifier = Modifier
                    .size(36.dp)
                    .clickable { onStartVoiceListening() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Voice Reminder",
                        tint = if (uiState.isListening) Color.White else AppleColors.Blue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            IconButton(onClick = { showDefaultsDialog = true }) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Customize Defaults",
                    tint = AppleColors.Orange
                )
            }
            Surface(
                color = AppleColors.Blue,
                shape = RoundedCornerShape(50),
                modifier = Modifier.clickable {
                    editingItem = null
                    showCreateDialog = true
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Reminder",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "New",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // Apple-clean Voice Reminder helper hint
        Surface(
            color = palette.groupedCard,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.6.dp, palette.separator.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clickable { onStartVoiceListening() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = if (uiState.isListening) AppleColors.Red else AppleColors.Blue,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (uiState.isListening) "Listening... बोलें: 'dawai reminder lagao' ya 'hatao'" else "Tap mic & say: \"Kal 8 baje dawai ka reminder lagao\" or \"dawai reminder hatao\"",
                    fontSize = 11.2.sp,
                    color = palette.labelSecondary,
                    maxLines = 2
                )
            }
        }

        // Optional permission banner
        if (!uiState.exactAlarmPermissionGranted || !uiState.notificationsPermissionGranted) {
            Surface(
                color = Color(0xFF281A08),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StarkMarkGold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = StarkMarkGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (!uiState.notificationsPermissionGranted) {
                            "Allow Notifications so reminders pop up on time."
                        } else {
                            "Allow Exact Alarms for on-the-minute reminders."
                        },
                        fontSize = 12.sp,
                        color = StarkTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (!uiState.notificationsPermissionGranted) onOpenNotificationSettings()
                            else onOpenExactAlarmSettings()
                        }
                    ) {
                        Text("Fix", color = StarkMarkGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Filter chips
        val filters = listOf(
            "all" to "All",
            "upcoming" to "Upcoming",
            "health" to "Health",
            "work" to "Work",
            "personal" to "Personal",
            "urgent" to "Urgent",
            "done" to "Done"
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.forEach { (id, label) ->
                FilterChip(
                    selected = selectedFilter == id,
                    onClick = { selectedFilter = id },
                    label = {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (selectedFilter == id) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StarkNeonCyan.copy(alpha = 0.22f),
                        selectedLabelColor = StarkNeonCyan,
                        containerColor = RemCard,
                        labelColor = StarkTextSecondary
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = StarkNeonCyan.copy(alpha = 0.12f),
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = StarkNeonCyan,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Text(
                        text = if (selectedFilter == "all") "No reminders yet" else "No reminders in this filter",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StarkTextPrimary
                    )
                    Text(
                        text = "Tap '+ New' or say:\n\"Kal subah 9 baje dawai ka reminder lagao\"",
                        fontSize = 12.5.sp,
                        color = StarkTextSecondary,
                        lineHeight = 18.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    ReminderCard(
                        item = item,
                        nowMs = now,
                        isHindi = isHindi,
                        onEdit = { editingItem = item },
                        onToggleEnabled = { onToggleEnabled(item.id) },
                        onMarkCompleted = { onMarkCompleted(item.id) },
                        onSnooze = { onSnoozeNow(item.id, item.snoozeMinutes) },
                        onDelete = { onDeleteReminder(item.id) }
                    )
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderCard(
    item: ReminderItem,
    nowMs: Long,
    isHindi: Boolean,
    onEdit: () -> Unit,
    onToggleEnabled: () -> Unit,
    onMarkCompleted: () -> Unit,
    onSnooze: () -> Unit,
    onDelete: () -> Unit
) {
    val catColor = Color(item.category.colorArgb)
    val relTime = ReminderScheduleHelper.formatRelativeTime(item.triggerAtMs, nowMs, isHindi)
    val dateFmt = SimpleDateFormat("dd MMM · hh:mm a", Locale.US)

    Surface(
        color = RemCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.enabled && !item.completed) catColor.copy(alpha = 0.35f) else RemCardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Category accent bar
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (item.completed) Color.Gray.copy(alpha = 0.4f) else catColor)
            )
            Spacer(modifier = Modifier.width(10.dp))

            // Completion checkbox
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (item.completed) catColor else Color.Transparent)
                    .border(2.dp, if (item.completed) catColor else catColor.copy(alpha = 0.7f), CircleShape)
                    .clickable { onMarkCompleted() },
                contentAlignment = Alignment.Center
            ) {
                if (item.completed) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Done",
                        tint = StarkBgDeep,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = item.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.completed) StarkTextSecondary else StarkTextPrimary,
                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        fontSize = 12.sp,
                        color = StarkTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "$relTime (${dateFmt.format(Date(item.triggerAtMs))})",
                        fontSize = 11.5.sp,
                        color = catColor,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SmallMetaChip(text = item.category.label, color = catColor)
                    if (item.repeatMode != ReminderRepeatMode.ONCE) {
                        val repLabel = if (item.repeatMode == ReminderRepeatMode.CUSTOM_DAYS && item.customDaysOfWeek.isNotEmpty()) {
                            ReminderScheduleHelper.formatDayChips(item.customDaysOfWeek)
                        } else {
                            item.repeatMode.label
                        }
                        SmallMetaChip(text = repLabel, color = StarkNeonCyan, icon = Icons.Rounded.Repeat)
                    }
                    SmallMetaChip(
                        text = item.alertStyle.label,
                        color = StarkMarkGold,
                        icon = when (item.alertStyle) {
                            ReminderAlertStyle.NOTIFICATION_ONLY -> Icons.Rounded.NotificationsActive
                            ReminderAlertStyle.VOICE_AND_VIBRATE -> Icons.Rounded.Vibration
                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                        }
                    )
                    if (item.leadMinutes > 0) {
                        SmallMetaChip(text = "-${item.leadMinutes}m early", color = StarkTextSecondary)
                    }
                }

                if (!item.completed) {
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.8.dp, StarkNeonCyan.copy(alpha = 0.4f)),
                            modifier = Modifier.clickable { onSnooze() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = "Snooze",
                                    tint = StarkNeonCyan,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Snooze ${item.snoozeMinutes}m",
                                    fontSize = 11.sp,
                                    color = StarkNeonCyan,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = Color(0xFFFF6B6B),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (!item.completed) {
                Switch(
                    checked = item.enabled,
                    onCheckedChange = { onToggleEnabled() }
                )
            }
        }
    }
}

@Composable
private fun SmallMetaChip(
    text: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = text,
                fontSize = 10.sp,
                color = color,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderEditorDialog(
    initial: ReminderItem?,
    defaults: ReminderDefaults,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onSave: (ReminderItem) -> Unit,
    onDelete: (() -> Unit)?
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var triggerAtMs by remember {
        mutableLongStateOf(initial?.triggerAtMs ?: (System.currentTimeMillis() + 30 * 60_000L))
    }
    var repeatMode by remember { mutableStateOf(initial?.repeatMode ?: ReminderRepeatMode.ONCE) }
    var customDays by remember { mutableStateOf(initial?.customDaysOfWeek ?: setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY)) }
    var alertStyle by remember { mutableStateOf(initial?.alertStyle ?: defaults.alertStyle) }
    var snoozeMinutes by remember { mutableIntStateOf(initial?.snoozeMinutes ?: defaults.snoozeMinutes) }
    var leadMinutes by remember { mutableIntStateOf(initial?.leadMinutes ?: defaults.leadMinutes) }
    var category by remember { mutableStateOf(initial?.category ?: defaults.category) }

    val dateFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US)
    val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF0A1222),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (initial == null) "New Reminder" else "Customize Reminder",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = StarkTextPrimary
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StarkTextSecondary)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Title (e.g., Dawai khani hai)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StarkNeonCyan,
                        unfocusedBorderColor = RemCardBorder,
                        focusedTextColor = StarkTextPrimary,
                        unfocusedTextColor = StarkTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(320) },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StarkNeonCyan,
                        unfocusedBorderColor = RemCardBorder,
                        focusedTextColor = StarkTextPrimary,
                        unfocusedTextColor = StarkTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick time preset pills
                Text("Quick Time", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StarkMarkGold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "+10m" to 10L,
                        "+30m" to 30L,
                        "+1h" to 60L,
                        "Tomorrow 9 AM" to -1L
                    ).forEach { (label, mins) ->
                        Surface(
                            color = RemCard,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.35f)),
                            modifier = Modifier.clickable {
                                if (mins > 0) {
                                    triggerAtMs = System.currentTimeMillis() + mins * 60_000L
                                } else {
                                    val c = Calendar.getInstance().apply {
                                        add(Calendar.DAY_OF_YEAR, 1)
                                        set(Calendar.HOUR_OF_DAY, 9)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    triggerAtMs = c.timeInMillis
                                }
                            }
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                color = StarkNeonCyan,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Date & Time Pickers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = triggerAtMs }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val updated = Calendar.getInstance().apply {
                                        timeInMillis = triggerAtMs
                                        set(Calendar.YEAR, y)
                                        set(Calendar.MONTH, m)
                                        set(Calendar.DAY_OF_MONTH, d)
                                    }
                                    triggerAtMs = updated.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(dateFmt.format(Date(triggerAtMs)), fontSize = 11.5.sp, color = StarkTextPrimary, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = triggerAtMs }
                            TimePickerDialog(
                                context,
                                { _, h, min ->
                                    val updated = Calendar.getInstance().apply {
                                        timeInMillis = triggerAtMs
                                        set(Calendar.HOUR_OF_DAY, h)
                                        set(Calendar.MINUTE, min)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    triggerAtMs = updated.timeInMillis
                                },
                                cal.get(Calendar.HOUR_OF_DAY),
                                cal.get(Calendar.MINUTE),
                                false
                            ).show()
                        },
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Text(timeFmt.format(Date(triggerAtMs)), fontSize = 11.5.sp, color = StarkNeonCyan, fontWeight = FontWeight.Bold)
                    }
                }

                // Repeat
                Text("Repeat", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StarkMarkGold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderRepeatMode.entries.forEach { mode ->
                        FilterChip(
                            selected = repeatMode == mode,
                            onClick = { repeatMode = mode },
                            label = { Text(if (isHindi) mode.labelHi else mode.label, fontSize = 11.5.sp) }
                        )
                    }
                }
                if (repeatMode == ReminderRepeatMode.CUSTOM_DAYS) {
                    val dayDefs = listOf(
                        Calendar.MONDAY to "M",
                        Calendar.TUESDAY to "T",
                        Calendar.WEDNESDAY to "W",
                        Calendar.THURSDAY to "T",
                        Calendar.FRIDAY to "F",
                        Calendar.SATURDAY to "S",
                        Calendar.SUNDAY to "S"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dayDefs.forEach { (calDay, letter) ->
                            val active = calDay in customDays
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (active) StarkNeonCyan else RemCard)
                                    .border(1.dp, if (active) StarkNeonCyan else RemCardBorder, CircleShape)
                                    .clickable {
                                        customDays = if (active && customDays.size > 1) customDays - calDay else customDays + calDay
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = letter,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) StarkBgDeep else StarkTextSecondary
                                )
                            }
                        }
                    }
                }

                // Alert Style
                Text("Alert Style", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StarkMarkGold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderAlertStyle.entries.forEach { style ->
                        FilterChip(
                            selected = alertStyle == style,
                            onClick = { alertStyle = style },
                            label = { Text(style.label, fontSize = 11.5.sp) }
                        )
                    }
                }

                // Snooze
                Text("Snooze Duration", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StarkMarkGold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderItem.SNOOZE_OPTIONS.forEach { min ->
                        FilterChip(
                            selected = snoozeMinutes == min,
                            onClick = { snoozeMinutes = min },
                            label = { Text("${min}m", fontSize = 11.5.sp) }
                        )
                    }
                }

                // Pre-reminder Lead Time
                Text("Early Alert (Lead Time)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StarkMarkGold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderItem.LEAD_OPTIONS.forEach { lead ->
                        FilterChip(
                            selected = leadMinutes == lead,
                            onClick = { leadMinutes = lead },
                            label = { Text(if (lead == 0) "On time" else "${lead}m early", fontSize = 11.5.sp) }
                        )
                    }
                }

                // Category
                Text("Category", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StarkMarkGold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(cat.colorArgb).copy(alpha = 0.25f),
                                selectedLabelColor = Color(cat.colorArgb)
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onDelete != null) {
                        TextButton(onClick = onDelete) {
                            Text("Delete", color = Color(0xFFFF6B6B), fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = StarkTextSecondary)
                    }
                    Button(
                        onClick = {
                            val cleanTitle = title.trim().ifBlank { "Reminder" }
                            val saved = ReminderItem(
                                id = initial?.id ?: "rem_${System.currentTimeMillis()}_${(100..999).random()}",
                                title = cleanTitle,
                                notes = notes.trim(),
                                triggerAtMs = triggerAtMs,
                                repeatMode = repeatMode,
                                customDaysOfWeek = if (repeatMode == ReminderRepeatMode.CUSTOM_DAYS) customDays else emptySet(),
                                alertStyle = alertStyle,
                                snoozeMinutes = snoozeMinutes,
                                leadMinutes = leadMinutes,
                                category = category,
                                enabled = true,
                                completed = false,
                                createdAtMs = initial?.createdAtMs ?: System.currentTimeMillis(),
                                lastFiredAtMs = initial?.lastFiredAtMs ?: 0L
                            )
                            onSave(saved)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StarkNeonCyan, contentColor = StarkBgDeep)
                    ) {
                        Text("Save Reminder", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderDefaultsDialog(
    current: ReminderDefaults,
    onDismiss: () -> Unit,
    onSave: (ReminderDefaults) -> Unit
) {
    var alertStyle by remember { mutableStateOf(current.alertStyle) }
    var snoozeMinutes by remember { mutableIntStateOf(current.snoozeMinutes) }
    var leadMinutes by remember { mutableIntStateOf(current.leadMinutes) }
    var category by remember { mutableStateOf(current.category) }
    var speakTitle by remember { mutableStateOf(current.speakTitleOnFire) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Color(0xFF0A1222),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, StarkMarkGold.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Customize Reminder Defaults", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StarkTextPrimary)
                Text("Applied automatically to voice & new reminders.", fontSize = 11.5.sp, color = StarkTextSecondary)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Speak reminder title aloud", fontSize = 13.sp, color = StarkTextPrimary)
                    Switch(checked = speakTitle, onCheckedChange = { speakTitle = it })
                }

                Text("Default Alert Style", fontSize = 12.sp, color = StarkMarkGold, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderAlertStyle.entries.forEach { st ->
                        FilterChip(selected = alertStyle == st, onClick = { alertStyle = st }, label = { Text(st.label, fontSize = 11.sp) })
                    }
                }

                Text("Default Snooze", fontSize = 12.sp, color = StarkMarkGold, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderItem.SNOOZE_OPTIONS.forEach { m ->
                        FilterChip(selected = snoozeMinutes == m, onClick = { snoozeMinutes = m }, label = { Text("${m}m", fontSize = 11.sp) })
                    }
                }

                Text("Default Early Alert", fontSize = 12.sp, color = StarkMarkGold, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderItem.LEAD_OPTIONS.forEach { l ->
                        FilterChip(selected = leadMinutes == l, onClick = { leadMinutes = l }, label = { Text(if (l == 0) "On time" else "${l}m early", fontSize = 11.sp) })
                    }
                }

                Text("Default Category", fontSize = 12.sp, color = StarkMarkGold, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label, fontSize = 11.sp) })
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = StarkTextSecondary) }
                    Button(
                        onClick = {
                            onSave(
                                ReminderDefaults(
                                    alertStyle = alertStyle,
                                    snoozeMinutes = snoozeMinutes,
                                    leadMinutes = leadMinutes,
                                    category = category,
                                    speakTitleOnFire = speakTitle
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StarkMarkGold, contentColor = StarkBgDeep)
                    ) {
                        Text("Save Defaults", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
