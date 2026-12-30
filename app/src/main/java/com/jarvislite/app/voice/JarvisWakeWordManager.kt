package com.jarvislite.app.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.concurrent.atomic.AtomicLong

/**
 * Main-thread-safe continuous "Jarvis" wake-word standby listener using Android SpeechRecognizer.
 * Prefers offline OnDeviceSpeechRecognizer on Android 12+ (API 31+) for quiet, low-latency wakeup.
 */
class JarvisWakeWordManager(
    context: Context,
    private val onStandbyStateChanged: (Boolean) -> Unit,
    private val onWakeWordDetected: (fullTranscript: String, commandAfterWake: String, isPartial: Boolean) -> Unit,
    private val onFallbackToDirectAudioStandby: (String) -> Unit
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionCounter = AtomicLong(0L)

    private var speechRecognizer: SpeechRecognizer? = null
    private var restartRunnable: Runnable? = null
    private var partialWakeRunnable: Runnable? = null
    private var desiredRunning: Boolean = false
    private var activeLocaleTag: String = "hi-IN"
    private var forceImmediateOnWake: Boolean = false
    private var isListeningNow: Boolean = false
    private var consecutiveHardErrors: Int = 0
    private var lastPartialWithWake: String = ""

    fun isActive(): Boolean = desiredRunning

    fun startStandby(localeTag: String, forceImmediate: Boolean = false) {
        runOnMain {
            activeLocaleTag = localeTag
            forceImmediateOnWake = forceImmediate
            if (desiredRunning && isListeningNow) return@runOnMain
            desiredRunning = true
            consecutiveHardErrors = 0
            onStandbyStateChanged(true)
            startCycle()
        }
    }

    fun pause() {
        runOnMain {
            desiredRunning = false
            isListeningNow = false
            sessionCounter.incrementAndGet()
            cancelScheduled()
            destroyRecognizer()
            onStandbyStateChanged(false)
        }
    }

    fun destroy() {
        pause()
    }

    private fun startCycle() {
        if (!desiredRunning) return
        val mySessionId = sessionCounter.incrementAndGet()
        cancelScheduled()
        destroyRecognizer()
        lastPartialWithWake = ""

        val recognizer = createBestRecognizer()
        if (recognizer == null) {
            desiredRunning = false
            isListeningNow = false
            onStandbyStateChanged(false)
            onFallbackToDirectAudioStandby("SpeechRecognizer unavailable on device — switching to Direct Audio wake-word mode.")
            return
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (mySessionId != sessionCounter.get() || !desiredRunning) return
                isListeningNow = true
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                if (mySessionId != sessionCounter.get()) return
                isListeningNow = false
            }

            override fun onError(error: Int) {
                if (mySessionId != sessionCounter.get()) return
                cancelPartialWake()
                isListeningNow = false
                destroyRecognizer()
                if (!desiredRunning) return

                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        consecutiveHardErrors = 0
                        scheduleRestart(500L)
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        desiredRunning = false
                        onStandbyStateChanged(false)
                    }
                    else -> {
                        consecutiveHardErrors++
                        if (consecutiveHardErrors >= MAX_HARD_ERRORS) {
                            desiredRunning = false
                            onStandbyStateChanged(false)
                            onFallbackToDirectAudioStandby(
                                "Wake-word SpeechRecognizer stopped (error $error) — switched to Direct Audio standby."
                            )
                        } else {
                            scheduleRestart(1800L)
                        }
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                if (mySessionId != sessionCounter.get()) return
                cancelPartialWake()
                isListeningNow = false
                destroyRecognizer()
                if (!desiredRunning) return

                consecutiveHardErrors = 0
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val matched = matches.firstOrNull { VoiceprintEngine.containsWakeWord(it) }
                if (matched != null) {
                    val trimmed = matched.trim()
                    val cmd = VoiceprintEngine.extractCommandAfterWakeWord(trimmed)
                    desiredRunning = false
                    onStandbyStateChanged(false)
                    onWakeWordDetected(trimmed, cmd, false)
                } else {
                    scheduleRestart(450L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (mySessionId != sessionCounter.get() || !desiredRunning) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isEmpty() || !VoiceprintEngine.containsWakeWord(partial)) return

                lastPartialWithWake = partial
                val remaining = VoiceprintEngine.extractCommandAfterWakeWord(partial)
                if (forceImmediateOnWake) {
                    cancelPartialWake()
                    isListeningNow = false
                    sessionCounter.incrementAndGet()
                    destroyRecognizer()
                    desiredRunning = false
                    onStandbyStateChanged(false)
                    onWakeWordDetected(partial, "", true)
                    return
                }

                // If user said only "Jarvis", wait 550ms to see if a full command follows immediately.
                if (remaining.isEmpty()) {
                    cancelPartialWake()
                    val r = Runnable {
                        if (mySessionId != sessionCounter.get() || !desiredRunning) return@Runnable
                        val latestRem = VoiceprintEngine.extractCommandAfterWakeWord(lastPartialWithWake)
                        if (latestRem.isEmpty()) {
                            isListeningNow = false
                            sessionCounter.incrementAndGet()
                            destroyRecognizer()
                            desiredRunning = false
                            onStandbyStateChanged(false)
                            onWakeWordDetected(lastPartialWithWake, "", true)
                        }
                    }
                    partialWakeRunnable = r
                    mainHandler.postDelayed(r, STANDALONE_WAKE_GRACE_MS)
                } else {
                    // User is speaking a full command after "Jarvis" — cancel early trigger and await onResults.
                    cancelPartialWake()
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        speechRecognizer = recognizer

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLocaleTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        try {
            recognizer.startListening(intent)
            isListeningNow = true
        } catch (_: Exception) {
            isListeningNow = false
            destroyRecognizer()
            consecutiveHardErrors++
            if (consecutiveHardErrors >= MAX_HARD_ERRORS) {
                desiredRunning = false
                onStandbyStateChanged(false)
                onFallbackToDirectAudioStandby("Failed to start wake-word listener — switched to Direct Audio standby.")
            } else {
                scheduleRestart(1800L)
            }
        }
    }

    private fun createBestRecognizer(): SpeechRecognizer? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val onDeviceOk = runCatching {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
            }.getOrDefault(false)
            if (onDeviceOk) {
                val od = runCatching {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                }.getOrNull()
                if (od != null) return od
            }
        }

        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            return null
        }
        val preferred = selectPreferredRecognitionService()
        return runCatching {
            if (preferred != null) {
                SpeechRecognizer.createSpeechRecognizer(appContext, preferred)
            } else {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            }
        }.getOrElse {
            runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
        }
    }

    private fun selectPreferredRecognitionService(): ComponentName? {
        val pm = appContext.packageManager
        val intent = Intent(RecognitionService.SERVICE_INTERFACE)
        val services = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(intent, 0)
            }
        }.getOrNull().orEmpty()
        if (services.isEmpty()) return null
        val components = services.mapNotNull { info ->
            val si = info.serviceInfo ?: return@mapNotNull null
            ComponentName(si.packageName, si.name)
        }
        components.firstOrNull { it.packageName == "com.google.android.tts" }?.let { return it }
        components.firstOrNull { it.packageName == "com.google.android.googlequicksearchbox" }?.let { return it }
        components.firstOrNull { it.packageName != "com.google.android.as" }?.let { return it }
        return components.firstOrNull()
    }

    private fun scheduleRestart(delayMs: Long) {
        cancelScheduled()
        val r = Runnable {
            if (desiredRunning) {
                startCycle()
            }
        }
        restartRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun cancelPartialWake() {
        partialWakeRunnable?.let { mainHandler.removeCallbacks(it) }
        partialWakeRunnable = null
    }

    private fun cancelScheduled() {
        cancelPartialWake()
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun destroyRecognizer() {
        val current = speechRecognizer
        speechRecognizer = null
        if (current != null) {
            runCatching { current.cancel() }
            runCatching { current.destroy() }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        private const val MAX_HARD_ERRORS = 4
        private const val STANDALONE_WAKE_GRACE_MS = 550L
    }
}
