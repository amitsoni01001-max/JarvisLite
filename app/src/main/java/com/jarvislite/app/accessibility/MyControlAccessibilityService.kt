package com.jarvislite.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.jarvislite.app.model.ExecutionResult
import com.jarvislite.app.safety.SensitiveAppBlocklist
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AccessibilityService providing guarded screen actions:
 * - click_text:<label>
 * - scroll_down
 * - scroll_up
 * - go_back
 * - go_home
 *
 * v2.0 IMPROVEMENT:
 * - Targets the active non-JarvisLite application window via `windows` so actions from
 *   the Floating Jarvis Orb affect the real underlying app (YouTube, Chrome, etc.).
 * - Still ignores com.jarvislite.app overlay events when tracking foreground package.
 *
 * SAFETY: Immediately ignores all screen reading and click actions whenever the active
 * foreground package matches SensitiveAppBlocklist (PhonePe, GPay, Paytm, BHIM, banking apps).
 */
class MyControlAccessibilityService : AccessibilityService() {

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
            _foregroundPackage.value = pkg
            val blocked = SensitiveAppBlocklist.isBlockedPackage(pkg)
            _isSensitiveAppActive.value = blocked
            // Mandatory guardrail: immediately return without reading window content.
            if (blocked) {
                return
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        _isSensitiveAppActive.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        _isSensitiveAppActive.value = false
        super.onDestroy()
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

        val normalized = target.trim()
        if (normalized.isEmpty()) {
            return ExecutionResult.Error("screen_action target is empty.")
        }

        // Global navigation actions do not inspect window content.
        when (normalized.lowercase()) {
            "go_back", "back" -> {
                val ok = performGlobalAction(GLOBAL_ACTION_BACK)
                return if (ok) {
                    ExecutionResult.Success("Performed global action: go_back")
                } else {
                    ExecutionResult.Error("Android declined GLOBAL_ACTION_BACK.")
                }
            }
            "go_home", "home" -> {
                val ok = performGlobalAction(GLOBAL_ACTION_HOME)
                return if (ok) {
                    ExecutionResult.Success("Performed global action: go_home")
                } else {
                    ExecutionResult.Error("Android declined GLOBAL_ACTION_HOME.")
                }
            }
        }

        val root = getTargetAppRootNode()
            ?: return ExecutionResult.Error(
                "No target app window available. Open the app you want to control (or use the Floating Jarvis Orb)."
            )

        return try {
            val rootPkg = root.packageName?.toString()
            if (!rootPkg.isNullOrBlank() && rootPkg != packageName) {
                _foregroundPackage.value = rootPkg
                val blocked = SensitiveAppBlocklist.isBlockedPackage(rootPkg)
                _isSensitiveAppActive.value = blocked
                if (blocked) {
                    val label = SensitiveAppBlocklist.describeBlockedPackage(rootPkg)
                    return ExecutionResult.Blocked(
                        "Ignored: $label is protected by the Sensitive App Blocklist."
                    )
                }
            }

            if (rootPkg == packageName) {
                return ExecutionResult.Error(
                    "Open another app (YouTube, Chrome, etc.) or turn on the Floating Jarvis Orb to run screen_action on that app."
                )
            }

            when {
                normalized.equals("scroll_down", ignoreCase = true) -> performScroll(root, forward = true)
                normalized.equals("scroll_up", ignoreCase = true) -> performScroll(root, forward = false)
                normalized.lowercase().startsWith("click_text:") -> {
                    val query = normalized.substringAfter(':').trim()
                    performClickText(root, query)
                }
                normalized.lowercase().startsWith("click_text ") -> {
                    val query = normalized.substringAfter(' ').trim()
                    performClickText(root, query)
                }
                else -> ExecutionResult.Error(
                    "Unsupported screen_action target '$target'. " +
                        "Supported: click_text:<label>, scroll_down, scroll_up, go_back, go_home."
                )
            }
        } finally {
            recycleSafely(root)
        }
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

    private fun performClickText(root: AccessibilityNodeInfo, query: String): ExecutionResult {
        if (query.isEmpty()) {
            return ExecutionResult.Error("click_text requires non-empty text after 'click_text:'.")
        }

        val matches = root.findAccessibilityNodeInfosByText(query).orEmpty()
        for (node in matches) {
            if (tryClickNodeOrAncestor(node)) {
                return ExecutionResult.Success("Clicked element matching '$query'.")
            }
        }

        val matchNode = findNodeByTextOrDescription(root, query.lowercase())
        if (matchNode != null && tryClickNodeOrAncestor(matchNode)) {
            return ExecutionResult.Success("Clicked element matching '$query'.")
        }

        return ExecutionResult.Error("Could not find a clickable element matching '$query' on screen.")
    }

    private fun findNodeByTextOrDescription(
        root: AccessibilityNodeInfo,
        queryLower: String
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODE_VISITS) {
            val current = queue.removeFirst()
            visited++

            val text = current.text?.toString()?.lowercase().orEmpty()
            val desc = current.contentDescription?.toString()?.lowercase().orEmpty()
            if ((text.isNotEmpty() && text.contains(queryLower)) ||
                (desc.isNotEmpty() && desc.contains(queryLower))
            ) {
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

        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = if (forward) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.28f
        val endY = if (forward) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.72f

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

    @Suppress("DEPRECATION")
    private fun recycleSafely(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { node.recycle() }
        }
    }

    companion object {
        private const val MAX_NODE_VISITS = 300
        private const val MAX_ANCESTOR_HOPS = 6

        @Volatile
        var instance: MyControlAccessibilityService? = null

        val emergencyStopped = AtomicBoolean(false)

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _foregroundPackage = MutableStateFlow<String?>(null)
        val foregroundPackage: StateFlow<String?> = _foregroundPackage.asStateFlow()

        private val _isSensitiveAppActive = MutableStateFlow(false)
        val isSensitiveAppActive: StateFlow<Boolean> = _isSensitiveAppActive.asStateFlow()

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
    }
}
