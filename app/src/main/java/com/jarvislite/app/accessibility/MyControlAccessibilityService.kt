package com.jarvislite.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Display
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.jarvislite.app.capture.ScreenshotSaver
import com.jarvislite.app.model.ExecutionResult
import com.jarvislite.app.model.ScreenElementInfo
import com.jarvislite.app.model.ScreenSnapshot
import com.jarvislite.app.model.TapVisualEvent
import com.jarvislite.app.safety.SensitiveAppBlocklist
import com.jarvislite.app.voice.MicStabilityPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * AccessibilityService providing guarded Live Screen Cast vision & full screen control:
 * - Captures normalized UI element map + API 30+ downscaled JPEG screenshot (`canTakeScreenshot`)
 * - Executes tap_id, tap_xy, long_press_xy, click_text (with gesture fallback), type_text,
 *   type_into, scroll_down/up, swipe_left/right, go_back, go_home, open_recents,
 *   open_notifications, open_quick_settings
 * - Emits TapVisualEvent so JarvisOverlayService flashes the cyan Stark targeting reticle
 *
 * SAFETY: Immediately aborts ALL screenshots, UI reading, typing, and gestures whenever
 * the active foreground package matches SensitiveAppBlocklist (PhonePe, GPay, Paytm, BHIM, banking apps).
 */
class MyControlAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var lastPaymentSiteScanMs: Long = 0L

    @Volatile
    private var lastScreenshotJpeg: ByteArray? = null

    @Volatile
    private var lastScreenshotPkg: String = ""

    @Volatile
    private var lastScreenshotAtMs: Long = 0L

    private fun clearScreenshotCache() {
        lastScreenshotJpeg = null
        lastScreenshotPkg = ""
        lastScreenshotAtMs = 0L
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()
        if (!pkg.isNullOrBlank()) {
            // Do not overwrite the tracked underlying app when our own floating overlay updates.
            if (pkg == packageName) {
                return
            }
            val blockedPkg = SensitiveAppBlocklist.isBlockedPackage(pkg)
            if (blockedPkg) {
                // Mandatory guardrail: immediately block without reading window content.
                _foregroundPackage.value = pkg
                _activePaymentSiteLabel.value = null
                _isSensitiveAppActive.value = true
                lastCapturedElements = emptyList()
                clearScreenshotCache()
                return
            }

            val eventType = event.eventType
            if (isTapRecordingActive &&
                (eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
                    eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED)
            ) {
                if (!_isSensitiveAppActive.value && pkg != packageName && !SensitiveAppBlocklist.isBlockedPackage(pkg)) {
                    recordLiveAccessibilityTap(event, pkg, isLongPress = eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED)
                }
                return
            }
            val isWindowState = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            val isWindowContent = eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            if (MicStabilityPolicy.shouldIgnoreTransientAccessibilityPackage(pkg, isWindowState)) {
                return
            }
            _foregroundPackage.value = pkg
            if (!isWindowState && !isWindowContent) return

            // Banking/UPI apps are already hard-blocked in O(1) above.
            // Passive screen-visit cache for opted-in Personal Linked Apps (strictly throttled off main thread).
            if (pkg in passiveCachePackages && !SensitiveAppBlocklist.isBrowserPackage(pkg)) {
                maybeCapturePassiveScreenCache(pkg)
            }

            // Only walk the AccessibilityNodeInfo tree for browsers to detect payment URLs.
            if (!SensitiveAppBlocklist.isBrowserPackage(pkg)) {
                _activePaymentSiteLabel.value = null
                _isSensitiveAppActive.value = false
                return
            }

            val now = System.currentTimeMillis()
            if (isWindowState || now - lastPaymentSiteScanMs >= PAYMENT_SITE_SCAN_INTERVAL_MS) {
                lastPaymentSiteScanMs = now
                val root = getTargetAppRootNode()
                if (root != null) {
                    try {
                        val rootPkg = root.packageName?.toString()
                        if (!rootPkg.isNullOrBlank() && SensitiveAppBlocklist.isBlockedPackage(rootPkg)) {
                            _foregroundPackage.value = rootPkg
                            _activePaymentSiteLabel.value = null
                            _isSensitiveAppActive.value = true
                            lastCapturedElements = emptyList()
                            clearScreenshotCache()
                            return
                        }
                        val siteLabel = detectBlockedPaymentSiteOnRoot(root)
                        _activePaymentSiteLabel.value = siteLabel
                        _isSensitiveAppActive.value = (siteLabel != null)
                        if (siteLabel != null) {
                            lastCapturedElements = emptyList()
                            clearScreenshotCache()
                        }
                    } finally {
                        recycleSafely(root)
                    }
                }
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        _activePaymentSiteLabel.value = null
        _isSensitiveAppActive.value = false
        lastCapturedElements = emptyList()
        clearScreenshotCache()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        _activePaymentSiteLabel.value = null
        _isSensitiveAppActive.value = false
        lastCapturedElements = emptyList()
        clearScreenshotCache()
        runCatching { screenshotExecutor.shutdownNow() }
        super.onDestroy()
    }

    fun captureScreenSnapshot(
        includeScreenshot: Boolean,
        onResult: (ScreenSnapshot?) -> Unit
    ) {
        if (emergencyStopped.get()) {
            onResult(null)
            return
        }
        if (SensitiveAppBlocklist.isBlockedPackage(_foregroundPackage.value)) {
            lastCapturedElements = emptyList()
            clearScreenshotCache()
            onResult(null)
            return
        }

        val delivered = AtomicBoolean(false)
        fun finishOnce(snapshot: ScreenSnapshot?) {
            if (delivered.compareAndSet(false, true)) {
                mainHandler.post { onResult(snapshot) }
            }
        }

        try {
            screenshotExecutor.execute {
                val root = try {
                    getTargetAppRootNode()
                } catch (_: Throwable) {
                    null
                }
                if (root == null) {
                    finishOnce(null)
                    return@execute
                }

                val rootPkg: String
                val elements: List<ScreenElementInfo>
                val screenW: Int
                val screenH: Int
                try {
                    rootPkg = root.packageName?.toString().orEmpty()
                    if (rootPkg.isBlank() || rootPkg == packageName) {
                        finishOnce(null)
                        return@execute
                    }
                    if (SensitiveAppBlocklist.isBlockedPackage(rootPkg)) {
                        _foregroundPackage.value = rootPkg
                        _activePaymentSiteLabel.value = null
                        _isSensitiveAppActive.value = true
                        lastCapturedElements = emptyList()
                        clearScreenshotCache()
                        finishOnce(null)
                        return@execute
                    }
                    val siteLabel = detectBlockedPaymentSiteOnRoot(root)
                    if (siteLabel != null) {
                        _activePaymentSiteLabel.value = siteLabel
                        _isSensitiveAppActive.value = true
                        lastCapturedElements = emptyList()
                        clearScreenshotCache()
                        finishOnce(null)
                        return@execute
                    }
                    _activePaymentSiteLabel.value = null
                    _isSensitiveAppActive.value = false
                    val size = getFullScreenSize()
                    screenW = size.first
                    screenH = size.second
                    elements = extractScreenElements(root, screenW, screenH)
                    lastCapturedElements = elements
                } catch (_: Throwable) {
                    finishOnce(null)
                    return@execute
                } finally {
                    recycleSafely(root)
                }

                val capturedAt = System.currentTimeMillis()
                if (!includeScreenshot || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    finishOnce(ScreenSnapshot(rootPkg, screenW, screenH, elements, null, capturedAt))
                    return@execute
                }

                val cachedBytes = lastScreenshotJpeg
                val cachedAgeMs = capturedAt - lastScreenshotAtMs
                if (cachedBytes != null &&
                    lastScreenshotPkg == rootPkg &&
                    cachedAgeMs in 0..SCREENSHOT_CACHE_REUSE_MS
                ) {
                    finishOnce(ScreenSnapshot(rootPkg, screenW, screenH, elements, cachedBytes, capturedAt))
                    return@execute
                }

                try {
                    takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        screenshotExecutor,
                        object : TakeScreenshotCallback {
                            override fun onSuccess(screenshot: ScreenshotResult) {
                                var hwBitmap: Bitmap? = null
                                var softBitmap: Bitmap? = null
                                var scaledBitmap: Bitmap? = null
                                val hwBuffer = screenshot.hardwareBuffer
                                val jpegBytes: ByteArray? = try {
                                    hwBitmap = Bitmap.wrapHardwareBuffer(hwBuffer, screenshot.colorSpace)
                                    if (hwBitmap == null) {
                                        null
                                    } else {
                                        softBitmap = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                        val src = softBitmap
                                        if (src == null) {
                                            null
                                        } else {
                                            val maxWidth = HD_SCREENCAST_MAX_WIDTH
                                            val target = if (src.width > maxWidth) {
                                                val ratio = maxWidth.toFloat() / src.width.toFloat()
                                                val newH = (src.height * ratio).toInt().coerceAtLeast(1)
                                                val created = Bitmap.createScaledBitmap(src, maxWidth, newH, true)
                                                scaledBitmap = created
                                                created
                                            } else {
                                                src
                                            }
                                            ByteArrayOutputStream().use { bos ->
                                                target.compress(Bitmap.CompressFormat.JPEG, HD_SCREENCAST_JPEG_QUALITY, bos)
                                                bos.toByteArray()
                                            }
                                        }
                                    }
                                } catch (_: Throwable) {
                                    null
                                } finally {
                                    runCatching { hwBuffer.close() }
                                    scaledBitmap?.let {
                                        if (it !== softBitmap) {
                                            runCatching { it.recycle() }
                                        }
                                    }
                                    runCatching { softBitmap?.recycle() }
                                    runCatching { hwBitmap?.recycle() }
                                }
                                if (jpegBytes != null &&
                                    jpegBytes.isNotEmpty() &&
                                    !SensitiveAppBlocklist.isBlockedPackage(rootPkg) &&
                                    !_isSensitiveAppActive.value
                                ) {
                                    lastScreenshotJpeg = jpegBytes
                                    lastScreenshotPkg = rootPkg
                                    lastScreenshotAtMs = System.currentTimeMillis()
                                }
                                finishOnce(
                                    ScreenSnapshot(
                                        packageName = rootPkg,
                                        screenWidth = screenW,
                                        screenHeight = screenH,
                                        elements = elements,
                                        screenshotJpeg = jpegBytes,
                                        capturedAtMs = capturedAt
                                    )
                                )
                            }

                            override fun onFailure(errorCode: Int) {
                                val fallbackBytes = if (errorCode == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                                    val c = lastScreenshotJpeg
                                    val age = System.currentTimeMillis() - lastScreenshotAtMs
                                    if (c != null && lastScreenshotPkg == rootPkg && age in 0..SCREENSHOT_RATE_LIMIT_FALLBACK_MS) c else null
                                } else {
                                    null
                                }
                                finishOnce(
                                    ScreenSnapshot(
                                        packageName = rootPkg,
                                        screenWidth = screenW,
                                        screenHeight = screenH,
                                        elements = elements,
                                        screenshotJpeg = fallbackBytes,
                                        capturedAtMs = capturedAt
                                    )
                                )
                            }
                        }
                    )
                } catch (_: Throwable) {
                    finishOnce(ScreenSnapshot(rootPkg, screenW, screenH, elements, null, capturedAt))
                }
            }
        } catch (_: Throwable) {
            finishOnce(null)
        }
    }

    fun takeAndSaveScreenshot(onResult: (ExecutionResult) -> Unit) {
        if (emergencyStopped.get()) {
            onResult(ExecutionResult.Blocked("Emergency Stop / Kill Switch is active. Screenshot aborted."))
            return
        }
        val trackedPkg = _foregroundPackage.value
        if (SensitiveAppBlocklist.isBlockedPackage(trackedPkg)) {
            val label = SensitiveAppBlocklist.describeBlockedPackage(trackedPkg)
            onResult(ExecutionResult.Blocked("Blocked: $label is protected by the Sensitive App Blocklist."))
            return
        }

        val peekRoot = getTargetAppRootNode()
        if (peekRoot != null) {
            try {
                val rootPkg = peekRoot.packageName?.toString()
                if (!rootPkg.isNullOrBlank() && rootPkg != packageName) {
                    _foregroundPackage.value = rootPkg
                    val blocked = SensitiveAppBlocklist.isBlockedPackage(rootPkg)
                    if (blocked) {
                        val label = SensitiveAppBlocklist.describeBlockedPackage(rootPkg)
                        _activePaymentSiteLabel.value = null
                        _isSensitiveAppActive.value = true
                        lastCapturedElements = emptyList()
                        onResult(ExecutionResult.Blocked("Blocked: $label is protected by the Sensitive App Blocklist."))
                        return
                    }
                    val siteLabel = detectBlockedPaymentSiteOnRoot(peekRoot)
                    _activePaymentSiteLabel.value = siteLabel
                    _isSensitiveAppActive.value = (siteLabel != null)
                    if (siteLabel != null) {
                        lastCapturedElements = emptyList()
                        onResult(ExecutionResult.Blocked("Blocked: $siteLabel is protected (Money/Payment Site Shield)."))
                        return
                    }
                }
            } finally {
                recycleSafely(peekRoot)
            }
        }

        val delivered = AtomicBoolean(false)
        fun finishOnce(result: ExecutionResult) {
            if (delivered.compareAndSet(false, true)) {
                mainHandler.post { onResult(result) }
            }
        }

        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                try {
                    takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        screenshotExecutor,
                        object : TakeScreenshotCallback {
                            override fun onSuccess(screenshot: ScreenshotResult) {
                                var hwBitmap: Bitmap? = null
                                var softBitmap: Bitmap? = null
                                val hwBuffer = screenshot.hardwareBuffer
                                val outcome: ExecutionResult = try {
                                    hwBitmap = Bitmap.wrapHardwareBuffer(hwBuffer, screenshot.colorSpace)
                                    softBitmap = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                                    val bmp = softBitmap
                                    if (bmp == null) {
                                        ExecutionResult.Error("Could not decode screenshot bitmap.")
                                    } else {
                                        ScreenshotSaver.saveBitmapToGallery(applicationContext, bmp).fold(
                                            onSuccess = { savedPath ->
                                                ExecutionResult.Success(
                                                    message = "Screenshot saved to $savedPath",
                                                    spokenOverride = "Screenshot saved."
                                                )
                                            },
                                            onFailure = { err ->
                                                ExecutionResult.Error(
                                                    "Failed to save screenshot: ${err.message ?: err.javaClass.simpleName}"
                                                )
                                            }
                                        )
                                    }
                                } catch (e: Throwable) {
                                    ExecutionResult.Error("Screenshot error: ${e.message ?: e.javaClass.simpleName}")
                                } finally {
                                    runCatching { hwBuffer.close() }
                                    runCatching { softBitmap?.recycle() }
                                    runCatching { hwBitmap?.recycle() }
                                }
                                finishOnce(outcome)
                            }

                            override fun onFailure(errorCode: Int) {
                                if (errorCode == ERROR_TAKE_SCREENSHOT_SECURE_WINDOW) {
                                    finishOnce(
                                        ExecutionResult.Blocked("Protected screen (FLAG_SECURE) cannot be captured.")
                                    )
                                } else {
                                    mainHandler.post {
                                        val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                                        finishOnce(
                                            if (ok) {
                                                ExecutionResult.Success(
                                                    message = "System screenshot captured!",
                                                    spokenOverride = "Screenshot saved."
                                                )
                                            } else {
                                                ExecutionResult.Error(
                                                    "Screenshot failed (code=$errorCode). Wait 1 second and try again."
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                } catch (e: Exception) {
                    val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                    finishOnce(
                        if (ok) {
                            ExecutionResult.Success(
                                message = "System screenshot captured!",
                                spokenOverride = "Screenshot saved."
                            )
                        } else {
                            ExecutionResult.Error("Screenshot failed: ${e.message ?: e.javaClass.simpleName}")
                        }
                    )
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                finishOnce(
                    if (ok) {
                        ExecutionResult.Success(
                            message = "System screenshot captured!",
                            spokenOverride = "Screenshot saved."
                        )
                    } else {
                        ExecutionResult.Error("Android declined system screenshot.")
                    }
                )
            }
            else -> {
                finishOnce(
                    ExecutionResult.Error(
                        "Voice screenshot requires Android 9+ with JarvisLite Accessibility Service enabled."
                    )
                )
            }
        }
    }

    fun executeScreenAction(target: String): ExecutionResult {
        if (emergencyStopped.get()) {
            return ExecutionResult.Blocked("Emergency Stop / Kill Switch is active. Screen action aborted.")
        }

        // Check tracked foreground package first WITHOUT touching window nodes.
        val trackedPkg = _foregroundPackage.value
        if (SensitiveAppBlocklist.isBlockedPackage(trackedPkg)) {
            val label = SensitiveAppBlocklist.describeBlockedPackage(trackedPkg)
            return ExecutionResult.Blocked(
                "Ignored: $label is protected by the Sensitive App Blocklist."
            )
        }

        val parsed = ScreenActionTargetParser.parse(target)
        if (parsed is ParsedScreenTarget.Unsupported) {
            val msg = if (target.trim().isEmpty()) {
                "screen_action target is empty."
            } else {
                "Unsupported screen_action target '$target'."
            }
            return ExecutionResult.Error(msg)
        }

        // Global system actions do not inspect window content.
        when (parsed) {
            ParsedScreenTarget.GoBack -> return runGlobalAction(GLOBAL_ACTION_BACK, "go_back")
            ParsedScreenTarget.GoHome -> return runGlobalAction(GLOBAL_ACTION_HOME, "go_home")
            ParsedScreenTarget.OpenRecents -> return runGlobalAction(GLOBAL_ACTION_RECENTS, "open_recents")
            ParsedScreenTarget.OpenNotifications -> return runGlobalAction(GLOBAL_ACTION_NOTIFICATIONS, "open_notifications")
            ParsedScreenTarget.OpenQuickSettings -> return runGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS, "open_quick_settings")
            else -> Unit
        }

        val root = getTargetAppRootNode()
            ?: return ExecutionResult.Error(
                "No target app window available. Open the app you want to control (with Floating Jarvis Orb active)."
            )

        return try {
            val rootPkg = root.packageName?.toString()
            if (!rootPkg.isNullOrBlank() && rootPkg != packageName) {
                _foregroundPackage.value = rootPkg
                val blocked = SensitiveAppBlocklist.isBlockedPackage(rootPkg)
                if (blocked) {
                    val label = SensitiveAppBlocklist.describeBlockedPackage(rootPkg)
                    _activePaymentSiteLabel.value = null
                    _isSensitiveAppActive.value = true
                    lastCapturedElements = emptyList()
                    return ExecutionResult.Blocked(
                        "Ignored: $label is protected by the Sensitive App Blocklist."
                    )
                }
                val siteLabel = detectBlockedPaymentSiteOnRoot(root)
                _activePaymentSiteLabel.value = siteLabel
                _isSensitiveAppActive.value = (siteLabel != null)
                if (siteLabel != null) {
                    lastCapturedElements = emptyList()
                    return ExecutionResult.Blocked(
                        "Ignored: $siteLabel is protected by the Money/Payment Site Shield."
                    )
                }
            }

            when (parsed) {
                ParsedScreenTarget.ScrollDown -> performScroll(root, forward = true)
                ParsedScreenTarget.ScrollUp -> performScroll(root, forward = false)
                ParsedScreenTarget.SwipeLeft -> performSwipeHorizontal(swipeLeft = true)
                ParsedScreenTarget.SwipeRight -> performSwipeHorizontal(swipeLeft = false)
                is ParsedScreenTarget.ClickText -> performClickTextMultiWindow(root, parsed.query, longPress = false)
                is ParsedScreenTarget.LongPressText -> performClickTextMultiWindow(root, parsed.query, longPress = true)
                is ParsedScreenTarget.TapId -> performTapId(root, parsed.id)
                is ParsedScreenTarget.TrainedTap -> performTrainedTap(root, parsed)
                is ParsedScreenTarget.TapXY -> performTapNormalized(parsed.xNorm, parsed.yNorm, "Tap", longPress = false)
                is ParsedScreenTarget.LongPressXY -> performTapNormalized(parsed.xNorm, parsed.yNorm, "Hold", longPress = true)
                is ParsedScreenTarget.TypeText -> performTypeText(root, parsed.text, parsed.pressEnter)
                is ParsedScreenTarget.TypeInto -> performTypeInto(parsed.xNorm, parsed.yNorm, parsed.text, parsed.pressEnter)
                is ParsedScreenTarget.TypeIntoLabel -> performTypeIntoLabel(root, parsed.fieldQuery, parsed.text, parsed.pressEnter)
                is ParsedScreenTarget.ReadScreen -> {
                    val (screenW, screenH) = getFullScreenSize()
                    val elements = extractScreenElements(root, screenW, screenH)
                    lastCapturedElements = elements
                    val labels = elements.map { it.label }.filter { it.isNotBlank() }.distinct().take(8)
                    val summary = if (labels.isNotEmpty()) labels.joinToString(", ") else "No readable text found."
                    ExecutionResult.Success("Screen: $summary", spokenOverride = summary)
                }
                else -> ExecutionResult.Error("Unsupported screen_action target '$target'.")
            }
        } finally {
            recycleSafely(root)
        }
    }

    private fun runGlobalAction(actionId: Int, label: String): ExecutionResult {
        val ok = performGlobalAction(actionId)
        return if (ok) {
            ExecutionResult.Success("Performed global action: $label")
        } else {
            ExecutionResult.Error("Android declined $label.")
        }
    }

    private fun getFullScreenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val bounds = wm?.currentWindowMetrics?.bounds
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                bounds.width() to bounds.height()
            } else {
                resources.displayMetrics.widthPixels.coerceAtLeast(1) to
                    resources.displayMetrics.heightPixels.coerceAtLeast(1)
            }
        } else {
            resources.displayMetrics.widthPixels.coerceAtLeast(1) to
                resources.displayMetrics.heightPixels.coerceAtLeast(1)
        }
    }

    private fun extractNodeDisplayLabel(node: AccessibilityNodeInfo, allowDescendantAggregation: Boolean): String {
        val text = node.text?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) return text
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (desc.isNotEmpty()) return desc
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val hint = node.hintText?.toString()?.trim().orEmpty()
            if (hint.isNotEmpty()) return hint
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val tooltip = node.tooltipText?.toString()?.trim().orEmpty()
            if (tooltip.isNotEmpty()) return tooltip
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val stateDesc = node.stateDescription?.toString()?.trim().orEmpty()
            if (stateDesc.isNotEmpty()) return stateDesc
        }
        if (allowDescendantAggregation && (node.isClickable || node.isLongClickable)) {
            val agg = aggregateDescendantLabel(node)
            if (agg.isNotEmpty()) return agg
        }
        return ""
    }

    private fun aggregateDescendantLabel(container: AccessibilityNodeInfo): String {
        val parts = mutableListOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        var childVisited = 0
        val topCount = container.childCount.coerceAtMost(12)
        for (i in 0 until topCount) {
            container.getChild(i)?.let { queue.add(it) }
        }
        while (queue.isNotEmpty() && childVisited < 12 && parts.size < 3) {
            val ch = queue.removeFirst()
            childVisited++
            if (!ch.isVisibleToUser) continue
            val t = ch.text?.toString()?.trim().orEmpty()
            val d = ch.contentDescription?.toString()?.trim().orEmpty()
            val piece = if (t.isNotEmpty()) t else d
            if (piece.isNotEmpty() && piece.length <= 42 && parts.none { it.equals(piece, ignoreCase = true) }) {
                parts.add(piece)
            }
            if (parts.size < 3 && childVisited < 10) {
                val gc = ch.childCount.coerceAtMost(4)
                for (j in 0 until gc) {
                    ch.getChild(j)?.let { queue.add(it) }
                }
            }
        }
        return parts.joinToString(" ").trim().take(80)
    }

    private fun extractScreenElements(
        root: AccessibilityNodeInfo,
        screenW: Int,
        screenH: Int
    ): List<ScreenElementInfo> {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val rawCollected = mutableListOf<ScreenElementInfo>()
        val rect = Rect()
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_SNAPSHOT_NODES && rawCollected.size < MAX_SNAPSHOT_ELEMENTS * 2) {
            val node = queue.removeFirst()
            visited++

            val count = node.childCount
            for (i in 0 until count) {
                node.getChild(i)?.let { queue.add(it) }
            }

            if (!node.isVisibleToUser) continue
            node.getBoundsInScreen(rect)
            if (rect.isEmpty || rect.right <= 0 || rect.bottom <= 0 || rect.left >= screenW || rect.top >= screenH) {
                continue
            }

            val clickable = node.isClickable || node.isLongClickable
            val editable = node.isEditable
            val scrollable = node.isScrollable
            val resHint = ScreenTextMatcher.sanitizeResourceIdHint(node.viewIdResourceName)
            val label = extractNodeDisplayLabel(node, allowDescendantAggregation = clickable)

            if (label.isEmpty() && resHint.isEmpty() && !clickable && !editable) continue

            val visL = rect.left.coerceIn(0, screenW)
            val visT = rect.top.coerceIn(0, screenH)
            val visR = rect.right.coerceIn(0, screenW)
            val visB = rect.bottom.coerceIn(0, screenH)
            val cxNorm = ((((visL + visR) * 0.5f) * 1000f) / screenW).toInt().coerceIn(0, 1000)
            val cyNorm = ((((visT + visB) * 0.5f) * 1000f) / screenH).toInt().coerceIn(0, 1000)
            val leftNorm = ((visL * 1000f) / screenW).toInt().coerceIn(0, 1000)
            val topNorm = ((visT * 1000f) / screenH).toInt().coerceIn(0, 1000)
            val rightNorm = ((visR * 1000f) / screenW).toInt().coerceIn(0, 1000)
            val bottomNorm = ((visB * 1000f) / screenH).toInt().coerceIn(0, 1000)
            val effectiveLabel = when {
                label.isNotEmpty() -> label
                resHint.isNotEmpty() -> resHint
                else -> node.className?.toString()?.substringAfterLast('.') ?: "View"
            }

            val duplicate = rawCollected.any { existing ->
                abs(existing.centerXNorm - cxNorm) < 18 &&
                    abs(existing.centerYNorm - cyNorm) < 18 &&
                    existing.label.equals(effectiveLabel, ignoreCase = true)
            }
            if (duplicate) continue

            val clsShort = node.className?.toString()?.substringAfterLast('.') ?: "View"
            rawCollected.add(
                ScreenElementInfo(
                    id = 0,
                    label = effectiveLabel,
                    classNameShort = clsShort,
                    centerXNorm = cxNorm,
                    centerYNorm = cyNorm,
                    clickable = clickable,
                    editable = editable,
                    scrollable = scrollable,
                    leftNorm = leftNorm,
                    topNorm = topNorm,
                    rightNorm = rightNorm,
                    bottomNorm = bottomNorm,
                    resourceIdHint = resHint
                )
            )
        }

        // Sort top-to-bottom, left-to-right in reading order before assigning IDs 1..N.
        return rawCollected
            .sortedWith(compareBy<ScreenElementInfo> { it.centerYNorm / 35 }.thenBy { it.centerXNorm })
            .take(MAX_SNAPSHOT_ELEMENTS)
            .mapIndexed { idx, item -> item.copy(id = idx + 1) }
    }

    /**
     * Collects all visible non-Jarvis application windows ordered by focus/active status then Z-layer desc.
     */
    private fun getCandidateAppRootNodes(): List<AccessibilityNodeInfo> {
        val ranked = mutableListOf<Triple<Boolean, Int, AccessibilityNodeInfo>>()
        runCatching {
            val windowList = windows
            if (!windowList.isNullOrEmpty()) {
                for (window in windowList) {
                    if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                    val root = window.root ?: continue
                    val pkg = root.packageName?.toString()
                    if (!pkg.isNullOrBlank() && pkg != packageName) {
                        val isFront = window.isActive || window.isFocused
                        ranked.add(Triple(isFront, window.layer, root))
                    } else {
                        recycleSafely(root)
                    }
                }
            }
        }
        if (ranked.isNotEmpty()) {
            return ranked
                .sortedWith(compareByDescending<Triple<Boolean, Int, AccessibilityNodeInfo>> { it.first }.thenByDescending { it.second })
                .map { it.third }
        }
        val active = rootInActiveWindow ?: return emptyList()
        val activePkg = active.packageName?.toString()
        return if (!activePkg.isNullOrBlank() && activePkg != packageName) {
            listOf(active)
        } else {
            emptyList()
        }
    }

    /**
     * Finds the topmost application window belonging to another app so overlay actions
     * operate on the underlying app instead of JarvisLite's own floating bubble.
     */
    private fun getTargetAppRootNode(): AccessibilityNodeInfo? {
        val roots = getCandidateAppRootNodes()
        if (roots.isEmpty()) return null
        for (i in 1 until roots.size) {
            recycleSafely(roots[i])
        }
        return roots.first()
    }

    private fun performTapId(root: AccessibilityNodeInfo, id: Int): ExecutionResult {
        val elem = lastCapturedElements.firstOrNull { it.id == id }
            ?: return ExecutionResult.Error("Element #$id is not in the latest screen map. Scan screen again.")
        val (screenW, screenH) = getFullScreenSize()
        val rect = Rect()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var bestNode: AccessibilityNodeInfo? = null
        var bestDistSq = 95 * 95 + 1
        while (queue.isNotEmpty() && visited < MAX_NODE_VISITS) {
            val node = queue.removeFirst()
            visited++
            val count = node.childCount
            for (i in 0 until count) {
                node.getChild(i)?.let { queue.add(it) }
            }
            if (!node.isVisibleToUser) continue
            node.getBoundsInScreen(rect)
            if (rect.isEmpty || rect.right <= 0 || rect.bottom <= 0 || rect.left >= screenW || rect.top >= screenH) continue
            val cxN = ((rect.centerX() * 1000f) / screenW).toInt()
            val cyN = ((rect.centerY() * 1000f) / screenH).toInt()
            val dx = cxN - elem.centerXNorm
            val dy = cyN - elem.centerYNorm
            val distSq = dx * dx + dy * dy
            if (distSq < bestDistSq) {
                val nodeLabel = extractNodeDisplayLabel(node, allowDescendantAggregation = node.isClickable)
                val labelMatches = elem.label.isBlank() ||
                    elem.label == elem.classNameShort ||
                    nodeLabel.equals(elem.label, ignoreCase = true) ||
                    (elem.resourceIdHint.isNotBlank() &&
                        ScreenTextMatcher.sanitizeResourceIdHint(node.viewIdResourceName)
                            .equals(elem.resourceIdHint, ignoreCase = true))
                if (labelMatches || distSq <= 35 * 35) {
                    bestDistSq = distSq
                    bestNode = node
                }
            }
        }
        if (bestNode != null) {
            val smart = executeSmartNodeTap(
                node = bestNode,
                matchedLabel = elem.label,
                longPress = false,
                screenW = screenW,
                screenH = screenH
            )
            if (smart is ExecutionResult.Success) {
                return ExecutionResult.Success("Tapped #$id '${elem.label}'.", spokenOverride = "Tapped.")
            }
        }
        val direct = performTapNormalized(elem.centerXNorm, elem.centerYNorm, elem.label, longPress = false)
        return if (direct is ExecutionResult.Success) {
            ExecutionResult.Success("Tapped #$id '${elem.label}'.", spokenOverride = "Tapped.")
        } else {
            direct
        }
    }

    private fun performTapNormalized(
        xNorm: Int,
        yNorm: Int,
        label: String,
        longPress: Boolean
    ): ExecutionResult {
        val (screenW, screenH) = getFullScreenSize()
        val px = ((xNorm.coerceIn(0, 1000) / 1000f) * screenW).coerceIn(6f, (screenW - 6).toFloat())
        val py = ((yNorm.coerceIn(0, 1000) / 1000f) * screenH).coerceIn(24f, (screenH - 12).toFloat())
        return dispatchPointGesture(px, py, label, longPress)
    }

    private fun isWebViewOrCustomTouch(node: AccessibilityNodeInfo): Boolean {
        val cls = node.className?.toString().orEmpty()
        if (cls.contains("WebView", ignoreCase = true)) return true
        val pkg = node.packageName?.toString().orEmpty()
        if (pkg.isNotEmpty() && SensitiveAppBlocklist.isBrowserPackage(pkg)) return true
        return !hasClickableAncestor(node)
    }

    private fun clampedVisibleCenter(rect: Rect, screenW: Int, screenH: Int): Pair<Float, Float>? {
        if (rect.isEmpty) return null
        val visL = rect.left.coerceIn(6, (screenW - 6).coerceAtLeast(6))
        val visR = rect.right.coerceIn(6, (screenW - 6).coerceAtLeast(6))
        val visT = rect.top.coerceIn(24, (screenH - 12).coerceAtLeast(24))
        val visB = rect.bottom.coerceIn(24, (screenH - 12).coerceAtLeast(24))
        if (visR < visL || visB < visT) return null
        return ((visL + visR) * 0.5f) to ((visT + visB) * 0.5f)
    }

    private fun executeSmartNodeTap(
        node: AccessibilityNodeInfo,
        matchedLabel: String,
        longPress: Boolean,
        screenW: Int,
        screenH: Int
    ): ExecutionResult {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val pt = clampedVisibleCenter(rect, screenW, screenH)
        val spoken = if (longPress) "Long-pressed." else "Tapped."
        val preferGesture = isWebViewOrCustomTouch(node)

        if (preferGesture && pt != null) {
            val gest = dispatchPointGesture(pt.first, pt.second, matchedLabel, longPress)
            if (gest is ExecutionResult.Success) {
                return gest.copy(spokenOverride = spoken)
            }
        }

        val actionOk = if (longPress) tryLongClickNodeOrAncestor(node) else tryClickNodeOrAncestor(node)
        if (actionOk) {
            if (pt != null) {
                _tapVisualEvent.value = TapVisualEvent(
                    xPx = pt.first,
                    yPx = pt.second,
                    label = matchedLabel.take(24),
                    timestampMs = System.currentTimeMillis()
                )
            }
            val verb = if (longPress) "Long-pressed" else "Tapped"
            return ExecutionResult.Success(message = "$verb '$matchedLabel'.", spokenOverride = spoken)
        }

        if (pt != null) {
            val fallback = dispatchPointGesture(pt.first, pt.second, matchedLabel, longPress)
            return if (fallback is ExecutionResult.Success) fallback.copy(spokenOverride = spoken) else fallback
        }
        return ExecutionResult.Error("Could not tap '$matchedLabel'.")
    }

    private fun dispatchPointGesture(
        px: Float,
        py: Float,
        label: String,
        longPress: Boolean
    ): ExecutionResult {
        _tapVisualEvent.value = TapVisualEvent(
            xPx = px,
            yPx = py,
            label = label.take(24),
            timestampMs = System.currentTimeMillis()
        )
        // Tiny non-zero stroke prevents OEM/WebView touch controllers from dropping zero-length taps.
        val path = Path().apply {
            moveTo(px, py)
            lineTo(px + 0.5f, py + 0.5f)
        }
        val durationMs = if (longPress) 700L else 95L
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = dispatchGesture(gesture, null, null)
        return if (dispatched) {
            val verb = if (longPress) "Long-pressed" else "Tapped"
            ExecutionResult.Success("$verb '$label' at (${px.toInt()}, ${py.toInt()}).")
        } else {
            ExecutionResult.Error("Android declined gesture tap at (${px.toInt()}, ${py.toInt()}).")
        }
    }

    private fun performClickTextMultiWindow(
        primaryRoot: AccessibilityNodeInfo,
        query: String,
        longPress: Boolean
    ): ExecutionResult {
        val primaryResult = performClickText(primaryRoot, query, longPress = longPress)
        if (primaryResult is ExecutionResult.Success) return primaryResult
        val allRoots = getCandidateAppRootNodes()
        val primaryPkg = primaryRoot.packageName?.toString().orEmpty()
        for (extraRoot in allRoots) {
            try {
                val extraPkg = extraRoot.packageName?.toString().orEmpty()
                if (extraPkg == primaryPkg) continue
                if (SensitiveAppBlocklist.isBlockedPackage(extraPkg)) {
                    clearScreenshotCache()
                    continue
                }
                if (detectBlockedPaymentSiteOnRoot(extraRoot) != null) {
                    clearScreenshotCache()
                    continue
                }
                val secondaryResult = performClickText(extraRoot, query, longPress = longPress)
                if (secondaryResult is ExecutionResult.Success) return secondaryResult
            } finally {
                recycleSafely(extraRoot)
            }
        }
        return primaryResult
    }

    private fun performClickText(
        root: AccessibilityNodeInfo,
        query: String,
        longPress: Boolean = false
    ): ExecutionResult {
        if (query.isEmpty()) {
            return ExecutionResult.Error("click_text requires non-empty text.")
        }

        val (screenW, screenH) = getFullScreenSize()
        val rect = Rect()
        val (nodes, candidates) = collectTapCandidates(root, screenW, screenH)
        val bestMatch = ScreenTextMatcher.findBestMatch(query, candidates)
        if (bestMatch != null && bestMatch.index in nodes.indices) {
            val matchedNode = nodes[bestMatch.index]
            return executeSmartNodeTap(
                node = matchedNode,
                matchedLabel = bestMatch.matchedLabel,
                longPress = longPress,
                screenW = screenW,
                screenH = screenH
            )
        }

        // Fallback to framework text search, preferring visible/on-screen nodes first.
        val frameworkMatches = root.findAccessibilityNodeInfosByText(query).orEmpty()
        val sortedMatches = frameworkMatches.sortedByDescending { node ->
            node.getBoundsInScreen(rect)
            val onScreen = node.isVisibleToUser && !rect.isEmpty &&
                rect.right > 0 && rect.bottom > 0 && rect.left < screenW && rect.top < screenH
            (if (onScreen) 2 else 0) + (if (hasClickableAncestor(node)) 1 else 0)
        }
        for (node in sortedMatches) {
            if (!node.isVisibleToUser) continue
            val res = executeSmartNodeTap(node, query, longPress, screenW, screenH)
            if (res is ExecutionResult.Success) return res
        }

        // Fallback to meaningful core term when query includes generic words like "button" or "icon".
        val genericTokens = setOf("button", "btn", "icon", "bar", "tab", "box", "field", "option", "menu", "app", "par", "pe", "me", "mein", "ka", "ki", "ke")
        val coreQuery = query.split(Regex("\\s+"))
            .filter { it.isNotBlank() && it.lowercase() !in genericTokens }
            .joinToString(" ")
            .trim()
        if (coreQuery.isNotEmpty() && !coreQuery.equals(query, ignoreCase = true)) {
            val coreMatch = ScreenTextMatcher.findBestMatch(coreQuery, candidates)
            if (coreMatch != null && coreMatch.index in nodes.indices) {
                val res = executeSmartNodeTap(nodes[coreMatch.index], coreMatch.matchedLabel, longPress, screenW, screenH)
                if (res is ExecutionResult.Success) return res
            }
        }

        return ExecutionResult.Error("'$query' not found on screen.")
    }

    private fun performTypeText(
        root: AccessibilityNodeInfo,
        text: String,
        pressEnter: Boolean,
        allowAutoOpenInput: Boolean = true
    ): ExecutionResult {
        val targetNode = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?.takeIf { it.isEditable && it.isVisibleToUser }
            ?: findFirstEditableNode(root)

        if (targetNode == null) {
            if (allowAutoOpenInput) {
                val triggers = listOf("search", "type a message", "message", "add a comment", "comment", "ask", "write")
                for (trigger in triggers) {
                    val opened = performClickText(root, trigger)
                    if (opened is ExecutionResult.Success) {
                        scheduleDelayedType(text, pressEnter)
                        return ExecutionResult.Success(
                            message = "Opened input box ('$trigger') and typing '$text'.",
                            spokenOverride = "Typed."
                        )
                    }
                }
            }
            return ExecutionResult.Error("No text box found on screen. Tap a search or message box first.")
        }

        runCatching { targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS) }
        runCatching { targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK) }

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        var typed = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (!typed) {
            typed = pasteIntoNode(targetNode, text)
        }
        if (!typed) {
            return ExecutionResult.Error("Could not type into this input field.")
        }

        if (pressEnter) {
            var enterSent = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                enterSent = runCatching {
                    targetNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                }.getOrDefault(false)
            }
            if (!enterSent) {
                mainHandler.postDelayed({
                    if (emergencyStopped.get()) return@postDelayed
                    if (SensitiveAppBlocklist.isBlockedPackage(_foregroundPackage.value)) return@postDelayed
                    val freshRoot = getTargetAppRootNode() ?: return@postDelayed
                    try {
                        val freshPkg = freshRoot.packageName?.toString()
                        if (SensitiveAppBlocklist.isBlockedPackage(freshPkg)) return@postDelayed
                        for (submitWord in listOf("send", "search", "go", "submit", "done")) {
                            if (performClickText(freshRoot, submitWord) is ExecutionResult.Success) {
                                break
                            }
                        }
                    } finally {
                        recycleSafely(freshRoot)
                    }
                }, 180L)
            }
        }
        val suffix = if (pressEnter) " + Enter" else ""
        return ExecutionResult.Success("Typed '$text'$suffix.", spokenOverride = "Typed.")
    }

    private fun pasteIntoNode(node: AccessibilityNodeInfo, text: String): Boolean {
        return runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText("jarvis_type", text))
            val existingText = node.text?.toString().orEmpty()
            val hintText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString().orEmpty()
            } else {
                ""
            }
            if (existingText.isNotEmpty() && existingText != hintText) {
                val selArgs = Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, existingText.length)
                }
                runCatching { node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs) }
            }
            node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }.getOrDefault(false)
    }

    private fun scheduleDelayedType(text: String, pressEnter: Boolean, attempt: Int = 0) {
        isDelayedTypePending.set(true)
        val delayMs = when (attempt) {
            0 -> 360L
            1 -> 450L
            else -> 550L
        }
        mainHandler.postDelayed({
            if (emergencyStopped.get() || SensitiveAppBlocklist.isBlockedPackage(_foregroundPackage.value)) {
                isDelayedTypePending.set(false)
                return@postDelayed
            }
            val freshRoot = getTargetAppRootNode() ?: run {
                if (attempt < 2) {
                    scheduleDelayedType(text, pressEnter, attempt = attempt + 1)
                } else {
                    isDelayedTypePending.set(false)
                }
                return@postDelayed
            }
            var retrying = false
            try {
                val freshPkg = freshRoot.packageName?.toString()
                if (SensitiveAppBlocklist.isBlockedPackage(freshPkg)) {
                    return@postDelayed
                }
                val hasEditable = freshRoot.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                    ?.takeIf { it.isEditable && it.isVisibleToUser } != null ||
                    findFirstEditableNode(freshRoot) != null
                if (!hasEditable && attempt < 2) {
                    retrying = true
                    scheduleDelayedType(text, pressEnter, attempt = attempt + 1)
                    return@postDelayed
                }
                performTypeText(freshRoot, text, pressEnter, allowAutoOpenInput = false)
            } finally {
                recycleSafely(freshRoot)
                if (!retrying) {
                    isDelayedTypePending.set(false)
                }
            }
        }, delayMs)
    }

    private fun performTypeInto(
        xNorm: Int,
        yNorm: Int,
        text: String,
        pressEnter: Boolean
    ): ExecutionResult {
        val tapOutcome = performTapNormalized(xNorm, yNorm, "Input", longPress = false)
        if (tapOutcome !is ExecutionResult.Success) {
            return tapOutcome
        }
        scheduleDelayedType(text, pressEnter)
        return ExecutionResult.Success(
            message = "Tapped input field and typing '$text'${if (pressEnter) " + Enter" else ""}.",
            spokenOverride = "Typed."
        )
    }

    private fun performTypeIntoLabel(
        root: AccessibilityNodeInfo,
        fieldQuery: String,
        text: String,
        pressEnter: Boolean
    ): ExecutionResult {
        val (screenW, screenH) = getFullScreenSize()
        val (nodes, candidates) = collectTapCandidates(root, screenW, screenH)
        val editableMatches = candidates.filter { idxCandidate ->
            nodes[idxCandidate.index].isEditable && nodes[idxCandidate.index].isVisibleToUser
        }
        val directEditable = ScreenTextMatcher.findBestMatch(fieldQuery, editableMatches)
        if (directEditable != null && directEditable.index in nodes.indices) {
            val node = nodes[directEditable.index]
            runCatching { node.performAction(AccessibilityNodeInfo.ACTION_FOCUS) }
            runCatching { node.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            var typed = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (!typed) typed = pasteIntoNode(node, text)
            if (typed) {
                if (pressEnter && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching { node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id) }
                }
                return ExecutionResult.Success(
                    message = "Typed '$text' in '${directEditable.matchedLabel}'.",
                    spokenOverride = "Typed."
                )
            }
        }

        val tapOutcome = performClickText(root, fieldQuery)
        if (tapOutcome !is ExecutionResult.Success) {
            return tapOutcome
        }
        scheduleDelayedType(text, pressEnter)
        return ExecutionResult.Success(
            message = "Typing '$text' in '$fieldQuery'${if (pressEnter) " + Enter" else ""}.",
            spokenOverride = "Typed."
        )
    }

    private fun collectTapCandidates(
        root: AccessibilityNodeInfo,
        screenW: Int,
        screenH: Int
    ): Pair<List<AccessibilityNodeInfo>, List<TapCandidate>> {
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        val candidates = mutableListOf<TapCandidate>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val rect = Rect()
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODE_VISITS) {
            val current = queue.removeFirst()
            visited++
            val text = current.text?.toString()?.trim().orEmpty()
            var desc = current.contentDescription?.toString()?.trim().orEmpty()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                current.hintText?.toString()?.trim().orEmpty()
            } else {
                ""
            }
            if (desc.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                desc = current.tooltipText?.toString()?.trim().orEmpty()
            }
            if (desc.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                desc = current.stateDescription?.toString()?.trim().orEmpty()
            }
            val isClickableLike = current.isClickable || current.isLongClickable
            val aggText = if (text.isEmpty() && desc.isEmpty() && hint.isEmpty() && isClickableLike) {
                aggregateDescendantLabel(current)
            } else {
                ""
            }
            val effectiveText = text.ifEmpty { aggText }
            val resHint = ScreenTextMatcher.sanitizeResourceIdHint(current.viewIdResourceName)
            if (effectiveText.isNotEmpty() || desc.isNotEmpty() || hint.isNotEmpty() || resHint.isNotEmpty()) {
                current.getBoundsInScreen(rect)
                val visibleOnScreen = current.isVisibleToUser &&
                    !rect.isEmpty &&
                    rect.right > 0 &&
                    rect.bottom > 0 &&
                    rect.left < screenW &&
                    rect.top < screenH
                val area = rect.width().coerceAtLeast(1) * rect.height().coerceAtLeast(1)
                val cyNorm = ((rect.centerY() * 1000f) / screenH.coerceAtLeast(1)).toInt().coerceIn(0, 1000)
                val idx = nodes.size
                nodes.add(current)
                candidates.add(
                    TapCandidate(
                        index = idx,
                        text = effectiveText,
                        contentDescription = desc,
                        hintText = hint,
                        clickableOrHasClickableAncestor = isClickableLike || hasClickableAncestor(current),
                        visibleAndOnScreen = visibleOnScreen,
                        areaPx = area,
                        resourceIdHint = resHint,
                        centerYNorm = cyNorm
                    )
                )
            }
            val count = current.childCount
            for (i in 0 until count) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
        return nodes to candidates
    }

    private fun hasClickableAncestor(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops <= MAX_ANCESTOR_HOPS) {
            if ((current.isClickable || current.isLongClickable) && current.isEnabled) return true
            current = current.parent
            hops++
        }
        return false
    }

    private fun findFirstEditableNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODE_VISITS) {
            val current = queue.removeFirst()
            visited++
            if (current.isEditable && current.isVisibleToUser) {
                return current
            }
            val count = current.childCount
            for (i in 0 until count) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun tryClickNodeOrAncestor(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops <= MAX_ANCESTOR_HOPS) {
            if (current.isClickable && current.isEnabled) {
                val clicked = current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (clicked) return true
            }
            current = current.parent
            hops++
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun tryLongClickNodeOrAncestor(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops <= MAX_ANCESTOR_HOPS) {
            if (current.isLongClickable && current.isEnabled) {
                val clicked = current.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
                if (clicked) return true
            }
            current = current.parent
            hops++
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
    }

    private fun performScroll(root: AccessibilityNodeInfo, forward: Boolean): ExecutionResult {
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        val label = if (forward) "scroll_down" else "scroll_up"

        val scrollable = findScrollableNode(root)
        if (scrollable != null && scrollable.performAction(action)) {
            return ExecutionResult.Success("Performed $label via scrollable container.")
        }

        val (screenW, screenH) = getFullScreenSize()
        val x = screenW * 0.5f
        val startY = if (forward) screenH * 0.72f else screenH * 0.28f
        val endY = if (forward) screenH * 0.28f else screenH * 0.72f

        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = dispatchGesture(gesture, null, null)
        return if (dispatched) {
            ExecutionResult.Success("Performed $label via swipe gesture.")
        } else {
            ExecutionResult.Error("Failed to perform $label (no scrollable node and gesture rejected).")
        }
    }

    private fun performSwipeHorizontal(swipeLeft: Boolean): ExecutionResult {
        val (screenW, screenH) = getFullScreenSize()
        val y = screenH * 0.5f
        val startX = if (swipeLeft) screenW * 0.82f else screenW * 0.18f
        val endX = if (swipeLeft) screenW * 0.18f else screenW * 0.82f
        val label = if (swipeLeft) "swipe_left" else "swipe_right"
        val path = Path().apply {
            moveTo(startX, y)
            lineTo(endX, y)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return if (dispatchGesture(gesture, null, null)) {
            ExecutionResult.Success("Performed $label gesture.")
        } else {
            ExecutionResult.Error("Android declined $label gesture.")
        }
    }

    private fun findScrollableNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODE_VISITS) {
            val current = queue.removeFirst()
            visited++
            if (current.isScrollable) {
                return current
            }
            val count = current.childCount
            for (i in 0 until count) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun detectBlockedPaymentSiteOnRoot(root: AccessibilityNodeInfo): String? {
        val collected = mutableListOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_PAYMENT_SCAN_NODES) {
            val node = queue.removeFirst()
            visited++
            val count = node.childCount
            for (i in 0 until count) {
                node.getChild(i)?.let { queue.add(it) }
            }
            if (!node.isVisibleToUser) continue

            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val isUrlBar = viewId.contains("url") ||
                viewId.contains("location_bar") ||
                viewId.contains("address") ||
                viewId.contains("omnibox")

            val text = node.text?.toString()?.trim().orEmpty()
            if (text.isNotEmpty() && (isUrlBar || text.length <= 120)) {
                collected.add(text)
            }
            if (isUrlBar) continue

            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (desc.isNotEmpty() && desc.length <= 120) {
                collected.add(desc)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val hint = node.hintText?.toString()?.trim().orEmpty()
                if (hint.isNotEmpty() && hint.length <= 120) {
                    collected.add(hint)
                }
            }
        }
        return SensitiveAppBlocklist.detectBlockedPaymentSiteInTexts(collected)
    }

    @Suppress("DEPRECATION")
    private fun recycleSafely(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { node.recycle() }
        }
    }

    private fun maybeCapturePassiveScreenCache(pkg: String) {
        if (pkg.isBlank() || pkg == packageName || SensitiveAppBlocklist.isBlockedPackage(pkg)) return
        if (emergencyStopped.get() || _isSensitiveAppActive.value) return
        val now = System.currentTimeMillis()
        val prev = lastPassiveCacheMsByPkg[pkg] ?: 0L
        if (now - prev < PASSIVE_CACHE_THROTTLE_MS) return
        lastPassiveCacheMsByPkg[pkg] = now
        screenshotExecutor.execute {
            runCatching {
                if (emergencyStopped.get() || _isSensitiveAppActive.value) return@execute
                val root = getTargetAppRootNode() ?: return@execute
                try {
                    val rootPkg = root.packageName?.toString().orEmpty()
                    if (rootPkg != pkg || SensitiveAppBlocklist.isBlockedPackage(rootPkg)) return@execute
                    if (detectBlockedPaymentSiteOnRoot(root) != null) return@execute
                    val (screenW, screenH) = getFullScreenSize()
                    val elements = extractScreenElements(root, screenW, screenH)
                    val summary = elements
                        .map { it.label.replace("\n", " ").trim() }
                        .filter { it.length >= 2 }
                        .distinct()
                        .take(45)
                        .joinToString(" | ")
                        .take(1800)
                    if (summary.isNotBlank()) {
                        com.jarvislite.app.linked.LinkedAppDataVault.updateScreenCache(pkg, summary, System.currentTimeMillis())
                    }
                } finally {
                    recycleSafely(root)
                }
            }
        }
    }

    private fun performTrainedTap(
        root: AccessibilityNodeInfo,
        parsed: ParsedScreenTarget.TrainedTap
    ): ExecutionResult {
        val (screenW, screenH) = getFullScreenSize()
        // Tier 1: Exact viewIdResourceName match (most resilient to dynamic text/layout shifts)
        if (parsed.viewId.isNotBlank()) {
            val found = runCatching { root.findAccessibilityNodeInfosByViewId(parsed.viewId) }.getOrNull().orEmpty()
            try {
                val best = found.firstOrNull { node ->
                    val r = android.graphics.Rect()
                    node.getBoundsInScreen(r)
                    node.isVisibleToUser && !r.isEmpty
                }
                if (best != null) {
                    val r = android.graphics.Rect()
                    best.getBoundsInScreen(r)
                    val cxNorm = ((r.exactCenterX() / screenW.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000)
                    val cyNorm = ((r.exactCenterY() / screenH.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000)
                    val label = parsed.labelHint.ifBlank { best.text?.toString()?.trim().orEmpty() }.ifBlank { "Trained Tap" }
                    val res = performTapNormalized(cxNorm, cyNorm, label, longPress = parsed.longPress)
                    if (res is ExecutionResult.Success) return res
                    val clicked = best.performAction(
                        if (parsed.longPress) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK
                    )
                    if (clicked) return ExecutionResult.Success("Tapped '$label' via resource ID.")
                }
            } finally {
                found.forEach { recycleSafely(it) }
            }
        }
        // Tier 2: Semantic label / contentDesc fuzzy match across visible windows
        if (parsed.labelHint.isNotBlank()) {
            val byLabel = performClickTextMultiWindow(root, parsed.labelHint, longPress = parsed.longPress)
            if (byLabel is ExecutionResult.Success) return byLabel
        }
        // Tier 3: Normalized coordinate fallback (0..1000)
        return performTapNormalized(
            parsed.xNorm,
            parsed.yNorm,
            parsed.labelHint.ifBlank { "Trained Tap" },
            longPress = parsed.longPress
        )
    }

    private fun recordLiveAccessibilityTap(event: AccessibilityEvent, pkg: String, isLongPress: Boolean) {
        if (!com.jarvislite.app.model.TapTrainingMatcher.isSafeToRecordPackage(pkg, packageName)) return
        val src = event.source
        val (screenW, screenH) = getFullScreenSize()
        val rect = android.graphics.Rect()
        var nodeText = ""
        var contentDesc = ""
        var viewId = ""
        try {
            if (src != null) {
                src.getBoundsInScreen(rect)
                nodeText = src.text?.toString()?.trim().orEmpty().take(60)
                contentDesc = src.contentDescription?.toString()?.trim().orEmpty().take(60)
                viewId = src.viewIdResourceName?.trim().orEmpty().take(100)
            }
            if (nodeText.isEmpty()) {
                nodeText = event.text?.firstOrNull()?.toString()?.trim().orEmpty().take(60)
            }
            if (contentDesc.isEmpty()) {
                contentDesc = event.contentDescription?.toString()?.trim().orEmpty().take(60)
            }
        } finally {
            if (src != null) recycleSafely(src)
        }
        if (rect.isEmpty && nodeText.isEmpty() && contentDesc.isEmpty() && viewId.isEmpty()) return
        val xNorm = if (!rect.isEmpty) ((rect.exactCenterX() / screenW.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000) else 500
        val yNorm = if (!rect.isEmpty) ((rect.exactCenterY() / screenH.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000) else 500
        val now = System.currentTimeMillis()
        val sig = "$pkg|$viewId|$nodeText|$xNorm,$yNorm|$isLongPress"
        if (sig == lastRecordedTapSig && (now - lastRecordedTapMs) < 350L) return
        lastRecordedTapSig = sig
        lastRecordedTapMs = now
        val appLabel = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info)?.toString().orEmpty()
        }.getOrDefault(pkg.substringAfterLast('.'))
        val step = com.jarvislite.app.model.TrainedTapStep(
            index = 0,
            packageName = pkg,
            appLabel = appLabel,
            nodeText = nodeText,
            contentDesc = contentDesc,
            viewIdResourceName = viewId,
            xNorm = xNorm,
            yNorm = yNorm,
            actionKind = if (isLongPress) "long_press" else "tap",
            delayAfterMs = 1400L
        )
        tapRecordCallback?.invoke(step)
    }

    /**
     * Captures the underlying accessibility node (if present) at normalized screen coordinates (0..1000)
     * so the Floating Crosshair picker works even inside WebViews or custom canvases.
     */
    fun capturePointAtNormalized(
        xNorm: Int,
        yNorm: Int,
        actionKind: String = "tap"
    ): com.jarvislite.app.model.TrainedTapStep? {
        val pkg = _foregroundPackage.value.orEmpty()
        if (!com.jarvislite.app.model.TapTrainingMatcher.isSafeToRecordPackage(pkg, packageName)) return null
        if (_isSensitiveAppActive.value) return null
        val cx = xNorm.coerceIn(0, 1000)
        val cy = yNorm.coerceIn(0, 1000)
        var nodeText = ""
        var contentDesc = ""
        var viewId = ""
        val root = getTargetAppRootNode()
        if (root != null) {
            try {
                val (screenW, screenH) = getFullScreenSize()
                val elements = extractScreenElements(root, screenW, screenH)
                val nearest = elements
                    .map { el ->
                        val dx = el.centerXNorm - cx
                        val dy = el.centerYNorm - cy
                        el to (dx * dx + dy * dy)
                    }
                    .filter { it.second <= 95 * 95 }
                    .minByOrNull { it.second }
                    ?.first
                if (nearest != null) {
                    nodeText = nearest.label.take(60)
                    viewId = nearest.resourceIdHint.take(100)
                }
            } finally {
                recycleSafely(root)
            }
        }
        val appLabel = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info)?.toString().orEmpty()
        }.getOrDefault(pkg.substringAfterLast('.'))
        return com.jarvislite.app.model.TrainedTapStep(
            index = 0,
            packageName = pkg,
            appLabel = appLabel,
            nodeText = nodeText,
            contentDesc = contentDesc,
            viewIdResourceName = viewId,
            xNorm = cx,
            yNorm = cy,
            actionKind = actionKind,
            delayAfterMs = 1400L
        )
    }

    companion object {
        private const val MAX_NODE_VISITS = 1500
        private const val MAX_SNAPSHOT_NODES = 1200
        private const val MAX_SNAPSHOT_ELEMENTS = 85
        private const val MAX_PAYMENT_SCAN_NODES = 90
        private const val PAYMENT_SITE_SCAN_INTERVAL_MS = 1200L
        private const val PASSIVE_CACHE_THROTTLE_MS = 6000L
        private const val MAX_ANCESTOR_HOPS = 8
        private const val HD_SCREENCAST_MAX_WIDTH = 960
        private const val HD_SCREENCAST_JPEG_QUALITY = 78
        private const val SCREENSHOT_CACHE_REUSE_MS = 1050L
        private const val SCREENSHOT_RATE_LIMIT_FALLBACK_MS = 4000L

        @Volatile
        var instance: MyControlAccessibilityService? = null

        @Volatile
        var isTapRecordingActive: Boolean = false

        @Volatile
        var tapRecordCallback: ((com.jarvislite.app.model.TrainedTapStep) -> Unit)? = null

        @Volatile
        private var lastRecordedTapMs: Long = 0L

        @Volatile
        private var lastRecordedTapSig: String = ""

        @Volatile
        var passiveCachePackages: Set<String> = emptySet()

        private val lastPassiveCacheMsByPkg = java.util.concurrent.ConcurrentHashMap<String, Long>()

        @Volatile
        private var lastCapturedElements: List<ScreenElementInfo> = emptyList()

        val emergencyStopped = AtomicBoolean(false)
        val isDelayedTypePending = AtomicBoolean(false)

        fun hasInteractiveContentOnCurrentWindow(minElements: Int = 2): Boolean {
            val service = instance ?: return false
            if (emergencyStopped.get()) return false
            val trackedPkg = _foregroundPackage.value
            if (SensitiveAppBlocklist.isBlockedPackage(trackedPkg)) return false
            val root = service.getTargetAppRootNode() ?: return false
            return try {
                val rootPkg = root.packageName?.toString().orEmpty()
                if (rootPkg.isBlank() || rootPkg == service.packageName) return false
                if (SensitiveAppBlocklist.isBlockedPackage(rootPkg)) return false
                val (screenW, screenH) = service.getFullScreenSize()
                val elements = service.extractScreenElements(root, screenW, screenH)
                elements.size >= minElements
            } finally {
                service.recycleSafely(root)
            }
        }

        /**
         * Returns a lightweight fingerprint of the active non-sensitive window so the
         * Task Engine can confirm a transition actually finished and settled.
         */
        fun captureWindowUiSignature(): com.jarvislite.app.model.UiWindowSignature? {
            val service = instance ?: return null
            if (emergencyStopped.get()) return null
            val trackedPkg = _foregroundPackage.value
            if (SensitiveAppBlocklist.isBlockedPackage(trackedPkg)) return null
            val root = service.getTargetAppRootNode() ?: return null
            return try {
                val rootPkg = root.packageName?.toString().orEmpty()
                if (rootPkg.isBlank() || rootPkg == service.packageName) return null
                if (SensitiveAppBlocklist.isBlockedPackage(rootPkg)) return null
                val (screenW, screenH) = service.getFullScreenSize()
                val elements = service.extractScreenElements(root, screenW, screenH)
                val sigKey = elements.take(14).joinToString("|") {
                    "${it.label}:${if (it.editable) 1 else 0}:${if (it.clickable) 1 else 0}"
                }
                com.jarvislite.app.model.UiWindowSignature(
                    packageName = rootPkg,
                    elementCount = elements.size,
                    topLabelsHash = sigKey.hashCode(),
                    hasEditableField = elements.any { it.editable }
                )
            } finally {
                service.recycleSafely(root)
            }
        }

        /**
         * Checks whether the active non-sensitive screen currently displays a viable UI target
         * matching [parsed], letting the Task Engine wait patiently before firing taps or typing.
         */
        fun hasMatchingTargetOnCurrentWindow(parsed: ParsedScreenTarget): Boolean {
            when (parsed) {
                ParsedScreenTarget.ScrollDown,
                ParsedScreenTarget.ScrollUp,
                ParsedScreenTarget.SwipeLeft,
                ParsedScreenTarget.SwipeRight,
                ParsedScreenTarget.GoBack,
                ParsedScreenTarget.GoHome,
                ParsedScreenTarget.OpenRecents,
                ParsedScreenTarget.OpenNotifications,
                ParsedScreenTarget.OpenQuickSettings -> return true
                else -> Unit
            }
            val service = instance ?: return false
            if (emergencyStopped.get()) return false
            val trackedPkg = _foregroundPackage.value
            if (SensitiveAppBlocklist.isBlockedPackage(trackedPkg)) return false
            val root = service.getTargetAppRootNode() ?: return false
            return try {
                val rootPkg = root.packageName?.toString().orEmpty()
                if (rootPkg.isBlank() || rootPkg == service.packageName) return false
                if (SensitiveAppBlocklist.isBlockedPackage(rootPkg)) return false
                val (screenW, screenH) = service.getFullScreenSize()
                val elements = service.extractScreenElements(root, screenW, screenH)
                if (elements.isEmpty()) return false
                when (parsed) {
                    is ParsedScreenTarget.ClickText,
                    is ParsedScreenTarget.LongPressText -> {
                        val query = if (parsed is ParsedScreenTarget.ClickText) parsed.query else (parsed as ParsedScreenTarget.LongPressText).query
                        val cands = elements.mapIndexed { idx, el ->
                            TapCandidate(
                                index = idx,
                                text = el.label,
                                contentDescription = "",
                                hintText = "",
                                clickableOrHasClickableAncestor = el.clickable,
                                visibleAndOnScreen = true,
                                areaPx = 100,
                                resourceIdHint = el.resourceIdHint,
                                centerYNorm = el.centerYNorm
                            )
                        }
                        ScreenTextMatcher.findBestMatch(query, cands) != null
                    }
                    is ParsedScreenTarget.TypeIntoLabel -> {
                        if (elements.any { it.editable }) return true
                        val cands = elements.mapIndexed { idx, el ->
                            TapCandidate(
                                index = idx,
                                text = el.label,
                                contentDescription = "",
                                hintText = "",
                                clickableOrHasClickableAncestor = el.clickable,
                                visibleAndOnScreen = true,
                                areaPx = 100,
                                resourceIdHint = el.resourceIdHint,
                                centerYNorm = el.centerYNorm
                            )
                        }
                        ScreenTextMatcher.findBestMatch(parsed.fieldQuery, cands) != null
                    }
                    is ParsedScreenTarget.TrainedTap -> {
                        val viewHit = parsed.viewId.isNotBlank() && runCatching {
                            root.findAccessibilityNodeInfosByViewId(parsed.viewId)?.isNotEmpty() == true
                        }.getOrDefault(false)
                        if (viewHit) return true
                        if (parsed.labelHint.isNotBlank()) {
                            val cands = elements.mapIndexed { idx, el ->
                                TapCandidate(
                                    index = idx,
                                    text = el.label,
                                    contentDescription = "",
                                    hintText = "",
                                    clickableOrHasClickableAncestor = el.clickable,
                                    visibleAndOnScreen = true,
                                    areaPx = 100,
                                    resourceIdHint = el.resourceIdHint,
                                    centerYNorm = el.centerYNorm
                                )
                            }
                            if (ScreenTextMatcher.findBestMatch(parsed.labelHint, cands) != null) return true
                        }
                        elements.size >= 2
                    }
                    is ParsedScreenTarget.TypeText -> elements.any { it.editable }
                    is ParsedScreenTarget.ReadScreen -> elements.count { it.label.isNotBlank() } >= 4
                    is ParsedScreenTarget.TapId -> elements.any { it.id == parsed.id } || elements.size >= 3
                    is ParsedScreenTarget.TapXY,
                    is ParsedScreenTarget.LongPressXY,
                    is ParsedScreenTarget.TypeInto -> elements.size >= 3
                    else -> true
                }
            } finally {
                service.recycleSafely(root)
            }
        }

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _foregroundPackage = MutableStateFlow<String?>(null)
        val foregroundPackage: StateFlow<String?> = _foregroundPackage.asStateFlow()

        private val _isSensitiveAppActive = MutableStateFlow(false)
        val isSensitiveAppActive: StateFlow<Boolean> = _isSensitiveAppActive.asStateFlow()

        private val _activePaymentSiteLabel = MutableStateFlow<String?>(null)
        val activePaymentSiteLabel: StateFlow<String?> = _activePaymentSiteLabel.asStateFlow()

        private val _tapVisualEvent = MutableStateFlow<TapVisualEvent?>(null)
        val tapVisualEvent: StateFlow<TapVisualEvent?> = _tapVisualEvent.asStateFlow()

        fun getLastCapturedElements(): List<ScreenElementInfo> = lastCapturedElements

        fun captureLiveSnapshot(
            includeScreenshot: Boolean,
            onResult: (ScreenSnapshot?) -> Unit
        ) {
            val service = instance
            if (service == null) {
                onResult(null)
                return
            }
            service.captureScreenSnapshot(includeScreenshot, onResult)
        }

        fun isServiceEnabledInSettings(context: Context): Boolean {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val expectedComponent = ComponentName(context, MyControlAccessibilityService::class.java)
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val entry = splitter.next()
                val component = ComponentName.unflattenFromString(entry)
                if (component == expectedComponent) {
                    return true
                }
            }
            return false
        }

        fun performScreenAction(target: String): ExecutionResult {
            val service = instance
                ?: return ExecutionResult.Error(
                    "Accessibility Service is not active. Enable 'JarvisLite Screen Control' in Android Settings."
                )
            return service.executeScreenAction(target)
        }

        fun captureVoiceScreenshot(onResult: (ExecutionResult) -> Unit) {
            val service = instance
            if (service == null) {
                onResult(
                    ExecutionResult.Error(
                        "Enable 'JarvisLite Screen Control' in Accessibility Settings first to take voice screenshots."
                    )
                )
                return
            }
            service.takeAndSaveScreenshot(onResult)
        }
    }
}
