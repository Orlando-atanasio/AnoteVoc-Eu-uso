package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object ImageUtils {
    fun saveResizedUriToInternalFile(
        context: Context,
        uri: Uri,
        subdir: String,
        maxEdgePx: Int,
        quality: Int = 85
    ): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val rawBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val rotated = applyExifRotation(bytes, rawBitmap)
            val scaled = scaleBitmap(rotated, maxEdgePx)
            val dir = File(context.filesDir, "media/$subdir").apply { mkdirs() }
            val outFile = File(dir, "${subdir}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            if (rotated !== rawBitmap) rawBitmap.recycle()
            if (scaled !== rotated) rotated.recycle()
            scaled.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun saveResizedFileToInternalFile(
        context: Context,
        sourceFile: File,
        subdir: String,
        maxEdgePx: Int,
        quality: Int = 82
    ): String? {
        return try {
            val bytes = sourceFile.readBytes()
            val rawBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val rotated = applyExifRotation(bytes, rawBitmap)
            val scaled = scaleBitmap(rotated, maxEdgePx)
            val dir = File(context.filesDir, "media/$subdir").apply { mkdirs() }
            val outFile = File(dir, "${subdir}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            if (rotated !== rawBitmap) rawBitmap.recycle()
            if (scaled !== rotated) rotated.recycle()
            scaled.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun pathOrDataUrlToDataUrl(pathOrUrl: String?): String? {
        if (pathOrUrl.isNullOrBlank()) return null
        if (pathOrUrl.startsWith("data:image/")) return pathOrUrl
        return try {
            val file = File(pathOrUrl)
            if (!file.exists()) return null
            val bytes = file.readBytes()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        } catch (_: Exception) {
            null
        }
    }

    fun dataUrlToInternalFile(context: Context, dataUrl: String?, subdir: String): String? {
        if (dataUrl.isNullOrBlank()) return null
        if (!dataUrl.startsWith("data:image/")) {
            val f = File(dataUrl)
            return if (f.exists()) dataUrl else null
        }
        return try {
            val comma = dataUrl.indexOf(',')
            if (comma < 0) return null
            val bytes = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT)
            val dir = File(context.filesDir, "media/$subdir").apply { mkdirs() }
            val outFile = File(dir, "${subdir}_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
            outFile.writeBytes(bytes)
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun decodeSampledBitmap(pathOrUrl: String?, maxEdge: Int = 1024): Bitmap? {
        if (pathOrUrl.isNullOrBlank()) return null
        return try {
            if (pathOrUrl.startsWith("data:image/")) {
                val comma = pathOrUrl.indexOf(',')
                if (comma < 0) return null
                val bytes = Base64.decode(pathOrUrl.substring(comma + 1), Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else {
                val file = File(pathOrUrl)
                if (!file.exists()) return null
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                var sample = 1
                while (opts.outWidth / sample > maxEdge || opts.outHeight / sample > maxEdge) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmap(src: Bitmap, maxEdgePx: Int): Bitmap {
        val maxDim = maxOf(src.width, src.height)
        if (maxDim <= maxEdgePx) return src
        val ratio = maxEdgePx.toFloat() / maxDim.toFloat()
        val w = maxOf(1, (src.width * ratio).toInt())
        val h = maxOf(1, (src.height * ratio).toInt())
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun applyExifRotation(bytes: ByteArray, bitmap: Bitmap): Bitmap {
        return try {
            val exif = ExifInterface(bytes.inputStream())
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) return bitmap
            val matrix = Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    fun bitmapToBase64DataUrl(bitmap: Bitmap, quality: Int = 85): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$b64"
    }
}
