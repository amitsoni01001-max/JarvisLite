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
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jarvislite.app.MainActivity
import com.jarvislite.app.R
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.capture.ScreenCaptureUtils
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.model.JarvisVisualPhase
import com.jarvislite.app.model.ActiveTaskPlan
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.model.TaskRunStatus
import com.jarvislite.app.model.TaskStepStatus
import com.jarvislite.app.model.TapVisualEvent
import com.jarvislite.app.model.computeLightningLateralOffset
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
 * Lightweight WindowManager Floating Jarvis Orb & Expandable Command HUD service.
 *
 * v6.0 (Mark-85 Live Screen Cast):
 * - Cyan holographic Stark Tap Reticle flashes wherever Accessibility taps on screen.
 * - Live Cast toggle, Scan Screen, Swipes, Recents, and auto-collapse before capture.
 * - Dynamic persistent notification with Speak, Cast ON/OFF, and Stop Orb actions.
 */
class JarvisOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var engine: JarvisEngine
    private lateinit var windowManager: WindowManager
    private lateinit var layoutParams: WindowManager.LayoutParams

    private var rootView: LinearLayout? = null
    private var orbColumn: LinearLayout? = null
    private var orbView: JarvisMiniOrbView? = null
    private var hudToggleChip: TextView? = null
    private var cancelCmdChip: TextView? = null
    private var stopRecChip: TextView? = null
    private var statusPill: TextView? = null
    private var hudPanel: LinearLayout? = null
    private var hudBadge: TextView? = null
    private var hudTranscript: TextView? = null
    private var btnSpeak: TextView? = null
    private var btnCast: TextView? = null
    private var btnAuto: TextView? = null
    private var btnCancelCmdHud: TextView? = null
    private var btnShotHud: TextView? = null
    private var btnRecHud: TextView? = null
    private var btnHeaderMute: TextView? = null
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

    private var lastShownText: String = ""
    private var lastDisplayedReplyId: Long = 0L
    private var lastDisplayedErrorText: String = ""
    private var lastNotificationSignature: String = ""

    private val hideStatusRunnable = Runnable {
        statusPill?.visibility = View.GONE
    }

    private val hideTaskCardRunnable = Runnable {
        taskCard?.visibility = View.GONE
    }

    override fun onCreate() {
        super.onCreate()
        engine = JarvisEngine.getInstance(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        dockedRight = engine.isOverlayDockedRight()
        createNotificationChannel()
        startForegroundSafely(engine.state.value)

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
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                engine.logUiMessage(LogLevel.INFO, "Floating Jarvis Orb stopped from notification.")
                stopSelf()
                return START_NOT_STICKY
            }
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
                startForegroundSafely(engine.state.value)
                engine.setOverlayRunning(true, micFgsActive)
                engine.logUiMessage(
                    LogLevel.INFO,
                    "Refreshed foreground service (BG Mic FGS=${if (micFgsActive) "ON" else "OFF"})."
                )
            }
        }
        return START_STICKY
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
        val notification = buildNotification(state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val preferredType = if (hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            try {
                startForeground(NOTIFICATION_ID, notification, preferredType)
                micFgsActive = hasMic
            } catch (_: SecurityException) {
                micFgsActive = false
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            }
        } else {
            micFgsActive = hasMic
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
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
        lastNotificationSignature = signature
        runCatching {
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(NOTIFICATION_ID, buildNotification(state))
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

        // Tappable live status pill
        val pill = TextView(this).apply {
            visibility = View.GONE
            maxWidth = dp(248)
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            textSize = 11.5f
            setTextColor(Color.parseColor("#E8FAFF"))
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE020814"))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#4CEEFF"))
            }
            elevation = dp(6).toFloat()
            setOnClickListener { toggleHudExpanded() }
        }

        // Docked Orb + compact HUD toggle chip
        val orbSize = dp(64)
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
            text = "HUD"
            gravity = Gravity.CENTER
            textSize = 9.0f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#4CEEFF"))
            setPadding(dp(9), dp(2), dp(9), dp(2))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EC020814"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor("#F3CE7A"))
            }
            elevation = dp(4).toFloat()
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                toggleHudExpanded()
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
        orbHolder.addView(orb, LinearLayout.LayoutParams(orbSize, orbSize))
        orbHolder.addView(
            hudChip,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(19)
            ).apply { topMargin = dp(2) }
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
            dp(268),
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }

        val taskCardParams = LinearLayout.LayoutParams(
            dp(256),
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
                        runCatching { windowManager.updateViewLayout(container, params) }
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

        runCatching {
            windowManager.addView(container, params)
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
                runCatching { windowManager.updateViewLayout(container, params) }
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
        runCatching { windowManager.updateViewLayout(container, params) }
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
        }
        renderState(engine.state.value)
        rootView?.let { rv ->
            if (::layoutParams.isInitialized) {
                applyDockGravity(rv, layoutParams, dockedRight)
            }
        }
    }

    private fun buildHudPanel(): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5020814"))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#4CEEFF"))
            }
            elevation = dp(10).toFloat()
        }

        // Header row
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = TextView(this).apply {
            text = "J.A.R.V.I.S. · MK-85"
            textSize = 10.5f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#F3CE7A"))
            letterSpacing = 0.08f
        }
        val badgeTv = TextView(this).apply {
            text = "READY"
            textSize = 8.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#2BF0B8"))
            setPadding(dp(6), dp(2), dp(6), dp(2))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2210B981"))
                cornerRadius = dp(8).toFloat()
                setStroke(dp(1), Color.parseColor("#442BF0B8"))
            }
        }
        val spacer = View(this)
        val muteIconTv = TextView(this).apply {
            text = "🔊"
            textSize = 12.5f
            setPadding(dp(6), dp(2), dp(6), dp(2))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                engine.toggleMute()
            }
        }
        val closeTv = TextView(this).apply {
            text = "✕"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#7FBCD4"))
            setPadding(dp(6), dp(2), dp(4), dp(2))
            setOnClickListener { toggleHudExpanded() }
        }
        header.addView(titleTv)
        header.addView(
            badgeTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(6) }
        )
        header.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        header.addView(muteIconTv)
        header.addView(closeTv)
        card.addView(header)

        // Live transcript / reply box
        val transcriptTv = TextView(this).apply {
            text = "Tap Speak or Scan to control this screen."
            textSize = 11f
            setTextColor(Color.parseColor("#E8FAFF"))
            maxLines = 4
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(9), dp(7), dp(9), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#061526"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor("#155C7A"))
            }
        }
        card.addView(
            transcriptTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8); bottomMargin = dp(8) }
        )

        // Primary 4-button row: Speak | Cast | Auto | KILL
        val primaryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val speakBtn = makeHudButton("Speak", "#04334C", "#4CEEFF") {
            if (hudExpanded) toggleHudExpanded()
            engine.toggleVoiceListening()
        }
        val castBtn = makeHudButton("Cast", "#0B192E", "#0E4F73") {
            engine.setScreenCastEnabled(!engine.state.value.screenCastEnabled)
        }
        val autoBtn = makeHudButton("Auto", "#0B192E", "#0E4F73") {
            engine.toggleHandsFreeMode(!engine.state.value.handsFreeMode)
        }
        val killBtn = makeHudButton("KILL", "#991B1B", "#FCA5A5") {
            engine.triggerEmergencyKillSwitch()
        }
        primaryRow.addView(speakBtn, weightParams(endMargin = 4))
        primaryRow.addView(castBtn, weightParams(endMargin = 4))
        primaryRow.addView(autoBtn, weightParams(endMargin = 4))
        primaryRow.addView(killBtn, weightParams(endMargin = 0))
        card.addView(primaryRow)

        val cancelCmdBtn = TextView(this).apply {
            text = "✕ Cancel Current Command (Keep Cast & Orb ON)"
            gravity = Gravity.CENTER
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FFE4E6"))
            setPadding(dp(6), dp(6), dp(6), dp(6))
            visibility = View.GONE
            background = makeRoundedBg("#3B0D14", "#FF6B6B", 10)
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
            ).apply { topMargin = dp(6) }
        )

        // Quick Actions Row 1: Scan | Torch | Vol + | Vol -
        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        row1.addView(
            makeHudChip("Scan") {
                if (hudExpanded) toggleHudExpanded()
                engine.runQuickCommand("screen par kya dikh raha hai")
            },
            weightParams(endMargin = 4)
        )
        row1.addView(makeHudChip("Torch") { engine.runQuickCommand("torch toggle") }, weightParams(endMargin = 4))
        row1.addView(makeHudChip("Vol +") { engine.runQuickCommand("volume up") }, weightParams(endMargin = 4))
        row1.addView(makeHudChip("Vol -") { engine.runQuickCommand("volume down") }, weightParams(endMargin = 0))
        card.addView(
            row1,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(7) }
        )

        // Quick Actions Row 2: Back | Home | Recents | Scroll ↓
        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        row2.addView(makeHudChip("Back") { engine.runQuickCommand("go back") }, weightParams(endMargin = 4))
        row2.addView(makeHudChip("Home") { engine.runQuickCommand("go home") }, weightParams(endMargin = 4))
        row2.addView(makeHudChip("Recents") { engine.runQuickCommand("recents kholo") }, weightParams(endMargin = 4))
        row2.addView(makeHudChip("Scroll ↓") { engine.runQuickCommand("scroll down") }, weightParams(endMargin = 0))
        card.addView(
            row2,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(5) }
        )

        // Quick Actions Row 3: Swipe ← | Swipe → | Play/‖ | Open App
        val row3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        row3.addView(makeHudChip("Swipe ←") { engine.runQuickCommand("swipe left") }, weightParams(endMargin = 4))
        row3.addView(makeHudChip("Swipe →") { engine.runQuickCommand("swipe right") }, weightParams(endMargin = 4))
        row3.addView(makeHudChip("Play/‖") { engine.runQuickCommand("play pause") }, weightParams(endMargin = 4))
        row3.addView(
            makeHudChip("Open App") {
                val launch = Intent(this@JarvisOverlayService, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                runCatching { startActivity(launch) }
                toggleHudExpanded()
            },
            weightParams(endMargin = 0)
        )
        card.addView(
            row3,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(5) }
        )

        // Capture Row: Screenshot (auto-collapses HUD first) | Screen Rec / Stop REC
        val captureRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val shotBtn = makeHudButton("Screenshot", "#061E33", "#4CEEFF") {
            if (hudExpanded) toggleHudExpanded()
            mainHandler.removeCallbacks(hideStatusRunnable)
            statusPill?.visibility = View.GONE
            mainHandler.postDelayed({
                engine.triggerVoiceScreenshot()
            }, 260L)
        }
        val recBtn = makeHudButton("Screen Rec", "#1D0E26", "#C084FC") {
            val starting = !engine.state.value.isScreenRecording
            if (starting && hudExpanded) toggleHudExpanded()
            engine.toggleScreenRecording()
        }
        captureRow.addView(shotBtn, weightParams(endMargin = 4))
        captureRow.addView(recBtn, weightParams(endMargin = 0))
        card.addView(
            captureRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        )

        // Compact live orb color legend
        val legendTv = TextView(this).apply {
            text = "🟢 Listen  🟠 Think  🟣 Output  🔴 Stop"
            gravity = Gravity.CENTER
            textSize = 9.0f
            setTextColor(Color.parseColor("#94C7DC"))
            setPadding(0, dp(7), 0, dp(1))
        }
        card.addView(
            legendTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Hide Orb link
        val hideBtn = TextView(this).apply {
            text = "Hide Floating Orb"
            gravity = Gravity.CENTER
            textSize = 10.5f
            setTextColor(Color.parseColor("#7FBCD4"))
            setPadding(0, dp(8), 0, dp(2))
            setOnClickListener {
                engine.logUiMessage(LogLevel.INFO, "Floating Jarvis Orb hidden from HUD.")
                stopSelf()
            }
        }
        card.addView(
            hideBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        hudBadge = badgeTv
        hudTranscript = transcriptTv
        btnSpeak = speakBtn
        btnCast = castBtn
        btnAuto = autoBtn
        btnCancelCmdHud = cancelCmdBtn
        btnShotHud = shotBtn
        btnRecHud = recBtn
        btnHeaderMute = muteIconTv
        return card
    }

    private fun makeHudButton(
        label: String,
        bgHex: String,
        strokeHex: String,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(4), dp(7), dp(4), dp(7))
            background = makeRoundedBg(bgHex, strokeHex, 10)
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
        }
    }

    private fun makeHudChip(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#7CF0FF"))
            setPadding(dp(2), dp(6), dp(2), dp(6))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            background = makeRoundedBg("#061526", "#155C7A", 8)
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
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(11), dp(9), dp(11), dp(9))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F2091220"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#7C4CEEFF"))
            }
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
            setPadding(0, dp(5), 0, 0)
        }
        val actionBtn = TextView(this).apply {
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(3), dp(8), dp(3))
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
        footerRow.addView(actionBtn)
        card.addView(footerRow)

        taskCard = card
        taskCardTitle = titleTv
        taskCardBadge = badgeTv
        taskCardChevron = chevTv
        taskCardProgressFill = fill
        taskCardStepsBox = stepsBox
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

        val renderKey = "${plan.id}|${plan.status}|${plan.completedCount}|${plan.totalCount}|${plan.activeStep?.stepNumber}|${plan.activeStep?.status}|$taskCardExpanded|${state.showCancelCommandButton}"
        if (renderKey != lastTaskCardKey) {
            lastTaskCardKey = renderKey
            card.background = GradientDrawable().apply {
                setColor(Color.parseColor("#F2091220"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), withAlphaArgb(accentArgb, 185))
            }
            taskCardTitle?.text = "✦ ${plan.title}"
            taskCardBadge?.text = when (plan.status) {
                TaskRunStatus.PLANNING -> "PLAN"
                TaskRunStatus.COMPLETED -> "✓ ${plan.totalCount}/${plan.totalCount}"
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
                        it.status == TaskStepStatus.RUNNING || it.status == TaskStepStatus.AWAITING_CONFIRMATION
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
                        text = "$symbol  ${step.stepNumber}. ${step.title}"
                        textSize = 10f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setTextColor(rowColor)
                        setPadding(0, dp(2), 0, dp(2))
                    }
                    box.addView(tv)
                }
            }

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
        if (!plan.isActive) {
            val finishKey = "${plan.id}:${plan.status}"
            if (finishKey != lastAutoHideTaskKey) {
                lastAutoHideTaskKey = finishKey
                mainHandler.removeCallbacks(hideTaskCardRunnable)
                mainHandler.postDelayed(hideTaskCardRunnable, 5000L)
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
        runCatching { windowManager.removeView(view) }
    }

    private fun observeEngineState() {
        scope.launch {
            engine.state.collect { state ->
                renderState(state)
            }
        }
    }

    private fun observeTapReticleEvents() {
        scope.launch {
            MyControlAccessibilityService.tapVisualEvent.collect { event ->
                if (event != null && event.timestampMs > lastTapTimestamp) {
                    lastTapTimestamp = event.timestampMs
                    showTapReticle(event)
                }
            }
        }
    }

    private fun showTapReticle(event: TapVisualEvent) {
        if (!Settings.canDrawOverlays(this)) return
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
            val added = runCatching { windowManager.addView(rv, lp) }.isSuccess
            if (!added) return
            reticleView = rv
            reticleParams = lp
        }

        reticleParams?.let { lp ->
            lp.x = targetX
            lp.y = targetY
            runCatching { windowManager.updateViewLayout(view, lp) }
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
        runCatching { windowManager.removeView(rv) }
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
        orb.updateState(
            phase = phase,
            coreColorArgb = coreArgb,
            accentColorArgb = accentArgb,
            rms = if (state.isListening) state.voiceRmsLevel else 0f,
            autoListen = state.handsFreeMode,
            screenCast = state.screenCastEnabled,
            taskProgress = state.activeTaskPlan?.progressFraction ?: 0f,
            isTaskActive = state.activeTaskPlan?.isActive == true
        )
        renderFloatingTaskCard(state)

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
        hudToggleChip?.text = chipLabel
        hudToggleChip?.setTextColor(chipTextColor)
        hudToggleChip?.background = GradientDrawable().apply {
            setColor(chipBgColor)
            cornerRadius = dp(10).toFloat()
            setStroke(dp(1), chipBorderColor)
        }

        val commandBusy = state.isListening || state.isProcessing || state.isSpeaking || state.pendingConfirmation != null || state.totalStepsCount > 1
        val showCancel = commandBusy && state.showCancelCommandButton
        cancelCmdChip?.visibility = if (showCancel) View.VISIBLE else View.GONE
        btnCancelCmdHud?.visibility = if (showCancel) View.VISIBLE else View.GONE
        if (state.isScreenRecording) {
            stopRecChip?.text = "■ REC ${ScreenCaptureUtils.formatDuration(state.screenRecordingDurationSec)}"
            stopRecChip?.visibility = View.VISIBLE
        } else {
            stopRecChip?.visibility = View.GONE
        }

        // Auto-dim inside JarvisLite's own UI so the orb never visually fights the Home screen.
        orbColumn?.alpha = if (engine.isUiVisible() && !hudExpanded) 0.45f else 1.0f

        updateNotificationIfNeeded(state)

        // Confirmation card
        val pending = state.pendingConfirmation
        if (pending != null && !engine.isUiVisible()) {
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

        // Expanded HUD live updates
        if (hudExpanded) {
            val badgeLabel = when {
                state.sensitiveAppActive -> "SHIELD"
                state.isScreenRecording -> "● REC ${ScreenCaptureUtils.formatDuration(state.screenRecordingDurationSec)}"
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
            hudBadge?.text = badgeLabel
            hudBadge?.setTextColor(if (state.isScreenRecording) Color.parseColor("#FCA5A5") else coreArgb)
            btnHeaderMute?.text = if (state.isMuted) "🔇" else "🔊"

            hudTranscript?.text = when {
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
                    "Say 'Jarvis' or tap Speak."
                else -> "Tap Speak or Scan to control this screen."
            }

            btnSpeak?.text = if (state.isListening) "Stop" else "Speak"
            btnSpeak?.background = makeRoundedBg(
                if (state.isListening) "#064E3B" else "#04334C",
                if (state.isListening) "#10F088" else "#4CEEFF",
                10
            )
            btnCast?.text = if (state.screenCastEnabled) "Cast ON" else "Cast"
            btnCast?.background = makeRoundedBg(
                if (state.screenCastEnabled) "#09253B" else "#061526",
                if (state.screenCastEnabled) "#F3CE7A" else "#155C7A",
                10
            )
            btnAuto?.text = if (state.handsFreeMode) "Auto ON" else "Auto"
            btnAuto?.background = makeRoundedBg(
                if (state.handsFreeMode) "#063D34" else "#061526",
                if (state.handsFreeMode) "#10F088" else "#155C7A",
                10
            )
            btnRecHud?.text = if (state.isScreenRecording) {
                "■ Stop REC ${ScreenCaptureUtils.formatDuration(state.screenRecordingDurationSec)}"
            } else {
                "Screen Rec"
            }
            btnRecHud?.background = makeRoundedBg(
                if (state.isScreenRecording) "#4A0A12" else "#1D0E26",
                if (state.isScreenRecording) "#FF3B30" else "#C084FC",
                10
            )
            return
        }

        // Status pill when HUD collapsed (never overlap JarvisLite's own Home screen Orb)
        if (engine.isUiVisible()) {
            mainHandler.removeCallbacks(hideStatusRunnable)
            statusPill?.visibility = View.GONE
            return
        }

        // Reset error dedup latch whenever error clears.
        if (state.lastOverlayError.isBlank()) {
            lastDisplayedErrorText = ""
        }

        // Quiet Auto-Listen cycles keep the orb green WITHOUT nagging with a floating text pill.
        if (state.isListening && state.isAutoListenQuietCycle && !state.isHearingSpeech) {
            mainHandler.removeCallbacks(hideStatusRunnable)
            statusPill?.visibility = View.GONE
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
            lastShownText = activeText
            showTemporaryStatus(
                text = activeText,
                isError = false,
                autoHide = false,
                borderHex = colorToHex(accentArgb),
                bgHex = colorToHex(darkTintBg(coreArgb))
            )
            return
        }

        // Idle popups: show each brand-new result or error ONCE (never repeat stale commands!).
        when {
            state.killSwitchBanner != null && state.killSwitchBanner != lastShownText -> {
                lastShownText = state.killSwitchBanner
                showTemporaryStatus(
                    text = state.killSwitchBanner,
                    isError = true,
                    autoHide = true,
                    borderHex = "#FF3B30",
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
                    borderHex = "#FF3B30",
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
                    borderHex = "#4CEEFF",
                    bgHex = "#EE020814",
                    durationMs = 2800L
                )
            }
        }
    }

    private fun showTemporaryStatus(
        text: String,
        isError: Boolean,
        autoHide: Boolean,
        borderHex: String = if (isError) "#FF3B30" else "#4CEEFF",
        bgHex: String = if (isError) "#F07F1D1D" else "#EE020814",
        durationMs: Long = if (isError) 3800L else 2800L
    ) {
        val pill = statusPill ?: return
        pill.text = text
        pill.background = GradientDrawable().apply {
            setColor(Color.parseColor(bgHex))
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), Color.parseColor(borderHex))
        }
        pill.visibility = View.VISIBLE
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
        private var animator: ValueAnimator? = null

        private var coreColorArgb: Int = Color.parseColor("#00E5FF")
        private var accentColorArgb: Int = Color.parseColor("#7CF7FF")
        private var whiteHotArgb: Int = blendTowardWhite(accentColorArgb, 0.70f)
        private val goldColorArgb: Int = Color.parseColor("#F3CE7A")
        private val goldGlowArgb: Int = Color.parseColor("#FFE6A3")

        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#EC02060C")
        }
        private val ringGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f * density
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.15f * density
        }
        private val caliperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.SQUARE
            strokeWidth = 1.45f * density
        }
        private val goldArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.SQUARE
            strokeWidth = 1.1f * density
        }
        private val plasmaGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.8f * density
        }
        private val plasmaMidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.65f * density
        }
        private val plasmaWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.85f * density
            color = Color.WHITE
        }
        private val boltGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 3.0f * density
        }
        private val boltCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 0.95f * density
            color = Color.WHITE
        }
        private val whiteDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.35f * density
        }
        private val autoRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * density
            pathEffect = DashPathEffect(floatArrayOf(4f * density, 3.5f * density), 0f)
            color = Color.argb(190, 0, 240, 120)
        }
        private val castRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.05f * density
        }
        private val glyphFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#050508")
            style = Paint.Style.FILL
        }
        private val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.9f * density
        }
        private val sweepMatrix = Matrix()
        private val glassHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.65f * density
            color = Color.argb(62, 255, 255, 255)
        }
        private val goldTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.15f * density
        }
        private val tipDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val flarePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.0f * density
        }
        private val progressTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f * density
            color = Color.argb(42, 255, 255, 255)
        }
        private val progressArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.2f * density
        }
        private val outerArcRect = RectF()
        private val midArcRect = RectF()
        private val glassArcRect = RectF()
        private val progressArcRect = RectF()
        private val stopRect = RectF()
        private val boltPath = Path()

        private var shaderWidth = 0
        private var shaderHeight = 0
        private var shaderCore = 0
        private var shaderAccent = 0
        private var haloShader: RadialGradient? = null
        private var coreShader: RadialGradient? = null
        private var sweepShader: SweepGradient? = null

        private val diagAngles = floatArrayOf(45f, 135f, 225f, 315f)
        private val boltCos = FloatArray(8)
        private val boltSin = FloatArray(8)

        init {
            for (i in 0 until 8) {
                val rad = Math.toRadians(i * 45.0)
                boltCos[i] = cos(rad).toFloat()
                boltSin[i] = sin(rad).toFloat()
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
            val changed = phase != currentPhase ||
                coreColorArgb != this.coreColorArgb ||
                accentColorArgb != this.accentColorArgb
            currentPhase = phase
            this.coreColorArgb = coreColorArgb
            this.accentColorArgb = accentColorArgb
            whiteHotArgb = blendTowardWhite(accentColorArgb, 0.70f)
            isAutoListen = autoListen
            isScreenCast = screenCast
            this.taskProgress = taskProgress.coerceIn(0f, 1f)
            this.isTaskActive = isTaskActive
            currentRms = rms.coerceIn(0f, 1f)
            if (changed) {
                rebuildShaders(width, height)
                adjustAnimatorSpeed(phase)
            }
            invalidate()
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

        private fun adjustAnimatorSpeed(phase: JarvisVisualPhase) {
            val targetDuration = when (phase) {
                JarvisVisualPhase.READY -> 8600L
                JarvisVisualPhase.LISTENING -> 2600L
                JarvisVisualPhase.VOICE_UPLOAD -> 2100L
                JarvisVisualPhase.AI_THINKING -> 1850L
                JarvisVisualPhase.SCREEN_VISION -> 2000L
                JarvisVisualPhase.EXECUTING -> 1400L
                JarvisVisualPhase.SPEAKING -> 2800L
                JarvisVisualPhase.SHIELD_ALERT -> 5200L
            }
            val anim = animator ?: return
            if (anim.duration != targetDuration) {
                anim.duration = targetDuration
            }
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

        private fun startAnimationLoop() {
            if (animator != null) return
            animator = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = 8600L
                interpolator = LinearInterpolator()
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.RESTART
                addUpdateListener { va ->
                    spinDeg = va.animatedValue as Float
                    smoothedRms += (currentRms - smoothedRms) * 0.25f
                    invalidate()
                }
                start()
            }
            adjustAnimatorSpeed(currentPhase)
        }

        fun stopAnimationLoop() {
            animator?.cancel()
            animator = null
        }

        private fun rebuildShaders(w: Int, h: Int) {
            if (w <= 0 || h <= 0) return
            shaderWidth = w
            shaderHeight = h
            shaderCore = coreColorArgb
            shaderAccent = accentColorArgb

            val cx = w / 2f
            val cy = h / 2f
            val minDim = minOf(w, h).toFloat()
            val coreR = (minDim * 0.165f).coerceAtLeast(1f)

            haloShader = RadialGradient(
                cx, cy, (minDim * 0.495f).coerceAtLeast(1f),
                intArrayOf(
                    withAlpha(coreColorArgb, 125),
                    withAlpha(accentColorArgb, 42),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            coreShader = RadialGradient(
                cx, cy, coreR,
                intArrayOf(
                    Color.WHITE,
                    withAlpha(whiteHotArgb, 240),
                    withAlpha(accentColorArgb, 200),
                    withAlpha(coreColorArgb, 90),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.24f, 0.52f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            sweepShader = SweepGradient(
                cx, cy,
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(coreColorArgb, 130),
                    withAlpha(accentColorArgb, 210),
                    withAlpha(goldGlowArgb, 185),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.25f, 0.52f, 0.76f, 1f)
            )
            sweepPaint.shader = sweepShader
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width
            val h = height
            if (w <= 0 || h <= 0) return
            if (w != shaderWidth || h != shaderHeight || shaderCore != coreColorArgb || shaderAccent != accentColorArgb) {
                rebuildShaders(w, h)
            }

            val cx = w / 2f
            val cy = h / 2f
            val minDim = minOf(w, h).toFloat()
            if (minDim <= 1f) return
            val animRad = Math.toRadians(spinDeg.toDouble()).toFloat()

            // Outer ambient halo + dark obsidian disc for crisp contrast over light & dark apps
            haloPaint.shader = haloShader
            canvas.drawCircle(cx, cy, minDim * 0.49f, haloPaint)
            canvas.drawCircle(cx, cy, minDim * 0.44f, backdropPaint)

            // Auto-Listen dashed green ring when idle, or Screen Cast accent ring
            if (currentPhase == JarvisVisualPhase.READY && isAutoListen) {
                canvas.save()
                canvas.rotate(-spinDeg * 0.45f, cx, cy)
                canvas.drawCircle(cx, cy, minDim * 0.46f, autoRingPaint)
                canvas.restore()
            } else if (isScreenCast && currentPhase != JarvisVisualPhase.SHIELD_ALERT) {
                castRingPaint.color = withAlpha(accentColorArgb, 138)
                canvas.drawCircle(cx, cy, minDim * 0.472f, castRingPaint)
            }

            // Outer tech ring (0.42*minDim) + mid tech ring (0.29*minDim) + Stark Gold accents
            val goldAlphaScale = if (currentPhase == JarvisVisualPhase.SHIELD_ALERT) 0.42f else 1.0f
            val outerR = minDim * 0.42f
            val midR = minDim * 0.29f
            val caliperR = minDim * 0.435f
            ringGlowPaint.color = withAlpha(coreColorArgb, 70)
            canvas.drawCircle(cx, cy, outerR, ringGlowPaint)
            ringPaint.color = withAlpha(coreColorArgb, 185)
            canvas.drawCircle(cx, cy, outerR, ringPaint)
            ringPaint.color = withAlpha(accentColorArgb, 165)
            canvas.drawCircle(cx, cy, midR, ringPaint)

            // 4 diagonal metallic Stark Gold caliper arcs slowly counter-rotating
            outerArcRect.set(cx - caliperR, cy - caliperR, cx + caliperR, cy + caliperR)
            midArcRect.set(cx - midR, cy - midR, cx + midR, cy + midR)
            canvas.save()
            canvas.rotate(-spinDeg * 0.35f, cx, cy)
            caliperPaint.color = withAlpha(goldGlowArgb, (230 * goldAlphaScale).toInt())
            for (d in diagAngles) {
                canvas.drawArc(outerArcRect, d - 22f, 44f, false, caliperPaint)
            }
            canvas.restore()

            // 4 delicate clockwise-rotating gold circuit arc accents on midR
            canvas.save()
            canvas.rotate(spinDeg * 0.35f, cx, cy)
            goldArcPaint.color = withAlpha(goldColorArgb, (165 * goldAlphaScale).toInt())
            for (d in diagAngles) {
                canvas.drawArc(midArcRect, d - 14f, 28f, false, goldArcPaint)
            }
            canvas.restore()

            // Expanding sonic ripple during Listening / Speaking
            if (currentPhase == JarvisVisualPhase.LISTENING || currentPhase == JarvisVisualPhase.SPEAKING) {
                val pulse = (spinDeg % 180f) / 180f
                val ripR = minDim * (0.165f + pulse * 0.285f + smoothedRms * 0.03f)
                ripplePaint.color = withAlpha(accentColorArgb, ((1f - pulse) * 195f).toInt())
                canvas.drawCircle(cx, cy, ripR, ripplePaint)
            }

            // Golden outer collar ring around inner plasma containment ring
            goldArcPaint.color = withAlpha(goldColorArgb, (140 * goldAlphaScale).toInt())
            canvas.drawCircle(cx, cy, minDim * 0.195f, goldArcPaint)

            // Glowing inner plasma containment ring (0.165*minDim)
            val plasmaR = minDim * 0.165f
            plasmaGlowPaint.color = withAlpha(coreColorArgb, 95)
            canvas.drawCircle(cx, cy, plasmaR, plasmaGlowPaint)
            plasmaMidPaint.color = withAlpha(accentColorArgb, 225)
            canvas.drawCircle(cx, cy, plasmaR, plasmaMidPaint)
            plasmaWhitePaint.alpha = 235
            canvas.drawCircle(cx, cy, plasmaR, plasmaWhitePaint)

            // Rotating liquid-plasma sweep aura on outerR (zero alloc matrix update)
            val ss = sweepShader
            if (ss != null) {
                sweepMatrix.setRotate(spinDeg * 1.4f, cx, cy)
                ss.setLocalMatrix(sweepMatrix)
                canvas.drawCircle(cx, cy, outerR, sweepPaint)
            }

            // 8 golden outer micro-ticks for precision Stark hardware depth
            goldTickPaint.color = withAlpha(goldGlowArgb, (185 * goldAlphaScale).toInt())
            val tickIn = minDim * 0.365f
            val tickOut = minDim * 0.405f
            for (i in 0 until 8) {
                val dx = boltCos[i]
                val dy = boltSin[i]
                canvas.drawLine(cx + dx * tickIn, cy + dy * tickIn, cx + dx * tickOut, cy + dy * tickOut, goldTickPaint)
            }

            // 8 half-length crackling radial lightning bolts + docking tip pinpoints
            boltGlowPaint.color = withAlpha(coreColorArgb, 175)
            tipDotPaint.color = withAlpha(accentColorArgb, 235)
            val segs = 6
            for (i in 0 until 8) {
                val isCardinal = i % 2 == 0
                val boltLen = minDim * (if (isCardinal) 0.26f else 0.22f)
                val amp = minDim * (if (isCardinal) 0.015f else 0.012f)
                val dx = boltCos[i]
                val dy = boltSin[i]
                val px = -dy
                val py = dx

                boltPath.reset()
                for (s in 0..segs) {
                    val frac = s.toFloat() / segs
                    val dist = boltLen * frac
                    val off = computeLightningLateralOffset(
                        segmentFrac = frac,
                        boltIndex = i,
                        segIndex = s,
                        animRad = animRad,
                        amplitude = amp
                    )
                    val bx = cx + dx * dist + px * off
                    val by = cy + dy * dist + py * off
                    if (s == 0) boltPath.moveTo(bx, by) else boltPath.lineTo(bx, by)
                }
                canvas.drawPath(boltPath, boltGlowPaint)
                boltCorePaint.alpha = if (isCardinal) 245 else 218
                canvas.drawPath(boltPath, boltCorePaint)
                canvas.drawCircle(cx + dx * boltLen, cy + dy * boltLen, (1.45f * density).coerceAtLeast(1f), tipDotPaint)
            }

            // Subtle top-left glass specular crescent (210..252 deg)
            val specR = minDim * 0.37f
            glassArcRect.set(cx - specR, cy - specR, cx + specR, cy + specR)
            canvas.drawArc(glassArcRect, 210f, 42f, false, glassHighlightPaint)

            // Outer Gemini Task Progress Arc when step-by-step task is active
            if (isTaskActive || taskProgress > 0.01f) {
                val pr = minDim * 0.478f
                progressArcRect.set(cx - pr, cy - pr, cx + pr, cy + pr)
                canvas.drawCircle(cx, cy, pr, progressTrackPaint)
                progressArcPaint.color = withAlpha(goldGlowArgb, 240)
                val sweep = (360f * taskProgress.coerceIn(0f, 1f)).coerceAtLeast(if (isTaskActive) 20f else 0f)
                canvas.drawArc(progressArcRect, -90f, sweep, false, progressArcPaint)
            }

            // Blazing white singularity star core + 4-point starburst lens flare
            corePaint.shader = coreShader
            canvas.drawCircle(cx, cy, minDim * (0.165f + smoothedRms * 0.045f), corePaint)
            flarePaint.color = Color.argb(210, 255, 255, 255)
            val sp = minDim * 0.115f
            canvas.drawLine(cx - sp, cy, cx + sp, cy, flarePaint)
            canvas.drawLine(cx, cy - sp, cx, cy + sp, flarePaint)
            whiteDotPaint.alpha = 255
            canvas.drawCircle(cx, cy, (minDim * (0.052f + smoothedRms * 0.015f)).coerceAtLeast(1f), whiteDotPaint)

            // Crisp dark state glyph only when needed for urgent alert/stop clarity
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
