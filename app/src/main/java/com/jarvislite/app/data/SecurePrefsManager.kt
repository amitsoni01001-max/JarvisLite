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
import com.jarvislite.app.model.VoiceProfile
import com.jarvislite.app.security.AppLockManager
import com.jarvislite.app.voice.VoiceprintEngine
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.GeneralSecurityException

/**
 * Manages persisted user settings using EncryptedSharedPreferences backed by Android Keystore.
 * Falls back cleanly to MODE_PRIVATE SharedPreferences only if Keystore initialization fails
 * after clearing a corrupted encrypted store.
 *
 * No API key is ever hardcoded in source code.
 */
class SecurePrefsManager(context: Context) {

    private val appContext = context.applicationContext
    private var prefs: SharedPreferences
    var isEncrypted: Boolean = true
        private set
    var storageModeLabel: String = "EncryptedSharedPreferences (AES-256)"
        private set

    init {
        prefs = initPreferences()
        // One-time v5.0 migration: reset confirm-all strict mode so safe apps no longer prompt repeatedly.
        if (!prefs.getBoolean(KEY_V5_SMART_CONFIRM_MIGRATED, false)) {
            prefs.edit()
                .putBoolean(KEY_CONFIRM_ALL_ACTIONS, false)
                .putBoolean(KEY_V5_SMART_CONFIRM_MIGRATED, true)
                .apply()
        }
        // One-time v7.0 migration: switch upgrading users to the new Gold-Cyan J.A.R.V.I.S. HUD theme.
        if (!prefs.getBoolean(KEY_V7_HUD_THEME_MIGRATED, false)) {
            prefs.edit()
                .putBoolean(KEY_STARK_HUD_THEME, true)
                .putBoolean(KEY_V7_HUD_THEME_MIGRATED, true)
                .apply()
        }
    }

    private fun initPreferences(): SharedPreferences {
        try {
            return createEncryptedPrefs()
        } catch (_: GeneralSecurityException) {
            clearEncryptedPrefsFile()
        } catch (_: IOException) {
            clearEncryptedPrefsFile()
        }

        return try {
            createEncryptedPrefs()
        } catch (e: Exception) {
            isEncrypted = false
            storageModeLabel = "Private SharedPreferences (Keystore fallback: ${e.javaClass.simpleName})"
            appContext.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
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

    private fun clearEncryptedPrefsFile() {
        runCatching {
            appContext.deleteSharedPreferences(ENCRYPTED_PREFS_NAME)
        }
    }

    fun getApiKey(): String = prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty().trim()

    fun setApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GEMINI_API_KEY, apiKey.trim()).apply()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_GEMINI_API_KEY).apply()
    }

    fun getModelName(): String {
        val saved = prefs.getString(KEY_GEMINI_MODEL, DEFAULT_MODEL).orEmpty().trim()
        val migrated = migrateRetiredModel(saved)
        if (migrated != saved) {
            prefs.edit().putString(KEY_GEMINI_MODEL, migrated).apply()
        }
        return migrated
    }

    fun setModelName(modelName: String) {
        val cleaned = modelName.trim().removePrefix("models/").ifEmpty { DEFAULT_MODEL }
        prefs.edit().putString(KEY_GEMINI_MODEL, cleaned).apply()
    }

    fun getSpeechLocale(): String {
        val saved = prefs.getString(KEY_SPEECH_LOCALE, DEFAULT_SPEECH_LOCALE).orEmpty().trim()
        return saved.ifEmpty { DEFAULT_SPEECH_LOCALE }
    }

    fun setSpeechLocale(localeTag: String) {
        prefs.edit().putString(KEY_SPEECH_LOCALE, localeTag.trim()).apply()
    }

    fun isConfirmAllActionsEnabled(): Boolean = prefs.getBoolean(KEY_CONFIRM_ALL_ACTIONS, false)

    fun setConfirmAllActionsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CONFIRM_ALL_ACTIONS, enabled).apply()
    }

    fun isFastLocalModeEnabled(): Boolean = prefs.getBoolean(KEY_FAST_LOCAL_MODE, true)

    fun setFastLocalModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FAST_LOCAL_MODE, enabled).apply()
    }

    fun isHandsFreeModeEnabled(): Boolean = prefs.getBoolean(KEY_HANDS_FREE_MODE, false)

    fun setHandsFreeModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HANDS_FREE_MODE, enabled).apply()
    }

    fun isMuted(): Boolean = prefs.getBoolean(KEY_TTS_MUTED, false)

    fun setMuted(muted: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_MUTED, muted).apply()
    }

    fun getPreferredTtsVoice(isHindi: Boolean): String {
        val key = if (isHindi) KEY_TTS_VOICE_HI else KEY_TTS_VOICE_EN
        return prefs.getString(key, "").orEmpty().trim()
    }

    fun setPreferredTtsVoice(isHindi: Boolean, voiceName: String) {
        val key = if (isHindi) KEY_TTS_VOICE_HI else KEY_TTS_VOICE_EN
        prefs.edit().putString(key, voiceName.trim()).apply()
    }

    fun getVoiceCaptureMode(): String {
        val saved = prefs.getString(KEY_VOICE_CAPTURE_MODE, DEFAULT_VOICE_MODE).orEmpty().trim()
        return saved.ifEmpty { DEFAULT_VOICE_MODE }
    }

    fun setVoiceCaptureMode(modeId: String) {
        prefs.edit().putString(KEY_VOICE_CAPTURE_MODE, modeId.trim()).apply()
    }

    fun getOverlayYRatio(): Float {
        return prefs.getFloat(KEY_OVERLAY_Y_RATIO, 0.32f).coerceIn(0.08f, 0.85f)
    }

    fun setOverlayYRatio(ratio: Float) {
        prefs.edit().putFloat(KEY_OVERLAY_Y_RATIO, ratio.coerceIn(0.08f, 0.85f)).apply()
    }

    fun isOverlayDockedRight(): Boolean = prefs.getBoolean(KEY_OVERLAY_DOCKED_RIGHT, true)

    fun setOverlayDockedRight(right: Boolean) {
        prefs.edit().putBoolean(KEY_OVERLAY_DOCKED_RIGHT, right).apply()
    }

    fun isStarkHudThemeEnabled(): Boolean = prefs.getBoolean(KEY_STARK_HUD_THEME, true)

    fun setStarkHudThemeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STARK_HUD_THEME, enabled).apply()
    }

    fun getSavedNotes(): List<String> {
        val raw = prefs.getString(KEY_SAVED_NOTES, "").orEmpty()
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
        val updated = (getSavedNotes() + clean).takeLast(MAX_SAVED_NOTES)
        val jsonArray = JSONArray()
        updated.forEach { jsonArray.put(it) }
        prefs.edit().putString(KEY_SAVED_NOTES, jsonArray.toString()).apply()
        return updated
    }

    fun clearNotes() {
        prefs.edit().remove(KEY_SAVED_NOTES).apply()
    }

    fun isScreenCastEnabled(): Boolean = prefs.getBoolean(KEY_SCREEN_CAST_ENABLED, false)

    fun setScreenCastEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SCREEN_CAST_ENABLED, enabled).apply()
    }

    fun isCustomInstructionsEnabled(): Boolean =
        prefs.getBoolean(KEY_CUSTOM_INSTRUCTIONS_ENABLED, true)

    fun setCustomInstructionsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CUSTOM_INSTRUCTIONS_ENABLED, enabled).apply()
    }

    fun getCustomInstructions(): List<CustomInstructionItem> {
        val raw = prefs.getString(KEY_CUSTOM_INSTRUCTIONS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<CustomInstructionItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val text = CustomInstructionFormatter.sanitizeRuleText(obj.optString("text"))
                val enabled = obj.optBoolean("enabled", true)
                if (id.isNotEmpty() && text.isNotEmpty()) {
                    list.add(CustomInstructionItem(id = id, text = text, enabled = enabled))
                }
            }
            list.take(CustomInstructionFormatter.MAX_RULES)
        }.getOrDefault(emptyList())
    }

    fun saveCustomInstructions(items: List<CustomInstructionItem>) {
        val trimmed = items
            .mapNotNull { item ->
                val cleanText = CustomInstructionFormatter.sanitizeRuleText(item.text)
                if (item.id.isBlank() || cleanText.isEmpty()) null
                else item.copy(text = cleanText)
            }
            .take(CustomInstructionFormatter.MAX_RULES)
        val arr = JSONArray()
        trimmed.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("text", item.text)
                    .put("enabled", item.enabled)
            )
        }
        prefs.edit().putString(KEY_CUSTOM_INSTRUCTIONS, arr.toString()).apply()
    }

    fun addCustomInstruction(text: String): List<CustomInstructionItem> {
        val clean = CustomInstructionFormatter.sanitizeRuleText(text)
        if (clean.isEmpty()) return getCustomInstructions()
        val current = getCustomInstructions()
        if (current.any { it.text.equals(clean, ignoreCase = true) }) {
            return current
        }
        val id = "rule_${System.currentTimeMillis()}"
        val updated = (current + CustomInstructionItem(id = id, text = clean, enabled = true))
            .takeLast(CustomInstructionFormatter.MAX_RULES)
        saveCustomInstructions(updated)
        return updated
    }

    fun updateCustomInstruction(id: String, newText: String): List<CustomInstructionItem> {
        val clean = CustomInstructionFormatter.sanitizeRuleText(newText)
        if (clean.isEmpty()) return getCustomInstructions()
        val updated = getCustomInstructions().map { item ->
            if (item.id == id) item.copy(text = clean) else item
        }
        saveCustomInstructions(updated)
        return updated
    }

    fun toggleCustomInstruction(id: String): List<CustomInstructionItem> {
        val updated = getCustomInstructions().map { item ->
            if (item.id == id) item.copy(enabled = !item.enabled) else item
        }
        saveCustomInstructions(updated)
        return updated
    }

    fun deleteCustomInstruction(id: String): List<CustomInstructionItem> {
        val updated = getCustomInstructions().filterNot { it.id == id }
        saveCustomInstructions(updated)
        return updated
    }

    fun clearCustomInstructions(): List<CustomInstructionItem> {
        prefs.edit().remove(KEY_CUSTOM_INSTRUCTIONS).apply()
        return emptyList()
    }

    // --- v9.0 Voice Lock & Approved Speakers ---
    fun isVoiceLockEnabled(): Boolean = prefs.getBoolean(KEY_VOICE_LOCK_ENABLED, false)

    fun setVoiceLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOICE_LOCK_ENABLED, enabled).apply()
    }

    fun getVoiceLockSensitivity(): String {
        val raw = prefs.getString(KEY_VOICE_LOCK_SENSITIVITY, "balanced").orEmpty().trim()
        return raw.ifEmpty { "balanced" }
    }

    fun setVoiceLockSensitivity(id: String) {
        prefs.edit().putString(KEY_VOICE_LOCK_SENSITIVITY, id.trim()).apply()
    }

    fun getVoiceProfiles(): List<VoiceProfile> {
        val raw = prefs.getString(KEY_VOICE_PROFILES, "").orEmpty()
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
        prefs.edit().putString(KEY_VOICE_PROFILES, arr.toString()).apply()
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
        val raw = prefs.getString(KEY_NOISE_CANCELLATION_LEVEL, DEFAULT_NOISE_CANCELLATION).orEmpty().trim()
        return raw.ifEmpty { DEFAULT_NOISE_CANCELLATION }
    }

    fun setNoiseCancellationLevel(levelId: String) {
        prefs.edit().putString(KEY_NOISE_CANCELLATION_LEVEL, levelId.trim()).apply()
    }

    fun isWakeWordAutoListenOnly(): Boolean = prefs.getBoolean(KEY_WAKE_WORD_AUTO_ONLY, false)

    fun setWakeWordAutoListenOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAKE_WORD_AUTO_ONLY, enabled).apply()
    }

    // --- v9.0 Command Pattern Learning & Turbo Speed ---
    fun isPatternLearningEnabled(): Boolean = prefs.getBoolean(KEY_PATTERN_LEARNING_ENABLED, true)

    fun setPatternLearningEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PATTERN_LEARNING_ENABLED, enabled).apply()
    }

    fun isTurboSpeedModeEnabled(): Boolean = prefs.getBoolean(KEY_TURBO_SPEED_MODE, true)

    fun setTurboSpeedModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TURBO_SPEED_MODE, enabled).apply()
    }

    fun getLearnedPatterns(): List<LearnedCommandPattern> {
        val raw = prefs.getString(KEY_LEARNED_PATTERNS, "").orEmpty()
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
        prefs.edit().putString(KEY_LEARNED_PATTERNS, arr.toString()).apply()
    }

    // --- v9.0 App Lock (Fingerprint + Multi-User Passcode) ---
    fun isAppLockEnabled(): Boolean = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false)

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled).apply()
    }

    fun isFingerprintUnlockEnabled(): Boolean = prefs.getBoolean(KEY_FINGERPRINT_UNLOCK_ENABLED, true)

    fun setFingerprintUnlockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FINGERPRINT_UNLOCK_ENABLED, enabled).apply()
    }

    fun getAppLockTimeout(): String {
        val raw = prefs.getString(KEY_APP_LOCK_TIMEOUT, "immediate").orEmpty().trim()
        return raw.ifEmpty { "immediate" }
    }

    fun setAppLockTimeout(timeoutId: String) {
        prefs.edit().putString(KEY_APP_LOCK_TIMEOUT, timeoutId.trim()).apply()
    }

    fun getAllowedPasscodeUsers(): List<AllowedPasscodeUser> {
        val raw = prefs.getString(KEY_ALLOWED_PASSCODE_USERS, "").orEmpty()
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
        prefs.edit().putString(KEY_ALLOWED_PASSCODE_USERS, arr.toString()).apply()
    }

    // --- v9.2 Cancel Button Toggle, Long-Speech Pause Patience & Wake-Word Standby ---
    fun isShowCancelCommandButton(): Boolean = prefs.getBoolean(KEY_SHOW_CANCEL_CMD_BUTTON, true)

    fun setShowCancelCommandButton(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_CANCEL_CMD_BUTTON, show).apply()
    }

    fun getSpeechPauseMode(): String {
        val raw = prefs.getString(KEY_SPEECH_PAUSE_MODE, DEFAULT_SPEECH_PAUSE_MODE).orEmpty().trim()
        return raw.ifEmpty { DEFAULT_SPEECH_PAUSE_MODE }
    }

    fun setSpeechPauseMode(modeId: String) {
        prefs.edit().putString(KEY_SPEECH_PAUSE_MODE, modeId.trim()).apply()
    }

    fun isWakeWordAlwaysOn(): Boolean = prefs.getBoolean(KEY_WAKE_WORD_ALWAYS_ON, false)

    fun setWakeWordAlwaysOn(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAKE_WORD_ALWAYS_ON, enabled).apply()
    }

    // --- v9.3 Actionable Jarvis Operating Manual ---
    fun isOperatingManualEnabled(): Boolean = prefs.getBoolean(KEY_OPERATING_MANUAL_ENABLED, true)

    fun setOperatingManualEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OPERATING_MANUAL_ENABLED, enabled).apply()
    }

    fun getOperatingManualCustomText(): String =
        prefs.getString(KEY_OPERATING_MANUAL_CUSTOM_TEXT, "").orEmpty().trim()

    fun setOperatingManualCustomText(text: String) {
        val clean = JarvisOperatingManual.sanitizeCustomNotes(text)
        prefs.edit().putString(KEY_OPERATING_MANUAL_CUSTOM_TEXT, clean).apply()
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_SPEECH_LOCALE = "hi-IN"
        const val DEFAULT_VOICE_MODE = "auto"
        const val DEFAULT_NOISE_CANCELLATION = "standard"
        const val DEFAULT_SPEECH_PAUSE_MODE = "patient"
        private const val MAX_SAVED_NOTES = 20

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

        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model_name"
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
        private const val KEY_SCREEN_CAST_ENABLED = "screen_cast_enabled"
        private const val KEY_CUSTOM_INSTRUCTIONS = "custom_instructions_json"
        private const val KEY_CUSTOM_INSTRUCTIONS_ENABLED = "custom_instructions_enabled"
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
    }
}
