package com.jarvislite.app.capture

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.jarvislite.app.accessibility.MyControlAccessibilityService
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.safety.SensitiveAppBlocklist

/**
 * Translucent consent trampoline so voice "screen recording start karo" works seamlessly
 * from both Home Screen and the Floating Background Orb over any app.
 */
class ScreenRecordConsentActivity : ComponentActivity() {

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val engine = JarvisEngine.getInstance(applicationContext)
        engine.markSuppressNextAutoLock()
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val serviceIntent = Intent(this, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_START
                putExtra(ScreenRecordService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenRecordService.EXTRA_RESULT_DATA, data)
            }
            runCatching {
                ContextCompat.startForegroundService(this, serviceIntent)
            }.onFailure { e ->
                engine.onScreenRecordStartError(
                    e.message ?: "Failed to launch screen recording service."
                )
            }
        } else {
            engine.onScreenRecordConsentDenied()
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = JarvisEngine.getInstance(applicationContext)

        if (SensitiveAppBlocklist.isBlockedPackage(MyControlAccessibilityService.foregroundPackage.value)) {
            engine.onScreenRecordSafetyBlocked()
            finish()
            return
        }

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mpm == null) {
            engine.onScreenRecordStartError("MediaProjection service unavailable on this device.")
            finish()
            return
        }

        engine.markSuppressNextAutoLock()
        runCatching {
            projectionLauncher.launch(mpm.createScreenCaptureIntent())
        }.onFailure { e ->
            engine.onScreenRecordStartError(
                e.message ?: "Could not open screen recording permission dialog."
            )
            finish()
        }
    }
}
