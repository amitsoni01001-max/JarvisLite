package com.jarvislite.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.jarvislite.app.ai.CommandPatternLearner
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.ai.JarvisOperatingManual
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AllowedPasscodeUser
import com.jarvislite.app.model.CustomInstructionItem
import com.jarvislite.app.model.LearnedCommandPattern
import com.jarvislite.app.model.LinkedAppItem
import com.jarvislite.app.model.LinkedAppMatcher
import com.jarvislite.app.model.OrbCustomButton
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.model.VoiceProfile
import com.jarvislite.app.security.AppLockManager
import com.jarvislite.app.voice.VoiceprintEngine
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore

/**
 * Manages persisted user settings using EncryptedSharedPreferences backed by Android Keystore.
 * Falls back cleanly to MODE_PRIVATE SharedPreferences if Keystore initialization or any
 * subsequent encrypted read/write fails.
 *
 * No API key is ever hardcoded in source code.
 */
class SecurePrefsManager(context: Context) {

    private val appContext = context.applicationContext
    @Volatile
    private var prefs: SharedPreferences
    // Non-encrypted private mirror strictly for non-secret user customizations
    // (custom instructions, linked personal apps, Orb HUD layout, reminders, notes) so an OEM
    // Android Keystore reset can NEVER wipe them. Secrets stay encrypted-only.
    private val durablePrefs: SharedPreferences =
        appContext.getSharedPreferences(DURABLE_USER_PREFS_NAME, Context.MODE_PRIVATE)
    @Volatile
    var isEncrypted: Boolean = true
        private set
    @Volatile
    var storageModeLabel: String = "EncryptedSharedPreferences (AES-256)"
        private set

    @Volatile private var cachedApiKey: String? = null
    @Volatile private var cachedModelName: String? = null
    @Volatile private var cachedVoiceCaptureMode: String? = null
    @Volatile private var cachedHandsFreeMode: Boolean? = null
    @Volatile private var cachedScreenCastEnabled: Boolean? = null
    @Volatile private var cachedConfirmAllActions: Boolean? = null

    init {
        prefs = initPreferences()
        // One-time v5.0 migration: reset confirm-all strict mode so safe apps no longer prompt repeatedly.
        if (!safeGetBoolean(KEY_V5_SMART_CONFIRM_MIGRATED, false)) {
            safePutBoolean(KEY_CONFIRM_ALL_ACTIONS, false)
            cachedConfirmAllActions = false
            safePutBoolean(KEY_V5_SMART_CONFIRM_MIGRATED, true)
        }
        // One-time v7.0 migration: switch upgrading users to the new Gold-Cyan J.A.R.V.I.S. HUD theme.
        if (!safeGetBoolean(KEY_V7_HUD_THEME_MIGRATED, false)) {
            safePutBoolean(KEY_STARK_HUD_THEME, true)
            safePutBoolean(KEY_V7_HUD_THEME_MIGRATED, true)
        }
    }

    private fun initPreferences(): SharedPreferences {
        try {
            return createEncryptedPrefs()
        } catch (_: Throwable) {
            clearEncryptedPrefsAndKeystoreAlias()
        }

        return try {
            createEncryptedPrefs()
        } catch (t: Throwable) {
            switchToFallback(t)
        }
    }

    private fun switchToFallback(cause: Throwable): SharedPreferences {
        isEncrypted = false
        cachedApiKey = null
        cachedModelName = null
        cachedVoiceCaptureMode = null
        cachedHandsFreeMode = null
        cachedScreenCastEnabled = null
        cachedConfirmAllActions = null
        storageModeLabel = "Private SharedPreferences (Keystore fallback: ${cause.javaClass.simpleName})"
        return appContext.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE).also {
            prefs = it
        }
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            ENCRYPTED_PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun clearEncryptedPrefsAndKeystoreAlias() {
        runCatching {
            appContext.deleteSharedPreferences(ENCRYPTED_PREFS_NAME)
        }
        runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore")
            ks.load(null)
            ks.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
        }
    }

    private fun safeGetString(key: String, defaultValue: String = ""): String {
        return try {
            prefs.getString(key, defaultValue).orEmpty()
        } catch (t: Throwable) {
            val fb = switchToFallback(t)
            runCatching { fb.getString(key, defaultValue).orEmpty() }.getOrDefault(defaultValue)
        }
    }

    private fun safeGetBoolean(key: String, defaultValue: Boolean): Boolean {
        return try {
            prefs.getBoolean(key, defaultValue)
        } catch (t: Throwable) {
            val fb = switchToFallback(t)
            runCatching { fb.getBoolean(key, defaultValue) }.getOrDefault(defaultValue)
        }
    }

    private fun safeGetFloat(key: String, defaultValue: Float): Float {
        return try {
            prefs.getFloat(key, defaultValue)
        } catch (t: Throwable) {
            val fb = switchToFallback(t)
            runCatching { fb.getFloat(key, defaultValue) }.getOrDefault(defaultValue)
        }
    }

    private fun safeContains(key: String): Boolean {
        return try {
            prefs.contains(key)
        } catch (t: Throwable) {
            val fb = switchToFallback(t)
            runCatching { fb.contains(key) }.getOrDefault(false)
        }
    }

    private fun safePutString(key: String, value: String) {
        try {
            prefs.edit().putString(key, value).apply()
        } catch (t: Throwable) {
            val fb = switchToFallback(t)
            runCatching { fb.edit().putString(key, value).apply() }
        }
    }

    private fun safePutBoolean(key: String, value: Boolean) {
        try {
            prefs.edit().putBoolean(key, value).apply()
        } catch (t: Throwable) {
            val fb = switchToFallback(t)
            runCatching { fb.edit().putBoolean(key, value).apply() }
        }
    }

    private fun safePutFloat(key: String, value: Float) {
        try {
            prefs.edit().putFloat(key, value).apply()
        } catch (t: Throwable) {
            val fb = switchToFallback(t)
            runCatching { fb.edit().putFloat(key, value).apply() }
        }
    }

    private fun safeRemove(key: String) {
        try {
            prefs.edit().remove(key).apply()
        } catch (t: Throwable) {
            val fb = switchToFallback(t)
            runCatching { fb.edit().remove(key).apply() }
        }
    }

    fun getApiKey(): String = cachedApiKey ?: safeGetString(KEY_GEMINI_API_KEY, "").trim().also {
        cachedApiKey = it
    }

    fun setApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        cachedApiKey = cleaned
        safePutString(KEY_GEMINI_API_KEY, cleaned)
    }

    fun clearApiKey() {
        cachedApiKey = ""
        safeRemove(KEY_GEMINI_API_KEY)
    }

    fun getModelName(): String {
        cachedModelName?.let { return it }
        val saved = safeGetString(KEY_GEMINI_MODEL, DEFAULT_MODEL).trim()
        val migrated = migrateRetiredModel(saved)
        if (!safeGetBoolean(KEY_V98_HELIUM_MODEL_MIGRATED, false)) {
            safePutBoolean(KEY_V98_HELIUM_MODEL_MIGRATED, true)
            if (saved.isEmpty() || saved.equals("gemini-3.5-flash-lite", ignoreCase = true)) {
                safePutString(KEY_GEMINI_MODEL, DEFAULT_MODEL)
                cachedModelName = DEFAULT_MODEL
                return DEFAULT_MODEL
            }
        }
        if (migrated != saved) {
            safePutString(KEY_GEMINI_MODEL, migrated)
        }
        cachedModelName = migrated
        return migrated
    }

    fun setModelName(modelName: String) {
        val cleaned = modelName.trim().removePrefix("models/").ifEmpty { DEFAULT_MODEL }
        cachedModelName = cleaned
        safePutString(KEY_GEMINI_MODEL, cleaned)
        safePutBoolean(KEY_V98_HELIUM_MODEL_MIGRATED, true)
    }

    fun getSpeechLocale(): String {
        val saved = safeGetString(KEY_SPEECH_LOCALE, DEFAULT_SPEECH_LOCALE).trim()
        return saved.ifEmpty { DEFAULT_SPEECH_LOCALE }
    }

    fun setSpeechLocale(localeTag: String) {
        safePutString(KEY_SPEECH_LOCALE, localeTag.trim())
    }

    fun isConfirmAllActionsEnabled(): Boolean = cachedConfirmAllActions
        ?: safeGetBoolean(KEY_CONFIRM_ALL_ACTIONS, false).also { cachedConfirmAllActions = it }

    fun setConfirmAllActionsEnabled(enabled: Boolean) {
        cachedConfirmAllActions = enabled
        safePutBoolean(KEY_CONFIRM_ALL_ACTIONS, enabled)
    }

    fun isFastLocalModeEnabled(): Boolean = safeGetBoolean(KEY_FAST_LOCAL_MODE, true)

    fun setFastLocalModeEnabled(enabled: Boolean) {
        safePutBoolean(KEY_FAST_LOCAL_MODE, enabled)
    }

    fun isHandsFreeModeEnabled(): Boolean = cachedHandsFreeMode
        ?: safeGetBoolean(KEY_HANDS_FREE_MODE, false).also { cachedHandsFreeMode = it }

    fun setHandsFreeModeEnabled(enabled: Boolean) {
        cachedHandsFreeMode = enabled
        safePutBoolean(KEY_HANDS_FREE_MODE, enabled)
    }

    fun isMuted(): Boolean = safeGetBoolean(KEY_TTS_MUTED, false)

    fun setMuted(muted: Boolean) {
        safePutBoolean(KEY_TTS_MUTED, muted)
    }

    fun getPreferredTtsVoice(isHindi: Boolean): String {
        val key = if (isHindi) KEY_TTS_VOICE_HI else KEY_TTS_VOICE_EN
        return safeGetString(key, "").trim()
    }

    fun setPreferredTtsVoice(isHindi: Boolean, voiceName: String) {
        val key = if (isHindi) KEY_TTS_VOICE_HI else KEY_TTS_VOICE_EN
        safePutString(key, voiceName.trim())
    }

    fun getVoiceCaptureMode(): String = cachedVoiceCaptureMode
        ?: safeGetString(KEY_VOICE_CAPTURE_MODE, DEFAULT_VOICE_MODE).trim().ifEmpty { DEFAULT_VOICE_MODE }.also {
            cachedVoiceCaptureMode = it
        }

    fun setVoiceCaptureMode(modeId: String) {
        val cleaned = modeId.trim()
        cachedVoiceCaptureMode = cleaned.ifEmpty { DEFAULT_VOICE_MODE }
        safePutString(KEY_VOICE_CAPTURE_MODE, cleaned)
    }

    fun getOverlayYRatio(): Float {
        return safeGetFloat(KEY_OVERLAY_Y_RATIO, 0.32f).coerceIn(0.08f, 0.85f)
    }

    fun setOverlayYRatio(ratio: Float) {
        safePutFloat(KEY_OVERLAY_Y_RATIO, ratio.coerceIn(0.08f, 0.85f))
    }

    fun isOverlayDockedRight(): Boolean = safeGetBoolean(KEY_OVERLAY_DOCKED_RIGHT, true)

    fun setOverlayDockedRight(right: Boolean) {
        safePutBoolean(KEY_OVERLAY_DOCKED_RIGHT, right)
    }

    fun isStarkHudThemeEnabled(): Boolean = safeGetBoolean(KEY_STARK_HUD_THEME, true)

    fun setStarkHudThemeEnabled(enabled: Boolean) {
        safePutBoolean(KEY_STARK_HUD_THEME, enabled)
    }

    fun getSavedNotes(): List<String> {
        val apple = getAppleNotes()
        if (apple.isNotEmpty()) {
            return apple.map { n ->
                if (n.title.isNotBlank() && n.body.isNotBlank() && !n.body.startsWith(n.title)) {
                    "${n.title}: ${n.body}"
                } else {
                    n.body.ifBlank { n.title }
                }
            }
        }
        val raw = safeGetString(KEY_SAVED_NOTES, "")
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optString(i, "").trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addNote(note: String): List<String> {
        val clean = note.trim()
        if (clean.isEmpty()) return getSavedNotes()
        val now = System.currentTimeMillis()
        val firstLine = clean.lineSequence().firstOrNull()?.trim().orEmpty().take(48)
        val item = com.jarvislite.app.model.AppleNoteItem(
            id = "note_${now}_${(100..999).random()}",
            title = if (firstLine.isNotBlank()) firstLine else "Voice Note",
            body = clean,
            folder = com.jarvislite.app.model.NoteFolder.VOICE,
            createdAtMs = now,
            updatedAtMs = now
        )
        val existing = getAppleNotes()
        saveAppleNotes(listOf(item) + existing)
        val updated = (readLegacyNotesOnly() + clean).takeLast(MAX_SAVED_NOTES)
        val jsonArray = JSONArray()
        updated.forEach { jsonArray.put(it) }
        safePutString(KEY_SAVED_NOTES, jsonArray.toString())
        return getSavedNotes()
    }

    private fun readLegacyNotesOnly(): List<String> {
        val raw = safeGetString(KEY_SAVED_NOTES, "")
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optString(i, "").trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearNotes() {
        safeRemove(KEY_SAVED_NOTES)
        writeDurableString(KEY_APPLE_NOTES_JSON, "[]")
    }

    @Synchronized
    fun getAppleNotes(): List<com.jarvislite.app.model.AppleNoteItem> {
        val raw = readDurableString(KEY_APPLE_NOTES_JSON)
        if (raw.isBlank()) {
            // Auto-migrate legacy quick notes into Apple Notes format once.
            val legacy = readLegacyNotesOnly()
            if (legacy.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val migrated = legacy.mapIndexed { idx, text ->
                    com.jarvislite.app.model.AppleNoteItem(
                        id = "legacy_${idx}_$now",
                        title = text.lineSequence().firstOrNull()?.trim().orEmpty().take(48).ifBlank { "Voice Note" },
                        body = text,
                        folder = com.jarvislite.app.model.NoteFolder.VOICE,
                        createdAtMs = now - (legacy.size - idx) * 1000L,
                        updatedAtMs = now - (legacy.size - idx) * 1000L
                    )
                }.reversed()
                saveAppleNotes(migrated)
                return migrated
            }
            return emptyList()
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isEmpty()) continue
                    add(
                        com.jarvislite.app.model.AppleNoteItem(
                            id = id,
                            title = obj.optString("title"),
                            body = obj.optString("body"),
                            folder = com.jarvislite.app.model.NoteFolder.fromId(obj.optString("folder")),
                            pinned = obj.optBoolean("pinned", false),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            updatedAtMs = obj.optLong("updatedAtMs", 0L)
                        ).sanitized()
                    )
                }
            }.sortedWith(
                compareByDescending<com.jarvislite.app.model.AppleNoteItem> { it.pinned }
                    .thenByDescending { it.updatedAtMs }
            ).take(com.jarvislite.app.model.NoteVoiceHelper.MAX_NOTES)
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveAppleNotes(notes: List<com.jarvislite.app.model.AppleNoteItem>): List<com.jarvislite.app.model.AppleNoteItem> {
        val clean = notes
            .map { it.sanitized() }
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<com.jarvislite.app.model.AppleNoteItem> { it.pinned }
                    .thenByDescending { it.updatedAtMs }
            )
            .take(com.jarvislite.app.model.NoteVoiceHelper.MAX_NOTES)
        val arr = JSONArray()
        clean.forEach { n ->
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("title", n.title)
                    .put("body", n.body)
                    .put("folder", n.folder.id)
                    .put("pinned", n.pinned)
                    .put("createdAtMs", n.createdAtMs)
                    .put("updatedAtMs", n.updatedAtMs)
            )
        }
        writeDurableString(KEY_APPLE_NOTES_JSON, arr.toString())
        return clean
    }

    fun isScreenCastEnabled(): Boolean = cachedScreenCastEnabled
        ?: safeGetBoolean(KEY_SCREEN_CAST_ENABLED, false).also { cachedScreenCastEnabled = it }

    fun setScreenCastEnabled(enabled: Boolean) {
        cachedScreenCastEnabled = enabled
        safePutBoolean(KEY_SCREEN_CAST_ENABLED, enabled)
    }

    @Synchronized
    private fun readDurableString(key: String): String {
        val primary = safeGetString(key, "")
        if (primary.isNotBlank()) {
            if (durablePrefs.getString(key, "").isNullOrBlank()) {
                runCatching { durablePrefs.edit().putString(key, primary).apply() }
            }
            return primary
        }
        val backup = runCatching { durablePrefs.getString(key, "").orEmpty() }.getOrDefault("")
        if (backup.isNotBlank()) {
            // Auto-heal encrypted store asynchronously after an OEM Keystore reset.
            safePutString(key, backup)
        }
        return backup
    }

    @Synchronized
    private fun writeDurableString(key: String, value: String) {
        safePutString(key, value)
        runCatching { durablePrefs.edit().putString(key, value).apply() }
    }

    @Synchronized
    private fun readDurableBoolean(key: String, defaultValue: Boolean): Boolean {
        return when {
            safeContains(key) -> {
                val primary = safeGetBoolean(key, defaultValue)
                if (!durablePrefs.contains(key)) {
                    runCatching { durablePrefs.edit().putBoolean(key, primary).apply() }
                }
                primary
            }
            runCatching { durablePrefs.contains(key) }.getOrDefault(false) -> {
                val backup = runCatching { durablePrefs.getBoolean(key, defaultValue) }.getOrDefault(defaultValue)
                safePutBoolean(key, backup)
                backup
            }
            else -> defaultValue
        }
    }

    @Synchronized
    private fun writeDurableBoolean(key: String, value: Boolean) {
        safePutBoolean(key, value)
        runCatching { durablePrefs.edit().putBoolean(key, value).apply() }
    }

    fun isCustomInstructionsEnabled(): Boolean =
        readDurableBoolean(KEY_CUSTOM_INSTRUCTIONS_ENABLED, true)

    fun setCustomInstructionsEnabled(enabled: Boolean) {
        writeDurableBoolean(KEY_CUSTOM_INSTRUCTIONS_ENABLED, enabled)
    }

    @Synchronized
    fun getCustomInstructions(): List<CustomInstructionItem> {
        val raw = readDurableString(KEY_CUSTOM_INSTRUCTIONS)
        val parsed = if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching {
                val arr = JSONArray(raw)
                val list = mutableListOf<CustomInstructionItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val text = CustomInstructionFormatter.sanitizeRuleText(obj.optString("text"))
                    val enabled = obj.optBoolean("enabled", true)
                    val locked = obj.optBoolean("locked", false) || CustomInstructionFormatter.isLockedId(id)
                    val category = com.jarvislite.app.model.InstructionCategory.fromId(obj.optString("category"))
                    val triggerPhrase = obj.optString("triggerPhrase").trim().take(120)
                    val actionDirective = obj.optString("actionDirective").trim().take(180)
                    val priority = obj.optInt("priority", 1).coerceIn(1, 5)
                    val hitCount = obj.optInt("hitCount", 0).coerceAtLeast(0)
                    val lastTriggeredAtMs = obj.optLong("lastTriggeredAtMs", 0L).coerceAtLeast(0L)
                    if (id.isNotEmpty() && text.isNotEmpty()) {
                        list.add(
                            CustomInstructionItem(
                                id = id,
                                text = text,
                                enabled = enabled,
                                locked = locked,
                                category = category,
                                triggerPhrase = triggerPhrase,
                                actionDirective = actionDirective,
                                priority = priority,
                                hitCount = hitCount,
                                lastTriggeredAtMs = lastTriggeredAtMs
                            )
                        )
                    }
                }
                list
            }.getOrDefault(emptyList())
        }
        return CustomInstructionFormatter.ensureLockedRules(parsed)
    }

    @Synchronized
    fun saveCustomInstructions(items: List<CustomInstructionItem>): List<CustomInstructionItem> {
        val normalized = CustomInstructionFormatter.ensureLockedRules(items)
        val arr = JSONArray()
        normalized.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("text", item.text)
                    .put("enabled", if (item.locked) true else item.enabled)
                    .put("locked", item.locked)
                    .put("category", item.category.id)
                    .put("triggerPhrase", item.triggerPhrase)
                    .put("actionDirective", item.actionDirective)
                    .put("priority", item.priority.coerceIn(1, 5))
                    .put("hitCount", item.hitCount.coerceAtLeast(0))
                    .put("lastTriggeredAtMs", item.lastTriggeredAtMs.coerceAtLeast(0L))
            )
        }
        writeDurableString(KEY_CUSTOM_INSTRUCTIONS, arr.toString())
        return normalized
    }

    @Synchronized
    fun addCustomInstruction(text: String): List<CustomInstructionItem> {
        return addAdvancedCustomInstruction(text = text)
    }

    @Synchronized
    fun addAdvancedCustomInstruction(
        text: String,
        category: com.jarvislite.app.model.InstructionCategory = com.jarvislite.app.model.InstructionCategory.BEHAVIOR,
        triggerPhrase: String = "",
        actionDirective: String = "",
        priority: Int = 1
    ): List<CustomInstructionItem> {
        val cleanTrig = triggerPhrase.trim().take(120)
        val cleanDir = actionDirective.trim().take(180)
        val effectiveText = CustomInstructionFormatter.sanitizeRuleText(
            text.ifBlank {
                if (cleanTrig.isNotBlank() && cleanDir.isNotBlank()) "Jab $cleanTrig bolu to $cleanDir" else ""
            }
        )
        if (effectiveText.isEmpty()) return getCustomInstructions()
        val current = getCustomInstructions()
        if (current.any { it.text.equals(effectiveText, ignoreCase = true) }) {
            return current
        }
        val id = "rule_${System.currentTimeMillis()}"
        val draft = CustomInstructionItem(
            id = id,
            text = effectiveText,
            enabled = true,
            locked = false,
            category = category,
            triggerPhrase = cleanTrig,
            actionDirective = cleanDir,
            priority = priority.coerceIn(1, 5)
        )
        val compiled = com.jarvislite.app.ai.AdvancedInstructionEngine.compileRule(draft)
        val enriched = draft.copy(
            category = compiled.category,
            triggerPhrase = compiled.trigger.ifBlank { cleanTrig },
            actionDirective = compiled.directive.ifBlank { cleanDir }
        )
        return saveCustomInstructions(current + enriched)
    }

    @Synchronized
    fun updateCustomInstruction(id: String, newText: String): List<CustomInstructionItem> {
        return updateAdvancedCustomInstruction(id = id, newText = newText)
    }

    @Synchronized
    fun updateAdvancedCustomInstruction(
        id: String,
        newText: String,
        category: com.jarvislite.app.model.InstructionCategory? = null,
        triggerPhrase: String? = null,
        actionDirective: String? = null,
        priority: Int? = null
    ): List<CustomInstructionItem> {
        if (CustomInstructionFormatter.isLockedId(id)) return getCustomInstructions()
        val clean = CustomInstructionFormatter.sanitizeRuleText(newText)
        if (clean.isEmpty()) return getCustomInstructions()
        val updated = getCustomInstructions().map { item ->
            if (item.id == id && !item.locked) {
                val next = item.copy(
                    text = clean,
                    category = category ?: item.category,
                    triggerPhrase = triggerPhrase?.trim()?.take(120) ?: item.triggerPhrase,
                    actionDirective = actionDirective?.trim()?.take(180) ?: item.actionDirective,
                    priority = priority?.coerceIn(1, 5) ?: item.priority
                )
                val compiled = com.jarvislite.app.ai.AdvancedInstructionEngine.compileRule(next)
                next.copy(
                    category = compiled.category,
                    triggerPhrase = if (triggerPhrase != null) triggerPhrase.trim().take(120) else compiled.trigger,
                    actionDirective = if (actionDirective != null) actionDirective.trim().take(180) else compiled.directive
                )
            } else {
                item
            }
        }
        return saveCustomInstructions(updated)
    }

    @Synchronized
    fun incrementCustomInstructionHit(id: String): List<CustomInstructionItem> {
        if (id.isBlank()) return getCustomInstructions()
        val now = System.currentTimeMillis()
        val updated = getCustomInstructions().map { item ->
            if (item.id == id && !item.locked) {
                item.copy(hitCount = item.hitCount + 1, lastTriggeredAtMs = now)
            } else {
                item
            }
        }
        return saveCustomInstructions(updated)
    }

    @Synchronized
    fun toggleCustomInstruction(id: String): List<CustomInstructionItem> {
        if (CustomInstructionFormatter.isLockedId(id)) return getCustomInstructions()
        val updated = getCustomInstructions().map { item ->
            if (item.id == id && !item.locked) item.copy(enabled = !item.enabled) else item
        }
        return saveCustomInstructions(updated)
    }

    @Synchronized
    fun deleteCustomInstruction(id: String): List<CustomInstructionItem> {
        if (CustomInstructionFormatter.isLockedId(id)) return getCustomInstructions()
        val updated = getCustomInstructions().filterNot { it.id == id && !it.locked }
        return saveCustomInstructions(updated)
    }

    @Synchronized
    fun clearCustomInstructions(): List<CustomInstructionItem> {
        return saveCustomInstructions(CustomInstructionFormatter.LOCKED_BUILTIN_RULES)
    }

    // --- v10.0.6 Trained Multi-Screen Tap Macros (durable encrypted storage) ---
    @Synchronized
    fun getTrainedTapMacros(): List<com.jarvislite.app.model.TrainedTapMacro> {
        val raw = readDurableString(KEY_TRAINED_TAP_MACROS)
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val trigger = obj.optString("voiceTrigger").trim()
                    if (id.isEmpty() || trigger.isEmpty()) continue
                    val aliasesArr = obj.optJSONArray("aliases")
                    val aliases = buildList {
                        if (aliasesArr != null) {
                            for (a in 0 until aliasesArr.length()) {
                                val s = aliasesArr.optString(a).trim()
                                if (s.isNotEmpty()) add(s)
                            }
                        }
                    }
                    val stepsArr = obj.optJSONArray("steps")
                    val steps = buildList {
                        if (stepsArr != null) {
                            for (sIdx in 0 until stepsArr.length()) {
                                val so = stepsArr.optJSONObject(sIdx) ?: continue
                                add(
                                    com.jarvislite.app.model.TrainedTapStep(
                                        index = so.optInt("index", sIdx),
                                        packageName = so.optString("packageName"),
                                        appLabel = so.optString("appLabel"),
                                        nodeText = so.optString("nodeText"),
                                        contentDesc = so.optString("contentDesc"),
                                        viewIdResourceName = so.optString("viewIdResourceName"),
                                        xNorm = so.optInt("xNorm", 500).coerceIn(0, 1000),
                                        yNorm = so.optInt("yNorm", 500).coerceIn(0, 1000),
                                        actionKind = so.optString("actionKind", "tap"),
                                        inputText = so.optString("inputText"),
                                        delayAfterMs = so.optLong("delayAfterMs", 1400L).coerceIn(500L, 4500L)
                                    )
                                )
                            }
                        }
                    }
                    if (steps.isEmpty()) continue
                    add(
                        com.jarvislite.app.model.TrainedTapMacro(
                            id = id,
                            name = name.ifBlank { trigger },
                            voiceTrigger = trigger,
                            aliases = aliases,
                            startPackageName = obj.optString("startPackageName"),
                            startAppLabel = obj.optString("startAppLabel"),
                            steps = steps.take(com.jarvislite.app.model.TapTrainingMatcher.MAX_STEPS_PER_MACRO),
                            enabled = obj.optBoolean("enabled", true),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            useCount = obj.optInt("useCount", 0).coerceAtLeast(0)
                        )
                    )
                }
            }.take(com.jarvislite.app.model.TapTrainingMatcher.MAX_MACROS)
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveTrainedTapMacros(macros: List<com.jarvislite.app.model.TrainedTapMacro>): List<com.jarvislite.app.model.TrainedTapMacro> {
        val capped = macros
            .filter { it.id.isNotBlank() && it.voiceTrigger.isNotBlank() && it.steps.isNotEmpty() }
            .distinctBy { it.id }
            .take(com.jarvislite.app.model.TapTrainingMatcher.MAX_MACROS)
        val arr = JSONArray()
        capped.forEach { m ->
            val aliasesArr = JSONArray()
            m.aliases.forEach { aliasesArr.put(it) }
            val stepsArr = JSONArray()
            m.steps.take(com.jarvislite.app.model.TapTrainingMatcher.MAX_STEPS_PER_MACRO).forEachIndexed { idx, step ->
                stepsArr.put(
                    JSONObject()
                        .put("index", idx)
                        .put("packageName", step.packageName)
                        .put("appLabel", step.appLabel)
                        .put("nodeText", step.nodeText)
                        .put("contentDesc", step.contentDesc)
                        .put("viewIdResourceName", step.viewIdResourceName)
                        .put("xNorm", step.xNorm.coerceIn(0, 1000))
                        .put("yNorm", step.yNorm.coerceIn(0, 1000))
                        .put("actionKind", step.actionKind)
                        .put("inputText", step.inputText)
                        .put("delayAfterMs", step.delayAfterMs.coerceIn(500L, 4500L))
                )
            }
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("voiceTrigger", m.voiceTrigger)
                    .put("aliases", aliasesArr)
                    .put("startPackageName", m.startPackageName)
                    .put("startAppLabel", m.startAppLabel)
                    .put("steps", stepsArr)
                    .put("enabled", m.enabled)
                    .put("createdAtMs", m.createdAtMs)
                    .put("useCount", m.useCount.coerceAtLeast(0))
            )
        }
        writeDurableString(KEY_TRAINED_TAP_MACROS, arr.toString())
        return capped
    }

    @Synchronized
    fun upsertTrainedTapMacro(macro: com.jarvislite.app.model.TrainedTapMacro): List<com.jarvislite.app.model.TrainedTapMacro> {
        val current = getTrainedTapMacros().filterNot { it.id == macro.id }
        return saveTrainedTapMacros(listOf(macro) + current)
    }

    @Synchronized
    fun removeTrainedTapMacro(macroId: String): List<com.jarvislite.app.model.TrainedTapMacro> {
        return saveTrainedTapMacros(getTrainedTapMacros().filterNot { it.id == macroId })
    }

    @Synchronized
    fun incrementTrainedTapMacroUse(macroId: String): List<com.jarvislite.app.model.TrainedTapMacro> {
        val updated = getTrainedTapMacros().map { m ->
            if (m.id == macroId) m.copy(useCount = m.useCount + 1) else m
        }
        return saveTrainedTapMacros(updated)
    }

    // --- v9.7 Personal Linked Apps (non-secret durable mirror) ---
    @Synchronized
    fun getLinkedApps(): List<LinkedAppItem> {
        val raw = readDurableString(KEY_LINKED_APPS)
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pkg = obj.optString("packageName").trim()
                    val name = obj.optString("appName").trim()
                    if (!LinkedAppMatcher.isLinkablePackage(pkg, name, appContext.packageName)) continue
                    add(
                        LinkedAppItem(
                            packageName = pkg,
                            appName = name.ifBlank { pkg },
                            alias = LinkedAppMatcher.sanitizeAlias(obj.optString("alias")),
                            allowReadInfo = obj.optBoolean("allowReadInfo", true),
                            allowControl = obj.optBoolean("allowControl", true),
                            usageNotes = LinkedAppMatcher.sanitizeNotes(obj.optString("usageNotes")),
                            pinnedToOrb = obj.optBoolean("pinnedToOrb", true),
                            enabled = obj.optBoolean("enabled", true),
                            linkedAtMs = obj.optLong("linkedAtMs", 0L),
                            syncNotifications = obj.optBoolean("syncNotifications", true),
                            autoCacheOnVisit = obj.optBoolean("autoCacheOnVisit", true),
                            dataEndpointUrl = LinkedAppMatcher.sanitizeEndpointUrl(obj.optString("dataEndpointUrl")),
                            dataEndpointHeader = LinkedAppMatcher.sanitizeEndpointHeader(obj.optString("dataEndpointHeader"))
                        )
                    )
                }
            }.distinctBy { it.packageName.lowercase() }.take(LinkedAppMatcher.MAX_LINKED_APPS)
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveLinkedApps(apps: List<LinkedAppItem>): List<LinkedAppItem> {
        val sanitized = apps
            .filter { LinkedAppMatcher.isLinkablePackage(it.packageName, it.appName, appContext.packageName) }
            .distinctBy { it.packageName.lowercase() }
            .take(LinkedAppMatcher.MAX_LINKED_APPS)
        val arr = JSONArray()
        sanitized.forEach { app ->
            arr.put(
                JSONObject()
                    .put("packageName", app.packageName)
                    .put("appName", app.appName)
                    .put("alias", LinkedAppMatcher.sanitizeAlias(app.alias))
                    .put("allowReadInfo", app.allowReadInfo)
                    .put("allowControl", app.allowControl)
                    .put("usageNotes", LinkedAppMatcher.sanitizeNotes(app.usageNotes))
                    .put("pinnedToOrb", app.pinnedToOrb)
                    .put("enabled", app.enabled)
                    .put("linkedAtMs", app.linkedAtMs)
                    .put("syncNotifications", app.syncNotifications)
                    .put("autoCacheOnVisit", app.autoCacheOnVisit)
                    .put("dataEndpointUrl", LinkedAppMatcher.sanitizeEndpointUrl(app.dataEndpointUrl))
                    .put("dataEndpointHeader", LinkedAppMatcher.sanitizeEndpointHeader(app.dataEndpointHeader))
            )
        }
        writeDurableString(KEY_LINKED_APPS, arr.toString())
        return sanitized
    }

    @Synchronized
    fun upsertLinkedApp(item: LinkedAppItem): List<LinkedAppItem> {
        if (!LinkedAppMatcher.isLinkablePackage(item.packageName, item.appName, appContext.packageName)) {
            return getLinkedApps()
        }
        val current = getLinkedApps().filterNot { it.packageName.equals(item.packageName, ignoreCase = true) }
        return saveLinkedApps(current + item)
    }

    @Synchronized
    fun removeLinkedApp(packageName: String): List<LinkedAppItem> {
        val updated = getLinkedApps().filterNot { it.packageName.equals(packageName.trim(), ignoreCase = true) }
        return saveLinkedApps(updated)
    }

    // --- v9.7 Translucent Sci-Fi Orb HUD Customizer Config ---
    @Synchronized
    fun getOrbHudConfig(): OrbHudConfig {
        val raw = readDurableString(KEY_ORB_HUD_CONFIG)
        if (raw.isBlank()) return OrbHudConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val schemaVersion = obj.optInt("schemaVersion", 1)
            val opacity = obj.optInt("opacityPercent", OrbHudConfig.DEFAULT_OPACITY_PERCENT)
            val customArr = obj.optJSONArray("customButtons")
            val custom = if (customArr != null) {
                buildList {
                    for (i in 0 until customArr.length()) {
                        val b = customArr.optJSONObject(i) ?: continue
                        add(
                            OrbCustomButton(
                                id = b.optString("id"),
                                label = b.optString("label"),
                                command = b.optString("command"),
                                linkedPackage = b.optString("linkedPackage"),
                                isTaskMode = b.optBoolean("isTaskMode", false)
                            )
                        )
                    }
                }
            } else {
                emptyList()
            }
            if (schemaVersion < OrbHudConfig.CURRENT_SCHEMA_VERSION) {
                val migrated = OrbHudConfig(
                    opacityPercent = opacity,
                    enabledBuiltIns = OrbHudConfig.DEFAULT_ENABLED_BUILT_INS,
                    customButtons = custom,
                    showLegend = false,
                    showTaskChipOnOrb = false
                ).sanitized()
                saveOrbHudConfig(migrated)
                return@runCatching migrated
            }
            val builtInsArr = obj.optJSONArray("enabledBuiltIns")
            val builtIns = if (builtInsArr != null) {
                buildList {
                    for (i in 0 until builtInsArr.length()) {
                        OrbHudButtonId.fromId(builtInsArr.optString(i))?.let { add(it) }
                    }
                }
            } else {
                OrbHudConfig.DEFAULT_ENABLED_BUILT_INS
            }
            OrbHudConfig(
                opacityPercent = opacity,
                enabledBuiltIns = builtIns,
                customButtons = custom,
                showLegend = obj.optBoolean("showLegend", false),
                showTaskChipOnOrb = obj.optBoolean("showTaskChipOnOrb", false)
            ).sanitized()
        }.getOrDefault(OrbHudConfig())
    }

    @Synchronized
    fun saveOrbHudConfig(config: OrbHudConfig): OrbHudConfig {
        val clean = config.sanitized()
        val builtInsArr = JSONArray()
        clean.enabledBuiltIns.forEach { builtInsArr.put(it.id) }
        val customArr = JSONArray()
        clean.customButtons.forEach { b ->
            customArr.put(
                JSONObject()
                    .put("id", b.id)
                    .put("label", b.label)
                    .put("command", b.command)
                    .put("linkedPackage", b.linkedPackage)
                    .put("isTaskMode", b.isTaskMode)
            )
        }
        val root = JSONObject()
            .put("schemaVersion", OrbHudConfig.CURRENT_SCHEMA_VERSION)
            .put("opacityPercent", clean.opacityPercent)
            .put("enabledBuiltIns", builtInsArr)
            .put("customButtons", customArr)
            .put("showLegend", clean.showLegend)
            .put("showTaskChipOnOrb", clean.showTaskChipOnOrb)
        writeDurableString(KEY_ORB_HUD_CONFIG, root.toString())
        return clean
    }

    @Synchronized
    fun resetOrbHudConfig(): OrbHudConfig = saveOrbHudConfig(OrbHudConfig())

    // --- v9.0 Voice Lock & Approved Speakers ---
    fun isVoiceLockEnabled(): Boolean = safeGetBoolean(KEY_VOICE_LOCK_ENABLED, false)

    fun setVoiceLockEnabled(enabled: Boolean) {
        safePutBoolean(KEY_VOICE_LOCK_ENABLED, enabled)
    }

    fun getVoiceLockSensitivity(): String {
        val raw = safeGetString(KEY_VOICE_LOCK_SENSITIVITY, "balanced").trim()
        return raw.ifEmpty { "balanced" }
    }

    fun setVoiceLockSensitivity(id: String) {
        safePutString(KEY_VOICE_LOCK_SENSITIVITY, id.trim())
    }

    fun getVoiceProfiles(): List<VoiceProfile> {
        val raw = safeGetString(KEY_VOICE_PROFILES, "")
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val embArr = obj.optJSONArray("embedding") ?: continue
                    val emb = buildList {
                        for (j in 0 until embArr.length()) {
                            val d = embArr.optDouble(j, Double.NaN)
                            if (d.isFinite()) add(d.toFloat())
                        }
                    }
                    if (id.isNotEmpty() && name.isNotEmpty() && emb.size == VoiceprintEngine.EMBEDDING_DIM) {
                        add(
                            VoiceProfile(
                                id = id,
                                name = name,
                                isOwner = obj.optBoolean("isOwner", false),
                                embedding = emb,
                                sampleCount = obj.optInt("sampleCount", 3),
                                enabled = obj.optBoolean("enabled", true),
                                createdAtMs = obj.optLong("createdAtMs", 0L)
                            )
                        )
                    }
                }
            }.take(VoiceprintEngine.MAX_PROFILES)
        }.getOrDefault(emptyList())
    }

    fun saveVoiceProfiles(profiles: List<VoiceProfile>) {
        val arr = JSONArray()
        profiles.take(VoiceprintEngine.MAX_PROFILES).forEach { profile ->
            val embArr = JSONArray()
            profile.embedding.forEach { v -> embArr.put(v.toDouble()) }
            arr.put(
                JSONObject()
                    .put("id", profile.id)
                    .put("name", profile.name.take(36))
                    .put("isOwner", profile.isOwner)
                    .put("embedding", embArr)
                    .put("sampleCount", profile.sampleCount)
                    .put("enabled", profile.enabled)
                    .put("createdAtMs", profile.createdAtMs)
            )
        }
        safePutString(KEY_VOICE_PROFILES, arr.toString())
    }

    fun addVoiceProfile(profile: VoiceProfile): List<VoiceProfile> {
        val updated = (getVoiceProfiles().filterNot { it.id == profile.id } + profile)
            .sortedByDescending { it.isOwner }
            .take(VoiceprintEngine.MAX_PROFILES)
        saveVoiceProfiles(updated)
        return updated
    }

    fun toggleVoiceProfile(id: String): List<VoiceProfile> {
        val updated = getVoiceProfiles().map { p ->
            if (p.id == id) p.copy(enabled = !p.enabled) else p
        }
        saveVoiceProfiles(updated)
        return updated
    }

    fun deleteVoiceProfile(id: String): List<VoiceProfile> {
        val updated = getVoiceProfiles().filterNot { it.id == id }
        saveVoiceProfiles(updated)
        return updated
    }

    // --- v9.0 Noise Cancellation & Wake-Word Guard ---
    fun getNoiseCancellationLevel(): String {
        val raw = safeGetString(KEY_NOISE_CANCELLATION_LEVEL, DEFAULT_NOISE_CANCELLATION).trim()
        return raw.ifEmpty { DEFAULT_NOISE_CANCELLATION }
    }

    fun setNoiseCancellationLevel(levelId: String) {
        safePutString(KEY_NOISE_CANCELLATION_LEVEL, levelId.trim())
    }

    fun isWakeWordAutoListenOnly(): Boolean = safeGetBoolean(KEY_WAKE_WORD_AUTO_ONLY, false)

    fun setWakeWordAutoListenOnly(enabled: Boolean) {
        safePutBoolean(KEY_WAKE_WORD_AUTO_ONLY, enabled)
    }

    // --- v9.0 Command Pattern Learning & Turbo Speed ---
    fun isPatternLearningEnabled(): Boolean = safeGetBoolean(KEY_PATTERN_LEARNING_ENABLED, true)

    fun setPatternLearningEnabled(enabled: Boolean) {
        safePutBoolean(KEY_PATTERN_LEARNING_ENABLED, enabled)
    }

    fun isTurboSpeedModeEnabled(): Boolean = safeGetBoolean(KEY_TURBO_SPEED_MODE, true)

    fun setTurboSpeedModeEnabled(enabled: Boolean) {
        safePutBoolean(KEY_TURBO_SPEED_MODE, enabled)
    }

    fun getLearnedPatterns(): List<LearnedCommandPattern> {
        val raw = safeGetString(KEY_LEARNED_PATTERNS, "")
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val norm = obj.optString("normalizedPhrase").trim()
                    val sample = obj.optString("samplePhrase").trim()
                    val action = ActionType.fromWireName(obj.optString("action"))
                    if (id.isNotEmpty() && norm.isNotEmpty() && sample.isNotEmpty() && action != ActionType.NONE) {
                        add(
                            LearnedCommandPattern(
                                id = id,
                                normalizedPhrase = norm,
                                samplePhrase = sample,
                                action = action,
                                target = obj.optString("target"),
                                spokenReply = obj.optString("spokenReply", "Done, sir."),
                                hitCount = obj.optInt("hitCount", 1).coerceAtLeast(1),
                                pinned = obj.optBoolean("pinned", false),
                                lastUsedMs = obj.optLong("lastUsedMs", 0L)
                            )
                        )
                    }
                }
            }.take(CommandPatternLearner.MAX_LEARNED_PATTERNS)
        }.getOrDefault(emptyList())
    }

    fun saveLearnedPatterns(patterns: List<LearnedCommandPattern>) {
        val arr = JSONArray()
        patterns.take(CommandPatternLearner.MAX_LEARNED_PATTERNS).forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("normalizedPhrase", p.normalizedPhrase)
                    .put("samplePhrase", p.samplePhrase)
                    .put("action", p.action.wireName)
                    .put("target", p.target)
                    .put("spokenReply", p.spokenReply)
                    .put("hitCount", p.hitCount)
                    .put("pinned", p.pinned)
                    .put("lastUsedMs", p.lastUsedMs)
            )
        }
        safePutString(KEY_LEARNED_PATTERNS, arr.toString())
    }

    // --- v9.0 App Lock (Fingerprint + Multi-User Passcode) ---
    fun isAppLockEnabled(): Boolean = safeGetBoolean(KEY_APP_LOCK_ENABLED, false)

    fun setAppLockEnabled(enabled: Boolean) {
        safePutBoolean(KEY_APP_LOCK_ENABLED, enabled)
    }

    fun isFingerprintUnlockEnabled(): Boolean = safeGetBoolean(KEY_FINGERPRINT_UNLOCK_ENABLED, true)

    fun setFingerprintUnlockEnabled(enabled: Boolean) {
        safePutBoolean(KEY_FINGERPRINT_UNLOCK_ENABLED, enabled)
    }

    fun getAppLockTimeout(): String {
        val raw = safeGetString(KEY_APP_LOCK_TIMEOUT, "immediate").trim()
        return raw.ifEmpty { "immediate" }
    }

    fun setAppLockTimeout(timeoutId: String) {
        safePutString(KEY_APP_LOCK_TIMEOUT, timeoutId.trim())
    }

    fun getAllowedPasscodeUsers(): List<AllowedPasscodeUser> {
        val raw = safeGetString(KEY_ALLOWED_PASSCODE_USERS, "")
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val hash = obj.optString("passcodeHash").trim()
                    if (id.isNotEmpty() && name.isNotEmpty() && hash.contains(':')) {
                        add(
                            AllowedPasscodeUser(
                                id = id,
                                name = name,
                                isOwner = obj.optBoolean("isOwner", false),
                                passcodeHash = hash,
                                enabled = obj.optBoolean("enabled", true),
                                createdAtMs = obj.optLong("createdAtMs", 0L)
                            )
                        )
                    }
                }
            }.take(AppLockManager.MAX_ALLOWED_USERS)
        }.getOrDefault(emptyList())
    }

    fun saveAllowedPasscodeUsers(users: List<AllowedPasscodeUser>) {
        val arr = JSONArray()
        users.take(AppLockManager.MAX_ALLOWED_USERS).forEach { user ->
            arr.put(
                JSONObject()
                    .put("id", user.id)
                    .put("name", user.name.take(36))
                    .put("isOwner", user.isOwner)
                    .put("passcodeHash", user.passcodeHash)
                    .put("enabled", user.enabled)
                    .put("createdAtMs", user.createdAtMs)
            )
        }
        safePutString(KEY_ALLOWED_PASSCODE_USERS, arr.toString())
    }

    // --- v9.2 Cancel Button Toggle, Long-Speech Pause Patience & Wake-Word Standby ---
    fun isShowCancelCommandButton(): Boolean = safeGetBoolean(KEY_SHOW_CANCEL_CMD_BUTTON, true)

    fun setShowCancelCommandButton(show: Boolean) {
        safePutBoolean(KEY_SHOW_CANCEL_CMD_BUTTON, show)
    }

    fun getSpeechPauseMode(): String {
        val raw = safeGetString(KEY_SPEECH_PAUSE_MODE, DEFAULT_SPEECH_PAUSE_MODE).trim()
        return raw.ifEmpty { DEFAULT_SPEECH_PAUSE_MODE }
    }

    fun setSpeechPauseMode(modeId: String) {
        safePutString(KEY_SPEECH_PAUSE_MODE, modeId.trim())
    }

    fun isWakeWordAlwaysOn(): Boolean = safeGetBoolean(KEY_WAKE_WORD_ALWAYS_ON, false)

    fun setWakeWordAlwaysOn(enabled: Boolean) {
        safePutBoolean(KEY_WAKE_WORD_ALWAYS_ON, enabled)
    }

    // --- v9.3 Actionable Jarvis Operating Manual ---
    fun isOperatingManualEnabled(): Boolean = safeGetBoolean(KEY_OPERATING_MANUAL_ENABLED, true)

    fun setOperatingManualEnabled(enabled: Boolean) {
        safePutBoolean(KEY_OPERATING_MANUAL_ENABLED, enabled)
    }

    fun getOperatingManualCustomText(): String =
        safeGetString(KEY_OPERATING_MANUAL_CUSTOM_TEXT, "").trim()

    fun setOperatingManualCustomText(text: String) {
        val clean = JarvisOperatingManual.sanitizeCustomNotes(text)
        safePutString(KEY_OPERATING_MANUAL_CUSTOM_TEXT, clean)
    }

    // --- v9.8 Chat Reply Mode & Persistent Long Conversation History (non-secret durable mirror) ---
    fun getChatReplyMode(): com.jarvislite.app.model.ChatReplyMode {
        val raw = readDurableString(KEY_CHAT_REPLY_MODE)
        return com.jarvislite.app.model.ChatReplyMode.fromWireName(raw)
    }

    fun setChatReplyMode(mode: com.jarvislite.app.model.ChatReplyMode) {
        writeDurableString(KEY_CHAT_REPLY_MODE, mode.wireName)
    }

    @Synchronized
    fun getChatHistory(): List<com.jarvislite.app.model.ChatTurn> {
        val raw = readDurableString(KEY_CHAT_HISTORY)
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<com.jarvislite.app.model.ChatTurn>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val u = obj.optString("u").trim()
                val a = obj.optString("a").trim()
                if (u.isEmpty() && a.isEmpty()) continue
                list.add(
                    com.jarvislite.app.model.ChatTurn(
                        userText = u,
                        assistantReply = a,
                        actionSummary = obj.optString("s"),
                        timestamp = obj.optString("t"),
                        isTaskOrAction = obj.optBoolean("task", false),
                        modelUsed = obj.optString("m")
                    )
                )
            }
            list.takeLast(MAX_CHAT_HISTORY_PERSISTED)
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveChatHistory(turns: List<com.jarvislite.app.model.ChatTurn>) {
        val arr = JSONArray()
        turns.takeLast(MAX_CHAT_HISTORY_PERSISTED).forEach { turn ->
            arr.put(
                JSONObject()
                    .put("u", turn.userText.take(2000))
                    .put("a", turn.assistantReply.take(com.jarvislite.app.model.ConversationReplyHelper.MAX_LONG_REPLY_CHARS))
                    .put("s", turn.actionSummary.take(120))
                    .put("t", turn.timestamp.take(24))
                    .put("task", turn.isTaskOrAction)
                    .put("m", turn.modelUsed.take(48))
            )
        }
        writeDurableString(KEY_CHAT_HISTORY, arr.toString())
    }

    @Synchronized
    fun clearChatHistory() {
        writeDurableString(KEY_CHAT_HISTORY, "[]")
    }

    // --- v9.9 Customizable Reminders (non-secret durable mirror) ---
    @Synchronized
    fun getReminders(): List<com.jarvislite.app.model.ReminderItem> {
        val raw = readDurableString(KEY_REMINDERS_JSON)
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val title = obj.optString("title").trim()
                    val triggerAt = obj.optLong("triggerAtMs", 0L)
                    if (id.isEmpty() || title.isEmpty() || triggerAt <= 0L) continue
                    val daysArr = obj.optJSONArray("customDays")
                    val days = buildSet {
                        if (daysArr != null) {
                            for (j in 0 until daysArr.length()) {
                                val d = daysArr.optInt(j, -1)
                                if (d in 1..7) add(d)
                            }
                        }
                    }
                    add(
                        com.jarvislite.app.model.ReminderItem(
                            id = id,
                            title = title,
                            notes = obj.optString("notes"),
                            triggerAtMs = triggerAt,
                            repeatMode = com.jarvislite.app.model.ReminderRepeatMode.fromId(obj.optString("repeatMode")),
                            customDaysOfWeek = days,
                            alertStyle = com.jarvislite.app.model.ReminderAlertStyle.fromId(obj.optString("alertStyle")),
                            snoozeMinutes = obj.optInt("snoozeMinutes", 10),
                            leadMinutes = obj.optInt("leadMinutes", 0),
                            category = com.jarvislite.app.model.ReminderCategory.fromId(obj.optString("category")),
                            enabled = obj.optBoolean("enabled", true),
                            completed = obj.optBoolean("completed", false),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            lastFiredAtMs = obj.optLong("lastFiredAtMs", 0L)
                        ).sanitized()
                    )
                }
            }.sortedWith(
                compareBy<com.jarvislite.app.model.ReminderItem> { it.completed }
                    .thenBy { !it.enabled }
                    .thenBy { it.triggerAtMs }
            ).take(com.jarvislite.app.model.ReminderScheduleHelper.MAX_REMINDERS)
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveReminders(items: List<com.jarvislite.app.model.ReminderItem>): List<com.jarvislite.app.model.ReminderItem> {
        val clean = items
            .map { it.sanitized() }
            .distinctBy { it.id }
            .sortedWith(
                compareBy<com.jarvislite.app.model.ReminderItem> { it.completed }
                    .thenBy { !it.enabled }
                    .thenBy { it.triggerAtMs }
            )
            .take(com.jarvislite.app.model.ReminderScheduleHelper.MAX_REMINDERS)
        val arr = JSONArray()
        clean.forEach { item ->
            val daysArr = JSONArray()
            item.customDaysOfWeek.sorted().forEach { daysArr.put(it) }
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("notes", item.notes)
                    .put("triggerAtMs", item.triggerAtMs)
                    .put("repeatMode", item.repeatMode.id)
                    .put("customDays", daysArr)
                    .put("alertStyle", item.alertStyle.id)
                    .put("snoozeMinutes", item.snoozeMinutes)
                    .put("leadMinutes", item.leadMinutes)
                    .put("category", item.category.id)
                    .put("enabled", item.enabled)
                    .put("completed", item.completed)
                    .put("createdAtMs", item.createdAtMs)
                    .put("lastFiredAtMs", item.lastFiredAtMs)
            )
        }
        writeDurableString(KEY_REMINDERS_JSON, arr.toString())
        return clean
    }

    @Synchronized
    fun getReminderDefaults(): com.jarvislite.app.model.ReminderDefaults {
        val raw = readDurableString(KEY_REMINDER_DEFAULTS_JSON)
        if (raw.isBlank()) return com.jarvislite.app.model.ReminderDefaults()
        return runCatching {
            val obj = JSONObject(raw)
            com.jarvislite.app.model.ReminderDefaults(
                alertStyle = com.jarvislite.app.model.ReminderAlertStyle.fromId(obj.optString("alertStyle")),
                snoozeMinutes = obj.optInt("snoozeMinutes", 10),
                leadMinutes = obj.optInt("leadMinutes", 0),
                category = com.jarvislite.app.model.ReminderCategory.fromId(obj.optString("category")),
                speakTitleOnFire = obj.optBoolean("speakTitleOnFire", true)
            ).sanitized()
        }.getOrDefault(com.jarvislite.app.model.ReminderDefaults())
    }

    @Synchronized
    fun saveReminderDefaults(defaults: com.jarvislite.app.model.ReminderDefaults): com.jarvislite.app.model.ReminderDefaults {
        val clean = defaults.sanitized()
        val obj = JSONObject()
            .put("alertStyle", clean.alertStyle.id)
            .put("snoozeMinutes", clean.snoozeMinutes)
            .put("leadMinutes", clean.leadMinutes)
            .put("category", clean.category.id)
            .put("speakTitleOnFire", clean.speakTitleOnFire)
        writeDurableString(KEY_REMINDER_DEFAULTS_JSON, obj.toString())
        return clean
    }

    // --- v9.9 Permanent Toggleable Humor ("Hansi-Majak") Built-in Rule (non-secret durable mirror) ---
    fun isPermanentHumorEnabled(): Boolean {
        val raw = readDurableString(KEY_PERMANENT_HUMOR_ENABLED)
        return if (raw.isBlank()) true else raw.equals("true", ignoreCase = true)
    }

    fun setPermanentHumorEnabled(enabled: Boolean) {
        writeDurableString(KEY_PERMANENT_HUMOR_ENABLED, if (enabled) "true" else "false")
    }

    companion object {
        const val DEFAULT_MODEL = com.jarvislite.app.ai.GeminiModelCatalog.DEFAULT_MODEL_ID
        const val DEFAULT_SPEECH_LOCALE = "hi-IN"
        const val DEFAULT_VOICE_MODE = "auto"
        const val DEFAULT_NOISE_CANCELLATION = "standard"
        const val DEFAULT_SPEECH_PAUSE_MODE = "patient"
        private const val MAX_SAVED_NOTES = 20
        private const val MAX_CHAT_HISTORY_PERSISTED = 60

        private val RETIRED_MODELS = setOf(
            "gemini-2.0-flash",
            "gemini-2.0-flash-exp",
            "gemini-2.0-flash-lite",
            "gemini-2.0-flash-001",
            "gemini-1.5-flash",
            "gemini-1.5-pro",
            "gemini-1.0-pro",
            "gemini-flash-latest"
        )

        fun migrateRetiredModel(raw: String): String {
            val cleaned = raw.trim().removePrefix("models/")
            if (cleaned.isEmpty()) return DEFAULT_MODEL
            return if (cleaned.lowercase() in RETIRED_MODELS) DEFAULT_MODEL else cleaned
        }

        private const val ENCRYPTED_PREFS_NAME = "jarvislite_secure_prefs"
        private const val FALLBACK_PREFS_NAME = "jarvislite_private_prefs"
        private const val DURABLE_USER_PREFS_NAME = "jarvislite_durable_user_data"

        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model_name"
        private const val KEY_V98_HELIUM_MODEL_MIGRATED = "v98_helium_model_migrated"
        private const val KEY_CHAT_REPLY_MODE = "chat_reply_mode"
        private const val KEY_CHAT_HISTORY = "chat_history_json"
        private const val KEY_REMINDERS_JSON = "reminders_list_json"
        private const val KEY_REMINDER_DEFAULTS_JSON = "reminder_defaults_json"
        private const val KEY_PERMANENT_HUMOR_ENABLED = "permanent_humor_instruction_enabled"
        private const val KEY_SPEECH_LOCALE = "speech_locale"
        private const val KEY_CONFIRM_ALL_ACTIONS = "confirm_all_actions"
        private const val KEY_V5_SMART_CONFIRM_MIGRATED = "v5_smart_confirm_migrated"
        private const val KEY_FAST_LOCAL_MODE = "fast_local_mode"
        private const val KEY_HANDS_FREE_MODE = "hands_free_mode"
        private const val KEY_TTS_MUTED = "tts_muted"
        private const val KEY_TTS_VOICE_HI = "tts_voice_hi"
        private const val KEY_TTS_VOICE_EN = "tts_voice_en"
        private const val KEY_VOICE_CAPTURE_MODE = "voice_capture_mode"
        private const val KEY_OVERLAY_Y_RATIO = "overlay_y_ratio"
        private const val KEY_OVERLAY_DOCKED_RIGHT = "overlay_docked_right"
        private const val KEY_STARK_HUD_THEME = "stark_hud_theme"
        private const val KEY_V7_HUD_THEME_MIGRATED = "v7_hud_theme_migrated"
        private const val KEY_SAVED_NOTES = "stark_saved_notes"
        private const val KEY_APPLE_NOTES_JSON = "apple_notes_list_json"
        private const val KEY_SCREEN_CAST_ENABLED = "screen_cast_enabled"
        private const val KEY_CUSTOM_INSTRUCTIONS = "custom_instructions_json"
        private const val KEY_CUSTOM_INSTRUCTIONS_ENABLED = "custom_instructions_enabled"
        private const val KEY_LINKED_APPS = "linked_personal_apps_json"
        private const val KEY_ORB_HUD_CONFIG = "orb_hud_config_json"
        private const val KEY_VOICE_LOCK_ENABLED = "voice_lock_enabled"
        private const val KEY_VOICE_LOCK_SENSITIVITY = "voice_lock_sensitivity"
        private const val KEY_VOICE_PROFILES = "voice_profiles_json"
        private const val KEY_NOISE_CANCELLATION_LEVEL = "noise_cancellation_level"
        private const val KEY_WAKE_WORD_AUTO_ONLY = "wake_word_auto_only"
        private const val KEY_PATTERN_LEARNING_ENABLED = "pattern_learning_enabled"
        private const val KEY_TURBO_SPEED_MODE = "turbo_speed_mode"
        private const val KEY_LEARNED_PATTERNS = "learned_patterns_json"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_FINGERPRINT_UNLOCK_ENABLED = "fingerprint_unlock_enabled"
        private const val KEY_APP_LOCK_TIMEOUT = "app_lock_timeout"
        private const val KEY_ALLOWED_PASSCODE_USERS = "allowed_passcode_users_json"
        private const val KEY_SHOW_CANCEL_CMD_BUTTON = "show_cancel_cmd_button"
        private const val KEY_SPEECH_PAUSE_MODE = "speech_pause_mode"
        private const val KEY_WAKE_WORD_ALWAYS_ON = "wake_word_always_on"
        private const val KEY_OPERATING_MANUAL_ENABLED = "operating_manual_enabled"
        private const val KEY_OPERATING_MANUAL_CUSTOM_TEXT = "operating_manual_custom_text"
        private const val KEY_TRAINED_TAP_MACROS = "trained_tap_macros_json"
    }
}
