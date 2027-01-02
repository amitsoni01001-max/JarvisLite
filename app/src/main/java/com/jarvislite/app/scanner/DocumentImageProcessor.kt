package com.jarvislite.app.scanner

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Android SDK image filter, rotation, Gallery save, and multi-page A4 PDF exporter
 * for the Apple-style Document Scanner & Visual Lens (zero extra Gradle dependencies).
 */
object DocumentImageProcessor {

    fun decodeDownscaledBitmap(jpegBytes: ByteArray, maxDimensionPx: Int = 1600): Bitmap? {
        if (jpegBytes.isEmpty()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, bounds)
            val maxRaw = max(bounds.outWidth, bounds.outHeight)
            if (maxRaw <= 0) return@runCatching null

            var sampleSize = 1
            while (maxRaw / sampleSize > maxDimensionPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, decodeOpts)
                ?: return@runCatching null
            scaleDownIfNeeded(decoded, maxDimensionPx)
        }.getOrNull()
    }

    fun applyFilter(source: Bitmap, style: DocumentFilterStyle): Bitmap {
        if (style == DocumentFilterStyle.COLOR) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val output = Bitmap.createBitmap(
            source.width.coerceAtLeast(1),
            source.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(output)
        val matrix = when (style) {
            DocumentFilterStyle.APPLE_ENHANCED -> buildContrastBrightnessMatrix(contrast = 1.38f, brightness = 18f, saturation = 1.12f)
            DocumentFilterStyle.GRAYSCALE -> buildGrayscaleContrastMatrix(contrast = 1.28f, brightness = 10f)
            DocumentFilterStyle.BLACK_WHITE -> buildGrayscaleContrastMatrix(contrast = 2.45f, brightness = -26f)
            DocumentFilterStyle.COLOR -> ColorMatrix()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    fun rotate90(source: Bitmap): Bitmap {
        val m = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
    }

    fun encodeJpegForVision(
        bitmap: Bitmap,
        maxDimensionPx: Int = 1080,
        quality: Int = 82
    ): ByteArray {
        val scaled = scaleDownIfNeeded(bitmap, maxDimensionPx)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), out)
        return out.toByteArray()
    }

    fun saveImageToGallery(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "JarvisScan"
    ): Result<String> = runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "${prefix}_$stamp.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/JarvisScans")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create MediaStore image entry.")
            resolver.openOutputStream(uri)?.use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "Failed to encode PNG." }
            } ?: error("Failed to open image output stream.")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Pictures/JarvisScans/$fileName"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "JarvisScans")
            dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "Failed to encode PNG." }
            }
            file.name
        }
    }

    fun exportPagesToPdf(
        context: Context,
        pages: List<Bitmap>,
        titlePrefix: String = "JarvisDoc"
    ): Result<String> = runCatching {
        require(pages.isNotEmpty()) { "No scanned pages to export." }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "${titlePrefix}_$stamp.pdf"
        val pdf = PdfDocument()
        try {
            val a4W = 595
            val a4H = 842
            val margin = 24f
            pages.forEachIndexed { idx, rawBmp ->
                val bmp = scaleDownIfNeeded(rawBmp, 1600)
                val info = PdfDocument.PageInfo.Builder(a4W, a4H, idx + 1).create()
                val page = pdf.startPage(info)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val availW = a4W - margin * 2f
                val availH = a4H - margin * 2f
                val scale = min(availW / bmp.width.coerceAtLeast(1), availH / bmp.height.coerceAtLeast(1))
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val left = (a4W - drawW) / 2f
                val top = (a4H - drawH) / 2f
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), paint)
                pdf.finishPage(page)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/JarvisScans")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore PDF entry.")
                resolver.openOutputStream(uri)?.use { stream ->
                    pdf.writeTo(stream)
                } ?: error("Failed to open PDF output stream.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Downloads/JarvisScans/$fileName"
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "JarvisScans")
                dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { stream ->
                    pdf.writeTo(stream)
                }
                file.name
            }
        } finally {
            runCatching { pdf.close() }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim || largest <= 0) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun buildContrastBrightnessMatrix(
        contrast: Float,
        brightness: Float,
        saturation: Float
    ): ColorMatrix {
        val sat = ColorMatrix().apply { setSaturation(saturation) }
        val t = (1f - contrast) * 128f + brightness
        val cb = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, t,
                0f, contrast, 0f, 0f, t,
                0f, 0f, contrast, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        sat.postConcat(cb)
        return sat
    }

    private fun buildGrayscaleContrastMatrix(contrast: Float, brightness: Float): ColorMatrix {
        val gray = ColorMatrix().apply { setSaturation(0f) }
        val t = (1f - contrast) * 128f + brightness
        val cb = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, t,
                0f, contrast, 0f, 0f, t,
                0f, 0f, contrast, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        gray.postConcat(cb)
        return gray
    }
}
