package com.jarvislite.app.capture

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream

/**
 * Saves full-resolution screenshots into the Android Gallery (Pictures/JarvisLite).
 */
object ScreenshotSaver {

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Result<String> {
        val fileName = ScreenCaptureUtils.buildScreenshotFileName(System.currentTimeMillis())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(context, bitmap, fileName)
        } else {
            saveLegacyFile(context, bitmap, fileName)
        }
    }

    private fun saveViaMediaStore(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ): Result<String> {
        val resolver = context.contentResolver
        val relPath = "${Environment.DIRECTORY_PICTURES}/JarvisLite"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, relPath)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return Result.failure(IllegalStateException("Could not create MediaStore image entry."))

        return try {
            resolver.openOutputStream(uri)?.use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                if (!ok) {
                    throw IllegalStateException("PNG compression failed.")
                }
            } ?: throw IllegalStateException("Could not open MediaStore output stream.")

            val doneValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, doneValues, null, null)
            Result.success("Pictures/JarvisLite/$fileName")
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            Result.failure(e)
        }
    }

    private fun saveLegacyFile(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ): Result<String> {
        return try {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                ?: return Result.failure(IllegalStateException("External Pictures storage unavailable."))
            val targetDir = File(baseDir, "JarvisLite").apply { mkdirs() }
            val outFile = File(targetDir, fileName)
            FileOutputStream(outFile).use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                if (!ok) {
                    throw IllegalStateException("PNG compression failed.")
                }
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(outFile.absolutePath),
                arrayOf("image/png"),
                null
            )
            Result.success("Pictures/JarvisLite/$fileName")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
