package com.jarvislite.app

import android.app.Application
import android.content.Context
import android.os.Looper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight Application subclass recording the latest uncaught crash summary
 * into plain private SharedPreferences so Settings can display diagnostics after restart.
 */
class JarvisApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                saveCrashSummary(this, throwable)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val CRASH_PREFS_NAME = "jarvislite_crash_diag"
        private const val KEY_LAST_CRASH = "last_crash_summary"
        private const val KEY_MIC_IN_PROGRESS = "mic_native_in_progress"
        private const val KEY_MIC_STAGE = "mic_native_stage"
        private const val KEY_MIC_TS = "mic_native_ts"

        fun saveCrashSummary(context: Context, throwable: Throwable) {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val frames = throwable.stackTrace.take(5).joinToString("\n") { "  at ${it.className}.${it.methodName}:${it.lineNumber}" }
            val summary = "[$timestamp] ${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}\n$frames"
            context.getSharedPreferences(CRASH_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_CRASH, summary.take(900))
                .commit()
        }

        fun saveDiagnosticMessage(context: Context, tag: String, message: String) {
            runCatching {
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val summary = "[$timestamp] $tag: $message"
                val editor = context.getSharedPreferences(CRASH_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_CRASH, summary.take(900))
                if (Looper.myLooper() == Looper.getMainLooper()) editor.apply() else editor.commit()
            }
        }

        fun markMicNativeAttempt(context: Context, stage: String) {
            runCatching {
                val editor = context.getSharedPreferences(CRASH_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_MIC_IN_PROGRESS, true)
                    .putString(KEY_MIC_STAGE, stage)
                    .putLong(KEY_MIC_TS, System.currentTimeMillis())
                // Keep synchronous commit() only on background IO threads (survives native SIGABRT) without blocking UI.
                if (Looper.myLooper() != Looper.getMainLooper()) editor.commit() else editor.apply()
            }
        }

        fun clearMicNativeAttempt(context: Context) {
            runCatching {
                context.getSharedPreferences(CRASH_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_MIC_IN_PROGRESS, false)
                    .remove(KEY_MIC_STAGE)
                    .apply()
            }
        }

        fun consumePreviousMicNativeCrash(context: Context): String? {
            return runCatching {
                val prefs = context.getSharedPreferences(CRASH_PREFS_NAME, Context.MODE_PRIVATE)
                if (!prefs.getBoolean(KEY_MIC_IN_PROGRESS, false)) {
                    return@runCatching null
                }
                val stage = prefs.getString(KEY_MIC_STAGE, "Mic:unknown").orEmpty().ifBlank { "Mic:unknown" }
                prefs.edit()
                    .putBoolean(KEY_MIC_IN_PROGRESS, false)
                    .remove(KEY_MIC_STAGE)
                    .commit()
                saveDiagnosticMessage(
                    context,
                    "NativeMicCrash",
                    "Previous mic session stopped abruptly at $stage — safe recovery triggered."
                )
                stage
            }.getOrNull()
        }

        fun getLastCrashSummary(context: Context): String {
            return runCatching {
                context.getSharedPreferences(CRASH_PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_LAST_CRASH, "")
                    .orEmpty()
                    .trim()
            }.getOrDefault("")
        }

        fun clearLastCrashSummary(context: Context) {
            runCatching {
                context.getSharedPreferences(CRASH_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_LAST_CRASH)
                    .apply()
            }
        }
    }
}
