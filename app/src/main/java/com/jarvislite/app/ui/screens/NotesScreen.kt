package com.jarvislite.app.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.AppleNoteItem
import com.jarvislite.app.model.NoteFolder
import com.jarvislite.app.ui.theme.AppleColors
import com.jarvislite.app.ui.theme.AppleGroupedCard
import com.jarvislite.app.ui.theme.AppleInsetDivider
import com.jarvislite.app.ui.theme.AppleSectionHeader
import com.jarvislite.app.ui.theme.rememberApplePalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Authentic Apple Notes-inspired written notes page with folders, search, pinning,
 * full-page editor, live Voice Dictation, and Voice Q&A powered by Jarvis.
 */
@Composable
fun NotesScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onSaveNote: (AppleNoteItem) -> AppleNoteItem,
    onDeleteNote: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onStartVoiceDictation: (noteId: String?) -> Unit,
    onAskAboutNote: (String) -> Unit
) {
    val palette = rememberApplePalette()
    val yellowAccent = palette.notesAccent
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("all") } // all, pinned, or folder id
    var editingNoteId by rememberSaveable { mutableStateOf<String?>(null) }
    var draftTitle by rememberSaveable { mutableStateOf("") }
    var draftBody by rememberSaveable { mutableStateOf("") }
    var draftFolderId by rememberSaveable { mutableStateOf(NoteFolder.PERSONAL.id) }
    var draftPinned by rememberSaveable { mutableStateOf(false) }
    var draftCreatedMs by rememberSaveable { mutableStateOf(0L) }
    var draftUpdatedMs by rememberSaveable { mutableStateOf(0L) }

    val openEditorFor: (AppleNoteItem?) -> Unit = { note ->
        val now = System.currentTimeMillis()
        if (note != null) {
            editingNoteId = note.id
            draftTitle = note.title
            draftBody = note.body
            draftFolderId = note.folder.id
            draftPinned = note.pinned
            draftCreatedMs = note.createdAtMs
            draftUpdatedMs = note.updatedAtMs
        } else {
            val newId = "note_${now}_${(100..999).random()}"
            editingNoteId = newId
            draftTitle = ""
            draftBody = ""
            draftFolderId = NoteFolder.fromId(selectedFilter).id
            draftPinned = false
            draftCreatedMs = now
            draftUpdatedMs = now
        }
    }

    // Keep editor synced when voice dictation appends text into the active note.
    val activeEditedFromState = editingNoteId?.let { id ->
        uiState.appleNotes.firstOrNull { it.id == id }
    }
    LaunchedEffect(activeEditedFromState?.updatedAtMs) {
        if (activeEditedFromState != null && activeEditedFromState.updatedAtMs > draftUpdatedMs) {
            draftTitle = activeEditedFromState.title
            draftBody = activeEditedFromState.body
            draftPinned = activeEditedFromState.pinned
            draftFolderId = activeEditedFromState.folder.id
            draftUpdatedMs = activeEditedFromState.updatedAtMs
        }
    }

    val saveCurrentAndClose: () -> Unit = {
        val id = editingNoteId
        if (id != null && (draftTitle.isNotBlank() || draftBody.isNotBlank())) {
            onSaveNote(
                AppleNoteItem(
                    id = id,
                    title = draftTitle,
                    body = draftBody,
                    folder = NoteFolder.fromId(draftFolderId),
                    pinned = draftPinned,
                    createdAtMs = if (draftCreatedMs > 0L) draftCreatedMs else System.currentTimeMillis(),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
        editingNoteId = null
    }

    val saveCurrentInPlace: () -> AppleNoteItem? = {
        val id = editingNoteId
        if (id == null) {
            null
        } else {
            val saved = onSaveNote(
                AppleNoteItem(
                    id = id,
                    title = draftTitle.ifBlank { "Voice Note" },
                    body = draftBody,
                    folder = NoteFolder.fromId(draftFolderId),
                    pinned = draftPinned,
                    createdAtMs = if (draftCreatedMs > 0L) draftCreatedMs else System.currentTimeMillis(),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            draftUpdatedMs = saved.updatedAtMs
            saved
        }
    }

    BackHandler(enabled = editingNoteId != null) {
        saveCurrentAndClose()
    }

    if (editingNoteId != null) {
        // Full-page Apple Notes Written Editor
        val wordCount = "$draftTitle $draftBody".trim().let {
            if (it.isEmpty()) 0 else it.split(Regex("\\s+")).count { w -> w.isNotBlank() }
        }
        val activeDictating = uiState.isListening && uiState.activeNoteDictationId == editingNoteId

        Scaffold(
            containerColor = palette.canvas,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.canvas)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { saveCurrentAndClose() }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Notes",
                            tint = yellowAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Notes",
                            color = yellowAccent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        val content = listOf(draftTitle.trim(), draftBody.trim()).filter { it.isNotEmpty() }.joinToString(". ")
                        if (content.isNotEmpty()) onSpeakText(content)
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read note aloud", tint = yellowAccent)
                    }
                    IconButton(onClick = {
                        draftPinned = !draftPinned
                        if (draftTitle.isNotBlank() || draftBody.isNotBlank()) saveCurrentInPlace()
                    }) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pin note",
                            tint = if (draftPinned) yellowAccent else palette.labelSecondary
                        )
                    }
                    IconButton(onClick = {
                        val shareText = listOf(draftTitle.trim(), draftBody.trim()).filter { it.isNotEmpty() }.joinToString("\n\n")
                        if (shareText.isNotEmpty()) {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, draftTitle.trim())
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Note")) }
                        }
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share note", tint = yellowAccent)
                    }
                    IconButton(onClick = {
                        editingNoteId?.let { onDeleteNote(it) }
                        editingNoteId = null
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note", tint = AppleColors.Red)
                    }
                    Text(
                        text = "Done",
                        color = yellowAccent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { saveCurrentAndClose() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            },
            bottomBar = {
                Surface(
                    color = palette.groupedCard,
                    border = BorderStroke(0.6.dp, palette.separator.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = if (activeDictating) AppleColors.Red.copy(alpha = 0.2f) else yellowAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.9.dp, if (activeDictating) AppleColors.Red else yellowAccent.copy(alpha = 0.6f)),
                            modifier = Modifier.clickable {
                                val saved = saveCurrentInPlace()
                                onStartVoiceDictation(saved?.id ?: editingNoteId)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Mic,
                                    contentDescription = "Voice Dictate",
                                    tint = if (activeDictating) AppleColors.Red else yellowAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (activeDictating) "Listening..." else "Voice Write",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (activeDictating) AppleColors.Red else yellowAccent
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                draftBody = if (draftBody.isEmpty() || draftBody.endsWith("\n")) {
                                    "$draftBody• "
                                } else {
                                    "$draftBody\n• "
                                }
                            }) {
                                Icon(Icons.Rounded.FormatListBulleted, contentDescription = "Bullet", tint = palette.labelPrimary)
                            }
                            IconButton(onClick = {
                                draftBody = if (draftBody.isEmpty() || draftBody.endsWith("\n")) {
                                    "$draftBody☐ "
                                } else {
                                    "$draftBody\n☐ "
                                }
                            }) {
                                Icon(Icons.Rounded.CheckBoxOutlineBlank, contentDescription = "Checkbox", tint = palette.labelPrimary)
                            }
                            Surface(
                                color = AppleColors.Blue.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable {
                                    val saved = saveCurrentInPlace()
                                    val t = saved?.title ?: draftTitle
                                    val b = saved?.body ?: draftBody
                                    onAskAboutNote("Mere '$t' note me likha hai: \"$b\". Is par madad ya summary do.")
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "Ask Jarvis", tint = AppleColors.Blue, modifier = Modifier.size(14.dp))
                                    Text("Ask", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppleColors.Blue)
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Edited ${dateFmt.format(Date(if (draftUpdatedMs > 0L) draftUpdatedMs else System.currentTimeMillis()))} · $wordCount words",
                    fontSize = 11.5.sp,
                    color = palette.labelSecondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                // Folder Selector Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NoteFolder.entries.forEach { folder ->
                        val active = draftFolderId == folder.id
                        Surface(
                            color = if (active) yellowAccent.copy(alpha = 0.2f) else palette.groupedCard,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                0.8.dp,
                                if (active) yellowAccent else palette.separator.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.clickable { draftFolderId = folder.id }
                        ) {
                            Text(
                                text = folder.label,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) yellowAccent else palette.labelSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Borderless Apple Notes Title
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (draftTitle.isEmpty()) {
                        Text(
                            text = "Note title",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.labelTertiary
                        )
                    }
                    BasicTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it.take(AppleNoteItem.MAX_TITLE_CHARS) },
                        textStyle = TextStyle(
                            color = palette.labelPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(yellowAccent),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Spacious Apple Notes Written Body Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 80.dp)
                ) {
                    if (draftBody.isEmpty()) {
                        Text(
                            text = "Likhein ya niche 'Voice Write' dabakar bolein...\n(e.g., Grocery list, meeting points, ideas)",
                            fontSize = 15.5.sp,
                            lineHeight = 23.sp,
                            color = palette.labelTertiary
                        )
                    }
                    BasicTextField(
                        value = draftBody,
                        onValueChange = { draftBody = it.take(AppleNoteItem.MAX_BODY_CHARS) },
                        textStyle = TextStyle(
                            color = palette.labelPrimary.copy(alpha = 0.94f),
                            fontSize = 15.5.sp,
                            lineHeight = 24.sp
                        ),
                        cursorBrush = SolidColor(yellowAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                    )
                }
            }
        }
        return
    }

    // Apple Notes List Page
    val filteredNotes = remember(uiState.appleNotes, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        uiState.appleNotes.filter { note ->
            val folderOk = when (selectedFilter) {
                "all" -> true
                "pinned" -> note.pinned
                else -> note.folder.id == selectedFilter
            }
            val searchOk = q.isEmpty() ||
                note.title.lowercase(Locale.US).contains(q) ||
                note.body.lowercase(Locale.US).contains(q)
            folderOk && searchOk
        }
    }
    val pinnedNotes = filteredNotes.filter { it.pinned }
    val regularNotes = filteredNotes.filterNot { it.pinned }

    Scaffold(
        containerColor = palette.canvas,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.canvas)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onNavigateBack() }
                            .padding(end = 8.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = yellowAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text("Jarvis", color = yellowAccent, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Surface(
                        color = yellowAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.clickable {
                            val summary = if (uiState.appleNotes.isEmpty()) {
                                "Abhi koi note save nahi hai."
                            } else {
                                uiState.appleNotes.take(3).joinToString(". ") { "${it.title}: ${it.previewLine()}" }
                            }
                            onSpeakText(summary)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read all notes", tint = yellowAccent, modifier = Modifier.size(16.dp))
                            Text("Sunao", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = yellowAccent)
                        }
                    }
                }

                Text(
                    text = "Notes",
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = palette.labelPrimary
                )

                // Apple rounded search field
                Surface(
                    color = palette.groupedCard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.labelSecondary, modifier = Modifier.size(18.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text("Search notes", fontSize = 15.sp, color = palette.labelTertiary)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                textStyle = TextStyle(color = palette.labelPrimary, fontSize = 15.sp),
                                cursorBrush = SolidColor(yellowAccent),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = palette.labelSecondary,
                                modifier = Modifier
                                    .size(17.dp)
                                    .clickable { searchQuery = "" }
                            )
                        }
                    }
                }

                // Folder Filter Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val chips = listOf("all" to "All", "pinned" to "Pinned") + NoteFolder.entries.map { it.id to it.label }
                    chips.forEach { (id, label) ->
                        val active = selectedFilter == id
                        Surface(
                            color = if (active) yellowAccent else palette.groupedCard,
                            shape = RoundedCornerShape(50),
                            border = if (active) null else BorderStroke(0.6.dp, palette.separator.copy(alpha = 0.55f)),
                            modifier = Modifier.clickable { selectedFilter = id }
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.Black else palette.labelPrimary,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = palette.groupedCard,
                border = BorderStroke(0.6.dp, palette.separator.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = if (uiState.isListening) AppleColors.Red.copy(alpha = 0.2f) else yellowAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.clickable { onStartVoiceDictation(null) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Mic,
                                contentDescription = "Voice Note",
                                tint = if (uiState.isListening) AppleColors.Red else yellowAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (uiState.isListening) "Listening..." else "Voice",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.isListening) AppleColors.Red else yellowAccent
                            )
                        }
                    }

                    Text(
                        text = "${uiState.appleNotes.size} Note${if (uiState.appleNotes.size == 1) "" else "s"}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.labelSecondary
                    )

                    IconButton(onClick = { openEditorFor(null) }) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "New Note",
                            tint = yellowAccent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredNotes.isEmpty()) {
                AppleGroupedCard(palette = palette) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, tint = yellowAccent, modifier = Modifier.size(38.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) "No matching notes" else "No Notes Yet",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.labelPrimary
                        )
                        Text(
                            text = "Tap the compose icon or say:\n\"Note likho kal subah meeting hai\"\n\"Mere notes mein kya likha hai?\"",
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            color = palette.labelSecondary
                        )
                    }
                }
            } else {
                if (pinnedNotes.isNotEmpty()) {
                    AppleSectionHeader("Pinned", palette = palette)
                    AppleGroupedCard(palette = palette) {
                        pinnedNotes.forEachIndexed { idx, note ->
                            if (idx > 0) AppleInsetDivider(palette = palette, startPadding = 16.dp)
                            AppleNoteListRow(
                                note = note,
                                dateLabel = dateFmt.format(Date(note.updatedAtMs)),
                                accent = yellowAccent,
                                palette = palette,
                                onOpen = { openEditorFor(note) },
                                onTogglePin = { onTogglePin(note.id) },
                                onSpeak = { onSpeakText("${note.title}. ${note.body}") },
                                onDelete = { onDeleteNote(note.id) }
                            )
                        }
                    }
                }
                if (regularNotes.isNotEmpty()) {
                    AppleSectionHeader("Notes", palette = palette)
                    AppleGroupedCard(palette = palette) {
                        regularNotes.forEachIndexed { idx, note ->
                            if (idx > 0) AppleInsetDivider(palette = palette, startPadding = 16.dp)
                            AppleNoteListRow(
                                note = note,
                                dateLabel = dateFmt.format(Date(note.updatedAtMs)),
                                accent = yellowAccent,
                                palette = palette,
                                onOpen = { openEditorFor(note) },
                                onTogglePin = { onTogglePin(note.id) },
                                onSpeak = { onSpeakText("${note.title}. ${note.body}") },
                                onDelete = { onDeleteNote(note.id) }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun AppleNoteListRow(
    note: AppleNoteItem,
    dateLabel: String,
    accent: Color,
    palette: com.jarvislite.app.ui.theme.ApplePalette,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onSpeak: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (note.pinned) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                }
                Text(
                    text = note.title,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "$dateLabel  ·  ${note.previewLine()}",
                fontSize = 12.5.sp,
                color = palette.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = note.folder.label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSpeak, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Speak", tint = palette.labelSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onTogglePin, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Rounded.PushPin,
                    contentDescription = "Pin",
                    tint = if (note.pinned) accent else palette.labelTertiary,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = AppleColors.Red.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
            }
        }
    }
}
