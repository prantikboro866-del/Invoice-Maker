package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object LogoImageHelper {
    private const val MAX_DIMENSION = 420
    private const val MAX_BASE64_LENGTH = 220_000

    suspend fun encodeUriToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image."))

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOptions)

            val maxSide = max(boundsOptions.outWidth, boundsOptions.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > MAX_DIMENSION * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val original = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
                ?: return@withContext Result.failure(IllegalArgumentException("Unsupported image format."))

            val scale = if (max(original.width, original.height) > MAX_DIMENSION) {
                MAX_DIMENSION.toFloat() / max(original.width, original.height).toFloat()
            } else {
                1f
            }
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                original
            }

            var quality = 85
            var encoded: String
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val base64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                encoded = "data:image/jpeg;base64,$base64"
                quality -= 15
            } while (encoded.length > MAX_BASE64_LENGTH && quality >= 25)

            if (scaled !== original) scaled.recycle()
            original.recycle()

            if (encoded.length > MAX_BASE64_LENGTH) {
                Result.failure(IllegalArgumentException("Image is too large even after compression."))
            } else {
                Result.success(encoded)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeBase64ToBitmap(dataUri: String): Bitmap? {
        if (dataUri.isBlank()) return null
        return try {
            val base64Part = if (dataUri.contains(",")) {
                dataUri.substringAfter(",")
            } else {
                dataUri
            }
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
