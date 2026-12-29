package com.jarvislite.app.executor

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AssistantAction
import com.jarvislite.app.model.ExecutionResult
import kotlin.math.roundToInt

/**
 * Local Android execution layer ("Hands") for all structured JarvisLite actions.
 * Every failure returns an explicit descriptive ExecutionResult.Error — never fails silently.
 */
class ActionExecutor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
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
            cameraManager.registerTorchCallback(torchCallback, mainHandler)
        }
    }

    fun execute(action: AssistantAction): ExecutionResult {
        return when (action.action) {
            ActionType.OPEN_APP -> openApp(action.target)
            ActionType.SET_TIMER -> setTimer(action.target)
            ActionType.ADJUST_VOLUME -> adjustVolume(action.target)
            ActionType.TOGGLE_FLASHLIGHT -> toggleFlashlight(action.target)
            ActionType.SEARCH_WEB -> searchWeb(action.target)
            ActionType.SCREEN_ACTION -> MyControlAccessibilityService.performScreenAction(action.target)
            ActionType.NONE -> ExecutionResult.Success("Conversational reply only (no device action).")
        }
    }

    fun turnFlashlightOffIfActive(): Boolean {
        val camId = torchCameraId ?: findFlashCameraId() ?: return false
        return if (torchEnabled) {
            runCatching {
                cameraManager.setTorchMode(camId, false)
                torchEnabled = false
                true
            }.getOrDefault(false)
        } else {
            false
        }
    }

    fun release() {
        runCatching {
            cameraManager.unregisterTorchCallback(torchCallback)
        }
    }

    private fun openApp(appQuery: String): ExecutionResult {
        val query = appQuery.trim()
        if (query.isEmpty()) {
            return ExecutionResult.Error("open_app target is empty.")
        }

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
        } catch (e: Exception) {
            return ExecutionResult.Error("Failed to query installed apps: ${e.message ?: e.javaClass.simpleName}")
        }

        val installed = resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm)?.toString().orEmpty()
            if (label.isBlank()) null else InstalledApp(label = label, packageName = pkg)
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
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launchIntent)
            ExecutionResult.Success(
                "Opened ${match.app.label} (${match.app.packageName}, score=${match.score})."
            )
        } catch (e: Exception) {
            ExecutionResult.Error(
                "Failed to launch ${match.app.label}: ${e.message ?: e.javaClass.simpleName}"
            )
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
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(intent)
            val labelSuffix = if (parsed.label.isNotEmpty()) " ('${parsed.label}')" else ""
            ExecutionResult.Success("Timer intent sent for ${parsed.seconds}s$labelSuffix.")
        } catch (_: ActivityNotFoundException) {
            ExecutionResult.Error("No Clock app available to handle AlarmClock.ACTION_SET_TIMER.")
        } catch (e: SecurityException) {
            ExecutionResult.Error("Permission denied setting timer: ${e.message}")
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to set timer: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun adjustVolume(rawTarget: String): ExecutionResult {
        val target = rawTarget.trim().lowercase()
        val stream = AudioManager.STREAM_MUSIC
        val maxVolume = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)

        return try {
            when {
                target == "up" || target == "increase" || target == "louder" -> {
                    audioManager.adjustStreamVolume(
                        stream,
                        AudioManager.ADJUST_RAISE,
                        AudioManager.FLAG_SHOW_UI
                    )
                }
                target == "down" || target == "decrease" || target == "lower" || target == "quieter" -> {
                    audioManager.adjustStreamVolume(
                        stream,
                        AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI
                    )
                }
                target == "mute" || target == "silent" -> {
                    audioManager.adjustStreamVolume(
                        stream,
                        AudioManager.ADJUST_MUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                }
                target == "unmute" -> {
                    audioManager.adjustStreamVolume(
                        stream,
                        AudioManager.ADJUST_UNMUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                }
                target == "max" || target == "full" -> {
                    audioManager.setStreamVolume(stream, maxVolume, AudioManager.FLAG_SHOW_UI)
                }
                target.startsWith("set:") -> {
                    val pct = target.substringAfter(':').trim().toIntOrNull()
                        ?: return ExecutionResult.Error("Invalid volume percentage in '$rawTarget'.")
                    val clampedPct = pct.coerceIn(0, 100)
                    val desiredIndex = ((clampedPct / 100f) * maxVolume).roundToInt()
                    audioManager.setStreamVolume(stream, desiredIndex, AudioManager.FLAG_SHOW_UI)
                }
                else -> return ExecutionResult.Error(
                    "Unsupported adjust_volume target '$rawTarget'. Use up, down, mute, unmute, max, or set:<0-100>."
                )
            }

            val current = audioManager.getStreamVolume(stream)
            val pct = ((current * 100f) / maxVolume).roundToInt()
            ExecutionResult.Success("Media volume updated ($target) -> $current/$maxVolume ($pct%).")
        } catch (e: SecurityException) {
            ExecutionResult.Error("AudioManager permission error: ${e.message}")
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to adjust volume: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun toggleFlashlight(rawTarget: String): ExecutionResult {
        val camId = torchCameraId ?: findFlashCameraId()
            ?: return ExecutionResult.Error("No camera with flashlight/torch found on this device.")
        torchCameraId = camId

        val desired = when (rawTarget.trim().lowercase()) {
            "on", "enable", "start", "1", "true" -> true
            "off", "disable", "stop", "0", "false" -> false
            "", "toggle" -> !torchEnabled
            else -> return ExecutionResult.Error(
                "Unsupported toggle_flashlight target '$rawTarget'. Use on, off, or toggle."
            )
        }

        return try {
            cameraManager.setTorchMode(camId, desired)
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
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(intent)
            ExecutionResult.Success("Opened Google Search for '$query'.")
        } catch (_: ActivityNotFoundException) {
            ExecutionResult.Error("No browser app found to open search query '$query'.")
        } catch (e: Exception) {
            ExecutionResult.Error("Failed to open search: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun findFlashCameraId(): String? {
        return try {
            val ids = cameraManager.cameraIdList
            var fallbackId: String? = null
            for (id in ids) {
                val chars = cameraManager.getCameraCharacteristics(id)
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
