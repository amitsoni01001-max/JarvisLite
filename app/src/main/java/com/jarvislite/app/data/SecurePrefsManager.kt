package com.jarvislite.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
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
        return saved.ifEmpty { DEFAULT_MODEL }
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

    companion object {
        const val DEFAULT_MODEL = "gemini-2.5-flash"
        const val DEFAULT_SPEECH_LOCALE = "hi-IN"
        const val DEFAULT_VOICE_MODE = "auto"
        private const val ENCRYPTED_PREFS_NAME = "jarvislite_secure_prefs"
        private const val FALLBACK_PREFS_NAME = "jarvislite_private_prefs"

        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model_name"
        private const val KEY_SPEECH_LOCALE = "speech_locale"
        private const val KEY_CONFIRM_ALL_ACTIONS = "confirm_all_actions"
        private const val KEY_FAST_LOCAL_MODE = "fast_local_mode"
        private const val KEY_HANDS_FREE_MODE = "hands_free_mode"
        private const val KEY_TTS_MUTED = "tts_muted"
        private const val KEY_VOICE_CAPTURE_MODE = "voice_capture_mode"
    }
}
