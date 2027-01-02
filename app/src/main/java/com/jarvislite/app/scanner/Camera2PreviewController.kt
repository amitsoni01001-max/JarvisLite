package com.jarvislite.app.scanner

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Size
import android.view.Surface
import android.view.TextureView
import java.io.ByteArrayOutputStream
import kotlin.math.abs

/**
 * Dependency-free Android Camera2 preview + JPEG capture controller for the Apple-style Scanner & Lens.
 */
class Camera2PreviewController(private val context: Context) {

    private val cameraManager: CameraManager? = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewRequestBuilder: CaptureRequest.Builder? = null
    private var activeTextureView: TextureView? = null
    private var activeCameraId: String? = null
    private var activeCharacteristics: CameraCharacteristics? = null
    private var currentUseFront = false
    private var currentFlashMode = "auto" // "auto", "on", "off"
    private var onErrorCallback: ((String) -> Unit)? = null

    @Volatile
    private var pendingCaptureCallback: ((ByteArray) -> Unit)? = null

    @Volatile
    private var pendingCaptureError: ((String) -> Unit)? = null

    @Volatile
    private var isReleased = false

    fun start(
        textureView: TextureView,
        useFrontCamera: Boolean = false,
        flashMode: String = "auto",
        onError: (String) -> Unit
    ) {
        isReleased = false
        activeTextureView = textureView
        currentUseFront = useFrontCamera
        currentFlashMode = flashMode
        onErrorCallback = onError

        ensureBackgroundThread()
        if (textureView.isAvailable) {
            openCamera(textureView.width, textureView.height)
        } else {
            textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                    if (!isReleased) openCamera(width, height)
                }

                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                    closeSessionAndDevice()
                    return true
                }

                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
        }
    }

    fun setFlashMode(mode: String) {
        currentFlashMode = mode
        val builder = previewRequestBuilder ?: return
        val session = captureSession ?: return
        val handler = backgroundHandler ?: return
        runCatching {
            applyFlashToPreview(builder)
            session.setRepeatingRequest(builder.build(), null, handler)
        }
    }

    fun switchCamera(useFront: Boolean) {
        if (currentUseFront == useFront) return
        currentUseFront = useFront
        closeSessionAndDevice()
        val tv = activeTextureView ?: return
        if (tv.isAvailable && !isReleased) {
            openCamera(tv.width, tv.height)
        }
    }

    fun capturePhoto(
        onCaptured: (ByteArray) -> Unit,
        onError: (String) -> Unit
    ) {
        val device = cameraDevice
        val session = captureSession
        val reader = imageReader
        val handler = backgroundHandler
        if (device == null || session == null || reader == null || handler == null) {
            onError("Camera is still initializing.")
            return
        }
        pendingCaptureCallback = onCaptured
        pendingCaptureError = onError

        runCatching {
            val captureBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                addTarget(reader.surface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                when (currentFlashMode) {
                    "on" -> {
                        set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                        set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                    }
                    "auto" -> {
                        set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON_AUTO_FLASH)
                        set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                    }
                    else -> {
                        set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                        set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                    }
                }
                val sensorOrientation = activeCharacteristics?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
                val jpegOrient = if (currentUseFront) (360 - sensorOrientation) % 360 else sensorOrientation
                set(CaptureRequest.JPEG_ORIENTATION, jpegOrient)
            }
            session.capture(captureBuilder.build(), null, handler)
        }.onFailure { e ->
            pendingCaptureCallback = null
            pendingCaptureError = null
            mainHandler.post { onError("Capture failed: ${e.message ?: e.javaClass.simpleName}") }
        }
    }

    fun release() {
        isReleased = true
        pendingCaptureCallback = null
        pendingCaptureError = null
        closeSessionAndDevice()
        runCatching {
            backgroundThread?.quitSafely()
            backgroundThread?.join(500L)
        }
        backgroundThread = null
        backgroundHandler = null
        activeTextureView = null
    }

    private fun ensureBackgroundThread() {
        if (backgroundThread != null) return
        val thread = HandlerThread("JarvisCamera2").apply { start() }
        backgroundThread = thread
        backgroundHandler = Handler(thread.looper)
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(viewW: Int, viewH: Int) {
        val handler = backgroundHandler ?: return
        val camMgr = cameraManager ?: run {
            mainHandler.post { onErrorCallback?.invoke("Camera service unavailable on this device.") }
            return
        }
        val camId = chooseCameraId(currentUseFront)
        if (camId == null) {
            mainHandler.post { onErrorCallback?.invoke("No compatible camera found on this device.") }
            return
        }
        activeCameraId = camId
        val chars = runCatching { camMgr.getCameraCharacteristics(camId) }.getOrNull()
        activeCharacteristics = chars

        val map = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val jpegSizes = map?.getOutputSizes(ImageFormat.JPEG).orEmpty()
        val chosenJpeg = chooseBestSize(jpegSizes, targetMaxDim = 1920) ?: Size(1280, 960)
        val previewSizes = map?.getOutputSizes(SurfaceTexture::class.java).orEmpty()
        val chosenPreview = chooseBestPreviewSize(previewSizes, viewW.coerceAtLeast(720), viewH.coerceAtLeast(1280))
            ?: Size(1280, 720)

        imageReader?.close()
        imageReader = ImageReader.newInstance(chosenJpeg.width, chosenJpeg.height, ImageFormat.JPEG, 2).apply {
            setOnImageAvailableListener({ reader ->
                val img = runCatching { reader.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                val rawBytes = try {
                    val buf = img.planes[0].buffer
                    ByteArray(buf.remaining()).also { buf.get(it) }
                } finally {
                    img.close()
                }
                val uprightBytes = normalizeCapturedOrientation(rawBytes)
                val cb = pendingCaptureCallback
                pendingCaptureCallback = null
                pendingCaptureError = null
                if (cb != null) {
                    mainHandler.post { cb(uprightBytes) }
                }
            }, handler)
        }

        runCatching {
            camMgr.openCamera(camId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (isReleased) {
                        camera.close()
                        return
                    }
                    cameraDevice = camera
                    createPreviewSession(camera, chosenPreview)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    if (cameraDevice === camera) cameraDevice = null
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    if (cameraDevice === camera) cameraDevice = null
                    mainHandler.post { onErrorCallback?.invoke("Camera error ($error). You can still import from Gallery.") }
                }
            }, handler)
        }.onFailure { e ->
            mainHandler.post {
                onErrorCallback?.invoke("Camera unavailable: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private fun createPreviewSession(device: CameraDevice, previewSize: Size) {
        val tv = activeTextureView ?: return
        val reader = imageReader ?: return
        val handler = backgroundHandler ?: return
        val st = tv.surfaceTexture ?: return
        st.setDefaultBufferSize(previewSize.width, previewSize.height)
        val previewSurface = Surface(st)

        runCatching {
            val builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(previewSurface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            }
            applyFlashToPreview(builder)
            previewRequestBuilder = builder

            @Suppress("DEPRECATION")
            device.createCaptureSession(
                listOf(previewSurface, reader.surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (isReleased) {
                            session.close()
                            return
                        }
                        captureSession = session
                        runCatching {
                            session.setRepeatingRequest(builder.build(), null, handler)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        mainHandler.post { onErrorCallback?.invoke("Failed to start camera preview.") }
                    }
                },
                handler
            )
        }.onFailure { e ->
            mainHandler.post { onErrorCallback?.invoke("Preview failed: ${e.message ?: e.javaClass.simpleName}") }
        }
    }

    private fun applyFlashToPreview(builder: CaptureRequest.Builder) {
        val hasFlash = activeCharacteristics?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        if (!hasFlash || currentUseFront) {
            builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            return
        }
        when (currentFlashMode) {
            "on" -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
                builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
            }
            "auto" -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON_AUTO_FLASH)
                builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            }
            else -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
                builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            }
        }
    }

    private fun normalizeCapturedOrientation(rawBytes: ByteArray): ByteArray {
        val bmp = DocumentImageProcessor.decodeDownscaledBitmap(rawBytes, maxDimensionPx = 1600) ?: return rawBytes
        val outBmp = if (currentUseFront) {
            val m = Matrix().apply { preScale(-1f, 1f) }
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        } else {
            bmp
        }
        return ByteArrayOutputStream().use { os ->
            outBmp.compress(Bitmap.CompressFormat.JPEG, 92, os)
            os.toByteArray()
        }
    }

    private fun closeSessionAndDevice() {
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { imageReader?.close() }
        imageReader = null
        previewRequestBuilder = null
    }

    private fun chooseCameraId(wantFront: Boolean): String? {
        val camMgr = cameraManager ?: return null
        val targetFacing = if (wantFront) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        return runCatching {
            val ids = camMgr.cameraIdList
            ids.firstOrNull { id ->
                camMgr.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == targetFacing
            } ?: ids.firstOrNull()
        }.getOrNull()
    }

    private fun chooseBestSize(sizes: Array<out Size>, targetMaxDim: Int): Size? {
        if (sizes.isEmpty()) return null
        val withinCap = sizes.filter { maxOf(it.width, it.height) <= targetMaxDim }
        val pool = if (withinCap.isNotEmpty()) withinCap else sizes.toList()
        return pool.maxByOrNull { it.width.toLong() * it.height.toLong() }
    }

    private fun chooseBestPreviewSize(sizes: Array<out Size>, viewW: Int, viewH: Int): Size? {
        if (sizes.isEmpty()) return null
        val targetRatio = maxOf(viewW, viewH).toFloat() / minOf(viewW, viewH).coerceAtLeast(1).toFloat()
        return sizes
            .filter { maxOf(it.width, it.height) <= 1920 }
            .minByOrNull { s ->
                val r = maxOf(s.width, s.height).toFloat() / minOf(s.width, s.height).coerceAtLeast(1).toFloat()
                abs(r - targetRatio)
            } ?: sizes.firstOrNull()
    }
}
