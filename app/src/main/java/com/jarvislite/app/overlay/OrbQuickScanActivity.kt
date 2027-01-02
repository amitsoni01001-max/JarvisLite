package com.jarvislite.app.overlay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.jarvislite.app.MainActivity
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.scanner.Camera2PreviewController
import com.jarvislite.app.scanner.DocumentImageProcessor
import com.jarvislite.app.scanner.ScanMode
import com.jarvislite.app.ui.screens.AppleLidar3DOverlay
import com.jarvislite.app.ui.theme.AppleColors
import com.jarvislite.app.ui.theme.JarvisLiteTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Translucent floating-card Camera2 + Apple 3D LiDAR Quick Scanner launched directly from
 * the Floating Orb or hands-free voice command ("ye scan karo", "3d lidar scan") without
 * forcing the user to open the full app or say "camera".
 * Results display straight inside the Floating Orb Insight Card over any app.
 */
class OrbQuickScanActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = JarvisEngine.getInstance(applicationContext)
        val initialMode = ScanMode.fromId(intent?.getStringExtra(EXTRA_MODE) ?: "lidar")
        val question = intent?.getStringExtra(EXTRA_QUESTION).orEmpty()
        val autoCapture = intent?.getBooleanExtra(EXTRA_AUTO_CAPTURE, true) ?: true

        setContent {
            val scope = rememberCoroutineScope()
            val cameraController = remember { Camera2PreviewController(this@OrbQuickScanActivity) }
            var hasCameraPerm by remember {
                mutableStateOf(
                    ContextCompat.checkSelfPermission(
                        this@OrbQuickScanActivity,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                )
            }
            var cameraError by remember { mutableStateOf("") }
            var isCapturing by remember { mutableStateOf(false) }
            var countdownSec by remember { mutableIntStateOf(if (autoCapture) 2 else 0) }
            var cameraReadyTick by remember { mutableIntStateOf(0) }

            val cameraPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasCameraPerm = granted
                engine.refreshSystemStatuses()
                if (!granted) {
                    cameraError = "Camera permission denied."
                }
            }

            val performCapture: (Int) -> Unit = object : (Int) -> Unit {
                override fun invoke(attempt: Int) {
                    if (!isCapturing && hasCameraPerm && cameraError.isBlank()) {
                        isCapturing = true
                        cameraController.capturePhoto(
                            onCaptured = { rawBytes ->
                                scope.launch {
                                    val visionBytes = withContext(Dispatchers.IO) {
                                        val bmp = DocumentImageProcessor.decodeDownscaledBitmap(rawBytes, maxDimensionPx = 1400)
                                        bmp?.let { DocumentImageProcessor.encodeJpegForVision(it) } ?: rawBytes
                                    }
                                    engine.analyzeOrbCameraScan(
                                        jpegBytes = visionBytes,
                                        question = question,
                                        mode = initialMode,
                                        useGoogleSearch = true
                                    )
                                    cameraController.release()
                                    finish()
                                }
                            },
                            onError = { err ->
                                isCapturing = false
                                if (autoCapture && attempt < 3 && err.contains("still initializing", ignoreCase = true)) {
                                    scope.launch {
                                        delay(600L)
                                        invoke(attempt + 1)
                                    }
                                } else {
                                    cameraError = err
                                }
                            }
                        )
                    }
                }
            }

            LaunchedEffect(Unit) {
                if (!hasCameraPerm) {
                    runCatching { cameraPermLauncher.launch(Manifest.permission.CAMERA) }
                }
            }

            // Hands-free auto-capture countdown when invoked by voice.
            LaunchedEffect(hasCameraPerm, autoCapture, cameraReadyTick) {
                if (autoCapture && hasCameraPerm && cameraError.isBlank() && cameraReadyTick > 0) {
                    countdownSec = 2
                    delay(900L)
                    countdownSec = 1
                    delay(900L)
                    countdownSec = 0
                    if (!isCapturing) performCapture(0)
                }
            }

            DisposableEffect(cameraController) {
                onDispose {
                    cameraController.release()
                }
            }

            JarvisLiteTheme(starkHud = true) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x8800040A))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finish() }
                        .padding(18.dp)
                ) {
                    Surface(
                        color = Color(0xF01C1C1E),
                        shape = RoundedCornerShape(26.dp),
                        border = BorderStroke(1.2.dp, AppleColors.Teal.copy(alpha = 0.65f)),
                        shadowElevation = 24.dp,
                        modifier = Modifier
                            .width(318.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Top Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(AppleColors.Teal)
                                    )
                                    Text(
                                        text = if (initialMode == ScanMode.LIDAR_3D) "Apple 3D LiDAR Scan" else "Jarvis Quick Scan",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                                IconButton(onClick = { finish() }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFF98989F), modifier = Modifier.size(18.dp))
                                }
                            }

                            // Floating Live Viewfinder Card with Apple 3D LiDAR Mesh
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(274.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.Black)
                                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (hasCameraPerm && cameraError.isBlank()) {
                                    AndroidView(
                                        factory = { ctx ->
                                            TextureView(ctx).also { tv ->
                                                cameraController.start(
                                                    textureView = tv,
                                                    useFrontCamera = false,
                                                    flashMode = "auto",
                                                    onError = { err -> cameraError = err }
                                                )
                                                cameraReadyTick++
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    AppleLidar3DOverlay(
                                        thermalStyle = false,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (countdownSec > 0 && !isCapturing) {
                                        Surface(
                                            color = Color(0xBB000000),
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, AppleColors.Teal),
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(top = 10.dp)
                                        ) {
                                            Text(
                                                text = "Auto-scanning in ${countdownSec}s...",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AppleColors.Teal,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (isCapturing) {
                                        CircularProgressIndicator(color = AppleColors.Teal, strokeWidth = 3.dp)
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = AppleColors.Teal, modifier = Modifier.size(34.dp))
                                        Text(
                                            text = cameraError.ifBlank { "Camera access needed for direct Orb scan." },
                                            fontSize = 12.sp,
                                            color = Color(0xFF98989F)
                                        )
                                        if (!hasCameraPerm) {
                                            Button(
                                                onClick = { runCatching { cameraPermLauncher.launch(Manifest.permission.CAMERA) } },
                                                shape = RoundedCornerShape(50),
                                                colors = ButtonDefaults.buttonColors(containerColor = AppleColors.Blue)
                                            ) {
                                                Text("Allow Camera", color = Color.White, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            // Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val openFull = Intent(this@OrbQuickScanActivity, MainActivity::class.java).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                            putExtra(MainActivity.EXTRA_OPEN_ROUTE, MainActivity.ROUTE_SCANNER)
                                            putExtra(MainActivity.EXTRA_SCANNER_MODE, initialMode.id)
                                        }
                                        runCatching { startActivity(openFull) }
                                        finish()
                                    },
                                    border = BorderStroke(0.9.dp, Color(0xFF38383A)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.OpenInFull, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Full", fontSize = 12.sp, color = Color.White)
                                }
                                Button(
                                    onClick = { performCapture(0) },
                                    enabled = hasCameraPerm && cameraError.isBlank() && !isCapturing,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AppleColors.Teal,
                                        contentColor = Color.Black
                                    ),
                                    modifier = Modifier.weight(1.4f)
                                ) {
                                    Text(
                                        text = if (isCapturing) "Scanning..." else "Snap Now",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "extra_orb_scan_mode"
        const val EXTRA_QUESTION = "extra_orb_scan_question"
        const val EXTRA_AUTO_CAPTURE = "extra_orb_scan_auto_capture"
    }
}
