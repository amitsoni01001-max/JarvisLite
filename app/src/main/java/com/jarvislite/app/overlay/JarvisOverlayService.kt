package com.jarvislite.app.overlay

import android.Manifest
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
import android.graphics.Color
import android.graphics.PixelFormat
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
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jarvislite.app.MainActivity
import com.jarvislite.app.R
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Lightweight WindowManager Floating Jarvis Orb service.
 * Uses pure Android Views (zero Compose-in-Service lifecycle risk) and stays 100% synced
 * with JarvisEngine so users can speak commands over YouTube, Chrome, or any regular app.
 */
class JarvisOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var engine: JarvisEngine
    private lateinit var windowManager: WindowManager

    private var rootView: LinearLayout? = null
    private var orbView: TextView? = null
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
        if (intent?.action == ACTION_STOP) {
            engine.logUiMessage(LogLevel.INFO, "Floating Jarvis Orb stopped from notification.")
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        mainHandler.removeCallbacks(hideStatusRunnable)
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
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_body))
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(0, "Stop Orb", stopPending)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlayView() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }

        // Compact confirmation card rendered over other apps when action needs approval.
        val confirmBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFFFFF"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#CBD5E1"))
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

        // Compact auto-hiding status pill above the orb
        val pill = TextView(this).apply {
            visibility = View.GONE
            maxWidth = dp(240)
            maxLines = 2
            textSize = 11.5f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE0F172A"))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#38BDF8"))
            }
            elevation = dp(6).toFloat()
        }

        // Draggable 58dp glowing Jarvis Orb
        val orbSize = dp(58)
        val orb = TextView(this).apply {
            text = "J"
            gravity = Gravity.CENTER
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = makeOrbDrawable("#1D4ED8", "#38BDF8")
            elevation = dp(10).toFloat()
        }

        val pillParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }

        val confirmParams = LinearLayout.LayoutParams(
            dp(248),
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }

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
            x = resources.displayMetrics.widthPixels - dp(76)
            y = (resources.displayMetrics.heightPixels * 0.42f).toInt()
        }

        // Drag vs Tap vs Long-Press handling
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var longPressTriggered = false
        val longPressRunnable = Runnable {
            longPressTriggered = true
            engine.triggerEmergencyKillSwitch()
            showTemporaryStatus("Emergency STOP! Open app or tap notification to hide.")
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
        when {
            state.sensitiveAppActive -> {
                orb.text = "!"
                orb.background = makeOrbDrawable("#DC2626", "#FCA5A5")
            }
            state.isListening -> {
                orb.text = "●"
                orb.background = makeOrbDrawable("#059669", "#6EE7B7")
            }
            state.isProcessing -> {
                orb.text = "…"
                orb.background = makeOrbDrawable("#D97706", "#FCD34D")
            }
            else -> {
                orb.text = "J"
                orb.background = makeOrbDrawable("#1D4ED8", "#38BDF8")
            }
        }

        // Show floating confirmation card when app is in background
        val pending = state.pendingConfirmation
        if (pending != null && !engine.isUiVisible()) {
            confirmTitle?.text = "Confirm: ${pending.action.rawActionName}"
            confirmDetail?.text = "${pending.action.target.ifBlank { "(none)" }}\n${pending.reason}"
            confirmCard?.visibility = View.VISIBLE
        } else {
            confirmCard?.visibility = View.GONE
        }

        // Show concise floating pill for live voice/reply updates
        val pillText = when {
            state.isListening && state.partialTranscript.isNotBlank() -> "\"${state.partialTranscript}\""
            state.isListening -> "Listening (${state.selectedLocale.tag})..."
            state.isProcessing -> "Thinking..."
            state.latestAssistantReply.isNotBlank() && !engine.isUiVisible() -> state.latestAssistantReply
            else -> ""
        }
        if (pillText.isNotEmpty() && pillText != lastShownText) {
            lastShownText = pillText
            showTemporaryStatus(pillText)
        }
    }

    private fun showTemporaryStatus(text: String) {
        val pill = statusPill ?: return
        pill.text = text
        pill.visibility = View.VISIBLE
        mainHandler.removeCallbacks(hideStatusRunnable)
        mainHandler.postDelayed(hideStatusRunnable, 4500L)
    }

    private fun makeOrbDrawable(fillHex: String, strokeHex: String): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(fillHex))
            setStroke(dp(3), Color.parseColor(strokeHex))
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        const val ACTION_STOP = "com.jarvislite.app.overlay.ACTION_STOP"
        private const val CHANNEL_ID = "jarvislite_overlay_channel"
        private const val NOTIFICATION_ID = 2001
    }
}
