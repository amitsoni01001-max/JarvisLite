package com.jarvislite.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.scanner.Camera2PreviewController
import com.jarvislite.app.scanner.DocumentFilterStyle
import com.jarvislite.app.scanner.DocumentImageProcessor
import com.jarvislite.app.scanner.ScanMode
import com.jarvislite.app.ui.theme.StarkBgDeep
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkNeonCyan
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val AppleBlue = Color(0xFF0A84FF)

private data class ScannedPageState(
    val id: Long,
    val baseBitmap: Bitmap,
    val filter: DocumentFilterStyle = DocumentFilterStyle.APPLE_ENHANCED
)

/**
 * Apple iOS Notes / VisionKit-inspired Document Scanner + Gemini Visual Lens.
 * Zero extra dependencies (uses Camera2 + TextureView + Canvas overlay + Android PdfDocument).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerLensScreen(
    uiState: AssistantUiState,
    initialModeId: String = "document",
    onNavigateBack: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onAnalyzeImage: (ByteArray, String, ScanMode, Boolean) -> Unit,
    onClearAnalysis: () -> Unit,
    onSpeakText: (String) -> Unit,
    onOpenChat: () -> Unit,
    onSaveToNotes: (title: String, body: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var scanMode by rememberSaveable(initialModeId) { mutableStateOf(ScanMode.fromId(initialModeId)) }
    var flashMode by rememberSaveable { mutableStateOf("auto") }
    var useFrontCamera by rememberSaveable { mutableStateOf(false) }
    var useGoogleSearch by rememberSaveable(scanMode) { mutableStateOf(scanMode.defaultUseSearch) }
    var lidarThermalStyle by rememberSaveable { mutableStateOf(false) }
    var showReviewSheet by rememberSaveable { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf("") }
    var promptDraft by rememberSaveable { mutableStateOf("") }
    var isCapturing by remember { mutableStateOf(false) }
    var selectedPageIdx by rememberSaveable { mutableIntStateOf(0) }

    val pages = remember { mutableStateListOf<ScannedPageState>() }
    val activePage = pages.getOrNull(selectedPageIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))

    val filteredPreview = remember(activePage?.id, activePage?.baseBitmap, activePage?.filter) {
        activePage?.let { DocumentImageProcessor.applyFilter(it.baseBitmap, it.filter) }
    }

    val cameraController = remember { Camera2PreviewController(context) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?.let { DocumentImageProcessor.decodeDownscaledBitmap(it, maxDimensionPx = 1600) }
                    }.getOrNull()
                }
                if (bmp != null) {
                    val defaultFilter = if (scanMode == ScanMode.DOCUMENT) DocumentFilterStyle.APPLE_ENHANCED else DocumentFilterStyle.COLOR
                    pages.add(ScannedPageState(id = System.currentTimeMillis(), baseBitmap = bmp, filter = defaultFilter))
                    selectedPageIdx = pages.lastIndex
                    showReviewSheet = true
                    onClearAnalysis()
                    if (scanMode != ScanMode.DOCUMENT) {
                        val visionBytes = withContext(Dispatchers.IO) {
                            DocumentImageProcessor.encodeJpegForVision(bmp)
                        }
                        onAnalyzeImage(visionBytes, "", scanMode, useGoogleSearch)
                    }
                } else {
                    statusBanner = "Could not load selected image."
                }
            }
        }
    }

    DisposableEffect(cameraController) {
        onDispose {
            cameraController.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (!showReviewSheet) {
            // Live Camera2 Viewfinder
            if (uiState.cameraPermissionGranted && cameraError.isBlank()) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).also { tv ->
                            cameraController.start(
                                textureView = tv,
                                useFrontCamera = useFrontCamera,
                                flashMode = flashMode,
                                onError = { err -> cameraError = err }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Clean Apple Permission / Fallback Card
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0A1424), Color(0xFF020408))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color(0xCC0D1829),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, AppleBlue.copy(alpha = 0.5f)),
                        modifier = Modifier.padding(horizontal = 28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = AppleBlue.copy(alpha = 0.16f),
                                shape = CircleShape,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (scanMode == ScanMode.DOCUMENT) Icons.Rounded.DocumentScanner else Icons.Rounded.CameraAlt,
                                        contentDescription = null,
                                        tint = AppleBlue,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (!uiState.cameraPermissionGranted) "Camera Access Needed" else "Camera Unavailable",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = StarkTextPrimary
                            )
                            Text(
                                text = cameraError.ifBlank {
                                    "Allow Camera access for Apple-style document scanning & instant Visual Search, or pick a photo from Gallery."
                                },
                                fontSize = 12.5.sp,
                                color = StarkTextSecondary,
                                lineHeight = 18.sp
                            )
                            if (!uiState.cameraPermissionGranted) {
                                Button(
                                    onClick = {
                                        cameraError = ""
                                        onRequestCameraPermission()
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppleBlue, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Allow Camera Access", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            OutlinedButton(
                                onClick = { galleryPicker.launch("image/*") },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = StarkNeonCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Import from Gallery", color = StarkNeonCyan)
                            }
                        }
                    }
                }
            }

            // Authentic Apple VisionKit / iOS Notes Framing & 3D LiDAR Mesh Overlay
            if (uiState.cameraPermissionGranted && cameraError.isBlank()) {
                if (scanMode == ScanMode.LIDAR_3D) {
                    AppleLidar3DOverlay(thermalStyle = lidarThermalStyle, modifier = Modifier.fillMaxSize())
                } else {
                    AppleScannerOverlay(mode = scanMode, modifier = Modifier.fillMaxSize())
                }
            }

            // Top translucent Apple Pill Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = Color(0x99000000),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(40.dp)
                        .clickable { onNavigateBack() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                Surface(
                    color = Color(0xAA0A0E18),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        0.8.dp,
                        if (scanMode == ScanMode.LIDAR_3D) Color(0xFF64D2FF).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier.clickable(enabled = scanMode == ScanMode.LIDAR_3D) {
                        lidarThermalStyle = !lidarThermalStyle
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (scanMode == ScanMode.DOCUMENT) Icons.Rounded.DocumentScanner else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = when (scanMode) {
                                ScanMode.DOCUMENT -> AppleBlue
                                ScanMode.LIDAR_3D -> if (lidarThermalStyle) Color(0xFFFF9F0A) else Color(0xFF64D2FF)
                                else -> StarkMarkGold
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (scanMode == ScanMode.LIDAR_3D) {
                                if (lidarThermalStyle) "LiDAR 3D · Thermal (tap)" else "LiDAR 3D · Mesh (tap)"
                            } else {
                                scanMode.subtitle
                            },
                            fontSize = 11.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = Color(0x99000000),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(40.dp)
                            .clickable {
                                flashMode = when (flashMode) {
                                    "auto" -> "on"
                                    "on" -> "off"
                                    else -> "auto"
                                }
                                cameraController.setFlashMode(flashMode)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (flashMode) {
                                    "on" -> Icons.Rounded.FlashOn
                                    "off" -> Icons.Rounded.FlashOff
                                    else -> Icons.Rounded.FlashAuto
                                },
                                contentDescription = "Flash",
                                tint = if (flashMode == "on") StarkMarkGold else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        color = Color(0x99000000),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(40.dp)
                            .clickable {
                                useFrontCamera = !useFrontCamera
                                cameraController.switchCamera(useFrontCamera)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = "Flip Camera", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Bottom Apple Camera Chrome (Mode Pills + Shutter Row)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC000000), Color(0xF2000000))
                        )
                    )
                    .padding(top = 18.dp, bottom = 24.dp, start = 14.dp, end = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScanMode.entries.forEach { mode ->
                        val active = scanMode == mode
                        Surface(
                            color = if (active) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .clickable {
                                    scanMode = mode
                                    useGoogleSearch = mode.defaultUseSearch
                                }
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.Black else Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Multi-page stack thumbnail or Gallery
                    if (pages.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clickable { showReviewSheet = true }
                        ) {
                            Image(
                                bitmap = pages.last().baseBitmap.asImageBitmap(),
                                contentDescription = "View Scanned Pages",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.5.dp, Color.White, RoundedCornerShape(12.dp))
                            )
                            Surface(
                                color = AppleBlue,
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(20.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("${pages.size}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = Color(0x66FFFFFF),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { galleryPicker.launch("image/*") }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Gallery", tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                        }
                    }

                    // Center: Iconic Apple circular white shutter button
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .border(3.5.dp, if (scanMode == ScanMode.DOCUMENT) Color.White else StarkNeonCyan, CircleShape)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(if (isCapturing) Color.LightGray else Color.White)
                            .clickable(enabled = uiState.cameraPermissionGranted && cameraError.isBlank() && !isCapturing) {
                                isCapturing = true
                                cameraController.capturePhoto(
                                    onCaptured = { rawBytes ->
                                        scope.launch {
                                            val bmp = withContext(Dispatchers.IO) {
                                                DocumentImageProcessor.decodeDownscaledBitmap(rawBytes, maxDimensionPx = 1600)
                                            }
                                            isCapturing = false
                                            if (bmp != null) {
                                                val defaultFilter = if (scanMode == ScanMode.DOCUMENT) DocumentFilterStyle.APPLE_ENHANCED else DocumentFilterStyle.COLOR
                                                pages.add(ScannedPageState(id = System.currentTimeMillis(), baseBitmap = bmp, filter = defaultFilter))
                                                selectedPageIdx = pages.lastIndex
                                                showReviewSheet = true
                                                statusBanner = ""
                                                onClearAnalysis()
                                                if (scanMode != ScanMode.DOCUMENT) {
                                                    val visionJpeg = withContext(Dispatchers.IO) {
                                                        DocumentImageProcessor.encodeJpegForVision(bmp)
                                                    }
                                                    onAnalyzeImage(visionJpeg, "", scanMode, useGoogleSearch)
                                                }
                                            } else {
                                                statusBanner = "Could not process captured photo."
                                            }
                                        }
                                    },
                                    onError = { err ->
                                        isCapturing = false
                                        statusBanner = err
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCapturing) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Right: Quick Gallery import / Save PDF hint
                    Surface(
                        color = Color(0x66000000),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.clickable {
                            if (pages.isNotEmpty()) showReviewSheet = true
                            else galleryPicker.launch("image/*")
                        }
                    ) {
                        Text(
                            text = if (pages.isNotEmpty()) "Done (${pages.size})" else "Gallery",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                if (statusBanner.isNotBlank()) {
                    Text(
                        text = statusBanner,
                        fontSize = 11.5.sp,
                        color = StarkMarkGold,
                        maxLines = 2
                    )
                }
            }
        } else {
            // Post-Scan Apple Review + Multi-Page Filter/PDF + Gemini Visual Search Panel
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF050811))
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showReviewSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Back to Camera", tint = StarkTextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (scanMode == ScanMode.DOCUMENT) "Apple Document Scan" else scanMode.label,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = StarkTextPrimary
                        )
                        Text(
                            text = "${pages.size} page${if (pages.size == 1) "" else "s"} ready · Filter, Save PDF or Ask Gemini",
                            fontSize = 11.sp,
                            color = StarkTextSecondary
                        )
                    }
                    Surface(
                        color = AppleBlue.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.clickable { showReviewSheet = false }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Page", tint = AppleBlue, modifier = Modifier.size(15.dp))
                            Text("Page", fontSize = 11.5.sp, color = AppleBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Main preview image
                    filteredPreview?.let { previewBmp ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF0D1320))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = "Scanned Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = Color(0xCC000000),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clickable {
                                            activePage?.let { cur ->
                                                val rotated = DocumentImageProcessor.rotate90(cur.baseBitmap)
                                                val idx = pages.indexOfFirst { it.id == cur.id }
                                                if (idx >= 0) pages[idx] = cur.copy(baseBitmap = rotated)
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate", tint = Color.White, modifier = Modifier.size(19.dp))
                                    }
                                }
                                if (pages.size > 1) {
                                    Surface(
                                        color = Color(0xCC3B0B10),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clickable {
                                                activePage?.let { cur ->
                                                    pages.removeAll { it.id == cur.id }
                                                    selectedPageIdx = selectedPageIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                                                }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove Page", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Multi-page thumbnail strip
                    if (pages.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pages.forEachIndexed { idx, pg ->
                                val selected = idx == selectedPageIdx
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            if (selected) 2.dp else 1.dp,
                                            if (selected) AppleBlue else Color.White.copy(alpha = 0.2f),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { selectedPageIdx = idx }
                                ) {
                                    Image(
                                        bitmap = pg.baseBitmap.asImageBitmap(),
                                        contentDescription = "Page ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Text(
                                        text = "${idx + 1}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .background(Color(0xAA000000))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Apple Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DocumentFilterStyle.entries.forEach { style ->
                            val selected = activePage?.filter == style
                            Surface(
                                color = if (selected) AppleBlue else Color(0xFF10192A),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.8.dp, if (selected) AppleBlue else Color.White.copy(alpha = 0.14f)),
                                modifier = Modifier.clickable {
                                    activePage?.let { cur ->
                                        val idx = pages.indexOfFirst { it.id == cur.id }
                                        if (idx >= 0) pages[idx] = cur.copy(filter = style)
                                    }
                                }
                            ) {
                                Text(
                                    text = style.label,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    // Export Row: Save PDF + Save Photo
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        val rendered = pages.map { DocumentImageProcessor.applyFilter(it.baseBitmap, it.filter) }
                                        DocumentImageProcessor.exportPagesToPdf(context, rendered)
                                    }
                                    statusBanner = result.fold(
                                        onSuccess = { "✓ PDF Saved: $it" },
                                        onFailure = { "PDF error: ${it.message}" }
                                    )
                                }
                            },
                            enabled = pages.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppleBlue, contentColor = Color.White),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save PDF (${pages.size})", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                filteredPreview?.let { bmp ->
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            DocumentImageProcessor.saveImageToGallery(context, bmp)
                                        }
                                        statusBanner = result.fold(
                                            onSuccess = { "✓ Saved Photo: $it" },
                                            onFailure = { "Save error: ${it.message}" }
                                        )
                                    }
                                }
                            },
                            enabled = filteredPreview != null,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, StarkNeonCyan.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = StarkNeonCyan, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save Photo", fontSize = 12.5.sp, color = StarkNeonCyan, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (statusBanner.isNotBlank()) {
                        Surface(
                            color = Color(0xFF0A241E),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, Color(0xFF10F088).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusBanner,
                                fontSize = 11.5.sp,
                                color = Color(0xFF9DFDF1),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Gemini Visual Search & Ask AI Card
                    Surface(
                        color = Color(0xFF0B1426),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, StarkMarkGold.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = StarkMarkGold, modifier = Modifier.size(17.dp))
                                    Text(
                                        text = "Scan & Search (Gemini Vision)",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StarkTextPrimary
                                    )
                                }
                                Surface(
                                    color = if (useGoogleSearch) AppleBlue.copy(alpha = 0.25f) else Color(0xFF162235),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(0.8.dp, if (useGoogleSearch) AppleBlue else Color.White.copy(alpha = 0.16f)),
                                    modifier = Modifier.clickable { useGoogleSearch = !useGoogleSearch }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Language,
                                            contentDescription = null,
                                            tint = if (useGoogleSearch) StarkNeonCyan else StarkTextSecondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (useGoogleSearch) "Search ON" else "Search OFF",
                                            fontSize = 10.sp,
                                            color = if (useGoogleSearch) StarkNeonCyan else StarkTextSecondary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            // Quick action chips
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Triple("🔍 Identify & Search", "Yeh kya hai? Iske baare me detail aur Google search info batao.", ScanMode.LENS_SEARCH),
                                    Triple("📝 Extract Text", "Saara text exact extract karo.", ScanMode.OCR_TEXT),
                                    Triple("🌐 Hindi Summary", "Iska saara matlab simple Hindi me samjhao.", ScanMode.DOCUMENT),
                                    Triple("🧮 Solve It", "Is question/problem ko step by step solve karo.", ScanMode.SMART_SOLVE)
                                ).forEach { (chipLabel, q, chipMode) ->
                                    Surface(
                                        color = Color(0xFF102038),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(0.8.dp, StarkNeonCyan.copy(alpha = 0.35f)),
                                        modifier = Modifier.clickable(enabled = !uiState.isAnalyzingVisual && filteredPreview != null) {
                                            scanMode = chipMode
                                            filteredPreview?.let { bmp ->
                                                scope.launch {
                                                    val bytes = withContext(Dispatchers.IO) {
                                                        DocumentImageProcessor.encodeJpegForVision(bmp)
                                                    }
                                                    onAnalyzeImage(bytes, q, chipMode, useGoogleSearch || chipMode.defaultUseSearch)
                                                }
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = chipLabel,
                                            fontSize = 11.sp,
                                            color = StarkNeonCyan,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = promptDraft,
                                    onValueChange = { promptDraft = it.take(300) },
                                    placeholder = { Text("Ask anything about this scan...", fontSize = 12.sp, color = StarkTextSecondary) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = StarkNeonCyan,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                                        focusedTextColor = StarkTextPrimary,
                                        unfocusedTextColor = StarkTextPrimary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = StarkNeonCyan,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clickable(enabled = !uiState.isAnalyzingVisual && filteredPreview != null) {
                                            val q = promptDraft.trim()
                                            promptDraft = ""
                                            filteredPreview?.let { bmp ->
                                                scope.launch {
                                                    val bytes = withContext(Dispatchers.IO) {
                                                        DocumentImageProcessor.encodeJpegForVision(bmp)
                                                    }
                                                    onAnalyzeImage(bytes, q, scanMode, useGoogleSearch)
                                                }
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Ask", tint = StarkBgDeep, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }

                            if (uiState.isAnalyzingVisual) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = StarkNeonCyan, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = if (useGoogleSearch) "Scanning & searching Google with Gemini..." else "Analyzing scan with Gemini...",
                                        fontSize = 12.sp,
                                        color = StarkNeonCyan
                                    )
                                }
                            }

                            if (uiState.visualAnalysisError.isNotBlank()) {
                                Text(uiState.visualAnalysisError, fontSize = 12.sp, color = Color(0xFFFF6B6B))
                            }

                            uiState.lastVisualResult?.let { result ->
                                Surface(
                                    color = Color(0xFF07111F),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(0.8.dp, StarkNeonCyan.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = result.answerText,
                                            fontSize = 13.sp,
                                            color = StarkTextPrimary,
                                            lineHeight = 19.sp
                                        )
                                        if (result.sources.isNotEmpty()) {
                                            Text("Google Sources", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = StarkMarkGold)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                result.sources.forEach { src ->
                                                    Surface(
                                                        color = AppleBlue.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable {
                                                            runCatching {
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                                                            }
                                                        }
                                                    ) {
                                                        Text(
                                                            text = src.title,
                                                            fontSize = 10.5.sp,
                                                            color = StarkNeonCyan,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Surface(
                                                color = Color.White.copy(alpha = 0.08f),
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.clickable { onSpeakText(result.answerText) }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = StarkNeonCyan, modifier = Modifier.size(14.dp))
                                                    Text("Sunao", fontSize = 11.sp, color = StarkTextPrimary)
                                                }
                                            }
                                            Surface(
                                                color = Color.White.copy(alpha = 0.08f),
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.clickable {
                                                    clipboard.setText(AnnotatedString(result.answerText))
                                                    statusBanner = "✓ Answer copied to clipboard."
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = StarkMarkGold, modifier = Modifier.size(14.dp))
                                                    Text("Copy", fontSize = 11.sp, color = StarkTextPrimary)
                                                }
                                            }
                                            Surface(
                                                color = Color.White.copy(alpha = 0.08f),
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.clickable {
                                                    onSaveToNotes("${scanMode.label} Scan", result.answerText)
                                                    statusBanner = "✓ Saved to Apple Notes."
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = Color(0xFFFFD60A), modifier = Modifier.size(14.dp))
                                                    Text("Save Note", fontSize = 11.sp, color = StarkTextPrimary)
                                                }
                                            }
                                            Surface(
                                                color = Color.White.copy(alpha = 0.08f),
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.clickable { onOpenChat() }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Forum, contentDescription = null, tint = StarkNeonCyan, modifier = Modifier.size(14.dp))
                                                    Text("Chat", fontSize = 11.sp, color = StarkTextPrimary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

/**
 * Apple iPhone Pro-inspired 3D LiDAR wireframe depth mesh, sweeping depth laser plane,
 * concentric radar pulse, and anchor crosshairs. Public for reuse in OrbQuickScanActivity.
 */
@Composable
fun AppleLidar3DOverlay(
    thermalStyle: Boolean = false,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "apple_lidar_3d")
    val sweepProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lidar_sweep"
    )
    val radarPulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lidar_radar"
    )
    val meshBreath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lidar_breath"
    )

    val meshCyan = Color(0xFF64D2FF)
    val meshGreen = Color(0xFF30D158)
    val meshGold = Color(0xFFFFD60A)
    val thermalIndigo = Color(0xFF5E5CE6)
    val thermalPink = Color(0xFFFF375F)
    val thermalOrange = Color(0xFFFF9F0A)

    fun depthColor(zNorm: Float, alpha: Float): Color {
        val z = zNorm.coerceIn(0f, 1f)
        return if (!thermalStyle) {
            when {
                z < 0.5f -> androidx.compose.ui.graphics.lerp(meshCyan, meshGreen, z * 2f).copy(alpha = alpha)
                else -> androidx.compose.ui.graphics.lerp(meshGreen, meshGold, (z - 0.5f) * 2f).copy(alpha = alpha)
            }
        } else {
            when {
                z < 0.35f -> androidx.compose.ui.graphics.lerp(thermalIndigo, thermalPink, z / 0.35f).copy(alpha = alpha)
                z < 0.7f -> androidx.compose.ui.graphics.lerp(thermalPink, thermalOrange, (z - 0.35f) / 0.35f).copy(alpha = alpha)
                else -> androidx.compose.ui.graphics.lerp(thermalOrange, meshGold, (z - 0.7f) / 0.3f).copy(alpha = alpha)
            }
        }
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 2f || h <= 2f) return@Canvas

            val cx = w / 2f
            val cy = h / 2f
            val cols = 9
            val rows = 11
            val sweepY = h * sweepProgress

            // Perspective 3D curved mesh grid points
            val grid = Array(rows + 1) { r ->
                val v = r.toFloat() / rows.toFloat()
                val baseY = h * (0.06f + v * 0.88f)
                val perspectiveScale = 0.68f + v * 0.44f
                Array(cols + 1) { c ->
                    val u = c.toFloat() / cols.toFloat()
                    val nx = (u - 0.5f) * 2f
                    val ny = (v - 0.5f) * 2f
                    val radial = kotlin.math.sqrt(nx * nx + ny * ny)
                    val zDome = (1f - (radial * 0.65f)).coerceIn(0f, 1f) +
                        0.12f * kotlin.math.sin((u * 6.28f) + meshBreath * 3.14f) * kotlin.math.cos(v * 4.5f)
                    val px = cx + (u - 0.5f) * w * 0.92f * perspectiveScale
                    val py = baseY - (zDome * 16f * (0.5f + 0.5f * meshBreath))
                    Triple(px, py, zDome.coerceIn(0f, 1f))
                }
            }

            // Draw triangulated wireframe depth mesh
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val p00 = grid[r][c]
                    val p10 = grid[r][c + 1]
                    val p01 = grid[r + 1][c]
                    val p11 = grid[r + 1][c + 1]

                    val midY = (p00.second + p11.second) * 0.5f
                    val distToSweep = kotlin.math.abs(midY - sweepY)
                    val sweepBoost = (1f - distToSweep / (h * 0.14f)).coerceIn(0f, 1f)
                    val zAvg = (p00.third + p10.third + p01.third + p11.third) * 0.25f
                    val lineAlpha = (0.18f + sweepBoost * 0.58f).coerceIn(0.12f, 0.85f)
                    val lineW = 1.2f + sweepBoost * 1.4f
                    val col = depthColor(zAvg, lineAlpha)

                    drawLine(col, Offset(p00.first, p00.second), Offset(p10.first, p10.second), strokeWidth = lineW)
                    drawLine(col, Offset(p00.first, p00.second), Offset(p01.first, p01.second), strokeWidth = lineW)
                    drawLine(col, Offset(p00.first, p00.second), Offset(p11.first, p11.second), strokeWidth = lineW * 0.85f)

                    if (c == cols - 1) {
                        drawLine(col, Offset(p10.first, p10.second), Offset(p11.first, p11.second), strokeWidth = lineW)
                    }
                    if (r == rows - 1) {
                        drawLine(col, Offset(p01.first, p01.second), Offset(p11.first, p11.second), strokeWidth = lineW)
                    }
                }
            }

            // Highlight vertex nodes near sweeping laser wave
            for (r in 0..rows) {
                for (c in 0..cols) {
                    val (px, py, pz) = grid[r][c]
                    val boost = (1f - kotlin.math.abs(py - sweepY) / (h * 0.11f)).coerceIn(0f, 1f)
                    if (boost > 0.15f || (r % 2 == 0 && c % 2 == 0)) {
                        val radius = 2.2f + boost * 3.8f
                        drawCircle(
                            color = if (boost > 0.55f) Color.White.copy(alpha = boost) else depthColor(pz, 0.45f + boost * 0.5f),
                            radius = radius,
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // Sweeping horizontal depth laser band + line
            val bandH = h * 0.085f
            val laserColor = if (thermalStyle) thermalOrange else meshCyan
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, laserColor.copy(alpha = 0.24f), Color.Transparent),
                    startY = sweepY - bandH,
                    endY = sweepY + bandH
                ),
                topLeft = Offset(0f, sweepY - bandH),
                size = Size(w, bandH * 2f)
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, laserColor, Color.White, laserColor, Color.Transparent),
                    startX = w * 0.04f,
                    endX = w * 0.96f
                ),
                start = Offset(w * 0.04f, sweepY),
                end = Offset(w * 0.96f, sweepY),
                strokeWidth = 3f
            )

            // Concentric radar depth rings from center
            val maxR = minOf(w, h) * 0.44f
            for (i in 0..1) {
                val p = (radarPulse + i * 0.5f) % 1f
                drawCircle(
                    color = laserColor.copy(alpha = (1f - p) * 0.55f),
                    radius = (maxR * p).coerceAtLeast(8f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.2f)
                )
            }

            // Center precision reticle + Apple Measure crosshair
            val retR = minOf(w, h) * 0.055f
            drawCircle(Color.White.copy(alpha = 0.85f), radius = retR, center = Offset(cx, cy), style = Stroke(width = 2f))
            drawCircle(meshGold, radius = 4.5f, center = Offset(cx, cy))
            drawLine(Color.White.copy(alpha = 0.8f), Offset(cx - retR * 1.4f, cy), Offset(cx - retR * 0.5f, cy), strokeWidth = 2f)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(cx + retR * 0.5f, cy), Offset(cx + retR * 1.4f, cy), strokeWidth = 2f)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(cx, cy - retR * 1.4f), Offset(cx, cy - retR * 0.5f), strokeWidth = 2f)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(cx, cy + retR * 0.5f), Offset(cx, cy + retR * 1.4f), strokeWidth = 2f)

            // 4 corner 3D anchor nodes & L-brackets
            val padX = w * 0.09f
            val padY = h * 0.14f
            val cLen = minOf(w, h) * 0.075f
            val brkCol = if (thermalStyle) meshGold else meshCyan
            val corners = listOf(
                Offset(padX, padY) to Pair(1f, 1f),
                Offset(w - padX, padY) to Pair(-1f, 1f),
                Offset(padX, h - padY) to Pair(1f, -1f),
                Offset(w - padX, h - padY) to Pair(-1f, -1f)
            )
            corners.forEach { (pt, dirs) ->
                drawLine(brkCol, pt, Offset(pt.x + cLen * dirs.first, pt.y), strokeWidth = 4.5f, cap = StrokeCap.Round)
                drawLine(brkCol, pt, Offset(pt.x, pt.y + cLen * dirs.second), strokeWidth = 4.5f, cap = StrokeCap.Round)
                drawCircle(Color.White, radius = 4f, center = pt)
            }
        }

        // Sleek Apple telemetry badge
        Surface(
            color = Color(0x99000000),
            shape = RoundedCornerShape(50),
            border = BorderStroke(0.8.dp, if (thermalStyle) thermalOrange.copy(alpha = 0.7f) else meshCyan.copy(alpha = 0.6f)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 12.dp)
        ) {
            Text(
                text = if (thermalStyle) "LiDAR 3D · THERMAL" else "LiDAR 3D · DEPTH MESH",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = if (thermalStyle) thermalOrange else meshCyan,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun AppleScannerOverlay(
    mode: ScanMode,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "apple_scan_beam")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_sweep"
    )

    Canvas(modifier = modifier) {
        val minDim = minOf(size.width, size.height)
        if (minDim <= 1f) return@Canvas

        val isDoc = mode == ScanMode.DOCUMENT
        val frameW = if (isDoc) size.width * 0.80f else size.width * 0.72f
        val frameH = if (isDoc) size.height * 0.56f else size.width * 0.72f
        val left = (size.width - frameW) / 2f
        val top = (size.height - frameH) / 2f - size.height * 0.04f
        val right = left + frameW
        val bottom = top + frameH
        val accent = if (isDoc) AppleBlue else StarkNeonCyan

        // Translucent iOS Notes blue paper quad fill in Document mode
        if (isDoc) {
            drawRoundRect(
                color = AppleBlue.copy(alpha = 0.13f),
                topLeft = Offset(left, top),
                size = Size(frameW, frameH),
                cornerRadius = CornerRadius(24f, 24f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.55f),
                topLeft = Offset(left, top),
                size = Size(frameW, frameH),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(width = 2.5f)
            )
        }

        // Crisp Apple corner L-brackets
        val cornerLen = (minDim * 0.09f).coerceAtLeast(18f)
        val strokeW = 7f
        val cap = StrokeCap.Round
        // Top-left
        drawLine(accent, Offset(left, top + cornerLen), Offset(left, top), strokeW, cap)
        drawLine(accent, Offset(left, top), Offset(left + cornerLen, top), strokeW, cap)
        // Top-right
        drawLine(accent, Offset(right - cornerLen, top), Offset(right, top), strokeW, cap)
        drawLine(accent, Offset(right, top), Offset(right, top + cornerLen), strokeW, cap)
        // Bottom-left
        drawLine(accent, Offset(left, bottom - cornerLen), Offset(left, bottom), strokeW, cap)
        drawLine(accent, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeW, cap)
        // Bottom-right
        drawLine(accent, Offset(right - cornerLen, bottom), Offset(right, bottom), strokeW, cap)
        drawLine(accent, Offset(right, bottom), Offset(right, bottom - cornerLen), strokeW, cap)

        // Subtle sweeping scan line
        val lineY = top + (frameH * sweep)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, accent.copy(alpha = 0.85f), Color.White, accent.copy(alpha = 0.85f), Color.Transparent),
                startX = left,
                endX = right
            ),
            start = Offset(left + 10f, lineY),
            end = Offset(right - 10f, lineY),
            strokeWidth = 3.5f
        )
    }
}
