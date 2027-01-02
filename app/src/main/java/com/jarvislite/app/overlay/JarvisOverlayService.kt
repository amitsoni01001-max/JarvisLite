package com.jarvislite.app.overlay

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jarvislite.app.JarvisApplication
import com.jarvislite.app.MainActivity
import com.jarvislite.app.R
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.capture.ScreenCaptureUtils
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.model.ActiveTaskPlan
import com.jarvislite.app.model.JarvisVisualPhase
import com.jarvislite.app.model.LinkedAppItem
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.model.OrbHudButtonId
import com.jarvislite.app.model.OrbHudConfig
import com.jarvislite.app.model.TaskRunStatus
import com.jarvislite.app.model.TaskStepStatus
import com.jarvislite.app.model.TapVisualEvent
import com.jarvislite.app.voice.MicStabilityPolicy
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lightweight WindowManager Floating Jarvis Orb & Liquid Glass Command HUD service.
 *
 * v10.0.4 (Liquid Glass Orb, Clean 4-Option HUD & Gemini Live HD Cast Edition):
 * - Apple Liquid Glass × Mark-85 Gold × Gemini Live breathing Orb & frosted pill bubble.
 * - Clean 2x2 default HUD (Speak, Cast, Auto, KILL) with full customization preserved.
 * - Gemini Live Cast bar & InsightCard follow-up wired cleanly to HD Vision pipeline.
 * - Preserves v10.0.3 decoupled voiceRmsFlow, pauseable/throttled Handler loop & off-main notify.
 */
class JarvisOverlayService : Service() {

    private val overlayExceptionHandler = CoroutineExceptionHandler { _, t ->
        runCatching {
            JarvisApplication.saveDiagnosticMessage(
                applicationContext,
                "OverlayScope",
                t.message ?: t.javaClass.simpleName
            )
            if (::engine.isInitialized) {
                engine.logUiMessage(
                    LogLevel.ERROR,
                    "Overlay error recovered: ${t.message ?: t.javaClass.simpleName}"
                )
            }
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + overlayExceptionHandler)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var engine: JarvisEngine
    private var windowManager: WindowManager? = null
    private lateinit var layoutParams: WindowManager.LayoutParams

    private var rootView: LinearLayout? = null
    private var orbColumn: LinearLayout? = null
    private var orbView: JarvisMiniOrbView? = null
    private var hudToggleChip: TextView? = null
    private var taskOrbChip: TextView? = null
    private var cancelCmdChip: TextView? = null
    private var stopRecChip: TextView? = null
    private var statusPill: TextView? = null
    private var hudPanel: LinearLayout? = null
    private var hudBadge: TextView? = null
    private var hudTranscript: TextView? = null
    private var hudButtonsContainer: LinearLayout? = null
    private var hudLegendRow: LinearLayout? = null
    private var liveCastBar: LinearLayout? = null
    private var liveCastLabelTv: TextView? = null
    private var insightCard: LinearLayout? = null
    private var insightTitleTv: TextView? = null
    private var insightMetaTv: TextView? = null
    private var insightBodyTv: TextView? = null
    private var lastInsightRenderKey: String = ""
    private var btnSpeak: TextView? = null
    private var btnCast: TextView? = null
    private var btnAuto: TextView? = null
    private var btnCancelCmdHud: TextView? = null
    private var btnShotHud: TextView? = null
    private var btnRecHud: TextView? = null
    private var btnHeaderMute: CyanWaveformIconView? = null
    private var lastHudConfigRenderKey: String = ""
    private var confirmCard: LinearLayout? = null
    private var confirmTitle: TextView? = null
    private var confirmDetail: TextView? = null
    private var confirmAllowSafeBtn: Button? = null
    private var taskCard: LinearLayout? = null
    private var taskCardTitle: TextView? = null
    private var taskCardBadge: TextView? = null
    private var taskCardChevron: TextView? = null
    private var taskCardProgressFill: View? = null
    private var taskCardStepsBox: LinearLayout? = null
    private var taskCardRetryBtn: TextView? = null
    private var taskCardSkipBtn: TextView? = null
    private var taskCardActionBtn: TextView? = null
    private var taskCardExpanded: Boolean = true
    private var lastTaskCardKey: String = ""
    private var lastAutoHideTaskKey: String = ""
    private var dismissedTaskId: Long = -1L

    private var reticleView: StarkTapReticleView? = null
    private var reticleParams: WindowManager.LayoutParams? = null
    private var lastTapTimestamp: Long = 0L

    private var snapAnimator: ValueAnimator? = null
    private var dockedRight: Boolean = true
    private var hudExpanded: Boolean = false
    private var micFgsActive: Boolean = false
    private var micFgsBlockedByOs: Boolean = false
    private var foregroundStartedOnce: Boolean = false

    private var lastShownText: String = ""
    private var lastDisplayedReplyId: Long = 0L
    private var lastDisplayedErrorText: String = ""
    private var lastNotificationSignature: String = ""
    private var lastNotificationPostMs: Long = 0L
    private var lastChipSignature: String = ""
    private var lastActiveStatusSignature: String = ""
    private var lastLiveCastVisible: Boolean? = null
    private var lastLiveCastText: String = ""
    private var lastControlVisKey: String = ""
    private var lastOrbAlpha: Float = -1f
    private var lastConfirmKey: String = ""
    private var lastHudLiveKey: String = ""
    private var lastStatusBgKey: String = ""

    private val hideStatusRunnable = Runnable {
        statusPill?.visibility = View.GONE
        lastActiveStatusSignature = ""
    }

    private val hideTaskCardRunnable = Runnable {
        val plan = engine.state.value.activeTaskPlan
        if (plan != null && !plan.isActive && plan.status != TaskRunStatus.FAILED) {
            dismissedTaskId = plan.id
            taskCard?.visibility = View.GONE
            engine.dismissActiveTaskPlan()
        }
    }

    override fun onCreate() {
        super.onCreate()
        runCatching {
            engine = JarvisEngine.getInstance(applicationContext)
            windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            dockedRight = engine.isOverlayDockedRight()
            createNotificationChannel()
            startForegroundSafely(engine.state.value)

            if (windowManager == null) {
                engine.logUiMessage(LogLevel.ERROR, "WindowManager unavailable. Floating Jarvis Orb stopped.")
                stopSelf()
                return
            }

            if (!Settings.canDrawOverlays(this)) {
                engine.logUiMessage(LogLevel.ERROR, "Overlay permission missing. Floating Jarvis Orb stopped.")
                stopSelf()
                return
            }

            attachOverlayView()
            engine.setOverlayRunning(true, micFgsActive)
            engine.logUiMessage(
                LogLevel.INFO,
                "Floating Jarvis HUD started (${if (micFgsActive) "BG Mic FGS active" else "specialUse FGS"}). Tap orb to speak or HUD for controls."
            )
            observeEngineState()
            observeTapReticleEvents()
        }.onFailure { err ->
            JarvisApplication.saveDiagnosticMessage(
                applicationContext,
                "OverlayCreate",
                err.message ?: err.javaClass.simpleName
            )
            runCatching {
                createNotificationChannel()
                if (!foregroundStartedOnce) {
                    val fallback = buildMinimalFallbackNotification()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        startForeground(
                            NOTIFICATION_ID,
                            fallback,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, fallback)
                    }
                    foregroundStartedOnce = true
                }
            }
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runCatching {
            if (!::engine.isInitialized) {
                engine = JarvisEngine.getInstance(applicationContext)
            }
            val action = intent?.action
            if (action == ACTION_STOP) {
                engine.logUiMessage(LogLevel.INFO, "Floating Jarvis Orb stopped from notification.")
                stopSelf()
                return START_NOT_STICKY
            }
            if (!foregroundStartedOnce) {
                createNotificationChannel()
                startForegroundSafely(engine.state.value)
            }
            when (action) {
                ACTION_CANCEL_CMD -> {
                    engine.cancelCurrentCommand()
                    showTemporaryStatus("Command stopped — Ready", isError = false, autoHide = true)
                }
                ACTION_LISTEN -> {
                    if (hudExpanded) toggleHudExpanded()
                    engine.toggleVoiceListening()
                }
                ACTION_TOGGLE_CAST -> {
                    engine.setScreenCastEnabled(!engine.state.value.screenCastEnabled)
                }
                ACTION_TOGGLE_AUTOLISTEN -> {
                    engine.toggleHandsFreeMode(!engine.state.value.handsFreeMode)
                }
                ACTION_REFRESH_FGS -> {
                    if (!micFgsBlockedByOs) {
                        startForegroundSafely(engine.state.value)
                        engine.setOverlayRunning(true, micFgsActive)
                        engine.logUiMessage(
                            LogLevel.INFO,
                            "Refreshed foreground service (BG Mic FGS=${if (micFgsActive) "ON" else "OFF"})."
                        )
                    }
                }
            }
        }.onFailure { err ->
            JarvisApplication.saveDiagnosticMessage(
                applicationContext,
                "OverlayCmd",
                err.message ?: err.javaClass.simpleName
            )
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        mainHandler.removeCallbacks(hideStatusRunnable)
        mainHandler.removeCallbacks(hideTaskCardRunnable)
        snapAnimator?.cancel()
        snapAnimator = null
        orbView?.stopAnimationLoop()
        detachTapReticle()
        scope.cancel()
        detachOverlayView()
        if (::engine.isInitialized) {
            engine.setOverlayRunning(false, false)
        }
        super.onDestroy()
    }

    private fun startForegroundSafely(state: AssistantUiState) {
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val notification = runCatching { buildNotification(state) }
            .getOrElse { buildMinimalFallbackNotification() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val tryMic = hasMic && !micFgsBlockedByOs
            val preferredType = if (tryMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            try {
                startForeground(NOTIFICATION_ID, notification, preferredType)
                micFgsActive = tryMic
                foregroundStartedOnce = true
            } catch (t: Throwable) {
                micFgsActive = false
                if (tryMic) micFgsBlockedByOs = true
                runCatching {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                    foregroundStartedOnce = true
                }.onFailure { fallbackErr ->
                    JarvisApplication.saveDiagnosticMessage(
                        applicationContext,
                        "OverlayFGS",
                        "Blocked by OS (${t.javaClass.simpleName}/${fallbackErr.javaClass.simpleName})"
                    )
                    if (::engine.isInitialized) {
                        engine.logUiMessage(
                            LogLevel.ERROR,
                            "Overlay foreground service blocked by OS (${t.javaClass.simpleName}/${fallbackErr.javaClass.simpleName})."
                        )
                    }
                    if (!foregroundStartedOnce) {
                        stopSelf()
                    }
                }
            }
        } else {
            micFgsActive = hasMic
            runCatching {
                startForeground(NOTIFICATION_ID, notification)
                foregroundStartedOnce = true
            }.onFailure { err ->
                JarvisApplication.saveDiagnosticMessage(
                    applicationContext,
                    "OverlayFGS",
                    err.message ?: err.javaClass.simpleName
                )
                if (::engine.isInitialized) {
                    engine.logUiMessage(
                        LogLevel.ERROR,
                        "Overlay foreground start failed: ${err.message ?: err.javaClass.simpleName}"
                    )
                }
                if (!foregroundStartedOnce) {
                    stopSelf()
                }
            }
        }
    }

    private fun buildMinimalFallbackNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_jarvis)
            .setContentTitle("Jarvis")
            .setContentText("Floating assistant active")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createNotificationChannel() {
        runCatching {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(state: AssistantUiState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val commandBusy = state.isListening || state.isProcessing || state.isSpeaking || state.pendingConfirmation != null
        val showCancelNotif = commandBusy && state.showCancelCommandButton
        val firstActionIntent = Intent(this, JarvisOverlayService::class.java).apply {
            action = if (showCancelNotif) ACTION_CANCEL_CMD else ACTION_LISTEN
        }
        val firstActionPending = PendingIntent.getService(
            this,
            if (showCancelNotif) 3 else 2,
            firstActionIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val castIntent = Intent(this, JarvisOverlayService::class.java).apply {
            action = ACTION_TOGGLE_CAST
        }
        val castPending = PendingIntent.getService(
            this,
            4,
            castIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, JarvisOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val statusText = when {
            state.sensitiveAppActive -> "Paused for banking/UPI safety shield"
            state.isScreenRecording -> "● REC ${ScreenCaptureUtils.formatDuration(state.screenRecordingDurationSec)} · Say 'stop recording' anytime"
            state.totalStepsCount > 1 && state.activeStepIndex > 0 ->
                "Step ${state.activeStepIndex}/${state.totalStepsCount}: ${state.activeStepSummary}"
            state.isListening && state.isHearingSpeech -> "Hearing your voice..."
            state.isListening && state.isAutoListenQuietCycle -> "Auto-Listen ON · Speak anytime"
            state.isListening -> if (state.screenCastEnabled) "Vision listening... Speak now" else "Listening... Speak now"
            state.isProcessing -> if (state.screenCastEnabled) "Analyzing screen + command..." else "Thinking with Gemini..."
            state.isSpeaking -> "Speaking reply..."
            state.isWakeWordStandbyActive -> "Say 'Jarvis' or tap Speak"
            state.screenCastEnabled -> "Screen Cast LIVE · Tap Speak over any app"
            state.handsFreeMode -> "Auto-Listen ON · Speak anytime"
            micFgsActive -> "Ready (BG Mic active) · Tap Speak"
            else -> getString(R.string.overlay_notification_body)
        }

        val castLabel = if (state.screenCastEnabled) "Cast ON" else "Cast"
        val firstActionLabel = if (showCancelNotif) "Cancel Cmd" else "Speak"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_jarvis)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(statusText)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, firstActionLabel, firstActionPending)
            .addAction(0, castLabel, castPending)
            .addAction(0, "Stop Orb", stopPending)
            .build()
    }

    private fun updateNotificationIfNeeded(state: AssistantUiState) {
        val hasPending = state.pendingConfirmation != null
        val signature = "${state.sensitiveAppActive}|${state.isScreenRecording}|${state.screenRecordingDurationSec}|${state.isListening}|${state.isHearingSpeech}|${state.isAutoListenQuietCycle}|${state.isProcessing}|${state.isSpeaking}|$hasPending|${state.showCancelCommandButton}|${state.isWakeWordStandbyActive}|${state.activeStepIndex}|${state.totalStepsCount}|${state.screenCastEnabled}|${state.handsFreeMode}|$micFgsActive"
        if (signature == lastNotificationSignature) return
        val nowMs = SystemClock.uptimeMillis()
        if (lastNotificationPostMs > 0L && (nowMs - lastNotificationPostMs) < 350L) return
        lastNotificationPostMs = nowMs
        lastNotificationSignature = signature
        scope.launch(Dispatchers.IO) {
            runCatching {
                val nm = getSystemService(NotificationManager::class.java) ?: return@launch
                nm.notify(NOTIFICATION_ID, buildNotification(state))
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlayView() {
        val dockGravity = if (dockedRight) Gravity.END else Gravity.START
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = dockGravity
            clipChildren = false
            clipToPadding = false
        }

        // Confirmation card for guarded actions (Mark-85 Stark dark glass)
        val confirmBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5071326"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#00E5FF"))
            }
            elevation = dp(10).toFloat()
        }
        val cTitle = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E6F7FF"))
        }
        val cDetail = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#7FB3D5"))
            maxLines = 3
        }
        val confirmBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(8), 0, 0)
        }
        val cancelBtn = Button(this).apply {
            text = "Cancel"
            textSize = 10.5f
            setTextColor(Color.parseColor("#7FB3D5"))
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(dp(6), 0, dp(6), 0)
            setOnClickListener { engine.dismissPendingAction() }
        }
        val allowSafeBtn = Button(this).apply {
            text = "Allow Safe"
            textSize = 10.5f
            visibility = View.GONE
            setTextColor(Color.parseColor("#00E5FF"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#042638"))
                cornerRadius = dp(8).toFloat()
                setStroke(dp(1), Color.parseColor("#00E5FF"))
            }
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { engine.disableConfirmAllAndExecutePending() }
        }
        val okBtn = Button(this).apply {
            text = "Confirm"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#030914"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00E5FF"))
                cornerRadius = dp(8).toFloat()
            }
            setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener { engine.confirmPendingAction() }
        }
        confirmBtnRow.addView(cancelBtn)
        confirmBtnRow.addView(
            allowSafeBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34)
            ).apply { marginEnd = dp(4) }
        )
        confirmBtnRow.addView(
            okBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34)
            )
        )
        confirmBox.addView(cTitle)
        confirmBox.addView(cDetail)
        confirmBox.addView(confirmBtnRow)

        // Expandable 268dp Floating Command HUD
        val panel = buildHudPanel()

        // Floating Gemini-style Step-by-Step Task Tracker Card (v9.6)
        val tCard = buildFloatingTaskCard()

        // Floating Gemini Live Screen Cast Insight Card (v9.9)
        val sInsightCard = buildFloatingInsightCard()

        // Tappable Apple Liquid Glass live status bubble
        val pill = TextView(this).apply {
            visibility = View.GONE
            maxWidth = dp(264)
            maxLines = 4
            ellipsize = TextUtils.TruncateAt.END
            textSize = 12f
            setLineSpacing(dp(2).toFloat(), 1.12f)
            setTextColor(Color.parseColor("#F1F9FF"))
            setPadding(dp(15), dp(10), dp(14), dp(10))
            background = LiquidGlassPillDrawable(
                accentColor = Color.parseColor("#38E8FF"),
                isError = false,
                density = resources.displayMetrics.density
            )
            elevation = dp(10).toFloat()
            setOnClickListener { toggleHudExpanded() }
        }

        // Docked Liquid-Plasma Orb (68dp) + sleek frosted glass toggle capsule
        val orbSize = dp(68)
        val orbHolder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            clipToPadding = false
        }
        val orb = JarvisMiniOrbView(this).apply {
            contentDescription = "Jarvis floating voice orb"
        }
        val hudChip = TextView(this).apply {
            text = "READY"
            gravity = Gravity.CENTER
            textSize = 8.6f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.06f
            setTextColor(Color.parseColor("#A5F3FC"))
            setPadding(dp(9), dp(2), dp(9), dp(2))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E607101E"))
                cornerRadius = dp(11).toFloat()
                setStroke(dp(1), Color.parseColor("#9938E8FF"))
            }
            elevation = dp(5).toFloat()
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                toggleHudExpanded()
            }
        }
        val taskChip = TextView(this).apply {
            text = "✦ TASK"
            gravity = Gravity.CENTER
            textSize = 8.5f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#F3CE7A"))
            setPadding(dp(8), dp(2), dp(8), dp(2))
            background = ChamferedHudButtonDrawable(
                fillColor = Color.argb(215, 10, 34, 48),
                strokeColor = Color.parseColor("#F3CE7A"),
                chamferPx = dp(5).toFloat()
            )
            elevation = dp(4).toFloat()
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                launchOrbTaskInput()
            }
            setOnLongClickListener {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                engine.startVoiceGuidedTask()
                true
            }
        }
        val stopCmdChip = TextView(this).apply {
            text = "✕ STOP"
            gravity = Gravity.CENTER
            textSize = 9.0f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#FFE4E6"))
            setPadding(dp(9), dp(3), dp(9), dp(3))
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE3B0B10"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor("#FF6B6B"))
            }
            elevation = dp(5).toFloat()
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                engine.cancelCurrentCommand()
                showTemporaryStatus("Command stopped — Ready", isError = false, autoHide = true)
            }
        }
        val recStopChip = TextView(this).apply {
            text = "■ REC 00:00"
            gravity = Gravity.CENTER
            textSize = 9.0f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#FFE4E6"))
            setPadding(dp(9), dp(3), dp(9), dp(3))
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE4A0A12"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor("#FF3B30"))
            }
            elevation = dp(5).toFloat()
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                engine.toggleScreenRecording()
            }
        }
        stopRecChip = recStopChip
        taskOrbChip = taskChip
        orbHolder.addView(orb, LinearLayout.LayoutParams(orbSize, orbSize))
        orbHolder.addView(
            hudChip,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(19)
            ).apply { topMargin = dp(2) }
        )
        orbHolder.addView(
            taskChip,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(19)
            ).apply { topMargin = dp(3) }
        )
        orbHolder.addView(
            stopCmdChip,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(3) }
        )
        orbHolder.addView(
            recStopChip,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(3) }
        )

        val confirmParams = LinearLayout.LayoutParams(
            dp(258),
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }

        val panelParams = LinearLayout.LayoutParams(
            dp(294),
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }

        val taskCardParams = LinearLayout.LayoutParams(
            dp(256),
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }

        val insightCardParams = LinearLayout.LayoutParams(
            dp(282),
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }

        val pillParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }

        val orbColParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        container.addView(confirmBox, confirmParams)
        container.addView(panel, panelParams)
        container.addView(tCard, taskCardParams)
        container.addView(sInsightCard, insightCardParams)
        container.addView(pill, pillParams)
        container.addView(orbHolder, orbColParams)

        val screenH = resources.displayMetrics.heightPixels
        val initialY = (screenH * engine.getOverlayYRatio()).toInt()
            .coerceIn(dp(28), screenH - orbSize - dp(48))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (dockedRight) Gravity.END else Gravity.START)
            x = dp(6)
            y = initialY
        }

        var dragStartRawX = 0f
        var dragStartRawY = 0f
        var dragStartWinX = 0
        var dragStartWinY = 0
        var moved = false
        var longPressTriggered = false
        val longPressRunnable = Runnable {
            longPressTriggered = true
            orb.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            engine.triggerEmergencyKillSwitch()
            showTemporaryStatus("Emergency STOP! Auto-Listen OFF.", isError = true, autoHide = true)
        }

        orb.setOnTouchListener { _, event ->
            val screenW = resources.displayMetrics.widthPixels
            val curScreenH = resources.displayMetrics.heightPixels
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    dragStartRawX = event.rawX
                    dragStartRawY = event.rawY
                    val curW = container.width.takeIf { it > 0 } ?: orbSize
                    dragStartWinX = if ((params.gravity and Gravity.END) == Gravity.END) {
                        screenW - curW - params.x
                    } else {
                        params.x
                    }
                    dragStartWinY = params.y
                    moved = false
                    longPressTriggered = false
                    mainHandler.postDelayed(longPressRunnable, 750L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - dragStartRawX).toInt()
                    val dy = (event.rawY - dragStartRawY).toInt()
                    if (abs(dx) > dp(8) || abs(dy) > dp(8)) {
                        if (!moved) {
                            moved = true
                            mainHandler.removeCallbacks(longPressRunnable)
                            params.gravity = Gravity.TOP or Gravity.START
                        }
                    }
                    if (moved) {
                        val curW = container.width.takeIf { it > 0 } ?: orbSize
                        params.x = (dragStartWinX + dx).coerceIn(0, (screenW - curW).coerceAtLeast(0))
                        params.y = (dragStartWinY + dy).coerceIn(dp(24), (curScreenH - orbSize - dp(32)).coerceAtLeast(dp(24)))
                        runCatching { windowManager?.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (moved) {
                        val curW = container.width.takeIf { it > 0 } ?: orbSize
                        val centerX = params.x + curW / 2
                        val snapToRight = centerX >= screenW / 2
                        snapToEdge(container, params, snapToRight, screenW, curW, curScreenH, orbSize)
                    } else if (!longPressTriggered) {
                        orb.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (hudExpanded) toggleHudExpanded()
                        val st = engine.state.value
                        if (st.isProcessing || st.isSpeaking) {
                            engine.cancelCurrentCommand()
                            showTemporaryStatus("Command stopped — Ready", isError = false, autoHide = true)
                        } else {
                            engine.toggleVoiceListening()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    true
                }
                else -> false
            }
        }

        rootView = container
        orbColumn = orbHolder
        orbView = orb
        hudToggleChip = hudChip
        cancelCmdChip = stopCmdChip
        statusPill = pill
        hudPanel = panel
        confirmCard = confirmBox
        confirmTitle = cTitle
        confirmDetail = cDetail
        confirmAllowSafeBtn = allowSafeBtn
        layoutParams = params

        val wm = windowManager
        if (wm == null) {
            engine.logUiMessage(LogLevel.ERROR, "WindowManager unavailable — floating orb skipped.")
            stopSelf()
            return
        }
        runCatching {
            wm.addView(container, params)
        }.onFailure { e ->
            engine.logUiMessage(LogLevel.ERROR, "Failed to attach floating orb: ${e.message}")
            stopSelf()
        }
    }

    private fun snapToEdge(
        container: LinearLayout,
        params: WindowManager.LayoutParams,
        snapToRight: Boolean,
        screenW: Int,
        viewW: Int,
        screenH: Int,
        orbSize: Int
    ) {
        dockedRight = snapToRight
        engine.setOverlayDockedRight(snapToRight)
        val yRatio = (params.y.toFloat() / screenH.coerceAtLeast(1)).coerceIn(0.08f, 0.85f)
        engine.setOverlayYRatio(yRatio)

        val targetX = if (snapToRight) (screenW - viewW - dp(6)).coerceAtLeast(0) else dp(6)
        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { va ->
                params.x = va.animatedValue as Int
                runCatching { windowManager?.updateViewLayout(container, params) }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    applyDockGravity(container, params, snapToRight)
                }
            })
            start()
        }
    }

    private fun applyDockGravity(
        container: LinearLayout,
        params: WindowManager.LayoutParams,
        toRight: Boolean
    ) {
        container.gravity = if (toRight) Gravity.END else Gravity.START
        params.gravity = Gravity.TOP or (if (toRight) Gravity.END else Gravity.START)
        params.x = dp(6)
        runCatching { windowManager?.updateViewLayout(container, params) }
    }

    private fun toggleHudExpanded() {
        hudExpanded = !hudExpanded
        hudPanel?.visibility = if (hudExpanded) View.VISIBLE else View.GONE
        hudToggleChip?.text = when {
            hudExpanded -> "▲"
            engine.state.value.screenCastEnabled -> "CAST"
            else -> "HUD"
        }
        if (hudExpanded) {
            mainHandler.removeCallbacks(hideStatusRunnable)
            statusPill?.visibility = View.GONE
            lastHudLiveKey = ""
        }
        renderState(engine.state.value)
        rootView?.let { rv ->
            if (::layoutParams.isInitialized) {
                applyDockGravity(rv, layoutParams, dockedRight)
            }
        }
    }

    private fun launchOrbTaskInput(mode: String = OrbTaskInputActivity.MODE_TASK) {
        if (hudExpanded) toggleHudExpanded()
        val intent = Intent(this, OrbTaskInputActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(OrbTaskInputActivity.EXTRA_MODE, mode)
        }
        runCatching { startActivity(intent) }
    }

    private fun openMainAppRoute(route: String?) {
        val launch = Intent(this@JarvisOverlayService, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!route.isNullOrBlank()) {
                putExtra(MainActivity.EXTRA_OPEN_ROUTE, route)
            }
        }
        runCatching { startActivity(launch) }
        if (hudExpanded) toggleHudExpanded()
    }

    private fun buildHudPanel(): LinearLayout {
        val initialCfg = engine.state.value.orbHudConfig
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = SciFiHudFrameDrawable(
                bgAlpha = initialCfg.computePanelBgAlpha(),
                density = resources.displayMetrics.density,
                drawCornerReticles = true
            )
            elevation = dp(12).toFloat()
        }

        // Header row: J.A.R.V.I.S. · Mr.Amit | pill badge | spacer | ⚙ | waveform mute | ✕
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = TextView(this).apply {
            text = "J.A.R.V.I.S. · Mr.Amit"
            textSize = 10.5f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#E8FDFF"))
            letterSpacing = 0.04f
            maxLines = 1
        }
        val badgeTv = TextView(this).apply {
            text = "READY"
            textSize = 8.0f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#2BF0B8"))
            setPadding(dp(6), dp(2), dp(6), dp(2))
            background = ChamferedHudButtonDrawable(
                fillColor = Color.argb(180, 6, 48, 44),
                strokeColor = Color.parseColor("#2BF0B8"),
                chamferPx = dp(4).toFloat()
            )
        }
        val spacer = View(this)
        val gearTv = TextView(this).apply {
            text = "⚙"
            textSize = 13.5f
            setTextColor(Color.parseColor("#7CEFFF"))
            setPadding(dp(5), dp(1), dp(5), dp(1))
            contentDescription = "Customize Orb HUD"
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                openMainAppRoute(MainActivity.ROUTE_ORB_CUSTOMIZER)
            }
        }
        val muteIcon = CyanWaveformIconView(this).apply {
            contentDescription = "Mute or unmute voice"
            isMuted = engine.state.value.isMuted
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                engine.toggleMute()
            }
        }
        val closeTv = TextView(this).apply {
            text = "✕"
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#8CF7FF"))
            setPadding(dp(6), dp(1), dp(2), dp(1))
            setOnClickListener { toggleHudExpanded() }
        }
        header.addView(titleTv)
        header.addView(
            badgeTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(5) }
        )
        header.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        header.addView(gearTv)
        header.addView(
            muteIcon,
            LinearLayout.LayoutParams(dp(22), dp(18)).apply { leftMargin = dp(2); rightMargin = dp(2) }
        )
        header.addView(closeTv)
        card.addView(header)

        // Translucent cyan-glass live transcript / status inset box
        val transcriptTv = TextView(this).apply {
            text = "Tap Speak, Task, or Scan to control this screen."
            textSize = 10.5f
            setTextColor(Color.parseColor("#ECFDFF"))
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = ChamferedHudButtonDrawable(
                fillColor = Color.argb(170, 5, 38, 48),
                strokeColor = Color.parseColor("#42E9FF"),
                chamferPx = dp(6).toFloat()
            )
        }
        card.addView(
            transcriptTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(7); bottomMargin = dp(7) }
        )

        // Live Screen Cast Gemini Quick Vision Bar (visible when Cast ON)
        val castBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = ChamferedHudButtonDrawable(
                fillColor = Color.argb(180, 14, 34, 48),
                strokeColor = Color.parseColor("#F3CE7A"),
                chamferPx = dp(6).toFloat()
            )
        }
        val castLabelTv = TextView(this).apply {
            text = "● GEMINI LIVE CAST · HD VISION"
            textSize = 8.4f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#F3CE7A"))
            maxLines = 1
        }
        val castChipsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, 0)
        }
        val castChipFill = Color.argb(190, 10, 42, 58)
        val castChipStroke = Color.parseColor("#38BDF8")
        castChipsRow.addView(
            makeChamferedBtn("✦ Ask", castChipFill, Color.parseColor("#F3CE7A"), "#FFF3CD", 8.2f) {
                launchOrbTaskInput(OrbTaskInputActivity.MODE_ASK_SCREEN)
            },
            weightParams(endMargin = 3)
        )
        castChipsRow.addView(
            makeChamferedBtn("Explain", castChipFill, castChipStroke, "#E4FBFF", 8.2f) {
                if (hudExpanded) toggleHudExpanded()
                engine.askAboutLiveScreen("Is screen ko detail me samjhao.", useGoogleSearch = true, speakSummary = true)
            },
            weightParams(endMargin = 3)
        )
        castChipsRow.addView(
            makeChamferedBtn("Solve", castChipFill, Color.parseColor("#A78BFA"), "#EDE9FE", 8.2f) {
                if (hudExpanded) toggleHudExpanded()
                engine.askAboutLiveScreen("Is screen par jo question ya problem hai use step-by-step solve karo.", useGoogleSearch = true, speakSummary = true)
            },
            weightParams(endMargin = 3)
        )
        castChipsRow.addView(
            makeChamferedBtn("OCR", castChipFill, castChipStroke, "#E4FBFF", 8.2f) {
                if (hudExpanded) toggleHudExpanded()
                engine.askAboutLiveScreen("Is screen par likha saara text exact extract karo.", useGoogleSearch = false, speakSummary = false)
            },
            weightParams(endMargin = 3)
        )
        castChipsRow.addView(
            makeChamferedBtn("Trans", castChipFill, castChipStroke, "#E4FBFF", 8.2f) {
                if (hudExpanded) toggleHudExpanded()
                engine.askAboutLiveScreen("Is screen ke content ko simple Hindi me translate aur explain karo.", useGoogleSearch = false, speakSummary = true)
            },
            weightParams(endMargin = 0)
        )
        castBar.addView(castLabelTv)
        castBar.addView(castChipsRow)
        liveCastBar = castBar
        liveCastLabelTv = castLabelTv
        card.addView(
            castBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        )

        // Cancel command banner (shown only when busy & enabled)
        val cancelCmdBtn = TextView(this).apply {
            text = "✕ Cancel Current Command"
            gravity = Gravity.CENTER
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FFE4E6"))
            setPadding(dp(6), dp(5), dp(6), dp(5))
            visibility = View.GONE
            background = ChamferedHudButtonDrawable(
                fillColor = Color.argb(200, 90, 16, 26),
                strokeColor = Color.parseColor("#FF5C6C"),
                chamferPx = dp(6).toFloat()
            )
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                engine.cancelCurrentCommand()
            }
        }
        card.addView(
            cancelCmdBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        )

        // Scrollable customizable buttons container
        val buttonsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val buttonsScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(
                buttonsContainer,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
        card.addView(
            buttonsScroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Colored circular dot status legend (matching reference HUD photo)
        val legendRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(4))
        }
        legendRow.addView(makeLegendDotItem("#10F088", "Listen"))
        legendRow.addView(makeLegendDotItem("#FF9F1C", "Think"))
        legendRow.addView(makeLegendDotItem("#C084FC", "Output"))
        legendRow.addView(makeLegendDotItem("#FF3B4E", "Stop"))
        card.addView(
            legendRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Centered chamfered Hide Floating Orb button (flanked by bottom-corner reticles)
        val hideBtnWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(1))
        }
        val hideBtn = TextView(this).apply {
            text = "Hide Floating Orb"
            gravity = Gravity.CENTER
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E8FDFF"))
            setPadding(dp(18), dp(6), dp(18), dp(6))
            background = ChamferedHudButtonDrawable(
                fillColor = Color.argb(185, 8, 52, 54),
                strokeColor = Color.parseColor("#3BF2D8"),
                chamferPx = dp(6).toFloat()
            )
            setOnClickListener {
                engine.logUiMessage(LogLevel.INFO, "Floating Jarvis Orb hidden from HUD.")
                stopSelf()
            }
        }
        hideBtnWrap.addView(hideBtn)
        card.addView(
            hideBtnWrap,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        hudBadge = badgeTv
        hudTranscript = transcriptTv
        hudButtonsContainer = buttonsContainer
        hudLegendRow = legendRow
        btnCancelCmdHud = cancelCmdBtn
        btnHeaderMute = muteIcon
        rebuildHudButtons(initialCfg, engine.state.value.linkedApps)
        return card
    }

    private fun makeLegendDotItem(hexColor: String, label: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), 0, dp(5), 0)
            val dot = View(this@JarvisOverlayService).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(hexColor))
                }
            }
            val tv = TextView(this@JarvisOverlayService).apply {
                text = label
                textSize = 8.8f
                setTextColor(Color.parseColor("#B6E7F2"))
                setPadding(dp(4), 0, 0, 0)
            }
            addView(dot, LinearLayout.LayoutParams(dp(7), dp(7)))
            addView(tv)
        }
    }

    private fun rebuildHudButtons(config: OrbHudConfig, linkedApps: List<LinkedAppItem>) {
        val container = hudButtonsContainer ?: return
        container.removeAllViews()
        btnSpeak = null
        btnCast = null
        btnAuto = null
        btnShotHud = null
        btnRecHud = null

        val btnAlpha = config.computeButtonBgAlpha()
        val tealFill = Color.argb(btnAlpha, 6, 56, 52)
        val tealStroke = Color.parseColor("#2BF5CE")
        val killFill = Color.argb((btnAlpha + 12).coerceIn(0, 255), 96, 15, 28)
        val killStroke = Color.parseColor("#FF4255")
        val taskFill = Color.argb(btnAlpha, 12, 42, 64)
        val taskStroke = Color.parseColor("#F3CE7A")

        fun addRow(views: List<View>, topMarginDp: Int = 5) {
            if (views.isEmpty()) return
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            views.forEachIndexed { idx, v ->
                val endM = if (idx < views.lastIndex) 4 else 0
                row.addView(v, weightParams(endMargin = endM))
            }
            container.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(topMarginDp) }
            )
        }

        // Check if user is on the clean 4-option default (no extra built-ins/customs/pinned apps).
        val coreSet = setOf(OrbHudButtonId.SPEAK, OrbHudButtonId.CAST, OrbHudButtonId.AUTO, OrbHudButtonId.KILL)
        val hasExtraBuiltIns = config.enabledBuiltIns.any { it !in coreSet }
        val hasPinnedApps = linkedApps.any { it.enabled && it.pinnedToOrb }
        val coreOnlyMode = !hasExtraBuiltIns && config.customButtons.isEmpty() && !hasPinnedApps

        // 1. Primary Row (Speak | Cast | Auto | KILL) — 2x2 spacious grid when clean default mode is active
        val primaryPadV = if (coreOnlyMode) 10 else 6
        val primaryTextSp = if (coreOnlyMode) 11.2f else 9.6f
        val primaryViews = listOf(
            OrbHudButtonId.SPEAK,
            OrbHudButtonId.CAST,
            OrbHudButtonId.AUTO,
            OrbHudButtonId.KILL
        ).filter { config.isBuiltInEnabled(it) }.map { id ->
            val v = when (id) {
                OrbHudButtonId.SPEAK -> makeChamferedBtn("🎙 Speak", tealFill, tealStroke, "#ECFDFF", primaryTextSp) {
                    if (hudExpanded) toggleHudExpanded()
                    engine.toggleVoiceListening()
                }.also { btnSpeak = it }
                OrbHudButtonId.CAST -> makeChamferedBtn("✦ Cast", Color.argb(btnAlpha, 12, 38, 66), Color.parseColor("#60A5FA"), "#EFF6FF", primaryTextSp) {
                    engine.setScreenCastEnabled(!engine.state.value.screenCastEnabled)
                }.also { btnCast = it }
                OrbHudButtonId.AUTO -> makeChamferedBtn("∞ Auto", Color.argb(btnAlpha, 8, 52, 42), Color.parseColor("#34D399"), "#ECFDF5", primaryTextSp) {
                    engine.toggleHandsFreeMode(!engine.state.value.handsFreeMode)
                }.also { btnAuto = it }
                else -> makeChamferedBtn("✕ KILL", killFill, killStroke, "#FFE4E8", primaryTextSp) {
                    engine.triggerEmergencyKillSwitch()
                }
            }
            v.setPadding(dp(4), dp(primaryPadV), dp(4), dp(primaryPadV))
            v
        }
        if (coreOnlyMode && primaryViews.size >= 3) {
            primaryViews.chunked(2).forEachIndexed { idx, pair ->
                addRow(pair, topMarginDp = if (idx == 0) 0 else 7)
            }
        } else {
            addRow(primaryViews, topMarginDp = 0)
        }

        // 2. Tasks & Linked Apps Row (wide chamfered gold-cyan buttons)
        val taskAppViews = listOf(
            OrbHudButtonId.VOICE_TASK,
            OrbHudButtonId.TYPE_TASK,
            OrbHudButtonId.ASK_SCREEN,
            OrbHudButtonId.CHAT,
            OrbHudButtonId.LINKED_APPS
        ).filter { config.isBuiltInEnabled(it) }.map { id ->
            when (id) {
                OrbHudButtonId.VOICE_TASK -> makeChamferedBtn("✦ Voice Task", taskFill, taskStroke, "#FFF3CD", 9.4f) {
                    if (hudExpanded) toggleHudExpanded()
                    engine.startVoiceGuidedTask()
                }
                OrbHudButtonId.TYPE_TASK -> makeChamferedBtn("✦ Type Task", taskFill, taskStroke, "#FFF3CD", 9.4f) {
                    launchOrbTaskInput(OrbTaskInputActivity.MODE_TASK)
                }
                OrbHudButtonId.ASK_SCREEN -> makeChamferedBtn("✦ Ask Screen", Color.argb(btnAlpha, 16, 46, 52), taskStroke, "#FFF3CD", 9.4f) {
                    launchOrbTaskInput(OrbTaskInputActivity.MODE_ASK_SCREEN)
                }
                OrbHudButtonId.CHAT -> makeChamferedBtn("💬 Chat", taskFill, Color.parseColor("#6CF5FF"), "#E4FBFF", 9.4f) {
                    openMainAppRoute(MainActivity.ROUTE_CHAT)
                }
                else -> makeChamferedBtn("Linked Apps", taskFill, Color.parseColor("#4CEEFF"), "#D8FAFF", 9.4f) {
                    openMainAppRoute(MainActivity.ROUTE_LINKED_APPS)
                }
            }
        }
        taskAppViews.chunked(2).forEach { chunk -> addRow(chunk, topMarginDp = 5) }

        // 3. Utility Controls & Navigation (4 per row)
        val utilityIds = listOf(
            OrbHudButtonId.SCAN,
            OrbHudButtonId.REMINDER,
            OrbHudButtonId.NOTES,
            OrbHudButtonId.TORCH,
            OrbHudButtonId.VOL_UP,
            OrbHudButtonId.VOL_DOWN,
            OrbHudButtonId.BACK,
            OrbHudButtonId.HOME,
            OrbHudButtonId.RECENTS,
            OrbHudButtonId.SCROLL_DOWN,
            OrbHudButtonId.SWIPE_LEFT,
            OrbHudButtonId.SWIPE_RIGHT,
            OrbHudButtonId.PLAY_PAUSE,
            OrbHudButtonId.OPEN_APP
        ).filter { config.isBuiltInEnabled(it) }
        val utilityViews = utilityIds.map { id ->
            val btnStroke = if (id == OrbHudButtonId.NOTES) Color.parseColor("#FFD60A") else tealStroke
            val btnText = if (id == OrbHudButtonId.NOTES) "#FFF7CC" else "#B5FFF0"
            makeChamferedBtn(id.defaultLabel, tealFill, btnStroke, btnText, 8.8f) {
                when (id) {
                    OrbHudButtonId.SCAN -> {
                        if (hudExpanded) toggleHudExpanded()
                        engine.askAboutLiveScreen("Is screen par kya dikh raha hai? Short me batao.", useGoogleSearch = false, speakSummary = true)
                    }
                    OrbHudButtonId.REMINDER -> openMainAppRoute(MainActivity.ROUTE_REMINDERS)
                    OrbHudButtonId.NOTES -> openMainAppRoute(MainActivity.ROUTE_NOTES)
                    OrbHudButtonId.TORCH -> engine.runQuickCommand("torch toggle")
                    OrbHudButtonId.VOL_UP -> engine.runQuickCommand("volume up")
                    OrbHudButtonId.VOL_DOWN -> engine.runQuickCommand("volume down")
                    OrbHudButtonId.BACK -> engine.runQuickCommand("go back")
                    OrbHudButtonId.HOME -> engine.runQuickCommand("go home")
                    OrbHudButtonId.RECENTS -> engine.runQuickCommand("recents kholo")
                    OrbHudButtonId.SCROLL_DOWN -> engine.runQuickCommand("scroll down")
                    OrbHudButtonId.SWIPE_LEFT -> engine.runQuickCommand("swipe left")
                    OrbHudButtonId.SWIPE_RIGHT -> engine.runQuickCommand("swipe right")
                    OrbHudButtonId.PLAY_PAUSE -> engine.runQuickCommand("play pause")
                    OrbHudButtonId.OPEN_APP -> openMainAppRoute(null)
                    else -> Unit
                }
            }
        }
        utilityViews.chunked(4).forEach { chunk -> addRow(chunk, topMarginDp = 5) }

        // 4. Capture Row (3D Scan | Screenshot | Screen Rec)
        val captureViews = listOf(
            OrbHudButtonId.SCANNER,
            OrbHudButtonId.SCREENSHOT,
            OrbHudButtonId.SCREEN_REC
        ).filter { config.isBuiltInEnabled(it) }.map { id ->
            when (id) {
                OrbHudButtonId.SCANNER -> makeChamferedBtn("3D Scan", Color.argb(btnAlpha, 8, 44, 62), Color.parseColor("#64D2FF"), "#E4F9FF", 9.2f) {
                    if (hudExpanded) toggleHudExpanded()
                    val orbScanIntent = Intent(this@JarvisOverlayService, OrbQuickScanActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(OrbQuickScanActivity.EXTRA_MODE, "lidar")
                        putExtra(OrbQuickScanActivity.EXTRA_AUTO_CAPTURE, false)
                    }
                    runCatching { startActivity(orbScanIntent) }
                }.also { scanBtn ->
                    scanBtn.setOnLongClickListener {
                        scanBtn.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        openMainAppRoute(MainActivity.ROUTE_SCANNER)
                        true
                    }
                }
                OrbHudButtonId.SCREENSHOT -> makeChamferedBtn("Screenshot", tealFill, tealStroke, "#ECFFF8", 9.2f) {
                    if (hudExpanded) toggleHudExpanded()
                    mainHandler.removeCallbacks(hideStatusRunnable)
                    statusPill?.visibility = View.GONE
                    mainHandler.postDelayed({
                        engine.triggerVoiceScreenshot()
                    }, 260L)
                }.also { btnShotHud = it }
                else -> makeChamferedBtn("Screen Rec", tealFill, Color.parseColor("#C084FC"), "#F3E8FF", 9.2f) {
                    val starting = !engine.state.value.isScreenRecording
                    if (starting && hudExpanded) toggleHudExpanded()
                    engine.toggleScreenRecording()
                }.also { btnRecHud = it }
            }
        }
        addRow(captureViews, topMarginDp = 5)

        // 5. Custom Shortcut Buttons + Pinned Personal Linked Apps (2 per row)
        val customViews = mutableListOf<View>()
        val existingPkgs = mutableSetOf<String>()
        config.customButtons.forEach { btn ->
            if (btn.linkedPackage.isNotBlank()) existingPkgs.add(btn.linkedPackage.lowercase())
            val label = if (btn.isTaskMode) "✦ ${btn.label}" else btn.label
            customViews.add(
                makeChamferedBtn(label, taskFill, if (btn.isTaskMode) taskStroke else Color.parseColor("#4CEEFF"), "#E8FDFF", 9.2f) {
                    if (hudExpanded) toggleHudExpanded()
                    when {
                        btn.isTaskMode && btn.command.isNotBlank() -> engine.startGuidedTask(btn.command)
                        btn.command.isNotBlank() -> engine.runQuickCommand(btn.command)
                        btn.linkedPackage.isNotBlank() -> engine.openLinkedApp(btn.linkedPackage)
                    }
                }
            )
        }
        linkedApps.filter { it.enabled && it.pinnedToOrb && it.packageName.lowercase() !in existingPkgs }.take(6).forEach { app ->
            val v = makeChamferedBtn("⊕ ${app.displayLabel}", Color.argb(btnAlpha, 6, 44, 58), Color.parseColor("#4CEEFF"), "#D8FAFF", 9.2f) {
                if (hudExpanded) toggleHudExpanded()
                engine.openLinkedApp(app.packageName)
            }
            v.setOnLongClickListener {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                if (hudExpanded) toggleHudExpanded()
                engine.readLinkedAppInfo(app.packageName)
                true
            }
            customViews.add(v)
        }
        customViews.chunked(2).forEach { chunk -> addRow(chunk, topMarginDp = 5) }

        hudLegendRow?.visibility = if (config.showLegend) View.VISIBLE else View.GONE
        hudPanel?.background = SciFiHudFrameDrawable(
            bgAlpha = config.computePanelBgAlpha(),
            density = resources.displayMetrics.density,
            drawCornerReticles = true
        )
    }

    private fun makeChamferedBtn(
        label: String,
        fillColor: Int,
        strokeColor: Int,
        textColorHex: String,
        textSizeSp: Float,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = textSizeSp
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(textColorHex))
            setPadding(dp(3), dp(6), dp(3), dp(6))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            background = ChamferedHudButtonDrawable(
                fillColor = fillColor,
                strokeColor = strokeColor,
                chamferPx = dp(6).toFloat()
            )
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
        }
    }

    private fun makeRoundedBg(bgHex: String, strokeHex: String, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(bgHex))
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), Color.parseColor(strokeHex))
        }
    }

    private fun weightParams(endMargin: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f
        ).apply {
            marginEnd = dp(endMargin)
        }
    }

    private fun buildFloatingTaskCard(): LinearLayout {
        val cfg = engine.state.value.orbHudConfig
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = SciFiHudFrameDrawable(
                bgAlpha = cfg.computePanelBgAlpha(),
                density = resources.displayMetrics.density,
                drawCornerReticles = false
            )
            elevation = dp(10).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                taskCardExpanded = !taskCardExpanded
                lastTaskCardKey = ""
                renderFloatingTaskCard(engine.state.value)
            }
        }
        val titleTv = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#ECF8FF"))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val badgeTv = TextView(this).apply {
            textSize = 9f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E5FF"))
            setPadding(dp(6), dp(2), dp(6), dp(2))
            background = makeRoundedBg("#092236", "#F3CE7A", 8)
        }
        val chevTv = TextView(this).apply {
            text = "▾"
            textSize = 12f
            setTextColor(Color.parseColor("#94C7DC"))
            setPadding(dp(6), 0, dp(2), 0)
        }
        header.addView(titleTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(
            badgeTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(6) }
        )
        header.addView(chevTv)
        card.addView(header)

        // Thin proportional progress bar
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#24FFFFFF"))
                cornerRadius = dp(4).toFloat()
            }
        }
        val fill = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00E5FF"))
                cornerRadius = dp(4).toFloat()
            }
        }
        track.addView(fill, LinearLayout.LayoutParams(0, dp(4), 0.15f))
        track.addView(View(this), LinearLayout.LayoutParams(0, dp(4), 0.85f))
        card.addView(
            track,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(4)
            ).apply { topMargin = dp(6); bottomMargin = dp(6) }
        )

        val stepsBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        card.addView(stepsBox)

        val footerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(6), 0, 0)
        }
        val retryBtn = TextView(this).apply {
            text = "↻ Retry"
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(9), dp(4), dp(9), dp(4))
            visibility = View.GONE
            background = ChamferedHudButtonDrawable(
                fillColor = Color.argb(200, 6, 62, 54),
                strokeColor = Color.parseColor("#2BF5CE"),
                chamferPx = dp(5).toFloat()
            )
            setTextColor(Color.parseColor("#DCFFF7"))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                engine.retryFailedTaskStep()
            }
        }
        val skipBtn = TextView(this).apply {
            text = "Skip ▸"
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(9), dp(4), dp(9), dp(4))
            visibility = View.GONE
            background = ChamferedHudButtonDrawable(
                fillColor = Color.argb(195, 16, 40, 62),
                strokeColor = Color.parseColor("#F3CE7A"),
                chamferPx = dp(5).toFloat()
            )
            setTextColor(Color.parseColor("#FFF0C2"))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                engine.skipFailedTaskStep()
            }
        }
        val actionBtn = TextView(this).apply {
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(9), dp(4), dp(9), dp(4))
            background = makeRoundedBg("#1B0D18", "#FF6B6B", 8)
            setTextColor(Color.parseColor("#FFE4E6"))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                val plan = engine.state.value.activeTaskPlan
                if (plan?.isActive == true) {
                    engine.cancelCurrentCommand()
                } else {
                    dismissedTaskId = plan?.id ?: -1L
                    mainHandler.removeCallbacks(hideTaskCardRunnable)
                    taskCard?.visibility = View.GONE
                    engine.dismissActiveTaskPlan()
                }
            }
        }
        footerRow.addView(
            retryBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(5) }
        )
        footerRow.addView(
            skipBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(5) }
        )
        footerRow.addView(actionBtn)
        card.addView(footerRow)

        taskCard = card
        taskCardTitle = titleTv
        taskCardBadge = badgeTv
        taskCardChevron = chevTv
        taskCardProgressFill = fill
        taskCardStepsBox = stepsBox
        taskCardRetryBtn = retryBtn
        taskCardSkipBtn = skipBtn
        taskCardActionBtn = actionBtn
        return card
    }

    private fun renderFloatingTaskCard(state: AssistantUiState) {
        val card = taskCard ?: return
        val plan: ActiveTaskPlan? = state.activeTaskPlan
        if (plan == null || plan.id == dismissedTaskId || engine.isUiVisible() || hudExpanded) {
            mainHandler.removeCallbacks(hideTaskCardRunnable)
            card.visibility = View.GONE
            return
        }

        val phasePair = JarvisVisualPhase.resolve(
            sensitiveAppActive = state.sensitiveAppActive,
            isStopped = state.killSwitchBanner != null,
            hasOverlayError = state.lastOverlayError.isNotBlank() && !engine.isUiVisible(),
            isListening = state.isListening,
            isHearingSpeech = state.isHearingSpeech,
            processingStage = state.processingStage,
            isProcessing = state.isProcessing,
            isMultiStepRunning = state.totalStepsCount > 1 && state.activeStepIndex > 0,
            isSpeaking = state.isSpeaking
        ).colors
        val accentArgb = when (plan.status) {
            TaskRunStatus.COMPLETED -> Color.parseColor("#10F088")
            TaskRunStatus.FAILED, TaskRunStatus.BLOCKED -> Color.parseColor("#FF4D5E")
            TaskRunStatus.CANCELLED -> Color.parseColor("#94A3B8")
            else -> phasePair.accentArgb.toInt()
        }

        val activeDetail = plan.activeStep?.detail.orEmpty()
        val renderKey = "${plan.id}|${plan.status}|${plan.completedCount}|${plan.totalCount}|${plan.activeStep?.index}|${plan.activeStep?.status}|$activeDetail|$taskCardExpanded|${state.showCancelCommandButton}|${state.canRetryFailedTask}|${state.canSkipFailedTask}|${state.orbHudConfig.opacityPercent}"
        if (renderKey != lastTaskCardKey) {
            lastTaskCardKey = renderKey
            card.background = SciFiHudFrameDrawable(
                bgAlpha = state.orbHudConfig.computePanelBgAlpha(),
                density = resources.displayMetrics.density,
                drawCornerReticles = false
            )
            taskCardTitle?.text = "✦ ${plan.title}"
            taskCardBadge?.text = when (plan.status) {
                TaskRunStatus.PLANNING -> "PLAN"
                TaskRunStatus.COMPLETED -> "✓ ${plan.totalCount}/${plan.totalCount}"
                TaskRunStatus.FAILED -> "RETRY"
                else -> "${plan.completedCount}/${plan.totalCount}"
            }
            taskCardBadge?.setTextColor(accentArgb)
            taskCardChevron?.text = if (taskCardExpanded) "▾" else "▸"

            val fill = taskCardProgressFill
            if (fill != null) {
                val track = fill.parent as? LinearLayout
                val frac = plan.progressFraction.coerceIn(0f, 1f).let {
                    if (plan.isActive && it < 0.08f) 0.08f else it
                }
                fill.background = GradientDrawable().apply {
                    setColor(accentArgb)
                    cornerRadius = dp(4).toFloat()
                }
                (fill.layoutParams as? LinearLayout.LayoutParams)?.weight = frac
                (track?.getChildAt(1)?.layoutParams as? LinearLayout.LayoutParams)?.weight = (1f - frac).coerceAtLeast(0.001f)
                track?.requestLayout()
            }

            val box = taskCardStepsBox
            box?.removeAllViews()
            if (taskCardExpanded && box != null) {
                val steps = plan.steps
                val rowsToShow = if (steps.size <= 4) {
                    steps
                } else {
                    val activeIdx = steps.indexOfFirst {
                        it.status == TaskStepStatus.RUNNING ||
                            it.status == TaskStepStatus.AWAITING_CONFIRMATION ||
                            it.status == TaskStepStatus.FAILED
                    }.takeIf { it >= 0 } ?: (steps.size - 1)
                    val start = (activeIdx - 1).coerceIn(0, (steps.size - 4).coerceAtLeast(0))
                    steps.subList(start, (start + 4).coerceAtMost(steps.size))
                }
                for (step in rowsToShow) {
                    val symbol = when (step.status) {
                        TaskStepStatus.COMPLETED -> "✓"
                        TaskStepStatus.RUNNING -> "◉"
                        TaskStepStatus.AWAITING_CONFIRMATION -> "?"
                        TaskStepStatus.FAILED, TaskStepStatus.BLOCKED -> "✕"
                        TaskStepStatus.SKIPPED -> "–"
                        TaskStepStatus.PENDING -> "○"
                    }
                    val rowColor = when (step.status) {
                        TaskStepStatus.COMPLETED -> Color.parseColor("#6EE7B7")
                        TaskStepStatus.RUNNING -> Color.parseColor("#7CF7FF")
                        TaskStepStatus.AWAITING_CONFIRMATION -> Color.parseColor("#FFE6A3")
                        TaskStepStatus.FAILED, TaskStepStatus.BLOCKED -> Color.parseColor("#FCA5A5")
                        else -> Color.parseColor("#94A3B8")
                    }
                    val tv = TextView(this).apply {
                        text = "$symbol  ${step.index}. ${step.title}"
                        textSize = 10f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setTextColor(rowColor)
                        setPadding(0, dp(2), 0, dp(1))
                    }
                    box.addView(tv)
                    if ((step.status == TaskStepStatus.RUNNING || step.status == TaskStepStatus.FAILED) &&
                        step.detail.isNotBlank()
                    ) {
                        val detailTv = TextView(this).apply {
                            text = "     ${step.detail}"
                            textSize = 8.8f
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            setTextColor(
                                if (step.status == TaskStepStatus.FAILED) Color.parseColor("#FECACA")
                                else Color.parseColor("#7CEEFF")
                            )
                            setPadding(0, 0, 0, dp(2))
                        }
                        box.addView(detailTv)
                    }
                }
            }

            val showRetry = plan.status == TaskRunStatus.FAILED && state.canRetryFailedTask
            val showSkip = showRetry && state.canSkipFailedTask
            taskCardRetryBtn?.visibility = if (showRetry) View.VISIBLE else View.GONE
            taskCardSkipBtn?.visibility = if (showSkip) View.VISIBLE else View.GONE

            val actionBtn = taskCardActionBtn
            if (actionBtn != null) {
                if (plan.isActive) {
                    actionBtn.visibility = if (state.showCancelCommandButton) View.VISIBLE else View.GONE
                    actionBtn.text = "✕ Stop"
                    actionBtn.setTextColor(Color.parseColor("#FFE4E6"))
                    actionBtn.background = makeRoundedBg("#3B0D14", "#FF6B6B", 8)
                } else {
                    actionBtn.visibility = View.VISIBLE
                    actionBtn.text = "Band Karein"
                    actionBtn.setTextColor(Color.parseColor("#E6F7FF"))
                    actionBtn.background = makeRoundedBg("#092236", "#4CEEFF", 8)
                }
            }
        }

        card.visibility = View.VISIBLE
        // Keep failed task card visible until user taps Retry / Skip / Band Karein.
        if (plan.isActive) {
            if (dismissedTaskId == plan.id) dismissedTaskId = -1L
            lastAutoHideTaskKey = ""
            mainHandler.removeCallbacks(hideTaskCardRunnable)
        } else if (plan.status != TaskRunStatus.FAILED) {
            val finishKey = "${plan.id}:${plan.status}"
            if (finishKey != lastAutoHideTaskKey) {
                lastAutoHideTaskKey = finishKey
                mainHandler.removeCallbacks(hideTaskCardRunnable)
                val delayMs = if (plan.status == TaskRunStatus.BLOCKED) 3500L else 2200L
                mainHandler.postDelayed(hideTaskCardRunnable, delayMs)
            }
        } else {
            mainHandler.removeCallbacks(hideTaskCardRunnable)
        }
    }

    private fun withAlphaArgb(argb: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(argb), Color.green(argb), Color.blue(argb))
    }

    private fun detachOverlayView() {
        val view = rootView ?: return
        rootView = null
        runCatching { windowManager?.removeView(view) }
    }

    private fun observeEngineState() {
        scope.launch {
            engine.state.collect { state ->
                runCatching {
                    renderState(state)
                }.onFailure { err ->
                    JarvisApplication.saveDiagnosticMessage(
                        applicationContext,
                        "OverlayRender",
                        err.message ?: err.javaClass.simpleName
                    )
                }
            }
        }
        scope.launch {
            engine.voiceRmsFlow.collect { rms ->
                orbView?.setLiveRms(rms)
            }
        }
    }

    private fun observeTapReticleEvents() {
        scope.launch {
            MyControlAccessibilityService.tapVisualEvent.collect { event ->
                if (event != null && event.timestampMs > lastTapTimestamp) {
                    lastTapTimestamp = event.timestampMs
                    runCatching { showTapReticle(event) }
                }
            }
        }
    }

    private fun showTapReticle(event: TapVisualEvent) {
        if (!Settings.canDrawOverlays(this)) return
        val wm = windowManager ?: return
        val sizePx = dp(76)
        val half = sizePx / 2
        val targetX = (event.xPx - half).toInt()
        val targetY = (event.yPx - half).toInt()

        val view = reticleView ?: StarkTapReticleView(this).also { rv ->
            val lp = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = targetX
                y = targetY
            }
            val added = runCatching { wm.addView(rv, lp) }.isSuccess
            if (!added) return
            reticleView = rv
            reticleParams = lp
        }

        reticleParams?.let { lp ->
            lp.x = targetX
            lp.y = targetY
            runCatching { wm.updateViewLayout(view, lp) }
        }
        view.visibility = View.VISIBLE
        view.playPulse {
            view.visibility = View.GONE
        }
    }

    private fun detachTapReticle() {
        val rv = reticleView ?: return
        reticleView = null
        reticleParams = null
        rv.cancelAnimation()
        runCatching { windowManager?.removeView(rv) }
    }

    private fun buildFloatingInsightCard(): LinearLayout {
        val cfg = engine.state.value.orbHudConfig
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = SciFiHudFrameDrawable(
                bgAlpha = cfg.computePanelBgAlpha().coerceAtLeast(210),
                density = resources.displayMetrics.density,
                drawCornerReticles = true
            )
            elevation = dp(12).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = TextView(this).apply {
            text = "✦ Gemini Screen Insight"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F3CE7A"))
        }
        val metaTv = TextView(this).apply {
            text = ""
            textSize = 8.5f
            setTextColor(Color.parseColor("#4CEEFF"))
            setPadding(dp(6), 0, dp(4), 0)
            maxLines = 1
        }
        val closeTv = TextView(this).apply {
            text = "✕"
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#94C7DC"))
            setPadding(dp(6), 0, dp(2), 0)
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                engine.dismissScreenInsight()
            }
        }
        header.addView(titleTv)
        header.addView(metaTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(closeTv)
        card.addView(header)

        val bodyScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        val bodyTv = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#ECFDFF"))
            setLineSpacing(dp(2).toFloat(), 1.15f)
            setPadding(0, dp(6), 0, dp(6))
        }
        bodyScroll.addView(
            bodyTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        card.addView(
            bodyScroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(150)
            ).apply { topMargin = dp(2); bottomMargin = dp(6) }
        )

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val fill = Color.argb(190, 6, 48, 56)
        val stroke = Color.parseColor("#4CEEFF")
        footer.addView(
            makeChamferedBtn("🔊 Speak", fill, stroke, "#E4FBFF", 9.0f) {
                engine.speakScreenInsightNow()
            },
            weightParams(endMargin = 4)
        )
        footer.addView(
            makeChamferedBtn("Copy", fill, stroke, "#E4FBFF", 8.8f) {
                val txt = engine.state.value.activeScreenInsight?.answer.orEmpty()
                if (txt.isNotBlank()) {
                    val cm = getSystemService(android.content.ClipboardManager::class.java)
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("Jarvis Screen Insight", txt))
                    showTemporaryStatus("Copied to clipboard", isError = false, autoHide = true)
                }
            },
            weightParams(endMargin = 4)
        )
        footer.addView(
            makeChamferedBtn("Save Note", fill, Color.parseColor("#FFD60A"), "#FFF7CC", 8.8f) {
                val cur = engine.state.value.activeScreenInsight
                if (cur != null && cur.answer.isNotBlank()) {
                    val noteTitle = if (cur.isCameraScan) "3D Scan · ${cur.appLabel}" else "Screen · ${cur.appLabel}"
                    engine.saveTextAsAppleNote(noteTitle, cur.answer, com.jarvislite.app.model.NoteFolder.SCANS)
                    showTemporaryStatus("Saved to Apple Notes", isError = false, autoHide = true)
                }
            },
            weightParams(endMargin = 4)
        )
        footer.addView(
            makeChamferedBtn("✦ Follow-up", fill, Color.parseColor("#F3CE7A"), "#FFF3CD", 8.6f) {
                launchOrbTaskInput(OrbTaskInputActivity.MODE_ASK_SCREEN)
            },
            weightParams(endMargin = 0)
        )
        card.addView(footer)

        insightCard = card
        insightTitleTv = titleTv
        insightMetaTv = metaTv
        insightBodyTv = bodyTv
        return card
    }

    private fun renderScreenInsightCard(state: AssistantUiState) {
        val card = insightCard ?: return
        val titleTv = insightTitleTv
        val metaTv = insightMetaTv ?: return
        val bodyTv = insightBodyTv ?: return
        val insight = state.activeScreenInsight
        val busy = state.isAnalyzingScreenInsight
        if (!busy && insight == null) {
            if (lastInsightRenderKey != "HIDDEN") {
                lastInsightRenderKey = "HIDDEN"
                card.visibility = View.GONE
            }
            return
        }
        val key = if (busy) "BUSY" else "${insight?.id}|${insight?.sources?.size ?: 0}|${insight?.isCameraScan}"
        if (key == lastInsightRenderKey) return
        lastInsightRenderKey = key
        card.visibility = View.VISIBLE
        if (busy) {
            titleTv?.text = "✦ Scanning with Gemini..."
            metaTv.text = "Analyzing…"
            bodyTv.text = "Analyzing visual scan with Gemini Vision & Search..."
        } else if (insight != null) {
            titleTv?.text = if (insight.isCameraScan) "📷 Apple 3D LiDAR · Scan" else "✦ Gemini Screen Insight"
            val srcBadge = if (insight.usedWebGrounding && insight.sources.isNotEmpty()) {
                "🌐 ${insight.sources.size} src · ${insight.appLabel}"
            } else {
                insight.appLabel
            }
            metaTv.text = srcBadge
            val srcLines = if (insight.sources.isNotEmpty()) {
                "\n\nSources: " + insight.sources.joinToString(" · ") { it.title }
            } else {
                ""
            }
            bodyTv.text = insight.answer + srcLines
        }
    }

    private fun renderState(state: AssistantUiState) {
        val orb = orbView ?: return
        val hasOverlayErr = state.lastOverlayError.isNotBlank() && !engine.isUiVisible()
        val isMultiStepActive = state.totalStepsCount > 1 && state.activeStepIndex > 0
        val phase = JarvisVisualPhase.resolve(
            sensitiveAppActive = state.sensitiveAppActive,
            isStopped = state.killSwitchBanner != null,
            hasOverlayError = hasOverlayErr,
            isListening = state.isListening,
            isHearingSpeech = state.isHearingSpeech,
            processingStage = state.processingStage,
            isProcessing = state.isProcessing,
            isMultiStepRunning = isMultiStepActive,
            isSpeaking = state.isSpeaking
        )
        val colorPair = phase.colors
        val coreArgb = colorPair.coreArgb.toInt()
        val accentArgb = colorPair.accentArgb.toInt()
        val uiVisible = engine.isUiVisible()
        orb.setPausedForForegroundApp(uiVisible && !hudExpanded)
        orb.updateState(
            phase = phase,
            coreColorArgb = coreArgb,
            accentColorArgb = accentArgb,
            rms = 0f,
            autoListen = state.handsFreeMode,
            screenCast = state.screenCastEnabled,
            taskProgress = state.activeTaskPlan?.progressFraction ?: 0f,
            isTaskActive = state.activeTaskPlan?.isActive == true
        )
        renderFloatingTaskCard(state)
        renderScreenInsightCard(state)
        val showLiveCast = state.screenCastEnabled && !state.sensitiveAppActive
        if (lastLiveCastVisible != showLiveCast) {
            lastLiveCastVisible = showLiveCast
            liveCastBar?.visibility = if (showLiveCast) View.VISIBLE else View.GONE
        }
        if (state.screenCastEnabled) {
            val fgLabel = state.foregroundPackage?.substringAfterLast('.')?.replaceFirstChar { it.uppercaseChar() }.orEmpty().ifBlank { "ACTIVE APP" }
            val castText = "● GEMINI LIVE CAST · $fgLabel · HD VISION"
            if (castText != lastLiveCastText) {
                lastLiveCastText = castText
                liveCastLabelTv?.text = castText
            }
        }

        val chipLabel: String
        val chipBgColor: Int
        val chipBorderColor: Int
        val chipTextColor: Int
        when {
            hudExpanded -> {
                chipLabel = "▲"
                chipBgColor = Color.parseColor("#EC05070B")
                chipBorderColor = coreArgb
                chipTextColor = coreArgb
            }
            state.sensitiveAppActive -> {
                chipLabel = "SHIELD"
                chipBgColor = darkTintBg(coreArgb)
                chipBorderColor = accentArgb
                chipTextColor = coreArgb
            }
            state.killSwitchBanner != null -> {
                chipLabel = "STOPPED"
                chipBgColor = darkTintBg(coreArgb)
                chipBorderColor = accentArgb
                chipTextColor = coreArgb
            }
            hasOverlayErr && !state.isListening && !state.isProcessing -> {
                chipLabel = "ERROR"
                chipBgColor = darkTintBg(coreArgb)
                chipBorderColor = accentArgb
                chipTextColor = coreArgb
            }
            isMultiStepActive -> {
                chipLabel = "STEP ${state.activeStepIndex}/${state.totalStepsCount}"
                chipBgColor = darkTintBg(coreArgb)
                chipBorderColor = accentArgb
                chipTextColor = coreArgb
            }
            phase == JarvisVisualPhase.LISTENING -> {
                chipLabel = when {
                    state.isHearingSpeech -> "HEARING"
                    state.isAutoListenQuietCycle -> "AUTO"
                    else -> "LISTEN"
                }
                chipBgColor = darkTintBg(coreArgb)
                chipBorderColor = accentArgb
                chipTextColor = coreArgb
            }
            phase != JarvisVisualPhase.READY -> {
                chipLabel = phase.shortChip
                chipBgColor = darkTintBg(coreArgb)
                chipBorderColor = accentArgb
                chipTextColor = coreArgb
            }
            state.isScreenRecording && !hudExpanded -> {
                val recTime = ScreenCaptureUtils.formatDuration(state.screenRecordingDurationSec)
                chipLabel = "REC $recTime"
                chipBgColor = Color.parseColor("#EE4A0A12")
                chipBorderColor = Color.parseColor("#FF3B30")
                chipTextColor = Color.parseColor("#FFE4E6")
            }
            state.isWakeWordStandbyActive -> {
                chipLabel = "JARVIS"
                chipBgColor = darkTintBg(coreArgb)
                chipBorderColor = Color.parseColor("#5CFFE0")
                chipTextColor = Color.parseColor("#5CFFE0")
            }
            state.screenCastEnabled -> {
                chipLabel = "CAST"
                chipBgColor = darkTintBg(coreArgb)
                chipBorderColor = accentArgb
                chipTextColor = coreArgb
            }
            state.handsFreeMode -> {
                chipLabel = "AUTO"
                chipBgColor = Color.parseColor("#EE042E1D")
                chipBorderColor = Color.parseColor("#10F088")
                chipTextColor = Color.parseColor("#10F088")
            }
            else -> {
                chipLabel = "READY"
                chipBgColor = darkTintBg(coreArgb)
                chipBorderColor = accentArgb
                chipTextColor = coreArgb
            }
        }
        val chipSig = "$chipLabel|$chipBgColor|$chipBorderColor|$chipTextColor"
        if (chipSig != lastChipSignature) {
            lastChipSignature = chipSig
            hudToggleChip?.text = chipLabel
            hudToggleChip?.setTextColor(chipTextColor)
            hudToggleChip?.background = GradientDrawable().apply {
                setColor(withAlphaArgb(chipBgColor, 228))
                cornerRadius = dp(11).toFloat()
                setStroke(dp(1), withAlphaArgb(chipBorderColor, 185))
            }
        }

        val commandBusy = state.isListening || state.isProcessing || state.isSpeaking || state.pendingConfirmation != null || state.totalStepsCount > 1
        val showCancel = commandBusy && state.showCancelCommandButton
        val showTaskChip = state.orbHudConfig.showTaskChipOnOrb && !hudExpanded
        val recDurStr = if (state.isScreenRecording) ScreenCaptureUtils.formatDuration(state.screenRecordingDurationSec) else ""
        val controlVisKey = "$showCancel|$showTaskChip|${state.isScreenRecording}|$recDurStr"
        if (controlVisKey != lastControlVisKey) {
            lastControlVisKey = controlVisKey
            cancelCmdChip?.visibility = if (showCancel) View.VISIBLE else View.GONE
            taskOrbChip?.visibility = if (showTaskChip) View.VISIBLE else View.GONE
            btnCancelCmdHud?.visibility = if (showCancel) View.VISIBLE else View.GONE
            if (state.isScreenRecording) {
                stopRecChip?.text = "■ REC $recDurStr"
                stopRecChip?.visibility = View.VISIBLE
            } else {
                stopRecChip?.visibility = View.GONE
            }
        }

        // Auto-dim inside JarvisLite's own UI so the orb never visually fights the Home screen.
        val targetOrbAlpha = if (uiVisible && !hudExpanded) 0.45f else 1.0f
        if (targetOrbAlpha != lastOrbAlpha) {
            lastOrbAlpha = targetOrbAlpha
            orbColumn?.alpha = targetOrbAlpha
        }

        updateNotificationIfNeeded(state)

        // Confirmation card
        val pending = state.pendingConfirmation
        val confirmKey = if (pending != null && !uiVisible) {
            "${pending.action.isLowConfidence}|${pending.action.rawActionName}|${pending.action.target}|${pending.reason}|${pending.isStrictModePrompt}"
        } else {
            "none"
        }
        if (confirmKey != lastConfirmKey) {
            lastConfirmKey = confirmKey
            if (pending != null && !uiVisible) {
                confirmTitle?.text = if (pending.action.isLowConfidence) {
                    "Unclear Voice — Confirm?"
                } else {
                    "Confirm: ${pending.action.rawActionName}"
                }
                confirmDetail?.text = "${pending.action.target.ifBlank { "(none)" }}\n${pending.reason}"
                confirmAllowSafeBtn?.visibility = if (pending.isStrictModePrompt) View.VISIBLE else View.GONE
                confirmCard?.visibility = View.VISIBLE
            } else {
                confirmCard?.visibility = View.GONE
            }
        }

        // Expanded HUD live updates
        if (hudExpanded) {
            val cfgKey = buildString {
                append(state.orbHudConfig.opacityPercent).append('|')
                append(state.orbHudConfig.showLegend).append('|')
                append(state.orbHudConfig.enabledBuiltIns.joinToString(",") { it.id }).append('|')
                append(state.orbHudConfig.customButtons.joinToString(";") { "${it.id}:${it.label}:${it.command}:${it.linkedPackage}:${it.isTaskMode}" }).append('|')
                append(state.linkedApps.filter { it.enabled && it.pinnedToOrb }.joinToString(",") { "${it.packageName}:${it.displayLabel}" })
            }
            if (cfgKey != lastHudConfigRenderKey) {
                lastHudConfigRenderKey = cfgKey
                lastHudLiveKey = ""
                rebuildHudButtons(state.orbHudConfig, state.linkedApps)
            }

            val badgeLabel = when {
                state.sensitiveAppActive -> "SHIELD"
                state.isScreenRecording -> "● REC $recDurStr"
                isMultiStepActive -> "STEP ${state.activeStepIndex}/${state.totalStepsCount}"
                state.isListening && state.isHearingSpeech -> "HEARING"
                state.isListening && state.isAutoListenQuietCycle -> "AUTO ON"
                state.killSwitchBanner != null -> "STOPPED"
                phase != JarvisVisualPhase.READY -> phase.shortChip
                state.isWakeWordStandbyActive -> "HEY JARVIS"
                state.screenCastEnabled -> "CAST LIVE"
                state.handsFreeMode -> "AUTO ON"
                micFgsActive -> "BG MIC OK"
                else -> "READY"
            }
            val transcriptText = when {
                isMultiStepActive ->
                    "Step ${state.activeStepIndex}/${state.totalStepsCount} · ${state.activeStepSummary}"
                state.isListening && state.isHearingSpeech ->
                    state.partialTranscript.ifBlank { "जी सर, सुन रही हूँ... बोलिए" }
                state.isListening && state.isAutoListenQuietCycle ->
                    "Auto-Listen ON · Speak anytime"
                state.isListening ->
                    state.partialTranscript.ifBlank { "Listening... Speak now" }
                phase == JarvisVisualPhase.VOICE_UPLOAD ->
                    state.partialTranscript.ifBlank { "आवाज़ समझ रही हूँ..." }
                phase == JarvisVisualPhase.SCREEN_VISION ->
                    "स्क्रीन देख रही हूँ..."
                phase == JarvisVisualPhase.EXECUTING ->
                    state.activeStepSummary.ifBlank { "काम कर रही हूँ, सर..." }
                state.isProcessing ->
                    state.partialTranscript.ifBlank { "विश्लेषण कर रही हूँ..." }
                state.killSwitchBanner != null ->
                    state.killSwitchBanner
                state.lastOverlayError.isNotBlank() ->
                    "Error: ${state.lastOverlayError}"
                state.latestAssistantReply.isNotBlank() ->
                    "J.A.R.V.I.S.: ${state.latestAssistantReply}"
                state.isWakeWordStandbyActive ->
                    "Say 'Jarvis', tap Speak, or launch a Task."
                else -> "Tap Speak, Task, or Scan to control this screen."
            }
            val btnAlpha = state.orbHudConfig.computeButtonBgAlpha()
            val hudLiveKey = "$badgeLabel|$coreArgb|${state.isMuted}|$transcriptText|${state.isListening}|${state.screenCastEnabled}|${state.handsFreeMode}|${state.isScreenRecording}|$recDurStr|$btnAlpha"
            if (hudLiveKey != lastHudLiveKey) {
                lastHudLiveKey = hudLiveKey
                hudBadge?.text = badgeLabel
                val badgeStroke = if (state.isScreenRecording) Color.parseColor("#FF4255") else coreArgb
                hudBadge?.setTextColor(if (state.isScreenRecording) Color.parseColor("#FCA5A5") else coreArgb)
                hudBadge?.background = ChamferedHudButtonDrawable(
                    fillColor = withAlphaArgb(darkTintBg(badgeStroke), 200),
                    strokeColor = badgeStroke,
                    chamferPx = dp(4).toFloat()
                )
                btnHeaderMute?.isMuted = state.isMuted
                hudTranscript?.text = transcriptText

                val tealFill = Color.argb(btnAlpha, 10, 42, 52)
                val tealStroke = Color.parseColor("#38F2D6")

                btnSpeak?.text = if (state.isListening) "■ Stop" else "🎙 Speak"
                btnSpeak?.background = ChamferedHudButtonDrawable(
                    fillColor = if (state.isListening) Color.argb((btnAlpha + 16).coerceIn(0, 255), 8, 92, 68) else tealFill,
                    strokeColor = if (state.isListening) Color.parseColor("#10F088") else tealStroke,
                    chamferPx = dp(12).toFloat()
                )
                btnCast?.text = if (state.screenCastEnabled) "✦ Cast ON" else "✦ Cast"
                btnCast?.background = ChamferedHudButtonDrawable(
                    fillColor = if (state.screenCastEnabled) Color.argb((btnAlpha + 18).coerceIn(0, 255), 32, 36, 78) else Color.argb(btnAlpha, 12, 38, 66),
                    strokeColor = if (state.screenCastEnabled) Color.parseColor("#A78BFA") else Color.parseColor("#60A5FA"),
                    chamferPx = dp(12).toFloat()
                )
                btnAuto?.text = if (state.handsFreeMode) "∞ Auto ON" else "∞ Auto"
                btnAuto?.background = ChamferedHudButtonDrawable(
                    fillColor = if (state.handsFreeMode) Color.argb((btnAlpha + 16).coerceIn(0, 255), 8, 86, 68) else Color.argb(btnAlpha, 8, 52, 42),
                    strokeColor = if (state.handsFreeMode) Color.parseColor("#10F088") else Color.parseColor("#34D399"),
                    chamferPx = dp(12).toFloat()
                )
                btnRecHud?.text = if (state.isScreenRecording) {
                    "■ Stop REC $recDurStr"
                } else {
                    "Screen Rec"
                }
                btnRecHud?.background = ChamferedHudButtonDrawable(
                    fillColor = if (state.isScreenRecording) Color.argb((btnAlpha + 16).coerceIn(0, 255), 96, 15, 28) else tealFill,
                    strokeColor = if (state.isScreenRecording) Color.parseColor("#FF3B30") else Color.parseColor("#C084FC"),
                    chamferPx = dp(12).toFloat()
                )
            }
            return
        }

        // Status pill when HUD collapsed (never overlap JarvisLite's own Home screen Orb)
        if (uiVisible) {
            mainHandler.removeCallbacks(hideStatusRunnable)
            if (statusPill?.visibility != View.GONE) {
                statusPill?.visibility = View.GONE
            }
            lastActiveStatusSignature = ""
            return
        }

        // Reset error dedup latch whenever error clears.
        if (state.lastOverlayError.isBlank()) {
            lastDisplayedErrorText = ""
        }

        // Quiet Auto-Listen cycles keep the orb green WITHOUT nagging with a floating text pill.
        if (state.isListening && state.isAutoListenQuietCycle && !state.isHearingSpeech) {
            mainHandler.removeCallbacks(hideStatusRunnable)
            if (statusPill?.visibility != View.GONE) {
                statusPill?.visibility = View.GONE
            }
            lastActiveStatusSignature = ""
            return
        }

        val isActive = state.isListening || state.isProcessing || state.isSpeaking || isMultiStepActive

        if (isActive) {
            val activeText = when {
                isMultiStepActive -> "Step ${state.activeStepIndex}/${state.totalStepsCount}: ${state.activeStepSummary}"
                state.isListening && state.isHearingSpeech -> state.partialTranscript.ifBlank { "जी सर, सुन रही हूँ..." }
                state.isListening -> state.partialTranscript.ifBlank { "Listening..." }
                phase == JarvisVisualPhase.VOICE_UPLOAD -> state.partialTranscript.ifBlank { "आवाज़ समझ रही हूँ..." }
                phase == JarvisVisualPhase.SCREEN_VISION -> "स्क्रीन देख रही हूँ..."
                phase == JarvisVisualPhase.EXECUTING -> state.activeStepSummary.ifBlank { "काम कर रही हूँ, सर..." }
                state.isProcessing -> state.partialTranscript.ifBlank { "विश्लेषण कर रही हूँ..." }
                else -> state.latestAssistantReply.ifBlank { "Speaking..." }
            }
            val activeSig = "$activeText|$coreArgb|$accentArgb"
            if (activeSig != lastActiveStatusSignature || statusPill?.visibility != View.VISIBLE) {
                lastActiveStatusSignature = activeSig
                lastShownText = activeText
                showTemporaryStatus(
                    text = activeText,
                    isError = false,
                    autoHide = false,
                    borderHex = colorToHex(accentArgb),
                    bgHex = colorToHex(darkTintBg(coreArgb))
                )
            }
            return
        }
        lastActiveStatusSignature = ""

        // Idle popups: show each brand-new result or error ONCE (never repeat stale commands!).
        when {
            state.killSwitchBanner != null && state.killSwitchBanner != lastShownText -> {
                lastShownText = state.killSwitchBanner
                showTemporaryStatus(
                    text = state.killSwitchBanner,
                    isError = true,
                    autoHide = true,
                    borderHex = "#FF4D6D",
                    bgHex = "#F03B0B10",
                    durationMs = 3600L
                )
            }
            state.lastOverlayError.isNotBlank() && state.lastOverlayError != lastDisplayedErrorText -> {
                lastDisplayedErrorText = state.lastOverlayError
                lastShownText = state.lastOverlayError
                showTemporaryStatus(
                    text = state.lastOverlayError,
                    isError = true,
                    autoHide = true,
                    borderHex = "#FF4D6D",
                    bgHex = "#F07F1D1D",
                    durationMs = 3800L
                )
            }
            state.latestReplyId > lastDisplayedReplyId && state.latestAssistantReply.isNotBlank() -> {
                lastDisplayedReplyId = state.latestReplyId
                lastShownText = state.latestAssistantReply
                showTemporaryStatus(
                    text = state.latestAssistantReply,
                    isError = false,
                    autoHide = true,
                    borderHex = "#38E8FF",
                    bgHex = "#EE020814",
                    durationMs = 3400L
                )
            }
        }
    }

    private fun showTemporaryStatus(
        text: String,
        isError: Boolean,
        autoHide: Boolean,
        borderHex: String = if (isError) "#FF4D6D" else "#38E8FF",
        bgHex: String = if (isError) "#F07F1D1D" else "#EE020814",
        durationMs: Long = if (isError) 3800L else 3200L
    ) {
        val pill = statusPill ?: return
        if (pill.text?.toString() != text) {
            pill.text = text
        }
        val bgKey = "$borderHex|$isError"
        if (bgKey != lastStatusBgKey) {
            lastStatusBgKey = bgKey
            pill.background = LiquidGlassPillDrawable(
                accentColor = runCatching { Color.parseColor(borderHex) }.getOrDefault(Color.parseColor("#38E8FF")),
                isError = isError,
                density = resources.displayMetrics.density
            )
        }
        if (pill.visibility != View.VISIBLE) {
            pill.visibility = View.VISIBLE
        }
        mainHandler.removeCallbacks(hideStatusRunnable)
        if (autoHide) {
            mainHandler.postDelayed(hideStatusRunnable, durationMs)
        }
    }

    private fun darkTintBg(argb: Int): Int {
        val r = (Color.red(argb) * 0.14f).toInt().coerceIn(4, 52)
        val g = (Color.green(argb) * 0.14f).toInt().coerceIn(4, 52)
        val b = (Color.blue(argb) * 0.14f).toInt().coerceIn(6, 56)
        return Color.argb(238, r, g, b)
    }

    private fun colorToHex(argb: Int): String {
        return String.format(java.util.Locale.US, "#%08X", argb)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    /**
     * Miniature Electric Arc Plasma HUD Reactor floating over other apps (v9.5).
     * Pre-allocates all Paint, Path, and RectF objects outside onDraw() for smooth 60fps.
     */
    private class JarvisMiniOrbView(context: Context) : View(context) {

        private val density = context.resources.displayMetrics.density
        private var currentPhase: JarvisVisualPhase = JarvisVisualPhase.READY
        private var isAutoListen: Boolean = false
        private var isScreenCast: Boolean = false
        private var taskProgress: Float = 0f
        private var isTaskActive: Boolean = false
        private var currentRms: Float = 0f
        private var smoothedRms: Float = 0f
        private var spinDeg: Float = 0f
        private val animHandler = Handler(Looper.getMainLooper())
        private var animLoopRunning: Boolean = false
        private var pausedForForegroundApp: Boolean = false
        private var lastTickRealtimeMs: Long = 0L

        private var coreColorArgb: Int = Color.parseColor("#00E5FF")
        private var accentColorArgb: Int = Color.parseColor("#7CF7FF")
        private var whiteHotArgb: Int = blendTowardWhite(accentColorArgb, 0.72f)
        private val goldColorArgb: Int = Color.parseColor("#F3CE7A")
        private val goldGlowArgb: Int = Color.parseColor("#FFE6A3")
        private val geminiCyanArgb: Int = Color.parseColor("#38BDF8")
        private val geminiVioletArgb: Int = Color.parseColor("#A78BFA")

        // Pre-allocated Paints (zero allocations in onDraw).
        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val spherePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val causticPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val outerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.95f * density
        }
        private val innerGlassRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.75f * density
            color = Color.argb(46, 255, 255, 255)
        }
        private val sweepOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.6f * density
        }
        private val sweepInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.6f * density
        }
        private val sweepOuterGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 5.0f * density
        }
        private val sweepMatrix = Matrix()
        private val sweepInnerMatrix = Matrix()
        private val goldBracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.35f * density
        }
        private val goldTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 0.85f * density
        }
        private val gyroBackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.0f * density
        }
        private val gyroFrontGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.8f * density
        }
        private val gyroFrontPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.15f * density
        }
        private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.25f * density
        }
        private val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.55f * density
        }
        private val autoRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.15f * density
            pathEffect = DashPathEffect(floatArrayOf(4f * density, 4f * density), 0f)
            color = Color.argb(180, 16, 240, 136)
        }
        private val castRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.25f * density
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val starGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val starFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        private val whiteDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        private val beadGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val specularMainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.0f * density
            color = Color.argb(102, 255, 255, 255)
        }
        private val specularBouncePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.2f * density
        }
        private val catchlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(150, 255, 255, 255)
        }
        private val progressTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.9f * density
            color = Color.argb(45, 255, 255, 255)
        }
        private val progressArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.2f * density
        }
        private val glyphFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B070C")
            style = Paint.Style.FILL
        }

        private val bezelRect = RectF()
        private val specRect = RectF()
        private val bounceRect = RectF()
        private val progressArcRect = RectF()
        private val catchlightRect = RectF()
        private val stopRect = RectF()
        private val gyroBackPath = Path()
        private val gyroFrontPath = Path()
        private val coreStarPath = Path()
        private val coreInnerStarPath = Path()

        private var shaderWidth = 0
        private var shaderHeight = 0
        private var shaderCore = 0
        private var shaderAccent = 0
        private var shaderCast = false
        private var haloShader: RadialGradient? = null
        private var sphereShader: RadialGradient? = null
        private var causticShader: RadialGradient? = null
        private var coreShader: RadialGradient? = null
        private var sweepOuterShader: SweepGradient? = null
        private var sweepInnerShader: SweepGradient? = null

        private val diagAngles = floatArrayOf(45f, 135f, 225f, 315f)
        private val tickCos = FloatArray(12) { cos(Math.toRadians(it * 30.0)).toFloat() }
        private val tickSin = FloatArray(12) { sin(Math.toRadians(it * 30.0)).toFloat() }
        private val eqCos = FloatArray(8) { cos(Math.toRadians(it * 45.0 + 22.5)).toFloat() }
        private val eqSin = FloatArray(8) { sin(Math.toRadians(it * 45.0 + 22.5)).toFloat() }

        init {
            buildConcaveStar(coreStarPath, radius = 1f, waistFrac = 0.22f)
            buildConcaveStar(coreInnerStarPath, radius = 0.56f, waistFrac = 0.16f)
        }

        private fun buildConcaveStar(path: Path, radius: Float, waistFrac: Float) {
            path.reset()
            val c = radius * waistFrac
            path.moveTo(0f, -radius)
            path.quadTo(c, -c, radius, 0f)
            path.quadTo(c, c, 0f, radius)
            path.quadTo(-c, c, -radius, 0f)
            path.quadTo(-c, -c, 0f, -radius)
            path.close()
        }

        fun setLiveRms(rms: Float) {
            currentRms = rms.coerceIn(0f, 1f)
        }

        fun setPausedForForegroundApp(paused: Boolean) {
            if (pausedForForegroundApp == paused) return
            pausedForForegroundApp = paused
            if (paused) {
                stopAnimationLoop()
            } else if (isAttachedToWindow) {
                startAnimationLoop()
                invalidate()
            }
        }

        fun updateState(
            phase: JarvisVisualPhase,
            coreColorArgb: Int,
            accentColorArgb: Int,
            rms: Float,
            autoListen: Boolean,
            screenCast: Boolean,
            taskProgress: Float = 0f,
            isTaskActive: Boolean = false
        ) {
            val clampedProgress = taskProgress.coerceIn(0f, 1f)
            val colorOrPhaseChanged = phase != currentPhase ||
                coreColorArgb != this.coreColorArgb ||
                accentColorArgb != this.accentColorArgb ||
                screenCast != isScreenCast
            val changed = colorOrPhaseChanged ||
                autoListen != isAutoListen ||
                isTaskActive != this.isTaskActive ||
                abs(clampedProgress - this.taskProgress) > 0.02f
            currentPhase = phase
            this.coreColorArgb = coreColorArgb
            this.accentColorArgb = accentColorArgb
            whiteHotArgb = blendTowardWhite(accentColorArgb, 0.72f)
            isAutoListen = autoListen
            isScreenCast = screenCast
            this.taskProgress = clampedProgress
            this.isTaskActive = isTaskActive
            if (phase != JarvisVisualPhase.LISTENING) {
                currentRms = rms.coerceIn(0f, 1f)
            }
            if (colorOrPhaseChanged) {
                rebuildShaders(width, height)
            }
            if (changed) {
                invalidate()
            }
            if (!pausedForForegroundApp && isAttachedToWindow && !animLoopRunning) {
                startAnimationLoop()
            }
        }

        private fun blendTowardWhite(argb: Int, amount: Float): Int {
            val inv = 1f - amount
            val r = (Color.red(argb) * inv + 255f * amount).toInt().coerceIn(0, 255)
            val g = (Color.green(argb) * inv + 255f * amount).toInt().coerceIn(0, 255)
            val b = (Color.blue(argb) * inv + 255f * amount).toInt().coerceIn(0, 255)
            return Color.argb(255, r, g, b)
        }

        private fun withAlpha(argb: Int, alpha: Int): Int {
            return Color.argb(alpha.coerceIn(0, 255), Color.red(argb), Color.green(argb), Color.blue(argb))
        }

        private fun phaseDurationMs(phase: JarvisVisualPhase): Long = when (phase) {
            JarvisVisualPhase.READY -> 8600L
            JarvisVisualPhase.LISTENING -> 2600L
            JarvisVisualPhase.VOICE_UPLOAD -> 2100L
            JarvisVisualPhase.AI_THINKING -> 1850L
            JarvisVisualPhase.SCREEN_VISION -> 2000L
            JarvisVisualPhase.EXECUTING -> 1400L
            JarvisVisualPhase.SPEAKING -> 2800L
            JarvisVisualPhase.SHIELD_ALERT -> 5200L
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            startAnimationLoop()
        }

        override fun onDetachedFromWindow() {
            stopAnimationLoop()
            super.onDetachedFromWindow()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            rebuildShaders(w, h)
        }

        private val frameTickRunnable = object : Runnable {
            override fun run() {
                if (!animLoopRunning || !isAttachedToWindow) {
                    animLoopRunning = false
                    return
                }
                val intervalMs = MicStabilityPolicy.computeOverlayFrameIntervalMs(
                    isUiVisible = pausedForForegroundApp,
                    hudExpanded = false,
                    isReadyPhase = currentPhase == JarvisVisualPhase.READY
                )
                if (intervalMs <= 0L) {
                    animLoopRunning = false
                    return
                }
                val now = SystemClock.uptimeMillis()
                val dtMs = (now - lastTickRealtimeMs).coerceIn(1L, 250L)
                lastTickRealtimeMs = now
                spinDeg = (spinDeg + (360f * dtMs / phaseDurationMs(currentPhase))) % 360f
                smoothedRms += (currentRms - smoothedRms) * 0.25f
                invalidate()
                animHandler.postDelayed(this, intervalMs)
            }
        }

        private fun startAnimationLoop() {
            if (animLoopRunning) return
            val intervalMs = MicStabilityPolicy.computeOverlayFrameIntervalMs(
                isUiVisible = pausedForForegroundApp,
                hudExpanded = false,
                isReadyPhase = currentPhase == JarvisVisualPhase.READY
            )
            if (intervalMs <= 0L) return
            animLoopRunning = true
            lastTickRealtimeMs = SystemClock.uptimeMillis()
            animHandler.removeCallbacks(frameTickRunnable)
            animHandler.postDelayed(frameTickRunnable, intervalMs)
        }

        fun stopAnimationLoop() {
            animLoopRunning = false
            animHandler.removeCallbacks(frameTickRunnable)
        }

        private fun rebuildShaders(w: Int, h: Int) {
            if (w <= 0 || h <= 0) return
            shaderWidth = w
            shaderHeight = h
            shaderCore = coreColorArgb
            shaderAccent = accentColorArgb
            shaderCast = isScreenCast

            val cx = w / 2f
            val cy = h / 2f
            val minDim = minOf(w, h).toFloat()
            val sphereR = (minDim * 0.43f).coerceAtLeast(1f)
            val coreR = (minDim * 0.225f).coerceAtLeast(1f)

            haloShader = RadialGradient(
                cx, cy, (minDim * 0.50f).coerceAtLeast(1f),
                intArrayOf(
                    withAlpha(if (isScreenCast) geminiVioletArgb else coreColorArgb, 132),
                    withAlpha(accentColorArgb, 50),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
            sphereShader = RadialGradient(
                cx - sphereR * 0.28f, cy - sphereR * 0.30f, sphereR * 1.48f,
                intArrayOf(
                    Color.parseColor("#FA172942"),
                    Color.parseColor("#F7091224"),
                    Color.parseColor("#F8050914"),
                    Color.parseColor("#FC02050B")
                ),
                floatArrayOf(0f, 0.36f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            causticShader = RadialGradient(
                cx + sphereR * 0.34f, cy + sphereR * 0.38f, sphereR * 0.72f,
                intArrayOf(
                    withAlpha(if (isScreenCast) geminiCyanArgb else accentColorArgb, 84),
                    withAlpha(coreColorArgb, 30),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            coreShader = RadialGradient(
                cx, cy, coreR,
                intArrayOf(
                    Color.WHITE,
                    withAlpha(whiteHotArgb, 232),
                    withAlpha(if (isScreenCast) geminiVioletArgb else accentColorArgb, 155),
                    withAlpha(coreColorArgb, 60),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.20f, 0.45f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            val useAurora = isScreenCast && currentPhase != JarvisVisualPhase.SHIELD_ALERT
            val outerColors = if (useAurora) {
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(geminiCyanArgb, 175),
                    withAlpha(geminiVioletArgb, 235),
                    withAlpha(goldGlowArgb, 220),
                    Color.WHITE,
                    withAlpha(geminiCyanArgb, 120),
                    Color.TRANSPARENT
                )
            } else {
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(coreColorArgb, 130),
                    withAlpha(accentColorArgb, 225),
                    withAlpha(goldGlowArgb, 200),
                    Color.TRANSPARENT
                )
            }
            val outerStops = if (useAurora) {
                floatArrayOf(0f, 0.18f, 0.38f, 0.56f, 0.66f, 0.80f, 1f)
            } else {
                floatArrayOf(0f, 0.24f, 0.52f, 0.76f, 1f)
            }
            sweepOuterShader = SweepGradient(cx, cy, outerColors, outerStops)
            sweepOuterPaint.shader = sweepOuterShader
            sweepOuterGlowPaint.shader = sweepOuterShader

            val innerColors = if (useAurora) {
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(goldGlowArgb, 195),
                    withAlpha(geminiVioletArgb, 215),
                    withAlpha(geminiCyanArgb, 170),
                    Color.TRANSPARENT
                )
            } else {
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(goldGlowArgb, 175),
                    withAlpha(whiteHotArgb, 220),
                    withAlpha(coreColorArgb, 125),
                    Color.TRANSPARENT
                )
            }
            sweepInnerShader = SweepGradient(
                cx, cy, innerColors, floatArrayOf(0f, 0.22f, 0.50f, 0.78f, 1f)
            )
            sweepInnerPaint.shader = sweepInnerShader

            // Precompute static 3D tilted orbital gyroscope halo paths (-22 deg ellipse).
            val gyroMajor = minDim * 0.455f
            val gyroMinor = minDim * 0.132f
            gyroBackPath.reset()
            gyroFrontPath.reset()
            val segs = 24
            for (s in 0..segs) {
                val frac = s.toFloat() / segs
                val tb = Math.PI.toFloat() + frac * Math.PI.toFloat()
                val bx = cx + cos(tb) * gyroMajor
                val by = cy + sin(tb) * gyroMinor
                if (s == 0) gyroBackPath.moveTo(bx, by) else gyroBackPath.lineTo(bx, by)
                val tf = frac * Math.PI.toFloat()
                val fx = cx + cos(tf) * gyroMajor
                val fy = cy + sin(tf) * gyroMinor
                if (s == 0) gyroFrontPath.moveTo(fx, fy) else gyroFrontPath.lineTo(fx, fy)
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width
            val h = height
            if (w <= 0 || h <= 0) return
            if (w != shaderWidth ||
                h != shaderHeight ||
                shaderCore != coreColorArgb ||
                shaderAccent != accentColorArgb ||
                shaderCast != isScreenCast
            ) {
                rebuildShaders(w, h)
            }

            val cx = w / 2f
            val cy = h / 2f
            val minDim = minOf(w, h).toFloat()
            if (minDim <= 1f) return
            val animRad = Math.toRadians(spinDeg.toDouble()).toFloat()
            val breath = sin(animRad * 2f) * 0.03f
            val goldScale = if (currentPhase == JarvisVisualPhase.SHIELD_ALERT) 0.40f else 1.0f
            val sphereR = minDim * 0.43f

            // 1. Soft atmospheric breathing phase halo
            haloPaint.shader = haloShader
            canvas.drawCircle(cx, cy, (minDim * (0.485f + breath + smoothedRms * 0.025f)).coerceAtMost(minDim * 0.50f), haloPaint)

            // 2. Back half of 3D tilted champagne-gold orbital gyro-ring (-22 deg)
            canvas.save()
            canvas.rotate(-22f, cx, cy)
            gyroBackPaint.color = withAlpha(goldColorArgb, (82 * goldScale).toInt())
            canvas.drawPath(gyroBackPath, gyroBackPaint)
            canvas.restore()

            // 3. Volumetric 3D obsidian-sapphire glass sphere + internal caustic refraction
            spherePaint.shader = sphereShader
            canvas.drawCircle(cx, cy, sphereR, spherePaint)
            causticPaint.shader = causticShader
            canvas.drawCircle(cx, cy, sphereR * 0.96f, causticPaint)

            // Outer frosted hairline glass rim + Auto-Listen / Cast aurora perimeter
            outerRimPaint.color = withAlpha(if (isScreenCast) geminiVioletArgb else coreColorArgb, 130)
            canvas.drawCircle(cx, cy, sphereR, outerRimPaint)
            canvas.drawCircle(cx, cy, sphereR * 0.93f, innerGlassRimPaint)
            if (currentPhase == JarvisVisualPhase.READY && isAutoListen) {
                canvas.save()
                canvas.rotate(-spinDeg * 0.45f, cx, cy)
                canvas.drawCircle(cx, cy, minDim * 0.455f, autoRingPaint)
                canvas.restore()
            } else if (isScreenCast && currentPhase != JarvisVisualPhase.SHIELD_ALERT) {
                castRingPaint.color = withAlpha(geminiVioletArgb, 148)
                canvas.drawCircle(cx, cy, minDim * 0.462f, castRingPaint)
            }

            // 4. Dual counter-rotating iridescent liquid-plasma ribbons (zero-alloc matrix rotation)
            val sOuter = sweepOuterShader
            if (sOuter != null) {
                sweepMatrix.setRotate(spinDeg * 1.25f, cx, cy)
                sOuter.setLocalMatrix(sweepMatrix)
                sweepOuterGlowPaint.alpha = 88
                canvas.drawCircle(cx, cy, minDim * 0.402f, sweepOuterGlowPaint)
                sweepOuterPaint.alpha = 238
                canvas.drawCircle(cx, cy, minDim * 0.402f, sweepOuterPaint)
            }
            val sInner = sweepInnerShader
            if (sInner != null) {
                sweepInnerMatrix.setRotate(-spinDeg * 1.65f, cx, cy)
                sInner.setLocalMatrix(sweepInnerMatrix)
                sweepInnerPaint.alpha = 212
                canvas.drawCircle(cx, cy, minDim * 0.292f, sweepInnerPaint)
            }

            // 5. Brushed Stark Gold micro-chronograph bezel (4 curved arcs + 12 delicate micro-ticks)
            val bezelR = minDim * 0.418f
            bezelRect.set(cx - bezelR, cy - bezelR, cx + bezelR, cy + bezelR)
            canvas.save()
            canvas.rotate(-spinDeg * 0.28f, cx, cy)
            goldBracketPaint.color = withAlpha(goldGlowArgb, (225 * goldScale).toInt())
            for (d in diagAngles) {
                canvas.drawArc(bezelRect, d - 18f, 36f, false, goldBracketPaint)
            }
            canvas.restore()

            goldTickPaint.color = withAlpha(goldColorArgb, (145 * goldScale).toInt())
            val tickIn = minDim * 0.352f
            val tickOut = minDim * 0.382f
            for (i in 0 until 12) {
                val dx = tickCos[i]
                val dy = tickSin[i]
                canvas.drawLine(cx + dx * tickIn, cy + dy * tickIn, cx + dx * tickOut, cy + dy * tickOut, goldTickPaint)
            }

            // 6. Listening / Speaking sonar rings + 8-bar circular voice micro-equalizer
            if (currentPhase == JarvisVisualPhase.LISTENING || currentPhase == JarvisVisualPhase.SPEAKING) {
                val p1 = (spinDeg % 180f) / 180f
                val p2 = ((spinDeg + 90f) % 180f) / 180f
                ripplePaint.color = withAlpha(accentColorArgb, ((1f - p1) * 185f).toInt())
                canvas.drawCircle(cx, cy, minDim * (0.145f + p1 * 0.245f + smoothedRms * 0.03f), ripplePaint)
                ripplePaint.color = withAlpha(goldGlowArgb, ((1f - p2) * 135f * goldScale).toInt())
                canvas.drawCircle(cx, cy, minDim * (0.145f + p2 * 0.245f), ripplePaint)

                val eqBaseR = minDim * 0.228f
                for (b in 0 until 8) {
                    val wv = (sin(animRad * 3f + b * 0.9f) * 0.5f + 0.5f)
                    val len = minDim * (0.016f + (0.034f * smoothedRms + 0.015f) * wv)
                    val ex = eqCos[b]
                    val ey = eqSin[b]
                    eqPaint.color = if (b % 2 == 0) {
                        withAlpha(goldGlowArgb, (200 * goldScale).toInt())
                    } else {
                        withAlpha(accentColorArgb, 215)
                    }
                    canvas.drawLine(cx + ex * eqBaseR, cy + ey * eqBaseR, cx + ex * (eqBaseR + len), cy + ey * (eqBaseR + len), eqPaint)
                }
            }

            // 7. Reactive radial plasma core + sculpted Gemini 4-point concave sparkle star
            corePaint.shader = coreShader
            canvas.drawCircle(cx, cy, minDim * (0.215f + breath * 0.35f + smoothedRms * 0.045f), corePaint)

            val starScale = minDim * (0.142f + breath * 0.20f + smoothedRms * 0.048f)
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(spinDeg * 0.35f)
            canvas.save()
            canvas.scale(starScale * 1.32f, starScale * 1.32f)
            starGlowPaint.color = withAlpha(if (isScreenCast) geminiVioletArgb else accentColorArgb, 115)
            canvas.drawPath(coreStarPath, starGlowPaint)
            canvas.restore()
            canvas.scale(starScale, starScale)
            starFillPaint.alpha = 248
            canvas.drawPath(coreStarPath, starFillPaint)
            canvas.rotate(45f)
            starFillPaint.color = withAlpha(goldGlowArgb, (215 * goldScale).toInt())
            canvas.drawPath(coreInnerStarPath, starFillPaint)
            starFillPaint.color = Color.WHITE
            canvas.restore()

            whiteDotPaint.alpha = 255
            canvas.drawCircle(cx, cy, (minDim * (0.036f + smoothedRms * 0.012f)).coerceAtLeast(1f), whiteDotPaint)

            // 8. Front half of 3D tilted champagne-gold orbital gyro-ring + 2 gliding photon beads
            val gyroMajor = minDim * 0.455f
            val gyroMinor = minDim * 0.132f
            canvas.save()
            canvas.rotate(-22f, cx, cy)
            gyroFrontGlowPaint.color = withAlpha(coreColorArgb, (85 * goldScale).toInt())
            canvas.drawPath(gyroFrontPath, gyroFrontGlowPaint)
            gyroFrontPaint.color = withAlpha(goldGlowArgb, (238 * goldScale).toInt())
            canvas.drawPath(gyroFrontPath, gyroFrontPaint)
            for (beadIdx in 0..1) {
                val bt = animRad * 1.15f + beadIdx * Math.PI.toFloat()
                val bx = cx + cos(bt) * gyroMajor
                val by = cy + sin(bt) * gyroMinor
                beadGlowPaint.color = withAlpha(if (beadIdx == 0) goldGlowArgb else accentColorArgb, (145 * goldScale).toInt())
                canvas.drawCircle(bx, by, (3.2f * density).coerceAtLeast(1.5f), beadGlowPaint)
                canvas.drawCircle(bx, by, (1.4f * density).coerceAtLeast(0.8f), whiteDotPaint)
            }
            canvas.restore()

            // 9. Apple 3D glass dome specular highlights & catchlight
            val specR = sphereR * 0.86f
            specRect.set(cx - specR, cy - specR, cx + specR, cy + specR)
            canvas.drawArc(specRect, 206f, 52f, false, specularMainPaint)
            val bounceR = sphereR * 0.84f
            bounceRect.set(cx - bounceR, cy - bounceR, cx + bounceR, cy + bounceR)
            specularBouncePaint.color = withAlpha(if (isScreenCast) geminiCyanArgb else accentColorArgb, 96)
            canvas.drawArc(bounceRect, 32f, 36f, false, specularBouncePaint)

            val clX = cx - sphereR * 0.34f
            val clY = cy - sphereR * 0.39f
            catchlightRect.set(clX - 2.6f * density, clY - 1.3f * density, clX + 2.6f * density, clY + 1.3f * density)
            canvas.save()
            canvas.rotate(-32f, clX, clY)
            canvas.drawOval(catchlightRect, catchlightPaint)
            canvas.restore()

            // Outer Gemini Task Progress Arc when step-by-step task is active
            if (isTaskActive || taskProgress > 0.01f) {
                val pr = minDim * 0.482f
                progressArcRect.set(cx - pr, cy - pr, cx + pr, cy + pr)
                canvas.drawCircle(cx, cy, pr, progressTrackPaint)
                progressArcPaint.color = withAlpha(goldGlowArgb, 245)
                val sweep = (360f * taskProgress.coerceIn(0f, 1f)).coerceAtLeast(if (isTaskActive) 20f else 0f)
                canvas.drawArc(progressArcRect, -90f, sweep, false, progressArcPaint)
            }

            // Minimal crisp center glyph only for Shield Alert
            if (currentPhase == JarvisVisualPhase.SHIELD_ALERT) {
                val half = 3.0f * density
                stopRect.set(cx - half, cy - half, cx + half, cy + half)
                canvas.drawRoundRect(stopRect, 1.1f * density, 1.1f * density, glyphFillPaint)
            }
        }
    }

    /**
     * Holographic Mark-85 Gold-and-Cyan tap reticle flashed wherever Accessibility taps on screen.
     * Pre-allocates all paints to avoid allocations inside onDraw().
     */
    private class StarkTapReticleView(context: Context) : View(context) {
        private val density = context.resources.displayMetrics.density

        private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * density
            strokeCap = Paint.Cap.SQUARE
            color = Color.parseColor("#F3CE7A")
        }

        private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * density
            color = Color.parseColor("#4CEEFF")
        }

        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#4CEEFF")
        }

        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }

        private var progress: Float = 0f
        private var pulseAnimator: ValueAnimator? = null

        fun playPulse(onEnd: () -> Unit) {
            cancelAnimation()
            progress = 0f
            invalidate()

            val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 680L
                interpolator = DecelerateInterpolator()
                addUpdateListener { va ->
                    progress = va.animatedValue as Float
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    private var wasCancelled = false

                    override fun onAnimationCancel(animation: Animator) {
                        wasCancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (!wasCancelled) {
                            pulseAnimator = null
                            onEnd()
                        }
                    }
                })
            }
            pulseAnimator = animator
            animator.start()
        }

        fun cancelAnimation() {
            val anim = pulseAnimator
            pulseAnimator = null
            anim?.cancel()
        }

        override fun onDetachedFromWindow() {
            cancelAnimation()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val cx = w * 0.5f
            val cy = h * 0.5f
            val maxR = minOf(w, h) * 0.48f
            val fade = (1f - progress).coerceIn(0f, 1f)

            // Expanding ice-cyan energy ripple
            val rippleR = maxR * (0.18f + progress * 0.80f)
            ripplePaint.alpha = (fade * 215f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, rippleR, ripplePaint)

            // Subtle central glow halo
            val haloR = maxR * (0.34f - progress * 0.14f)
            haloPaint.alpha = (fade * 78f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, haloR, haloPaint)

            // Contracting 4 corner champagne-gold targeting brackets
            val boxHalf = maxR * (0.86f - progress * 0.40f)
            val arm = boxHalf * 0.46f
            val left = cx - boxHalf
            val right = cx + boxHalf
            val top = cy - boxHalf
            val bottom = cy + boxHalf
            bracketPaint.alpha = (fade * 250f).toInt().coerceIn(0, 255)

            // Top-left
            canvas.drawLine(left, top, left + arm, top, bracketPaint)
            canvas.drawLine(left, top, left, top + arm, bracketPaint)
            // Top-right
            canvas.drawLine(right, top, right - arm, top, bracketPaint)
            canvas.drawLine(right, top, right, top + arm, bracketPaint)
            // Bottom-left
            canvas.drawLine(left, bottom, left + arm, bottom, bracketPaint)
            canvas.drawLine(left, bottom, left, bottom - arm, bracketPaint)
            // Bottom-right
            canvas.drawLine(right, bottom, right - arm, bottom, bracketPaint)
            canvas.drawLine(right, bottom, right, bottom - arm, bracketPaint)

            // Crisp white center lock dot
            val dotR = (4.2f - progress * 1.4f) * density
            dotPaint.alpha = (fade * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, dotR.coerceAtLeast(1f * density), dotPaint)
        }
    }

    /**
     * Apple VisionOS x Mark-85 frosted obsidian glass HUD panel:
     * - Smooth 18dp rounded rectangle with dark translucent sapphire-obsidian vertical gradient
     * - Crisp thin translucent cyan-gold rim, subtle top glass specular sheen, and minimal corner ticks
     */
    private class SciFiHudFrameDrawable(
        private val bgAlpha: Int,
        private val density: Float,
        private val drawCornerReticles: Boolean = true
    ) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.15f * density
            color = Color.argb(145, 76, 226, 255)
        }
        private val innerHairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.7f * density
            color = Color.argb(38, 255, 255, 255)
        }
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.25f * density
            color = Color.argb(66, 255, 255, 255)
        }
        private val cornerGoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.55f * density
            color = Color.argb(185, 243, 206, 122)
        }
        private val panelRect = RectF()
        private val innerRect = RectF()
        private var lastH = 0f

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 2f || h <= 2f) return

            val pad = 2.0f * density
            val r = (18f * density).coerceAtMost(minOf(w, h) * 0.28f)
            panelRect.set(pad, pad, w - pad, h - pad)
            innerRect.set(pad + 1.4f * density, pad + 1.4f * density, w - pad - 1.4f * density, h - pad - 1.4f * density)

            if (h != lastH) {
                lastH = h
                val topAlpha = (bgAlpha + 14).coerceIn(120, 246)
                val botAlpha = bgAlpha.coerceIn(108, 240)
                fillPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    Color.argb(topAlpha, 12, 22, 38),
                    Color.argb(botAlpha, 5, 10, 20),
                    Shader.TileMode.CLAMP
                )
            }

            canvas.drawRoundRect(panelRect, r, r, fillPaint)
            canvas.drawRoundRect(panelRect, r, r, rimPaint)
            canvas.drawRoundRect(innerRect, (r - 1.4f * density).coerceAtLeast(2f), (r - 1.4f * density).coerceAtLeast(2f), innerHairPaint)

            // Subtle Apple glass top specular sheen
            canvas.drawLine(pad + r, pad + 1.6f * density, w - pad - r, pad + 1.6f * density, sheenPaint)

            // Minimal Mark-85 champagne-gold corner accent brackets
            if (drawCornerReticles && w > 64f * density && h > 48f * density) {
                val arm = 8.5f * density
                val inset = pad + 5.5f * density
                canvas.drawLine(inset, inset + arm * 0.45f, inset + arm * 0.45f, inset, cornerGoldPaint)
                canvas.drawLine(w - inset - arm * 0.45f, inset, w - inset, inset + arm * 0.45f, cornerGoldPaint)
                canvas.drawLine(inset, h - inset - arm * 0.45f, inset + arm * 0.45f, h - inset, cornerGoldPaint)
                canvas.drawLine(w - inset - arm * 0.45f, h - inset, w - inset, h - inset - arm * 0.45f, cornerGoldPaint)
            }
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha.coerceIn(0, 255)
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            invalidateSelf()
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Sleek Apple Liquid Glass pill button drawable (smooth rounded capsule with top specular sheen).
     */
    private class ChamferedHudButtonDrawable(
        private val fillColor: Int,
        strokeColor: Int,
        private val chamferPx: Float
    ) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            color = Color.argb(52, Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor))
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.25f
            color = Color.argb(205, Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor))
        }
        private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.0f
            color = Color.argb(72, 255, 255, 255)
        }
        private val btnRect = RectF()
        private var lastH = 0f

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 2f || h <= 2f) return
            val pad = 1.4f
            val r = chamferPx.coerceIn(6f, minOf(w, h) * 0.44f)
            btnRect.set(pad, pad, w - pad, h - pad)

            if (h != lastH) {
                lastH = h
                val topCol = Color.argb(
                    (Color.alpha(fillColor) + 18).coerceIn(0, 255),
                    (Color.red(fillColor) + 18).coerceIn(0, 255),
                    (Color.green(fillColor) + 22).coerceIn(0, 255),
                    (Color.blue(fillColor) + 26).coerceIn(0, 255)
                )
                fillPaint.shader = LinearGradient(0f, 0f, 0f, h, topCol, fillColor, Shader.TileMode.CLAMP)
            }
            canvas.drawRoundRect(btnRect, r, r, fillPaint)
            canvas.drawRoundRect(btnRect, r, r, glowPaint)
            canvas.drawRoundRect(btnRect, r, r, strokePaint)
            if (w > r * 2f + 4f) {
                canvas.drawLine(pad + r * 0.85f, pad + 1.2f, w - pad - r * 0.85f, pad + 1.2f, highlightPaint)
            }
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha.coerceIn(0, 255)
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            invalidateSelf()
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Apple Liquid Glass floating status bubble with dark obsidian gradient, soft accent rim,
     * subtle top specular sheen, and a crisp left glowing vertical accent bar.
     */
    private class LiquidGlassPillDrawable(
        accentColor: Int,
        private val isError: Boolean,
        private val density: Float
    ) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.1f * density
            color = Color.argb(165, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 0.9f * density
            color = Color.argb(42, 255, 255, 255)
        }
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(235, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        private val pillRect = RectF()
        private val barRect = RectF()
        private var lastH = 0f

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 2f || h <= 2f) return
            val pad = 1.2f * density
            val r = (18f * density).coerceAtMost(h * 0.45f)
            pillRect.set(pad, pad, w - pad, h - pad)

            if (h != lastH) {
                lastH = h
                val topCol = if (isError) Color.parseColor("#F5210D15") else Color.parseColor("#F40D1728")
                val botCol = if (isError) Color.parseColor("#EF10060A") else Color.parseColor("#EE050A14")
                fillPaint.shader = LinearGradient(0f, 0f, 0f, h, topCol, botCol, Shader.TileMode.CLAMP)
            }
            canvas.drawRoundRect(pillRect, r, r, fillPaint)
            canvas.drawRoundRect(pillRect, r, r, rimPaint)
            if (w > r * 2f) {
                canvas.drawLine(pad + r * 0.9f, pad + 1.3f * density, w - pad - r * 0.9f, pad + 1.3f * density, sheenPaint)
            }
            // Sleek left glowing vertical accent bar
            val barW = 3.0f * density
            val barPadV = (h * 0.24f).coerceAtLeast(6f * density)
            val barX = pad + 6.5f * density
            barRect.set(barX, barPadV, barX + barW, (h - barPadV).coerceAtLeast(barPadV + 2f * density))
            canvas.drawRoundRect(barRect, barW * 0.5f, barW * 0.5f, barPaint)
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha.coerceIn(0, 255)
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            invalidateSelf()
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Glowing 5-bar cyan audio waveform icon matching the reference HUD header mute toggle.
     */
    private class CyanWaveformIconView(context: Context) : View(context) {
        private val density = context.resources.displayMetrics.density
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * density
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#6CF5FF")
        }
        private val slashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * density
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#FF5263")
        }

        var isMuted: Boolean = false
            set(value) {
                if (field != value) {
                    field = value
                    barPaint.color = if (value) Color.argb(120, 120, 190, 210) else Color.parseColor("#6CF5FF")
                    invalidate()
                }
            }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 2f || h <= 2f) return
            val cy = h * 0.5f
            val heights = floatArrayOf(0.24f, 0.48f, 0.72f, 0.46f, 0.22f)
            val startX = w * 0.14f
            val step = (w * 0.72f) / (heights.size - 1)
            for (i in heights.indices) {
                val x = startX + i * step
                val half = h * heights[i] * 0.5f
                canvas.drawLine(x, cy - half, x, cy + half, barPaint)
            }
            if (isMuted) {
                canvas.drawLine(w * 0.15f, h * 0.84f, w * 0.85f, h * 0.16f, slashPaint)
            }
        }
    }

    companion object {
        const val ACTION_STOP = "com.jarvislite.app.overlay.ACTION_STOP"
        const val ACTION_CANCEL_CMD = "com.jarvislite.app.overlay.ACTION_CANCEL_CMD"
        const val ACTION_LISTEN = "com.jarvislite.app.overlay.ACTION_LISTEN"
        const val ACTION_TOGGLE_AUTOLISTEN = "com.jarvislite.app.overlay.ACTION_TOGGLE_AUTOLISTEN"
        const val ACTION_TOGGLE_CAST = "com.jarvislite.app.overlay.ACTION_TOGGLE_CAST"
        const val ACTION_REFRESH_FGS = "com.jarvislite.app.overlay.ACTION_REFRESH_FGS"
        private const val CHANNEL_ID = "jarvislite_overlay_channel"
        private const val NOTIFICATION_ID = 2001
    }
}
