package com.jarvislite.app

import android.app.Application
import android.content.Context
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

        fun saveCrashSummary(context: Context, throwable: Throwable) {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val frames = throwable.stackTrace.take(5).joinToString("\n") { "  at ${it.className}.${it.methodName}:${it.lineNumber}" }
            val summary = "[$timestamp] ${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}\n$frames"
            context.getSharedPreferences(CRASH_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_CRASH, summary.take(900))
                .commit()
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
