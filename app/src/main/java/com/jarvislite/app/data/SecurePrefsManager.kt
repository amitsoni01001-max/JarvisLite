package com.jarvislite.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.jarvislite.app.ai.CustomInstructionFormatter
import com.jarvislite.app.model.CustomInstructionItem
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

    companion object {
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_SPEECH_LOCALE = "hi-IN"
        const val DEFAULT_VOICE_MODE = "auto"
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
        private const val KEY_VOICE_CAPTURE_MODE = "voice_capture_mode"
        private const val KEY_OVERLAY_Y_RATIO = "overlay_y_ratio"
        private const val KEY_OVERLAY_DOCKED_RIGHT = "overlay_docked_right"
        private const val KEY_STARK_HUD_THEME = "stark_hud_theme"
        private const val KEY_V7_HUD_THEME_MIGRATED = "v7_hud_theme_migrated"
        private const val KEY_SAVED_NOTES = "stark_saved_notes"
        private const val KEY_SCREEN_CAST_ENABLED = "screen_cast_enabled"
        private const val KEY_CUSTOM_INSTRUCTIONS = "custom_instructions_json"
        private const val KEY_CUSTOM_INSTRUCTIONS_ENABLED = "custom_instructions_enabled"
    }
}
