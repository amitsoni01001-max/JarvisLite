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
    private var sessionWatchdogRunnable: Runnable? = null
    private var desiredRunning: Boolean = false
    private var activeLocaleTag: String = "hi-IN"
    private var forceImmediateOnWake: Boolean = false
    private var isListeningNow: Boolean = false
    private var avoidOnDeviceRecognizer: Boolean = true
    private var preferSystemDefault: Boolean = false
    private var currentUsingOnDevice: Boolean = false
    private var consecutiveHardErrors: Int = 0
    private var lastPartialWithWake: String = ""

    @Volatile
    private var cachedRecognitionAvailable: Boolean? = null

    @Volatile
    private var cachedPreferredComponent: ComponentName? = null

    @Volatile
    private var componentResolved: Boolean = false

    init {
        Thread({
            runCatching {
                cachedRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
                cachedPreferredComponent = resolvePreferredRecognitionServiceUncached()
                componentResolved = true
            }
        }, "JarvisWakeProbe").apply { isDaemon = true }.start()
    }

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
        if (!desiredRunning && !isListeningNow && speechRecognizer == null &&
            restartRunnable == null && sessionWatchdogRunnable == null && partialWakeRunnable == null
        ) {
            return
        }
        runOnMain {
            val wasRunning = desiredRunning || isListeningNow || speechRecognizer != null ||
                restartRunnable != null || sessionWatchdogRunnable != null || partialWakeRunnable != null
            if (!wasRunning) return@runOnMain
            desiredRunning = false
            isListeningNow = false
            sessionCounter.incrementAndGet()
            cancelScheduled()
            scheduleDestroyRecognizer(speechRecognizer)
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
        scheduleDestroyRecognizer(speechRecognizer)
        lastPartialWithWake = ""

        try {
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
                    runCatching {
                        if (mySessionId != sessionCounter.get() || !desiredRunning) return
                        isListeningNow = true
                        resetSessionWatchdog(mySessionId)
                    }
                }

                override fun onBeginningOfSpeech() {
                    runCatching {
                        if (mySessionId != sessionCounter.get() || !desiredRunning) return
                        resetSessionWatchdog(mySessionId)
                    }
                }

                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    runCatching {
                        if (mySessionId != sessionCounter.get()) return
                        isListeningNow = false
                    }
                }

                override fun onError(error: Int) {
                    runCatching {
                        if (mySessionId != sessionCounter.get()) return
                        cancelScheduled()
                        isListeningNow = false
                        val failedOnDevice = currentUsingOnDevice
                        scheduleDestroyRecognizer(recognizer)
                        if (!desiredRunning) return

                        when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                consecutiveHardErrors = 0
                                scheduleRestart(QUIET_RESTART_MS)
                            }
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                desiredRunning = false
                                onStandbyStateChanged(false)
                            }
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                                preferSystemDefault = !preferSystemDefault
                                consecutiveHardErrors++
                                if (consecutiveHardErrors >= MAX_HARD_ERRORS) {
                                    desiredRunning = false
                                    onStandbyStateChanged(false)
                                    onFallbackToDirectAudioStandby(
                                        "Wake-word SpeechRecognizer busy (error $error) — switched to Direct Audio standby."
                                    )
                                } else {
                                    scheduleRestart(BUSY_RESTART_MS)
                                }
                            }
                            else -> {
                                if (failedOnDevice && !avoidOnDeviceRecognizer) {
                                    avoidOnDeviceRecognizer = true
                                    consecutiveHardErrors = 0
                                    scheduleRestart(QUIET_RESTART_MS)
                                    return
                                }
                                preferSystemDefault = !preferSystemDefault
                                consecutiveHardErrors++
                                if (consecutiveHardErrors >= MAX_HARD_ERRORS) {
                                    desiredRunning = false
                                    onStandbyStateChanged(false)
                                    onFallbackToDirectAudioStandby(
                                        "Wake-word SpeechRecognizer stopped (error $error) — switched to Direct Audio standby."
                                    )
                                } else {
                                    scheduleRestart(ERROR_RESTART_MS)
                                }
                            }
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    runCatching {
                        if (mySessionId != sessionCounter.get()) return
                        cancelScheduled()
                        isListeningNow = false
                        scheduleDestroyRecognizer(recognizer)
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
                            scheduleRestart(QUIET_RESTART_MS)
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    runCatching {
                        if (mySessionId != sessionCounter.get() || !desiredRunning) return
                        resetSessionWatchdog(mySessionId)
                        val matches = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            .orEmpty()
                        val partial = matches.firstOrNull { VoiceprintEngine.containsWakeWord(it) }?.trim().orEmpty()
                        if (partial.isEmpty()) return

                        lastPartialWithWake = partial
                        val remaining = VoiceprintEngine.extractCommandAfterWakeWord(partial)
                        if (forceImmediateOnWake) {
                            cancelScheduled()
                            isListeningNow = false
                            sessionCounter.incrementAndGet()
                            scheduleDestroyRecognizer(recognizer)
                            desiredRunning = false
                            onStandbyStateChanged(false)
                            onWakeWordDetected(partial, "", true)
                            return
                        }

                        if (remaining.isEmpty()) {
                            cancelPartialWake()
                            val r = Runnable {
                                if (mySessionId != sessionCounter.get() || !desiredRunning) return@Runnable
                                val latestRem = VoiceprintEngine.extractCommandAfterWakeWord(lastPartialWithWake)
                                if (latestRem.isEmpty()) {
                                    cancelScheduled()
                                    isListeningNow = false
                                    sessionCounter.incrementAndGet()
                                    scheduleDestroyRecognizer(recognizer)
                                    desiredRunning = false
                                    onStandbyStateChanged(false)
                                    onWakeWordDetected(lastPartialWithWake, "", true)
                                }
                            }
                            partialWakeRunnable = r
                            mainHandler.postDelayed(r, STANDALONE_WAKE_GRACE_MS)
                        } else {
                            cancelPartialWake()
                        }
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
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            }

            resetSessionWatchdog(mySessionId)

            recognizer.startListening(intent)
            isListeningNow = true
        } catch (_: Throwable) {
            cancelScheduled()
            isListeningNow = false
            val failedOnDevice = currentUsingOnDevice
            destroyRecognizer()
            if (failedOnDevice && !avoidOnDeviceRecognizer) {
                avoidOnDeviceRecognizer = true
                consecutiveHardErrors = 0
                scheduleRestart(QUIET_RESTART_MS)
                return
            }
            preferSystemDefault = !preferSystemDefault
            consecutiveHardErrors++
            if (consecutiveHardErrors >= MAX_HARD_ERRORS) {
                desiredRunning = false
                onStandbyStateChanged(false)
                onFallbackToDirectAudioStandby("Failed to start wake-word listener — switched to Direct Audio standby.")
            } else {
                scheduleRestart(ERROR_RESTART_MS)
            }
        }
    }

    private fun scheduleDestroyRecognizer(target: SpeechRecognizer?) {
        if (target == null) return
        if (speechRecognizer === target) {
            speechRecognizer = null
        }
        mainHandler.post {
            runCatching { target.cancel() }
            runCatching { target.destroy() }
        }
    }

    private fun createBestRecognizer(): SpeechRecognizer? {
        if (!avoidOnDeviceRecognizer && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val onDeviceOk = runCatching {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
            }.getOrDefault(false)
            if (onDeviceOk) {
                val od = runCatching {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                }.getOrNull()
                if (od != null) {
                    currentUsingOnDevice = true
                    return od
                }
            }
        }

        currentUsingOnDevice = false
        val available = cachedRecognitionAvailable ?: runCatching {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        }.getOrDefault(false).also { cachedRecognitionAvailable = it }
        if (!available) {
            return null
        }
        val preferExplicitGoogle = MicStabilityPolicy.shouldUseExplicitGoogleRecognizerFirst(preferSystemDefault)
        return if (preferExplicitGoogle) {
            val preferred = selectPreferredRecognitionService()
            val primary = if (preferred != null) {
                runCatching { SpeechRecognizer.createSpeechRecognizer(appContext, preferred) }.getOrNull()
            } else {
                null
            }
            primary ?: runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
        } else {
            runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull() ?: run {
                val preferred = selectPreferredRecognitionService()
                if (preferred != null) {
                    runCatching { SpeechRecognizer.createSpeechRecognizer(appContext, preferred) }.getOrNull()
                } else {
                    null
                }
            }
        }
    }

    private fun selectPreferredRecognitionService(): ComponentName? {
        if (componentResolved) return cachedPreferredComponent
        return resolvePreferredRecognitionServiceUncached().also {
            cachedPreferredComponent = it
            componentResolved = true
        }
    }

    private fun resolvePreferredRecognitionServiceUncached(): ComponentName? {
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
            if (!si.exported || si.packageName.isNullOrBlank() || si.name.isNullOrBlank()) return@mapNotNull null
            ComponentName(si.packageName, si.name)
        }
        components.firstOrNull { it.packageName == "com.google.android.tts" }?.let { return it }
        components.firstOrNull { it.packageName == "com.google.android.googlequicksearchbox" }?.let { return it }
        components.firstOrNull { it.packageName != "com.google.android.as" }?.let { return it }
        return components.firstOrNull()
    }

    private fun resetSessionWatchdog(sessionId: Long) {
        cancelSessionWatchdog()
        val r = Runnable {
            if (sessionId != sessionCounter.get() || !desiredRunning) return@Runnable
            cancelPartialWake()
            isListeningNow = false
            scheduleDestroyRecognizer(speechRecognizer)
            scheduleRestart(QUIET_RESTART_MS)
        }
        sessionWatchdogRunnable = r
        mainHandler.postDelayed(r, SESSION_WATCHDOG_MS)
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

    private fun cancelSessionWatchdog() {
        sessionWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        sessionWatchdogRunnable = null
    }

    private fun cancelPartialWake() {
        partialWakeRunnable?.let { mainHandler.removeCallbacks(it) }
        partialWakeRunnable = null
    }

    private fun cancelScheduled() {
        cancelSessionWatchdog()
        cancelPartialWake()
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun destroyRecognizer() {
        val current = speechRecognizer
        speechRecognizer = null
        currentUsingOnDevice = false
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
        private const val MAX_HARD_ERRORS = 6
        private const val STANDALONE_WAKE_GRACE_MS = 700L
        private const val QUIET_RESTART_MS = 450L
        private const val BUSY_RESTART_MS = 1200L
        private const val ERROR_RESTART_MS = 1400L
        private const val SESSION_WATCHDOG_MS = 14_000L
    }
}
