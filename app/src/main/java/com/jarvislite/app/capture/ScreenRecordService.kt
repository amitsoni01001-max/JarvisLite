package com.jarvislite.app.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.MediaScannerConnection
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.jarvislite.app.MainActivity
import com.jarvislite.app.R
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.safety.SensitiveAppBlocklist
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

sealed class ScreenRecordEvent(open val timestampMs: Long) {
    data class Started(override val timestampMs: Long) : ScreenRecordEvent(timestampMs)
    data class Saved(
        val fileName: String,
        val durationSec: Int,
        override val timestampMs: Long
    ) : ScreenRecordEvent(timestampMs)

    data class StoppedForSafety(
        val appLabel: String,
        val savedFileName: String?,
        override val timestampMs: Long
    ) : ScreenRecordEvent(timestampMs)

    data class Error(
        val message: String,
        override val timestampMs: Long
    ) : ScreenRecordEvent(timestampMs)
}

/**
 * Dedicated Android 14-compliant MediaProjection Foreground Service for video-only HD screen recording.
 *
 * Key design choices:
 * - Separate from JarvisOverlayService so overlay never requires mediaProjection FGS permissions.
 * - Calls startForeground(..., FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) BEFORE getMediaProjection().
 * - Registers MediaProjection.Callback BEFORE createVirtualDisplay() (mandatory on Android 14+).
 * - Records video-only H.264 MP4 (no AudioSource.MIC) so JarvisLite's voice mic stays free to say "stop recording".
 * - Auto-stops immediately whenever a Banking/UPI app from SensitiveAppBlocklist comes into foreground.
 */
class ScreenRecordService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val stopping = AtomicBoolean(false)

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var pendingVideoUri: Uri? = null
    private var legacyOutputFile: File? = null
    private var currentFileName: String = ""
    private var currentSavedLabel: String = ""
    private var startedAtMs: Long = 0L

    private var timerJob: Job? = null
    private var safetyWatcherJob: Job? = null
    private var projectionCallback: MediaProjection.Callback? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRecordingAndFinish(abortedForSafety = false, safetyLabel = null)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                if (_isRecording.value) {
                    return START_NOT_STICKY
                }
                startForegroundForProjection(0)
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                val resultData = extractResultData(intent)
                if (resultCode == 0 || resultData == null) {
                    emitErrorAndStop("Screen recording permission data missing.")
                    return START_NOT_STICKY
                }
                val activeSiteLabel = MyControlAccessibilityService.activePaymentSiteLabel.value
                val fgPkg = MyControlAccessibilityService.foregroundPackage.value
                if (SensitiveAppBlocklist.isBlockedPackage(fgPkg) || !activeSiteLabel.isNullOrBlank()) {
                    val label = activeSiteLabel ?: SensitiveAppBlocklist.describeBlockedPackage(fgPkg)
                    _lastEvent.value = ScreenRecordEvent.StoppedForSafety(
                        appLabel = label,
                        savedFileName = null,
                        timestampMs = System.currentTimeMillis()
                    )
                    finishServiceOnly()
                    return START_NOT_STICKY
                }
                beginRecording(resultCode, resultData)
            }
            else -> {
                finishServiceOnly()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (_isRecording.value) {
            stopRecordingAndFinish(abortedForSafety = false, safetyLabel = null)
        } else {
            releaseResources()
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun startForegroundForProjection(durationSec: Int) {
        val notification = buildNotification(durationSec)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                REC_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(REC_NOTIFICATION_ID, notification)
        }
    }

    private fun extractResultData(intent: Intent): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
    }

    private fun beginRecording(resultCode: Int, resultData: Intent) {
        stopping.set(false)
        try {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mpm.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException("Android returned null MediaProjection.")
            mediaProjection = projection

            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post {
                        stopRecordingAndFinish(abortedForSafety = false, safetyLabel = null)
                    }
                }
            }
            projectionCallback = callback
            // Mandatory on Android 14 (API 34) BEFORE calling createVirtualDisplay().
            projection.registerCallback(callback, mainHandler)

            val (rawW, rawH, densityDpi) = readDisplayMetrics()
            val (videoW, videoH) = ScreenCaptureUtils.computeSafeVideoSize(rawW, rawH, maxShortSide = 720)
            currentFileName = ScreenCaptureUtils.buildRecordingFileName(System.currentTimeMillis())
            currentSavedLabel = "Movies/JarvisLite/$currentFileName"

            val recorder = createConfiguredRecorder(videoW, videoH)
            mediaRecorder = recorder

            val surface = recorder.surface
            virtualDisplay = projection.createVirtualDisplay(
                "JarvisLiteScreenRec",
                videoW,
                videoH,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                mainHandler
            )

            recorder.start()
            startedAtMs = System.currentTimeMillis()
            _recordingDurationSec.value = 0
            _isRecording.value = true
            _lastEvent.value = ScreenRecordEvent.Started(startedAtMs)

            startTimerLoop()
            startSafetyWatcher()
        } catch (e: SecurityException) {
            cleanupFailedOutput()
            emitErrorAndStop("Screen recording blocked by Android security: ${e.message ?: "permission denied"}")
        } catch (e: Exception) {
            cleanupFailedOutput()
            emitErrorAndStop("Screen recording failed to start: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun readDisplayMetrics(): Triple<Int, Int, Int> {
        val densityDpi = resources.displayMetrics.densityDpi.coerceAtLeast(160)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val bounds = wm?.currentWindowMetrics?.bounds
            val w = bounds?.width()?.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
            val h = bounds?.height()?.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
            Triple(w, h, densityDpi)
        } else {
            Triple(
                resources.displayMetrics.widthPixels,
                resources.displayMetrics.heightPixels,
                densityDpi
            )
        }
    }

    private fun createConfiguredRecorder(videoW: Int, videoH: Int): MediaRecorder {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relPath = "${Environment.DIRECTORY_MOVIES}/JarvisLite"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, currentFileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, relPath)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore video entry.")
            pendingVideoUri = uri
            val pfd = contentResolver.openFileDescriptor(uri, "w")
                ?: throw IllegalStateException("Could not open MediaStore video file descriptor.")
            outputPfd = pfd
            recorder.setOutputFile(pfd.fileDescriptor)
        } else {
            val baseDir = getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                ?: throw IllegalStateException("External Movies storage unavailable.")
            val dir = File(baseDir, "JarvisLite").apply { mkdirs() }
            val file = File(dir, currentFileName)
            legacyOutputFile = file
            recorder.setOutputFile(file.absolutePath)
        }

        recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        recorder.setVideoSize(videoW, videoH)
        recorder.setVideoEncodingBitRate(VIDEO_BITRATE)
        recorder.setVideoFrameRate(VIDEO_FPS)
        recorder.prepare()
        return recorder
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (_isRecording.value) {
                delay(1000L)
                if (!_isRecording.value) break
                val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L)
                    .toInt()
                    .coerceAtLeast(1)
                _recordingDurationSec.value = elapsedSec
                runCatching {
                    val nm = getSystemService(NotificationManager::class.java)
                    nm.notify(REC_NOTIFICATION_ID, buildNotification(elapsedSec))
                }
            }
        }
    }

    private fun startSafetyWatcher() {
        safetyWatcherJob?.cancel()
        safetyWatcherJob = scope.launch {
            MyControlAccessibilityService.isSensitiveAppActive.collect { active ->
                if (active && _isRecording.value) {
                    val pkg = MyControlAccessibilityService.foregroundPackage.value
                    val label = MyControlAccessibilityService.activePaymentSiteLabel.value
                        ?: SensitiveAppBlocklist.describeBlockedPackage(pkg)
                    stopRecordingAndFinish(abortedForSafety = true, safetyLabel = label)
                }
            }
        }
    }

    private fun stopRecordingAndFinish(abortedForSafety: Boolean, safetyLabel: String?) {
        if (!stopping.compareAndSet(false, true)) return

        timerJob?.cancel()
        timerJob = null
        safetyWatcherJob?.cancel()
        safetyWatcherJob = null

        val wasRecording = _isRecording.value
        val elapsedSec = if (startedAtMs > 0L) {
            ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(0)
        } else {
            _recordingDurationSec.value
        }

        var savedOk = false
        val recorder = mediaRecorder
        mediaRecorder = null
        if (recorder != null) {
            if (wasRecording) {
                try {
                    recorder.stop()
                    savedOk = true
                } catch (_: RuntimeException) {
                    // Stopping <500ms after start can throw RuntimeException with no frames written.
                    savedOk = false
                }
            }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }

        releaseDisplayAndProjection()
        closeOutputDescriptor()

        val savedLabel = if (savedOk) {
            finalizeSavedOutput()
            currentSavedLabel
        } else {
            cleanupFailedOutput()
            null
        }

        _isRecording.value = false
        _recordingDurationSec.value = 0

        val now = System.currentTimeMillis()
        when {
            abortedForSafety -> {
                _lastEvent.value = ScreenRecordEvent.StoppedForSafety(
                    appLabel = safetyLabel ?: "Banking/UPI app",
                    savedFileName = savedLabel,
                    timestampMs = now
                )
            }
            savedLabel != null -> {
                _lastEvent.value = ScreenRecordEvent.Saved(
                    fileName = savedLabel,
                    durationSec = elapsedSec,
                    timestampMs = now
                )
            }
            wasRecording -> {
                _lastEvent.value = ScreenRecordEvent.Error(
                    message = "Recording was too short to save. Try recording for at least 1 second.",
                    timestampMs = now
                )
            }
        }

        finishServiceOnly()
    }

    private fun finalizeSavedOutput() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = pendingVideoUri
            pendingVideoUri = null
            if (uri != null) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    contentResolver.update(uri, values, null, null)
                }
            }
        } else {
            val file = legacyOutputFile
            legacyOutputFile = null
            if (file != null && file.exists()) {
                MediaScannerConnection.scanFile(
                    this,
                    arrayOf(file.absolutePath),
                    arrayOf("video/mp4"),
                    null
                )
            }
        }
    }

    private fun cleanupFailedOutput() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = pendingVideoUri
            pendingVideoUri = null
            if (uri != null) {
                runCatching { contentResolver.delete(uri, null, null) }
            }
        } else {
            val file = legacyOutputFile
            legacyOutputFile = null
            if (file != null && file.exists()) {
                runCatching { file.delete() }
            }
        }
    }

    private fun releaseDisplayAndProjection() {
        virtualDisplay?.let { vd ->
            virtualDisplay = null
            runCatching { vd.release() }
        }
        val projection = mediaProjection
        val callback = projectionCallback
        mediaProjection = null
        projectionCallback = null
        if (projection != null) {
            if (callback != null) {
                runCatching { projection.unregisterCallback(callback) }
            }
            runCatching { projection.stop() }
        }
    }

    private fun closeOutputDescriptor() {
        outputPfd?.let { pfd ->
            outputPfd = null
            runCatching { pfd.close() }
        }
    }

    private fun releaseResources() {
        timerJob?.cancel()
        timerJob = null
        safetyWatcherJob?.cancel()
        safetyWatcherJob = null
        mediaRecorder?.let { r ->
            mediaRecorder = null
            runCatching { r.reset() }
            runCatching { r.release() }
        }
        releaseDisplayAndProjection()
        closeOutputDescriptor()
        cleanupFailedOutput()
        _isRecording.value = false
        _recordingDurationSec.value = 0
    }

    private fun emitErrorAndStop(message: String) {
        releaseResources()
        _lastEvent.value = ScreenRecordEvent.Error(message, System.currentTimeMillis())
        finishServiceOnly()
    }

    private fun finishServiceOnly() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            REC_CHANNEL_ID,
            getString(R.string.screen_record_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(durationSec: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val openPending = PendingIntent.getActivity(
            this,
            10,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, ScreenRecordService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            11,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val timeText = ScreenCaptureUtils.formatDuration(durationSec)
        return NotificationCompat.Builder(this, REC_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_jarvis)
            .setContentTitle(getString(R.string.screen_record_notification_title))
            .setContentText("Recording · $timeText (Say 'stop recording' or tap below)")
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Stop & Save", stopPending)
            .build()
    }

    companion object {
        private const val REC_CHANNEL_ID = "jarvislite_screen_record"
        private const val REC_NOTIFICATION_ID = 4102
        private const val VIDEO_BITRATE = 4_000_000
        private const val VIDEO_FPS = 30

        const val ACTION_START = "com.jarvislite.app.capture.START"
        const val ACTION_STOP = "com.jarvislite.app.capture.STOP"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        private val _isRecording = MutableStateFlow(false)
        val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

        private val _recordingDurationSec = MutableStateFlow(0)
        val recordingDurationSec: StateFlow<Int> = _recordingDurationSec.asStateFlow()

        private val _lastEvent = MutableStateFlow<ScreenRecordEvent?>(null)
        val lastEvent: StateFlow<ScreenRecordEvent?> = _lastEvent.asStateFlow()

        fun requestStop(context: Context) {
            if (!_isRecording.value) return
            val stopIntent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.startService(stopIntent)
            }.onFailure {
                runCatching { context.stopService(Intent(context, ScreenRecordService::class.java)) }
            }
        }
    }
}
