package com.jarvislite.app.overlay

import android.Manifest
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
import android.graphics.Paint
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
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jarvislite.app.MainActivity
import com.jarvislite.app.R
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.model.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight WindowManager Floating Jarvis Orb service.
 *
 * v3.0:
 * - Pure monochrome vector icon R.drawable.ic_stat_jarvis (fixes RemoteServiceException crash).
 * - Direct "Speak" + "Stop Orb" actions inside the persistent notification.
 * - Custom Canvas-drawn animated Arc-Reactor JarvisMiniOrbView reacting live to audio RMS.
 * - Always displays live hearing status, processing status, replies, and exact errors in the pill.
 */
class JarvisOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var engine: JarvisEngine
    private lateinit var windowManager: WindowManager

    private var rootView: LinearLayout? = null
    private var orbView: JarvisMiniOrbView? = null
    private var statusPill: TextView? = null
    private var confirmCard: LinearLayout? = null
    private var confirmTitle: TextView? = null
    private var confirmDetail: TextView? = null

    private var lastShownText: String = ""
    private val hideStatusRunnable = Runnable {
        statusPill?.visibility = View.GONE
    }

    override fun onCreate() {
        super.onCreate()
        engine = JarvisEngine.getInstance(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForegroundSafely()

        if (!Settings.canDrawOverlays(this)) {
            engine.logUiMessage(LogLevel.ERROR, "Overlay permission missing. Floating Jarvis Orb stopped.")
            stopSelf()
            return
        }

        attachOverlayView()
        engine.setOverlayRunning(true)
        engine.logUiMessage(LogLevel.INFO, "Floating Jarvis Orb started! Tap orb over any app to speak.")
        observeEngineState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                engine.logUiMessage(LogLevel.INFO, "Floating Jarvis Orb stopped from notification.")
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_LISTEN -> {
                engine.toggleVoiceListening()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        mainHandler.removeCallbacks(hideStatusRunnable)
        orbView?.stopAnimationLoop()
        scope.cancel()
        detachOverlayView()
        if (::engine.isInitialized) {
            engine.setOverlayRunning(false)
        }
        super.onDestroy()
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val hasMic = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val preferredType = if (hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            try {
                startForeground(NOTIFICATION_ID, notification, preferredType)
            } catch (_: SecurityException) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            }
        } else {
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

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val speakIntent = Intent(this, JarvisOverlayService::class.java).apply {
            action = ACTION_LISTEN
        }
        val speakPending = PendingIntent.getService(
            this,
            2,
            speakIntent,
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

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_jarvis)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_body))
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(0, "Speak", speakPending)
            .addAction(0, "Stop Orb", stopPending)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlayView() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            clipChildren = false
            clipToPadding = false
        }

        val confirmBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFFFFF"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#BFDBFE"))
            }
            elevation = dp(8).toFloat()
        }
        val cTitle = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        }
        val cDetail = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#475569"))
            maxLines = 3
        }
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(8), 0, 0)
        }
        val cancelBtn = Button(this).apply {
            text = "Cancel"
            textSize = 11f
            setTextColor(Color.parseColor("#475569"))
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { engine.dismissPendingAction() }
        }
        val okBtn = Button(this).apply {
            text = "Confirm"
            textSize = 11f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1D4ED8"))
                cornerRadius = dp(8).toFloat()
            }
            setOnClickListener { engine.confirmPendingAction() }
        }
        btnRow.addView(cancelBtn)
        btnRow.addView(okBtn)
        confirmBox.addView(cTitle)
        confirmBox.addView(cDetail)
        confirmBox.addView(btnRow)

        val pill = TextView(this).apply {
            visibility = View.GONE
            maxWidth = dp(250)
            maxLines = 3
            textSize = 11.5f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE0F172A"))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#06B6D4"))
            }
            elevation = dp(6).toFloat()
        }

        // 68dp canvas box provides generous room around the 44dp core sphere for rotating rings & ripples
        val orbSize = dp(68)
        val orb = JarvisMiniOrbView(this).apply {
            contentDescription = "Jarvis floating voice orb"
        }

        val pillParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }

        val confirmParams = LinearLayout.LayoutParams(
            dp(252),
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }

        val orbParams = LinearLayout.LayoutParams(orbSize, orbSize)

        container.addView(confirmBox, confirmParams)
        container.addView(pill, pillParams)
        container.addView(orb, orbParams)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - dp(80)
            y = (resources.displayMetrics.heightPixels * 0.42f).toInt()
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var longPressTriggered = false
        val longPressRunnable = Runnable {
            longPressTriggered = true
            engine.triggerEmergencyKillSwitch()
            showTemporaryStatus("Emergency STOP! Tap notification to hide orb.", isError = true)
        }

        orb.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    longPressTriggered = false
                    mainHandler.postDelayed(longPressRunnable, 750L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > dp(8) || abs(dy) > dp(8)) {
                        moved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (moved) {
                        params.x = (initialX + dx).coerceIn(0, resources.displayMetrics.widthPixels - orbSize)
                        params.y = (initialY + dy).coerceIn(dp(24), resources.displayMetrics.heightPixels - orbSize - dp(24))
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (!moved && !longPressTriggered) {
                        engine.toggleVoiceListening()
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
        orbView = orb
        statusPill = pill
        confirmCard = confirmBox
        confirmTitle = cTitle
        confirmDetail = cDetail

        runCatching {
            windowManager.addView(container, params)
        }.onFailure { e ->
            engine.logUiMessage(LogLevel.ERROR, "Failed to attach floating orb: ${e.message}")
            stopSelf()
        }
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

    private fun renderState(state: AssistantUiState) {
        val orb = orbView ?: return
        val mode = when {
            state.sensitiveAppActive -> OrbMode.ALERT
            state.isListening && state.isHearingSpeech -> OrbMode.HEARING
            state.isListening -> OrbMode.LISTENING
            state.isProcessing -> OrbMode.PROCESSING
            state.lastOverlayError.isNotBlank() && !engine.isUiVisible() -> OrbMode.ALERT
            else -> OrbMode.IDLE
        }
        orb.updateState(mode, if (state.isListening) state.voiceRmsLevel else 0f)

        val pending = state.pendingConfirmation
        if (pending != null && !engine.isUiVisible()) {
            confirmTitle?.text = "Confirm: ${pending.action.rawActionName}"
            confirmDetail?.text = "${pending.action.target.ifBlank { "(none)" }}\n${pending.reason}"
            confirmCard?.visibility = View.VISIBLE
        } else {
            confirmCard?.visibility = View.GONE
        }

        val isError: Boolean
        val pillText = when {
            state.isListening && state.isHearingSpeech -> {
                isError = false
                if (state.partialTranscript.isNotBlank()) state.partialTranscript else "Hearing your voice..."
            }
            state.isListening -> {
                isError = false
                if (state.partialTranscript.isNotBlank()) state.partialTranscript else "Listening... Speak now"
            }
            state.isProcessing -> {
                isError = false
                if (state.partialTranscript.isNotBlank()) state.partialTranscript else "Sending audio to Gemini..."
            }
            state.lastOverlayError.isNotBlank() && !engine.isUiVisible() -> {
                isError = true
                state.lastOverlayError
            }
            state.latestAssistantReply.isNotBlank() && !engine.isUiVisible() -> {
                isError = false
                state.latestAssistantReply
            }
            else -> {
                isError = false
                ""
            }
        }
        if (pillText.isNotEmpty() && pillText != lastShownText) {
            lastShownText = pillText
            showTemporaryStatus(pillText, isError = isError)
        }
    }

    private fun showTemporaryStatus(text: String, isError: Boolean) {
        val pill = statusPill ?: return
        pill.text = text
        pill.background = GradientDrawable().apply {
            setColor(Color.parseColor(if (isError) "#F0991B1B" else "#EE0F172A"))
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), Color.parseColor(if (isError) "#FCA5A5" else "#06B6D4"))
        }
        pill.visibility = View.VISIBLE
        mainHandler.removeCallbacks(hideStatusRunnable)
        mainHandler.postDelayed(hideStatusRunnable, if (isError) 6000L else 4500L)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private enum class OrbMode {
        IDLE,
        LISTENING,
        HEARING,
        PROCESSING,
        ALERT
    }

    /**
     * Custom hardware-friendly Arc-Reactor mini orb drawn directly onto Canvas.
     * Pre-allocates Paint/RectF/Shaders outside onDraw to stay buttery smooth over other apps.
     */
    private class JarvisMiniOrbView(context: Context) : View(context) {

        private val density = context.resources.displayMetrics.density
        private var orbMode: OrbMode = OrbMode.IDLE
        private var currentRms: Float = 0f
        private var smoothedRms: Float = 0f
        private var spinDeg: Float = 0f
        private var animator: ValueAnimator? = null

        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(135, 255, 255, 255)
            strokeWidth = 1.9f * density
        }
        private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.0f * density
        }
        private val glyphFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }

        private val outerArcRect = RectF()
        private val sheenRect = RectF()
        private val micBodyRect = RectF()
        private val micStandRect = RectF()

        private var shaderWidth = 0
        private var shaderHeight = 0
        private var shaderMode: OrbMode? = null
        private var sweepShader: SweepGradient? = null
        private var coreShader: RadialGradient? = null
        private var haloShader: RadialGradient? = null

        private var accentColor = Color.parseColor("#06B6D4")
        private var midColor = Color.parseColor("#2563EB")
        private var deepColor = Color.parseColor("#1E3A8A")

        fun updateState(mode: OrbMode, rms: Float) {
            val modeChanged = mode != orbMode
            orbMode = mode
            currentRms = rms.coerceIn(0f, 1f)
            if (modeChanged) {
                applyPalette(mode)
                rebuildShaders(width, height)
                adjustAnimatorSpeed(mode)
            }
            invalidate()
        }

        private fun applyPalette(mode: OrbMode) {
            when (mode) {
                OrbMode.IDLE -> {
                    accentColor = Color.parseColor("#06B6D4")
                    midColor = Color.parseColor("#2563EB")
                    deepColor = Color.parseColor("#1E3A8A")
                }
                OrbMode.LISTENING -> {
                    accentColor = Color.parseColor("#34D399")
                    midColor = Color.parseColor("#059669")
                    deepColor = Color.parseColor("#065F46")
                }
                OrbMode.HEARING -> {
                    accentColor = Color.parseColor("#6EE7B7")
                    midColor = Color.parseColor("#10B981")
                    deepColor = Color.parseColor("#047857")
                }
                OrbMode.PROCESSING -> {
                    accentColor = Color.parseColor("#FBBF24")
                    midColor = Color.parseColor("#D97706")
                    deepColor = Color.parseColor("#92400E")
                }
                OrbMode.ALERT -> {
                    accentColor = Color.parseColor("#FCA5A5")
                    midColor = Color.parseColor("#DC2626")
                    deepColor = Color.parseColor("#7F1D1D")
                }
            }
        }

        private fun adjustAnimatorSpeed(mode: OrbMode) {
            val targetDuration = when (mode) {
                OrbMode.HEARING -> 1400L
                OrbMode.LISTENING -> 2200L
                OrbMode.PROCESSING -> 1700L
                OrbMode.ALERT -> 2400L
                OrbMode.IDLE -> 5400L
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
                duration = 5400L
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
            adjustAnimatorSpeed(orbMode)
        }

        fun stopAnimationLoop() {
            animator?.cancel()
            animator = null
        }

        private fun rebuildShaders(w: Int, h: Int) {
            if (w <= 0 || h <= 0) return
            shaderWidth = w
            shaderHeight = h
            shaderMode = orbMode

            val cx = w / 2f
            val cy = h / 2f
            val minDim = minOf(w, h).toFloat()
            val coreR = minDim * 0.305f
            val haloR = minDim * 0.49f

            sweepShader = SweepGradient(
                cx,
                cy,
                intArrayOf(
                    Color.argb(28, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                    accentColor,
                    midColor,
                    Color.argb(28, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
                ),
                floatArrayOf(0f, 0.32f, 0.68f, 1f)
            )
            coreShader = RadialGradient(
                cx - coreR * 0.28f,
                cy - coreR * 0.30f,
                coreR * 1.48f,
                intArrayOf(Color.argb(235, 255, 255, 255), accentColor, midColor, deepColor),
                floatArrayOf(0f, 0.22f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            haloShader = RadialGradient(
                cx,
                cy,
                haloR,
                intArrayOf(
                    Color.argb(120, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                    Color.argb(35, Color.red(midColor), Color.green(midColor), Color.blue(midColor)),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width
            val h = height
            if (w <= 0 || h <= 0) return
            if (w != shaderWidth || h != shaderHeight || shaderMode != orbMode) {
                rebuildShaders(w, h)
            }

            val cx = w / 2f
            val cy = h / 2f
            val minDim = minOf(w, h).toFloat()
            val coreR = minDim * (0.295f + smoothedRms * 0.03f)
            val ringR = minDim * 0.395f
            val dotR = minDim * 0.448f
            val radPhase = Math.toRadians(spinDeg.toDouble())

            // 1. Soft radial glow halo + reactive ripple
            haloPaint.shader = haloShader
            canvas.drawCircle(cx, cy, minDim * 0.49f, haloPaint)

            if (orbMode == OrbMode.LISTENING || orbMode == OrbMode.HEARING) {
                val pulse = ((spinDeg % 180f) / 180f)
                val rippleR = coreR + (ringR * 1.18f - coreR) * pulse + smoothedRms * 3.5f * density
                val alpha = ((1f - pulse) * (110f + smoothedRms * 100f)).toInt().coerceIn(0, 220)
                ripplePaint.color = Color.argb(
                    alpha,
                    Color.red(accentColor),
                    Color.green(accentColor),
                    Color.blue(accentColor)
                )
                canvas.drawCircle(cx, cy, rippleR, ripplePaint)
            }

            // 2. Rotating plasma arc ring
            outerArcRect.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR)
            ringPaint.shader = sweepShader
            ringPaint.strokeWidth = 2.6f * density
            canvas.save()
            canvas.rotate(spinDeg, cx, cy)
            canvas.drawArc(outerArcRect, 0f, 165f, false, ringPaint)
            canvas.drawArc(outerArcRect, 200f, 95f, false, ringPaint)
            canvas.restore()

            // 3. 12 orbiting HUD dots
            dotPaint.color = Color.argb(
                if (orbMode == OrbMode.IDLE) 140 else 210,
                Color.red(accentColor),
                Color.green(accentColor),
                Color.blue(accentColor)
            )
            for (i in 0 until 12) {
                val ang = Math.toRadians((i * 30.0) - (spinDeg * 0.45))
                val dx = cx + (cos(ang) * dotR).toFloat()
                val dy = cy + (sin(ang) * dotR).toFloat()
                val r = if (i % 3 == 0) 1.7f * density else 1.0f * density
                canvas.drawCircle(dx, dy, r, dotPaint)
            }

            // 4. 3D glass sphere core
            corePaint.shader = coreShader
            canvas.drawCircle(cx, cy, coreR, corePaint)

            // Crisp dark rim for contrast over bright white apps
            ringPaint.shader = null
            ringPaint.strokeWidth = 1.1f * density
            ringPaint.color = Color.argb(95, Color.red(deepColor), Color.green(deepColor), Color.blue(deepColor))
            canvas.drawCircle(cx, cy, coreR, ringPaint)

            // Top-left specular sheen arc
            val sheenR = coreR * 0.72f
            sheenRect.set(cx - sheenR, cy - sheenR, cx + sheenR, cy + sheenR)
            canvas.drawArc(sheenRect, 208f, 68f, false, sheenPaint)

            // 5. Crisp vector center glyph
            when (orbMode) {
                OrbMode.IDLE -> {
                    val mw = 3.2f * density
                    val mh = 5.4f * density
                    micBodyRect.set(cx - mw, cy - mh - 1.2f * density, cx + mw, cy + mh - 2.6f * density)
                    canvas.drawRoundRect(micBodyRect, mw, mw, glyphFillPaint)

                    val sw = 5.8f * density
                    micStandRect.set(cx - sw, cy - 3.0f * density, cx + sw, cy + 4.8f * density)
                    canvas.drawArc(micStandRect, 0f, 180f, false, glyphPaint)
                    canvas.drawLine(cx, cy + 4.8f * density, cx, cy + 7.8f * density, glyphPaint)
                    canvas.drawLine(cx - 3.4f * density, cy + 7.8f * density, cx + 3.4f * density, cy + 7.8f * density, glyphPaint)
                }

                OrbMode.LISTENING, OrbMode.HEARING -> {
                    val barSpacing = 5.2f * density
                    for (idx in -1..1) {
                        val bx = cx + idx * barSpacing
                        val wave = (sin(radPhase * 2.0 + idx * 1.1) * 0.5 + 0.5).toFloat()
                        val halfH = (3.0f + smoothedRms * 5.2f + wave * 3.8f) * density
                        canvas.drawLine(bx, cy - halfH, bx, cy + halfH, glyphPaint)
                    }
                }

                OrbMode.PROCESSING -> {
                    for (idx in -1..1) {
                        val bx = cx + idx * 5.8f * density
                        val wave = (sin(radPhase * 2.2 - idx * 0.9) * 0.5 + 0.5).toFloat()
                        val by = cy - (wave - 0.5f) * 4.5f * density
                        canvas.drawCircle(bx, by, (1.8f + wave * 0.9f) * density, glyphFillPaint)
                    }
                }

                OrbMode.ALERT -> {
                    canvas.drawLine(cx, cy - 6.8f * density, cx, cy + 1.8f * density, glyphPaint)
                    canvas.drawCircle(cx, cy + 5.8f * density, 1.6f * density, glyphFillPaint)
                }
            }
        }
    }

    companion object {
        const val ACTION_STOP = "com.jarvislite.app.overlay.ACTION_STOP"
        const val ACTION_LISTEN = "com.jarvislite.app.overlay.ACTION_LISTEN"
        private const val CHANNEL_ID = "jarvislite_overlay_channel"
        private const val NOTIFICATION_ID = 2001
    }
}
