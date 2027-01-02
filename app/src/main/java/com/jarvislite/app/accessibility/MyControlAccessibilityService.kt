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
                return
            }

            val eventType = event.eventType
            val isWindowState = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            val isWindowContent = eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            if (MicStabilityPolicy.shouldIgnoreTransientAccessibilityPackage(pkg, isWindowState)) {
                return
            }
            _foregroundPackage.value = pkg
            if (!isWindowState && !isWindowContent) return

            // Banking/UPI apps are already hard-blocked in O(1) above.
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
                            return
                        }
                        val siteLabel = detectBlockedPaymentSiteOnRoot(root)
                        _activePaymentSiteLabel.value = siteLabel
                        _isSensitiveAppActive.value = (siteLabel != null)
                        if (siteLabel != null) {
                            lastCapturedElements = emptyList()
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
                        finishOnce(null)
                        return@execute
                    }
                    val siteLabel = detectBlockedPaymentSiteOnRoot(root)
                    if (siteLabel != null) {
                        _activePaymentSiteLabel.value = siteLabel
                        _isSensitiveAppActive.value = true
                        lastCapturedElements = emptyList()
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
                                            val maxWidth = 480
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
                                                target.compress(Bitmap.CompressFormat.JPEG, 55, bos)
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
                                // Gracefully continue with UI element map if screenshot is denied or unavailable.
                                finishOnce(
                                    ScreenSnapshot(
                                        packageName = rootPkg,
                                        screenWidth = screenW,
                                        screenHeight = screenH,
                                        elements = elements,
                                        screenshotJpeg = null,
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
                is ParsedScreenTarget.ClickText -> performClickText(root, parsed.query)
                is ParsedScreenTarget.TapId -> performTapId(root, parsed.id)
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

    private fun extractScreenElements(
        root: AccessibilityNodeInfo,
        screenW: Int,
        screenH: Int
    ): List<ScreenElementInfo> {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val collected = mutableListOf<ScreenElementInfo>()
        val rect = Rect()
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_SNAPSHOT_NODES && collected.size < MAX_SNAPSHOT_ELEMENTS) {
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

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()?.trim().orEmpty()
            } else {
                ""
            }
            val label = when {
                text.isNotEmpty() -> text
                desc.isNotEmpty() -> desc
                hint.isNotEmpty() -> hint
                else -> ""
            }

            val clickable = node.isClickable
            val editable = node.isEditable
            val scrollable = node.isScrollable

            if (label.isEmpty() && !clickable && !editable) continue

            val cxNorm = ((rect.centerX() * 1000f) / screenW).toInt().coerceIn(0, 1000)
            val cyNorm = ((rect.centerY() * 1000f) / screenH).toInt().coerceIn(0, 1000)

            val duplicate = collected.any { existing ->
                abs(existing.centerXNorm - cxNorm) < 18 &&
                    abs(existing.centerYNorm - cyNorm) < 18 &&
                    existing.label.equals(label, ignoreCase = true)
            }
            if (duplicate) continue

            val clsShort = node.className?.toString()?.substringAfterLast('.') ?: "View"
            collected.add(
                ScreenElementInfo(
                    id = collected.size + 1,
                    label = label.ifEmpty { clsShort },
                    classNameShort = clsShort,
                    centerXNorm = cxNorm,
                    centerYNorm = cyNorm,
                    clickable = clickable,
                    editable = editable,
                    scrollable = scrollable
                )
            )
        }
        return collected
    }

    /**
     * Finds the topmost application window belonging to another app so overlay actions
     * operate on the underlying app instead of JarvisLite's own floating bubble.
     */
    private fun getTargetAppRootNode(): AccessibilityNodeInfo? {
        runCatching {
            val windowList = windows
            if (!windowList.isNullOrEmpty()) {
                for (window in windowList) {
                    if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                    val root = window.root ?: continue
                    val pkg = root.packageName?.toString()
                    if (!pkg.isNullOrBlank() && pkg != packageName) {
                        return root
                    }
                    recycleSafely(root)
                }
            }
        }
        return rootInActiveWindow
    }

    private fun performTapId(root: AccessibilityNodeInfo, id: Int): ExecutionResult {
        val elem = lastCapturedElements.firstOrNull { it.id == id }
            ?: return ExecutionResult.Error("Element #$id is not in the latest screen map. Scan screen again.")
        if (elem.label.isNotBlank() && elem.label != elem.classNameShort) {
            val semantic = performClickText(root, elem.label)
            if (semantic is ExecutionResult.Success) {
                return ExecutionResult.Success("Tapped #$id '${elem.label}'.")
            }
        }
        return performTapNormalized(elem.centerXNorm, elem.centerYNorm, elem.label, longPress = false)
    }

    private fun performTapNormalized(
        xNorm: Int,
        yNorm: Int,
        label: String,
        longPress: Boolean
    ): ExecutionResult {
        val (screenW, screenH) = getFullScreenSize()
        val px = ((xNorm.coerceIn(0, 1000) / 1000f) * screenW).coerceIn(1f, (screenW - 1).toFloat())
        val py = ((yNorm.coerceIn(0, 1000) / 1000f) * screenH).coerceIn(1f, (screenH - 1).toFloat())
        return dispatchPointGesture(px, py, label, longPress)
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
        val path = Path().apply { moveTo(px, py) }
        val durationMs = if (longPress) 650L else 65L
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

    private fun performClickText(root: AccessibilityNodeInfo, query: String): ExecutionResult {
        if (query.isEmpty()) {
            return ExecutionResult.Error("click_text requires non-empty text after 'click_text:'.")
        }

        val (screenW, screenH) = getFullScreenSize()
        val rect = Rect()
        val (nodes, candidates) = collectTapCandidates(root, screenW, screenH)
        val bestMatch = ScreenTextMatcher.findBestMatch(query, candidates)
        if (bestMatch != null && bestMatch.index in nodes.indices) {
            val matchedNode = nodes[bestMatch.index]
            matchedNode.getBoundsInScreen(rect)
            if (tryClickNodeOrAncestor(matchedNode)) {
                if (!rect.isEmpty) {
                    _tapVisualEvent.value = TapVisualEvent(
                        rect.centerX().toFloat(),
                        rect.centerY().toFloat(),
                        bestMatch.matchedLabel.take(24),
                        System.currentTimeMillis()
                    )
                }
                return ExecutionResult.Success(
                    message = "Tapped '${bestMatch.matchedLabel}' (score=${bestMatch.score}).",
                    spokenOverride = "Tapped."
                )
            }
            if (!rect.isEmpty) {
                val res = dispatchPointGesture(
                    rect.centerX().toFloat(),
                    rect.centerY().toFloat(),
                    bestMatch.matchedLabel,
                    longPress = false
                )
                return if (res is ExecutionResult.Success) {
                    res.copy(spokenOverride = "Tapped.")
                } else {
                    res
                }
            }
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
            node.getBoundsInScreen(rect)
            if (tryClickNodeOrAncestor(node)) {
                if (!rect.isEmpty) {
                    _tapVisualEvent.value = TapVisualEvent(
                        rect.centerX().toFloat(),
                        rect.centerY().toFloat(),
                        query.take(24),
                        System.currentTimeMillis()
                    )
                }
                return ExecutionResult.Success(
                    message = "Tapped '$query'.",
                    spokenOverride = "Tapped."
                )
            }
            if (!rect.isEmpty && node.isVisibleToUser) {
                val res = dispatchPointGesture(
                    rect.centerX().toFloat(),
                    rect.centerY().toFloat(),
                    query,
                    longPress = false
                )
                return if (res is ExecutionResult.Success) {
                    res.copy(spokenOverride = "Tapped.")
                } else {
                    res
                }
            }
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
                val matchedNode = nodes[coreMatch.index]
                matchedNode.getBoundsInScreen(rect)
                if (tryClickNodeOrAncestor(matchedNode)) {
                    if (!rect.isEmpty) {
                        _tapVisualEvent.value = TapVisualEvent(
                            rect.centerX().toFloat(),
                            rect.centerY().toFloat(),
                            coreMatch.matchedLabel.take(24),
                            System.currentTimeMillis()
                        )
                    }
                    return ExecutionResult.Success(
                        message = "Tapped '${coreMatch.matchedLabel}' (matched '$coreQuery').",
                        spokenOverride = "Tapped."
                    )
                }
                if (!rect.isEmpty) {
                    val res = dispatchPointGesture(
                        rect.centerX().toFloat(),
                        rect.centerY().toFloat(),
                        coreMatch.matchedLabel,
                        longPress = false
                    )
                    if (res is ExecutionResult.Success) {
                        return res.copy(spokenOverride = "Tapped.")
                    }
                }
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
            val desc = current.contentDescription?.toString()?.trim().orEmpty()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                current.hintText?.toString()?.trim().orEmpty()
            } else {
                ""
            }
            if (text.isNotEmpty() || desc.isNotEmpty() || hint.isNotEmpty()) {
                current.getBoundsInScreen(rect)
                val visibleOnScreen = current.isVisibleToUser &&
                    !rect.isEmpty &&
                    rect.right > 0 &&
                    rect.bottom > 0 &&
                    rect.left < screenW &&
                    rect.top < screenH
                val area = rect.width().coerceAtLeast(1) * rect.height().coerceAtLeast(1)
                val idx = nodes.size
                nodes.add(current)
                candidates.add(
                    TapCandidate(
                        index = idx,
                        text = text,
                        contentDescription = desc,
                        hintText = hint,
                        clickableOrHasClickableAncestor = hasClickableAncestor(current),
                        visibleAndOnScreen = visibleOnScreen,
                        areaPx = area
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
            if (current.isClickable && current.isEnabled) return true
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

    companion object {
        private const val MAX_NODE_VISITS = 900
        private const val MAX_SNAPSHOT_NODES = 700
        private const val MAX_SNAPSHOT_ELEMENTS = 60
        private const val MAX_PAYMENT_SCAN_NODES = 90
        private const val PAYMENT_SITE_SCAN_INTERVAL_MS = 1200L
        private const val MAX_ANCESTOR_HOPS = 6

        @Volatile
        var instance: MyControlAccessibilityService? = null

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
                    is ParsedScreenTarget.ClickText -> {
                        val cands = elements.mapIndexed { idx, el ->
                            TapCandidate(
                                index = idx,
                                text = el.label,
                                contentDescription = "",
                                hintText = "",
                                clickableOrHasClickableAncestor = el.clickable,
                                visibleAndOnScreen = true,
                                areaPx = 100
                            )
                        }
                        ScreenTextMatcher.findBestMatch(parsed.query, cands) != null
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
                                areaPx = 100
                            )
                        }
                        ScreenTextMatcher.findBestMatch(parsed.fieldQuery, cands) != null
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
