package com.zhuzhang.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class AttachmentManager(private val context: Context) {

    val attachmentsDir: File
        get() = File(context.filesDir, "attachments").apply { if (!exists()) mkdirs() }

    private val cameraTempDir: File
        get() = File(context.cacheDir, "camera").apply { if (!exists()) mkdirs() }

    fun resolveFile(relativePath: String): File = File(attachmentsDir, relativePath)

    /**
     * Creates a temporary FileProvider URI for Android TakePicture contract.
     */
    fun createCameraCaptureUri(): Pair<Uri, File> {
        val tempFile = File(cameraTempDir, "cap_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return uri to tempFile
    }

    /**
     * Imports an image from a content URI (photo picker or camera), applies EXIF rotation,
     * scales down if longest edge > 1920px, and saves as JPEG 85% in private attachments dir.
     * Returns relative filename.
     */
    suspend fun importFromUri(uri: Uri): String = withContext(Dispatchers.IO) {
        val orientation = readExifOrientation(uri)

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }

        val maxDim = 1920
        val rawMax = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        if (rawMax > maxDim) {
            while ((rawMax / (sampleSize * 2)) >= maxDim) {
                sampleSize *= 2
            }
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: throw IllegalStateException("无法读取所选图片")

        val oriented = applyExifRotation(decoded, orientation)
        val finalBitmap = scaleToMaxDimension(oriented, maxDim)

        val fileName = "att_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        val outFile = resolveFile(fileName)
        FileOutputStream(outFile).use { fos ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos)
        }

        if (finalBitmap !== oriented) finalBitmap.recycle()
        if (oriented !== decoded) oriented.recycle()
        decoded.recycle()

        fileName
    }

    fun deleteFileQuietly(relativePath: String) {
        runCatching {
            val file = resolveFile(relativePath)
            if (file.exists()) file.delete()
        }
    }

    /**
     * Copies an existing attachment image so a converted Project/Payment owns its own independent file.
     */
    fun duplicateFile(relativePath: String): String? {
        return runCatching {
            val src = resolveFile(relativePath)
            if (!src.exists()) return null
            val newName = "att_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
            src.copyTo(resolveFile(newName), overwrite = true)
            newName
        }.getOrNull()
    }

    fun clearAllFiles() {
        attachmentsDir.listFiles()?.forEach { it.delete() }
    }

    /**
     * Cleans stale camera captures and share-report PNG exports older than [maxAgeMillis] (default 24h)
     * so cacheDir never grows unboundedly over a multi-month renovation.
     */
    fun cleanupOldTempFiles(maxAgeMillis: Long = 24L * 60L * 60L * 1000L) {
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        listOf(
            File(context.cacheDir, "camera"),
            File(context.cacheDir, "exports"),
            File(context.cacheDir, "updates")
        ).forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && file.lastModified() < cutoff) {
                        runCatching { file.delete() }
                    }
                }
            }
        }
    }

    private fun readExifOrientation(uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleToMaxDimension(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
