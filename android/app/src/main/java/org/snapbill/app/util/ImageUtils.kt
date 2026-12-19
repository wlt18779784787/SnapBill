package org.snapbill.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.IOException

object ImageUtils {

    /** Decodes a downscaled preview bitmap from a content Uri. */
    fun decodePreview(context: Context, uri: Uri, maxDim: Int = 900): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = context.contentResolver.openInputStream(uri)
                ?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

            val longest = maxOf(bitmap.width, bitmap.height)
            if (longest > maxDim) {
                val scale = maxDim.toFloat() / longest
                val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
                if (scaled !== bitmap) bitmap.recycle()
                scaled
            } else {
                bitmap
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Reads the image, downscales it and returns a JPEG Base64 string for the model. */
    fun encodeJpegBase64(context: Context, uri: Uri, maxDim: Int = 1280, quality: Int = 80): String {
        val bitmap = decodePreview(context, uri, maxDim) ?: throw IOException("无法读取所选图片")
        val out = ByteArrayOutputStream()
        try {
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        } finally {
            bitmap.recycle()
        }
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
