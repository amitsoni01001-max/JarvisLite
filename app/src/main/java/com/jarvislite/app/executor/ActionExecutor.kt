package com.jarvislite.app.executor

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.ExecutionResult
import com.jarvislite.app.model.InstalledAppCandidate
import com.jarvislite.app.model.LinkedAppItem
import com.jarvislite.app.model.LinkedAppMatcher
import com.jarvislite.app.safety.SensitiveAppBlocklist
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Local Android execution layer ("Hands") for all JarvisLite actions.
 * Every failure returns an explicit descriptive ExecutionResult.Error — never fails silently.
 */
class ActionExecutor(
    context: Context,
    private val onAddNote: (String) -> List<String> = { emptyList() },
    private val onReadNotes: () -> List<String> = { emptyList() },
    private val onClearNotes: () -> Unit = {},
    private val onToggleScreenCast: (String) -> ExecutionResult = {
        ExecutionResult.Error("Screen Cast controller unavailable.")
    },
    private val onTakeScreenshot: () -> ExecutionResult = {
        ExecutionResult.Error("Screenshot controller unavailable.")
    },
    private val onScreenRecord: (String) -> ExecutionResult = {
        ExecutionResult.Error("Screen recorder unavailable.")
    },
    private val onSetReminder: (String) -> ExecutionResult = {
        ExecutionResult.Error("Reminder controller unavailable.")
    },
    private val onOpenScanner: (String) -> ExecutionResult = {
        ExecutionResult.Error("Scanner unavailable.")
    },
    private val onQuickNote: ((String) -> ExecutionResult)? = null,
    private val getLocaleTag: () -> String = { "hi-IN" },
    private val linkedAppsProvider: () -> List<LinkedAppItem> = { emptyList() }
) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var torchEnabled = false

    @Volatile
    private var torchCameraId: String? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (torchCameraId == null || torchCameraId == cameraId) {
                torchEnabled = enabled
            }
        }
    }

    init {
        runCatching {
            torchCameraId = findFlashCameraId()
            cameraManager?.registerTorchCallback(torchCallback, mainHandler)
        }
    }

    fun execute(action: AssistantAction): ExecutionResult {
        return when (action.action) {
            ActionType.OPEN_APP -> openApp(action.target)
            ActionType.OPEN_CAMERA -> openCamera(action.target)
            ActionType.OPEN_SCANNER -> onOpenScanner(action.target)
            ActionType.PLAY_YOUTUBE -> playYouTube(action.target)
            ActionType.MEDIA_CONTROL -> mediaControl(action.target)
            ActionType.SET_TIMER -> setTimer(action.target)
            ActionType.SET_ALARM -> setAlarm(action.target)
            ActionType.SET_REMINDER -> onSetReminder(action.target)
            ActionType.ADJUST_VOLUME -> adjustVolume(action.target)
            ActionType.TOGGLE_FLASHLIGHT -> toggleFlashlight(action.target)
            ActionType.SEARCH_WEB -> searchWeb(action.target)
            ActionType.NAVIGATE_MAPS -> navigateMaps(action.target)
            ActionType.QUICK_NOTE -> onQuickNote?.invoke(action.target) ?: quickNote(action.target)
            ActionType.MAKE_CALL -> makeCall(action.target)
            ActionType.SEND_WHATSAPP -> sendWhatsApp(action.target)
            ActionType.SEND_SMS -> sendSms(action.target)
            ActionType.OPEN_SETTINGS -> openSettings(action.target)
            ActionType.DEVICE_STATUS -> deviceStatus(action.target)
            ActionType.SCREEN_CAST -> onToggleScreenCast(action.target)
            ActionType.TAKE_SCREENSHOT -> onTakeScreenshot()
            ActionType.SCREEN_RECORD -> onScreenRecord(action.target)
            ActionType.SCREEN_ACTION -> MyControlAccessibilityService.performScreenAction(action.target)
            ActionType.NONE -> ExecutionResult.Success("Conversational reply only (no device action).")
        }
    }

    fun turnFlashlightOffIfActive(): Boolean {
        val cm = cameraManager ?: return false
        val camId = torchCameraId ?: findFlashCameraId() ?: return false
        return if (torchEnabled) {
            runCatching {
                cm.setTorchMode(camId, false)
                torchEnabled = false
                true
            }.getOrDefault(false)
        } else {
            false
        }
    }

    fun release() {
        runCatching {
            cameraManager?.unregisterTorchCallback(torchCallback)
        }
    }

    private fun startExternalActivity(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        appContext.startActivity(intent)
    }

    private fun queryInstalledLauncherApps(): List<InstalledApp> {
        val pm = appContext.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm)?.toString().orEmpty()
            if (label.isBlank()) null else InstalledApp(label = label, packageName = pkg)
        }
    }

    fun resolvePackageForAppQuery(appQuery: String): String? {
        val query = appQuery.trim()
        if (query.isEmpty()) return null
        if (query.startsWith("pkg:", ignoreCase = true)) {
            return query.substring(4).trim().ifBlank { null }
        }
        LinkedAppMatcher.findLinkedApp(query, linkedAppsProvider())?.let {
            return it.packageName
        }
        return AppMatcher.findBestMatch(query, queryInstalledLauncherApps())?.app?.packageName
    }

    fun listInstalledLauncherApps(linkedPackages: Set<String>): List<InstalledAppCandidate> {
        val lowerLinked = linkedPackages.map { it.lowercase() }.toSet()
        return queryInstalledLauncherApps()
            .distinctBy { it.packageName.lowercase() }
            .filterNot { it.packageName.equals(appContext.packageName, ignoreCase = true) }
            .map { app ->
                val blocked = !LinkedAppMatcher.isLinkablePackage(
                    packageName = app.packageName,
                    appName = app.label,
                    selfPackage = appContext.packageName
                )
                InstalledAppCandidate(
                    packageName = app.packageName,
                    appName = app.label,
                    isBlockedSensitive = blocked,
                    isAlreadyLinked = app.packageName.lowercase() in lowerLinked
                )
            }
            .sortedWith(
                compareBy<InstalledAppCandidate> { it.isBlockedSensitive }
                    .thenByDescending { it.isAlreadyLinked }
                    .thenBy { it.appName.lowercase() }
            )
    }

    private fun openApp(appQuery: String): ExecutionResult {
        val query = appQuery.trim()
        if (query.isEmpty()) {
            return ExecutionResult.Error("open_app target is empty.")
        }

        val pm = appContext.packageManager

        // 1. Direct package launch (used by Personal Linked Apps & Orb shortcuts).
        if (query.startsWith("pkg:", ignoreCase = true)) {
            val directPkg = query.substring(4).trim()
            if (directPkg.isEmpty()) return ExecutionResult.Error("Package name is empty.")
            if (SensitiveAppBlocklist.isBlockedPackage(directPkg)) {
                val label = SensitiveAppBlocklist.describeBlockedPackage(directPkg)
                return ExecutionResult.Blocked("Blocked: $label is protected by the Sensitive App Blocklist.")
            }
            val launchIntent = pm.getLaunchIntentForPackage(directPkg)
                ?: return ExecutionResult.Error("Linked app '$directPkg' is not installed or cannot be launched.")
            val appName = runCatching {
                val ai = pm.getApplicationInfo(directPkg, 0)
                pm.getApplicationLabel(ai)?.toString().orEmpty()
            }.getOrDefault(directPkg).ifBlank { directPkg }
            return try {
                startExternalActivity(launchIntent)
                ExecutionResult.Success("Opened $appName ($directPkg).")
            } catch (e: SecurityException) {
                ExecutionResult.Error(
                    "Blocked launching $appName: allow 'Display pop-up windows while running in the background' in App Info."
                )
            } catch (e: Exception) {
                ExecutionResult.Error("Failed to launch $appName: ${e.message ?: e.javaClass.simpleName}")
            }
        }

        // 2. Personal Linked App alias / name priority.
        val linkedMatch = LinkedAppMatcher.findLinkedApp(query, linkedAppsProvider())
        if (linkedMatch != null) {
            if (SensitiveAppBlocklist.isBlockedPackage(linkedMatch.packageName)) {
                return ExecutionResult.Blocked("Blocked: ${linkedMatch.appName} is protected by the Sensitive App Blocklist.")
            }
            val launchIntent = pm.getLaunchIntentForPackage(linkedMatch.packageName)
                ?: return ExecutionResult.Error("Linked app '${linkedMatch.appName}' (${linkedMatch.packageName}) is not installed.")
            return try {
                startExternalActivity(launchIntent)
                ExecutionResult.Success("Opened ${linkedMatch.displayLabel} (${linkedMatch.packageName}, linked).")
            } catch (e: SecurityException) {
                ExecutionResult.Error(
                    "Blocked launching ${linkedMatch.displayLabel}: allow 'Display pop-up windows while running in the background' in App Info."
                )
            } catch (e: Exception) {
                ExecutionResult.Error("Failed to launch ${linkedMatch.displayLabel}: ${e.message ?: e.javaClass.simpleName}")
            }
        }

        // 3. Fuzzy launcher app matching.
        val installed = queryInstalledLauncherApps()
        if (installed.isEmpty()) {
            return ExecutionResult.Error("Failed to query installed apps.")
        }

        val match = AppMatcher.findBestMatch(query, installed)
            ?: return ExecutionResult.Error(
                "No installed app matched '$query' (scanned ${installed.size} launcher apps)."
            )

        val launchIntent = pm.getLaunchIntentForPackage(match.app.packageName)
            ?: return ExecutionResult.Error(
                "Matched '${match.app.label}' (${match.app.packageName}) but no launch intent was found."
            )

        return try {
            startExternalActivity(launchIntent)
            ExecutionResult.Success(
                "Opened ${match.app.label} (${match.app.packageName}, score=${match.score})."
            )
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked launching ${match.app.label}: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error(
                "Failed to launch ${match.app.label}: ${e.message ?: e.javaClass.simpleName}"
            )
        }
    }

    private fun playYouTube(rawQuery: String): ExecutionResult {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            return openApp("YouTube")
        }

        val ytSearchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", query)
        }
        try {
            startExternalActivity(ytSearchIntent)
            return ExecutionResult.Success("Opened YouTube search for '$query'.")
        } catch (_: Exception) {
            // Fall through to browser/YouTube URL fallback
        }

        val webUri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        val fallbackIntent = Intent(Intent.ACTION_VIEW, webUri)
        return try {
            startExternalActivity(fallbackIntent)
            ExecutionResult.Success("Opened YouTube results for '$query'.")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked opening YouTube: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open YouTube: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun setTimer(rawTarget: String): ExecutionResult {
        val parsed = TimerParser.parse(rawTarget)
            ?: return ExecutionResult.Error(
                "Could not parse timer duration from '$rawTarget'. Expected seconds (e.g. '300') or '5m'."
            )

        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, parsed.seconds)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            if (parsed.label.isNotEmpty()) {
                putExtra(AlarmClock.EXTRA_MESSAGE, parsed.label)
            }
        }

        return try {
            startExternalActivity(intent)
            val labelSuffix = if (parsed.label.isNotEmpty()) " ('${parsed.label}')" else ""
            ExecutionResult.Success("Timer intent sent for ${parsed.seconds}s$labelSuffix.")
        } catch (_: ActivityNotFoundException) {
            ExecutionResult.Error("No Clock app available to handle AlarmClock.ACTION_SET_TIMER.")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Permission denied setting timer: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to set timer: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun setAlarm(rawTarget: String): ExecutionResult {
        val parsed = AlarmParser.parse(rawTarget)
            ?: return ExecutionResult.Error(
                "Could not parse alarm time from '$rawTarget'. Expected HH:mm, '7:30 am', or 'subah 6 baje'."
            )

        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, parsed.hour24)
            putExtra(AlarmClock.EXTRA_MINUTES, parsed.minute)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            if (parsed.label.isNotEmpty()) {
                putExtra(AlarmClock.EXTRA_MESSAGE, parsed.label)
            }
        }

        return try {
            startExternalActivity(intent)
            val labelSuffix = if (parsed.label.isNotEmpty()) " ('${parsed.label}')" else ""
            ExecutionResult.Success("Alarm set screen opened for ${parsed.formatted24h()}$labelSuffix.")
        } catch (_: ActivityNotFoundException) {
            ExecutionResult.Error("No Clock app available to handle AlarmClock.ACTION_SET_ALARM.")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Permission denied setting alarm: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to set alarm: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun adjustVolume(rawTarget: String): ExecutionResult {
        val am = audioManager ?: return ExecutionResult.Error("AudioManager unavailable on this device.")
        val target = rawTarget.trim().lowercase()
        val stream = AudioManager.STREAM_MUSIC
        val maxVolume = am.getStreamMaxVolume(stream).coerceAtLeast(1)
        val step = (maxVolume / 5).coerceAtLeast(2)

        return try {
            when {
                target in setOf("up", "increase", "louder", "badhao", "badha") -> {
                    val current = am.getStreamVolume(stream)
                    val next = (current + step).coerceAtMost(maxVolume)
                    am.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
                }
                target in setOf("down", "decrease", "lower", "quieter", "kam", "dheeme") -> {
                    val current = am.getStreamVolume(stream)
                    val next = (current - step).coerceAtLeast(0)
                    am.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
                }
                target == "mute" || target == "silent" -> {
                    am.adjustStreamVolume(
                        stream,
                        AudioManager.ADJUST_MUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                }
                target == "unmute" -> {
                    am.adjustStreamVolume(
                        stream,
                        AudioManager.ADJUST_UNMUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                }
                target == "max" || target == "full" -> {
                    am.setStreamVolume(stream, maxVolume, AudioManager.FLAG_SHOW_UI)
                }
                target.startsWith("set:") -> {
                    val pct = target.substringAfter(':').trim().toIntOrNull()
                        ?: return ExecutionResult.Error("Invalid volume percentage in '$rawTarget'.")
                    val clampedPct = pct.coerceIn(0, 100)
                    val desiredIndex = ((clampedPct / 100f) * maxVolume).roundToInt()
                    am.setStreamVolume(stream, desiredIndex, AudioManager.FLAG_SHOW_UI)
                }
                else -> return ExecutionResult.Error(
                    "Unsupported adjust_volume target '$rawTarget'. Use up, down, mute, unmute, max, or set:<0-100>."
                )
            }

            val current = am.getStreamVolume(stream)
            val pct = ((current * 100f) / maxVolume).roundToInt()
            ExecutionResult.Success("Media volume updated ($target) -> $current/$maxVolume ($pct%).")
        } catch (e: SecurityException) {
            ExecutionResult.Error("AudioManager permission error: ${e.message}")
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to adjust volume: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun toggleFlashlight(rawTarget: String): ExecutionResult {
        val cm = cameraManager ?: return ExecutionResult.Error("CameraManager unavailable on this device.")
        val camId = torchCameraId ?: findFlashCameraId()
            ?: return ExecutionResult.Error("No camera with flashlight/torch found on this device.")
        torchCameraId = camId

        val desired = when (rawTarget.trim().lowercase()) {
            "on", "enable", "start", "1", "true", "chalu", "jalao" -> true
            "off", "disable", "stop", "0", "false", "band" -> false
            "", "toggle" -> !torchEnabled
            else -> return ExecutionResult.Error(
                "Unsupported toggle_flashlight target '$rawTarget'. Use on, off, or toggle."
            )
        }

        return try {
            cm.setTorchMode(camId, desired)
            torchEnabled = desired
            ExecutionResult.Success("Flashlight turned ${if (desired) "ON" else "OFF"}.")
        } catch (e: CameraAccessException) {
            ExecutionResult.Error("CameraAccessException toggling flashlight: ${e.message ?: e.reason}")
        } catch (e: IllegalArgumentException) {
            ExecutionResult.Error("Flashlight unavailable on camera $camId: ${e.message}")
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to toggle flashlight: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun searchWeb(rawQuery: String): ExecutionResult {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            return ExecutionResult.Error("search_web target query is empty.")
        }

        val uri = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
        val intent = Intent(Intent.ACTION_VIEW, uri)

        return try {
            startExternalActivity(intent)
            ExecutionResult.Success("Opened Google Search for '$query'.")
        } catch (_: ActivityNotFoundException) {
            ExecutionResult.Error("No browser app found to open search query '$query'.")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked opening browser: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open search: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun makeCall(rawTarget: String): ExecutionResult {
        val target = rawTarget.trim()
        if (target.isEmpty()) {
            return ExecutionResult.Error("make_call target is empty.")
        }

        val digitsOnly = target.replace(Regex("[^0-9+]"), "")
        val resolvedNumber = if (digitsOnly.count { it.isDigit() } >= 5) {
            digitsOnly
        } else {
            val lookup = lookupContactNumber(target)
            if (lookup == null) {
                val hasContactsPerm = ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.READ_CONTACTS
                ) == PackageManager.PERMISSION_GRANTED
                return if (!hasContactsPerm) {
                    ExecutionResult.Error(
                        "Contacts permission needed to call '$target' by name. Tap the Contacts badge on Home or speak a phone number."
                    )
                } else {
                    ExecutionResult.Error("No contact matched '$target'.")
                }
            }
            lookup.second
        }

        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$resolvedNumber"))
        return try {
            startExternalActivity(intent)
            ExecutionResult.Success("Opened dialer for $resolvedNumber.")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked opening dialer: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open dialer: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun sendWhatsApp(rawTarget: String): ExecutionResult {
        val parts = rawTarget.split("|", limit = 2)
        val recipientRaw = if (parts.size == 2) parts[0].trim() else ""
        val message = if (parts.size == 2) parts[1].trim() else parts[0].trim()

        if (message.isEmpty()) {
            return ExecutionResult.Error("WhatsApp message text is empty.")
        }

        if (recipientRaw.isNotEmpty()) {
            val rawDigits = recipientRaw.replace(Regex("[^0-9]"), "")
            val phoneDigits = if (rawDigits.length >= 7) {
                rawDigits
            } else {
                lookupContactNumber(recipientRaw)?.second?.replace(Regex("[^0-9]"), "")
            }

            if (!phoneDigits.isNullOrBlank()) {
                val formattedPhone = if (phoneDigits.length == 10) "91$phoneDigits" else phoneDigits
                val uri = Uri.parse(
                    "https://api.whatsapp.com/send?phone=$formattedPhone&text=${Uri.encode(message)}"
                )
                val waIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage("com.whatsapp")
                }
                try {
                    startExternalActivity(waIntent)
                    return ExecutionResult.Success("Opened WhatsApp chat with $recipientRaw.")
                } catch (_: Exception) {
                    val browserIntent = Intent(Intent.ACTION_VIEW, uri)
                    runCatching {
                        startExternalActivity(browserIntent)
                        return ExecutionResult.Success("Opened WhatsApp link for $recipientRaw.")
                    }
                }
            }
        }

        // Fallback: open WhatsApp share picker with prefilled text.
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_TEXT, message)
        }
        return try {
            startExternalActivity(sendIntent)
            ExecutionResult.Success("Opened WhatsApp to choose recipient for message.")
        } catch (_: ActivityNotFoundException) {
            ExecutionResult.Error("WhatsApp is not installed on this device.")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked opening WhatsApp: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open WhatsApp: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun sendSms(rawTarget: String): ExecutionResult {
        val parts = rawTarget.split("|", limit = 2)
        val recipientRaw = if (parts.size == 2) parts[0].trim() else ""
        val message = if (parts.size == 2) parts[1].trim() else parts[0].trim()
        if (message.isEmpty()) {
            return ExecutionResult.Error("SMS message text is empty.")
        }

        val resolvedPhone = if (recipientRaw.isNotEmpty()) {
            val rawDigits = recipientRaw.replace(Regex("[^0-9+]"), "")
            if (rawDigits.count { it.isDigit() } >= 5) {
                rawDigits
            } else {
                lookupContactNumber(recipientRaw)?.second?.replace(Regex("[^0-9+]"), "").orEmpty()
            }
        } else {
            ""
        }

        val smsUri = Uri.parse("smsto:${Uri.encode(resolvedPhone)}")
        val smsIntent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
            putExtra("sms_body", message)
        }
        return try {
            startExternalActivity(smsIntent)
            val who = when {
                recipientRaw.isNotBlank() && resolvedPhone.isNotBlank() -> recipientRaw
                resolvedPhone.isNotBlank() -> resolvedPhone
                else -> "choose recipient"
            }
            ExecutionResult.Success("Opened SMS composer ($who).")
        } catch (_: ActivityNotFoundException) {
            ExecutionResult.Error("No SMS messaging app found on this device.")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked opening SMS app: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open SMS app: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun openSettings(rawTarget: String): ExecutionResult {
        val target = rawTarget.trim().lowercase()
        val intent = when (target) {
            "wifi", "wi-fi", "internet" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "display", "brightness" -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            "sound", "volume" -> Intent(Settings.ACTION_SOUND_SETTINGS)
            "battery" -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            "location", "gps" -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            "apps" -> Intent(Settings.ACTION_APPLICATION_SETTINGS)
            "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }

        return try {
            startExternalActivity(intent)
            ExecutionResult.Success("Opened Android settings ($target).")
        } catch (_: ActivityNotFoundException) {
            runCatching {
                startExternalActivity(Intent(Settings.ACTION_SETTINGS))
            }
            ExecutionResult.Success("Opened main Android Settings.")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked opening Settings: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open settings: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun openCamera(rawTarget: String): ExecutionResult {
        val target = rawTarget.trim().lowercase()
        val intent = when (target) {
            "video", "record" -> Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)
            "selfie", "front" -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
            else -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        }
        return try {
            startExternalActivity(intent)
            val modeLabel = when (target) {
                "video", "record" -> "video camera"
                "selfie", "front" -> "selfie camera"
                else -> "camera"
            }
            ExecutionResult.Success("Opened $modeLabel.")
        } catch (_: ActivityNotFoundException) {
            openApp("Camera")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked opening Camera: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open camera: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun mediaControl(rawTarget: String): ExecutionResult {
        val target = rawTarget.trim().lowercase()
        val keyCode = when (target) {
            "next", "skip" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous", "prev", "back" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP
            "", "play_pause", "toggle", "resume" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            else -> return ExecutionResult.Error(
                "Unsupported media_control target '$rawTarget'. Use play_pause, play, pause, next, previous, or stop."
            )
        }
        val am = audioManager ?: return ExecutionResult.Error("AudioManager unavailable on this device.")
        return try {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            ExecutionResult.Success("Media command sent: ${target.ifEmpty { "play_pause" }}.")
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to send media control: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun navigateMaps(rawDestination: String): ExecutionResult {
        val destination = rawDestination.trim()
        if (destination.isEmpty()) {
            return ExecutionResult.Error("navigate_maps destination is empty.")
        }
        val encoded = Uri.encode(destination)
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            startExternalActivity(navIntent)
            return ExecutionResult.Success("Started Google Maps navigation to '$destination'.")
        } catch (_: Exception) {
            // Fall through to geo URI and browser fallback
        }

        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded"))
        try {
            startExternalActivity(geoIntent)
            return ExecutionResult.Success("Opened map directions for '$destination'.")
        } catch (_: Exception) {
            // Fall through to browser Maps URL
        }

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
        )
        return try {
            startExternalActivity(webIntent)
            ExecutionResult.Success("Opened Google Maps web search for '$destination'.")
        } catch (e: SecurityException) {
            ExecutionResult.Error(
                "Blocked opening Maps: allow 'Display pop-up windows while running in the background' in App Info."
            )
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open Maps: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun quickNote(rawTarget: String): ExecutionResult {
        val trimmed = rawTarget.trim()
        val lower = trimmed.lowercase()
        return when {
            lower == "clear" -> {
                onClearNotes()
                ExecutionResult.Success(
                    message = "All saved notes cleared.",
                    spokenOverride = "Notes cleared."
                )
            }
            lower.isEmpty() || lower in setOf("read", "list", "show") -> {
                val notes = onReadNotes()
                if (notes.isEmpty()) {
                    ExecutionResult.Success(
                        message = "No saved notes yet.",
                        spokenOverride = "No saved notes."
                    )
                } else {
                    val recent = notes.takeLast(4)
                    val joined = recent.mapIndexed { idx, text -> "${idx + 1}. $text" }.joinToString(" | ")
                    ExecutionResult.Success(
                        message = "Notes (${notes.size}): $joined",
                        spokenOverride = "${notes.size} notes saved."
                    )
                }
            }
            else -> {
                val noteText = if (lower.startsWith("add:")) {
                    trimmed.substring(4).trim()
                } else {
                    trimmed
                }
                if (noteText.isEmpty()) {
                    return ExecutionResult.Error("quick_note text is empty.")
                }
                val updated = onAddNote(noteText)
                ExecutionResult.Success(
                    message = "Saved note #${updated.size}: $noteText",
                    spokenOverride = "Note saved."
                )
            }
        }
    }

    private fun deviceStatus(rawTarget: String): ExecutionResult {
        val target = rawTarget.trim().lowercase()
        val batteryPct = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        }.getOrDefault(-1)
        val charging = batteryManager?.isCharging == true
        val now = Date()
        val timeText = SimpleDateFormat("hh:mm a", Locale.US).format(now)
        val dateText = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.US).format(now)
        val pctLabel = if (batteryPct in 0..100) "$batteryPct%" else "unknown"

        val isHindi = getLocaleTag().trim().lowercase(Locale.US).startsWith("hi")

        return when {
            target.contains("date") -> {
                ExecutionResult.Success(
                    message = "Date: $dateText",
                    spokenOverride = if (isHindi) {
                        "जी सर, आज की तारीख $dateText है।"
                    } else {
                        "Today's date is $dateText, Sir."
                    }
                )
            }
            target.contains("system") || target.contains("status") || target.contains("report") -> {
                val notesCount = onReadNotes().size
                val chargeNote = if (charging) " (charging)" else ""
                val spokenHi = if (charging) {
                    "जी सर, सभी सिस्टम ऑनलाइन हैं। बैटरी $pctLabel है और चार्ज हो रही है। अभी समय $timeText है।"
                } else {
                    "जी सर, सभी सिस्टम ऑनलाइन हैं। बैटरी $pctLabel है और समय $timeText है।"
                }
                ExecutionResult.Success(
                    message = "Mr.Amit Systems Online | Battery: $pctLabel$chargeNote | $timeText | $dateText | Notes: $notesCount",
                    spokenOverride = if (isHindi) spokenHi else "All systems online, Sir. Battery is at $pctLabel and the time is $timeText."
                )
            }
            target.contains("battery") -> {
                val chargeNote = if (charging) " (charging)" else ""
                val spoken = if (batteryPct in 0..100) {
                    if (isHindi) {
                        if (charging) "जी सर, बैटरी $pctLabel है और चार्ज हो रही है।" else "जी सर, बैटरी $pctLabel है।"
                    } else {
                        "Battery is at $pctLabel${if (charging) " and charging" else ""}, Sir."
                    }
                } else {
                    if (isHindi) "माफ़ कीजिए सर, बैटरी की जानकारी उपलब्ध नहीं है।" else "Battery status is unavailable, Sir."
                }
                ExecutionResult.Success("Battery: $pctLabel$chargeNote", spokenOverride = spoken)
            }
            target.contains("time") -> {
                ExecutionResult.Success(
                    message = "Current time: $timeText",
                    spokenOverride = if (isHindi) "जी सर, अभी समय $timeText है।" else "The time is $timeText, Sir."
                )
            }
            else -> {
                ExecutionResult.Success(
                    message = "Battery: $pctLabel | Time: $timeText | $dateText",
                    spokenOverride = if (isHindi) {
                        "जी सर, बैटरी $pctLabel है और समय $timeText है।"
                    } else {
                        "Battery is at $pctLabel and the time is $timeText, Sir."
                    }
                )
            }
        }
    }

    private fun lookupContactNumber(nameQuery: String): Pair<String, String>? {
        val hasPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return null

        return try {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            val args = arrayOf("%${nameQuery.trim()}%")
            appContext.contentResolver.query(uri, projection, selection, args, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0).orEmpty()
                    val num = cursor.getString(1).orEmpty()
                    if (num.isNotBlank()) return name to num
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun findFlashCameraId(): String? {
        val cm = cameraManager ?: return null
        return try {
            val ids = cm.cameraIdList
            var fallbackId: String? = null
            for (id in ids) {
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (!hasFlash) continue
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    return id
                }
                if (fallbackId == null) {
                    fallbackId = id
                }
            }
            fallbackId
        } catch (_: Exception) {
            null
        }
    }
}
