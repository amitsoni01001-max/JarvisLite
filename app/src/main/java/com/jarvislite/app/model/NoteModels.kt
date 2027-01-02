package com.jarvislite.app.model

import java.util.Locale

enum class NoteFolder(
    val id: String,
    val label: String,
    val labelHi: String
) {
    PERSONAL("personal", "Personal", "निजी"),
    WORK("work", "Work", "काम"),
    IDEAS("ideas", "Ideas", "आइडिया"),
    VOICE("voice", "Voice", "आवाज़"),
    SCANS("scans", "Scans", "स्कैन");

    companion object {
        fun fromId(raw: String?): NoteFolder {
            val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: PERSONAL
        }
    }
}

data class AppleNoteItem(
    val id: String,
    val title: String,
    val body: String,
    val folder: NoteFolder = NoteFolder.PERSONAL,
    val pinned: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun sanitized(): AppleNoteItem {
        val cleanBody = body.replace("\r\n", "\n").trimEnd().take(MAX_BODY_CHARS)
        val rawTitle = title.replace(Regex("[\\r\\n\\t]+"), " ").replace(Regex("\\s+"), " ").trim().take(MAX_TITLE_CHARS)
        val derivedTitle = if (rawTitle.isNotEmpty()) {
            rawTitle
        } else {
            cleanBody.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(48).orEmpty().ifBlank { "Untitled Note" }
        }
        return copy(
            id = id.trim().ifBlank { "note_${System.currentTimeMillis()}" },
            title = derivedTitle,
            body = cleanBody
        )
    }

    fun wordCount(): Int {
        val combined = "$title $body".trim()
        if (combined.isEmpty()) return 0
        return combined.split(Regex("\\s+")).count { it.isNotBlank() }
    }

    fun previewLine(): String {
        val firstBodyLine = body.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        return if (firstBodyLine.equals(title, ignoreCase = true)) {
            body.lineSequence().drop(1).map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
                .ifBlank { "No additional text" }
        } else {
            firstBodyLine.ifBlank { "No additional text" }
        }
    }

    companion object {
        const val MAX_TITLE_CHARS = 90
        const val MAX_BODY_CHARS = 12_000
    }
}

enum class NoteVoiceIntentKind {
    ADD,
    APPEND,
    READ_ALL,
    QUERY,
    OPEN_PAGE,
    DELETE_MATCH,
    DELETE_LAST,
    CLEAR_ALL
}

data class ParsedNoteVoiceCommand(
    val kind: NoteVoiceIntentKind,
    val titleHint: String = "",
    val content: String = "",
    val query: String = ""
) {
    fun toWireTarget(): String {
        return when (kind) {
            NoteVoiceIntentKind.ADD -> if (titleHint.isNotBlank()) "add:$titleHint: $content" else "add:$content"
            NoteVoiceIntentKind.APPEND -> "append:$titleHint|$content"
            NoteVoiceIntentKind.READ_ALL -> "read"
            NoteVoiceIntentKind.QUERY -> "query:$query"
            NoteVoiceIntentKind.OPEN_PAGE -> "open"
            NoteVoiceIntentKind.DELETE_MATCH -> "delete:$query"
            NoteVoiceIntentKind.DELETE_LAST -> "delete:last"
            NoteVoiceIntentKind.CLEAR_ALL -> "clear"
        }
    }
}

/**
 * Pure-Kotlin Apple Notes voice intent parser, matcher, and Gemini context formatter.
 */
object NoteVoiceHelper {

    const val MAX_NOTES = 120

    fun parseVoiceCommand(raw: String): ParsedNoteVoiceCommand? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.US).replace(Regex("\\s+"), " ").trim()

        // 1. Structured targets (from Gemini or LocalCommandParser)
        when {
            lower == "open" -> return ParsedNoteVoiceCommand(NoteVoiceIntentKind.OPEN_PAGE)
            lower == "clear" -> return ParsedNoteVoiceCommand(NoteVoiceIntentKind.CLEAR_ALL)
            lower == "read" || lower == "list" || lower == "show" -> return ParsedNoteVoiceCommand(NoteVoiceIntentKind.READ_ALL)
            lower == "delete:last" -> return ParsedNoteVoiceCommand(NoteVoiceIntentKind.DELETE_LAST)
            lower.startsWith("delete:") -> {
                val q = trimmed.substringAfter(':').trim()
                return if (q.equals("all", true)) ParsedNoteVoiceCommand(NoteVoiceIntentKind.CLEAR_ALL)
                else if (q.equals("last", true)) ParsedNoteVoiceCommand(NoteVoiceIntentKind.DELETE_LAST)
                else if (q.isNotEmpty()) ParsedNoteVoiceCommand(NoteVoiceIntentKind.DELETE_MATCH, query = q)
                else null
            }
            lower.startsWith("query:") -> {
                val q = trimmed.substringAfter(':').trim()
                return if (q.isNotEmpty()) ParsedNoteVoiceCommand(NoteVoiceIntentKind.QUERY, query = q)
                else ParsedNoteVoiceCommand(NoteVoiceIntentKind.READ_ALL)
            }
            lower.startsWith("append:") -> {
                val payload = trimmed.substringAfter(':')
                val title = payload.substringBefore('|').trim()
                val text = payload.substringAfter('|', "").trim()
                if (title.isNotEmpty() && text.isNotEmpty()) {
                    return ParsedNoteVoiceCommand(NoteVoiceIntentKind.APPEND, titleHint = title, content = text)
                }
            }
            lower.startsWith("add:") -> {
                val content = trimmed.substringAfter(':').trim()
                if (content.isNotEmpty()) {
                    return ParsedNoteVoiceCommand(NoteVoiceIntentKind.ADD, content = content)
                }
            }
        }

        // 2. Clear all notes
        if (containsAny(lower, "clear notes", "delete all notes", "sab notes delete", "sab notes hata", "saare notes delete", "notes clear", "notes delete all", "सभी नोट्स हटाओ", "नोट्स क्लियर", "सभी नोट्स डिलीट")) {
            return ParsedNoteVoiceCommand(NoteVoiceIntentKind.CLEAR_ALL)
        }

        // 3. Delete last note
        if (containsAny(lower, "last note delete", "last note hata", "aakhiri note hata", "aakhiri note delete", "delete last note", "आखिरी नोट हटाओ")) {
            return ParsedNoteVoiceCommand(NoteVoiceIntentKind.DELETE_LAST)
        }

        // 4. Delete specific note ("grocery note delete karo", "delete shopping note")
        val hiDel = Regex("^(.+?)\\s+(?:wala\\s+)?(?:note|notes|नोट)\\s+(?:delete|hata|hatao|remove|mitao|डिलीट|हटाओ|हटा\\s*दो).*$", RegexOption.IGNORE_CASE).find(trimmed)
        if (hiDel != null) {
            val q = cleanNoteQuery(hiDel.groupValues[1])
            if (q.isNotEmpty()) return ParsedNoteVoiceCommand(NoteVoiceIntentKind.DELETE_MATCH, query = q)
        }
        val enDel = Regex("^(?:delete|remove)\\s+(?:my\\s+)?(?:the\\s+)?(.+?)\\s+note$", RegexOption.IGNORE_CASE).find(trimmed)
        if (enDel != null) {
            val q = cleanNoteQuery(enDel.groupValues[1])
            if (q.isNotEmpty()) return ParsedNoteVoiceCommand(NoteVoiceIntentKind.DELETE_MATCH, query = q)
        }

        // 5. Open Notes page
        if (containsAny(lower, "notes page kholo", "apple notes kholo", "notes kholo", "open notes", "open apple notes", "note page kholo", "notes app kholo", "नोट्स खोलो", "नोट्स पेज खोलो")) {
            return ParsedNoteVoiceCommand(NoteVoiceIntentKind.OPEN_PAGE)
        }

        // 6. Query specific topic inside notes ("grocery note mein kya likha hai", "what is in my meeting note")
        val hiTopicQ = Regex("^(?:mere\\s+|my\\s+)?(.+?)\\s+(?:wale\\s+|wala\\s+)?(?:note|notes|नोट)\\s+(?:mein|me|main|में)\\s+(?:kya\\s+likha|kya\\s+hai|क्या\\s+लिखा|क्या\\s+है)", RegexOption.IGNORE_CASE).find(trimmed)
        if (hiTopicQ != null) {
            val q = cleanNoteQuery(hiTopicQ.groupValues[1])
            if (q.isNotEmpty()) return ParsedNoteVoiceCommand(NoteVoiceIntentKind.QUERY, query = q)
            return ParsedNoteVoiceCommand(NoteVoiceIntentKind.READ_ALL)
        }
        val enTopicQ = Regex("^what(?:'s|\\s+is|\\s+did\\s+i\\s+write)\\s+(?:in\\s+)?(?:my\\s+)?(.+?)\\s+notes?\\??$", RegexOption.IGNORE_CASE).find(trimmed)
        if (enTopicQ != null) {
            val q = cleanNoteQuery(enTopicQ.groupValues[1])
            if (q.isNotEmpty()) return ParsedNoteVoiceCommand(NoteVoiceIntentKind.QUERY, query = q)
        }

        // 7. Read / ask all notes
        if (containsAny(
                lower,
                "read notes", "show notes", "my notes", "mere notes", "notes dikhao", "notes sunao", "notes padho",
                "notes mein kya likha", "notes me kya likha", "note mein kya likha", "note me kya likha",
                "what did i write in my notes", "what's in my notes", "what is in my notes", "read my notes",
                "मेरे नोट्स", "नोट्स दिखाओ", "नोट्स में क्या लिखा", "नोट में क्या लिखा", "नोट्स पढ़ो", "नोट्स सुनाओ"
            )
        ) {
            return ParsedNoteVoiceCommand(NoteVoiceIntentKind.READ_ALL)
        }

        // 8. Append to named note ("<title> note mein <content> add karo/likho", "add <content> to <title> note")
        val hiAppend = Regex("^(.+?)\\s+(?:note|notes|नोट)\\s+(?:mein|me|main|में)\\s+(.+?)\\s+(?:add|jod|jodo|likh|likho|लिखो|जोड़ो)(?:\\s+(?:karo|kar\\s+do|do))?$", RegexOption.IGNORE_CASE).find(trimmed)
        if (hiAppend != null) {
            val title = cleanNoteQuery(hiAppend.groupValues[1])
            val content = hiAppend.groupValues[2].trim()
            if (title.isNotEmpty() && content.isNotEmpty() && !lower.contains("kya likha") && !lower.contains("क्या लिखा")) {
                return ParsedNoteVoiceCommand(NoteVoiceIntentKind.APPEND, titleHint = title, content = content)
            }
        }
        val enAppend = Regex("^add\\s+(.+?)\\s+to\\s+(?:my\\s+)?(.+?)\\s+notes?$", RegexOption.IGNORE_CASE).find(trimmed)
        if (enAppend != null) {
            val content = enAppend.groupValues[1].trim()
            val title = cleanNoteQuery(enAppend.groupValues[2])
            if (title.isNotEmpty() && content.isNotEmpty()) {
                return ParsedNoteVoiceCommand(NoteVoiceIntentKind.APPEND, titleHint = title, content = content)
            }
        }

        // 9. Create new titled or untitled note
        val titledNew = Regex("^(?:naya\\s+note\\s+banao|new\\s+note|note\\s+banao|create\\s+note)\\s*:?\\s+([^:]+):\\s*(.+)$", RegexOption.IGNORE_CASE).find(trimmed)
        if (titledNew != null) {
            val title = titledNew.groupValues[1].trim()
            val content = titledNew.groupValues[2].trim()
            if (title.isNotEmpty() && content.isNotEmpty()) {
                return ParsedNoteVoiceCommand(NoteVoiceIntentKind.ADD, titleHint = title, content = content)
            }
        }

        val addPatterns = listOf(
            Regex("^(?:save|add|take|write|make)\\s+(?:a\\s+)?note\\s*(?:that|:)?\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(?:note\\s+likho|note\\s+karo|note\\s+save\\s+karo|notes?\\s+(?:mein|me|में)\\s+likho|notes?\\s+(?:mein|me|में)\\s+save\\s+karo|नोट\\s+लिखो|नोट\\s+करो)\\s*:?\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^remember\\s+(?:that\\s+)?(.+)$", RegexOption.IGNORE_CASE)
        )
        for (regex in addPatterns) {
            val match = regex.find(trimmed)
            if (match != null) {
                val content = match.groupValues[1].trim()
                if (content.isNotEmpty()) {
                    return ParsedNoteVoiceCommand(NoteVoiceIntentKind.ADD, content = content)
                }
            }
        }
        return null
    }

    fun findMatchingNotes(notes: List<AppleNoteItem>, query: String): List<AppleNoteItem> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return notes
        val tokens = q.split(Regex("\\s+")).filter { it.length >= 2 }
        return notes.filter { note ->
            val hay = "${note.title} ${note.body} ${note.folder.label} ${note.folder.labelHi}".lowercase(Locale.US)
            hay.contains(q) || (tokens.isNotEmpty() && tokens.all { hay.contains(it) })
        }
    }

    fun formatNotesForPrompt(notes: List<AppleNoteItem>, maxNotes: Int = 15): String {
        if (notes.isEmpty()) return ""
        return buildString {
            append("[SAVED APPLE NOTES (${notes.size}):\n")
            notes.take(maxNotes).forEachIndexed { idx, n ->
                val bodyPreview = n.body.replace("\n", " ").trim().take(200)
                val pinMark = if (n.pinned) "📌 " else ""
                append("${idx + 1}. $pinMark[${n.folder.label}] ${n.title}: $bodyPreview\n")
            }
            append("Answer questions about the user's notes accurately from this list. Use quick_note actions to add/append/query/delete/open.]")
        }
    }

    fun buildSpokenNotesSummary(notes: List<AppleNoteItem>, query: String, isHindi: Boolean): String {
        val matches = if (query.isBlank()) notes else findMatchingNotes(notes, query)
        if (notes.isEmpty()) {
            return if (isHindi) "जी सर, अभी आपके नोट्स में कुछ भी सेव नहीं है।" else "You don't have any saved notes yet, Sir."
        }
        if (matches.isEmpty()) {
            return if (isHindi) "माफ़ कीजिए सर, '$query' नाम का कोई नोट नहीं मिला।" else "I couldn't find any note matching '$query', Sir."
        }
        return if (matches.size == 1) {
            val n = matches.first()
            val snippet = n.body.replace("\n", ", ").trim().take(220).ifBlank { n.title }
            if (isHindi) "जी सर, '${n.title}' नोट में लिखा है: $snippet।" else "Your note '${n.title}' says: $snippet, Sir."
        } else {
            val top = matches.take(4).joinToString(", ") { n ->
                val snip = n.previewLine().take(60)
                if (snip != "No additional text") "${n.title} ($snip)" else n.title
            }
            if (isHindi) "जी सर, आपके ${matches.size} नोट्स हैं: $top।" else "You have ${matches.size} matching notes, Sir: $top."
        }
    }

    private fun cleanNoteQuery(raw: String): String {
        return raw.replace(Regex("\\b(mere|my|the|is|ye|yeh|note|notes|wala|wale|ka|ke|ki|a|an|please|jarvis)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun containsAny(text: String, vararg tokens: String): Boolean = tokens.any { text.contains(it) }
}
