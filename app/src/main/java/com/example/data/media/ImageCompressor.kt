package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.graphics.scale
import com.example.core.AppConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compresses selected listing photos on-device before Supabase Storage upload:
 * - Reads EXIF orientation and normalizes pixels upright
 * - Downscales to max edge <= 1080 px (PRD F3)
 * - Re-encodes to fresh WebP bytes (strips all camera EXIF metadata including GPS tags)
 * - Enforces <= 5 MB maximum upload size
 */
@Singleton
class ImageCompressor internal constructor(
    private val context: Context,
    private val decodeBounds: (InputStream, BitmapFactory.Options) -> Bitmap? = { stream, options ->
        BitmapFactory.decodeStream(stream, null, options)
    },
    private val bitmapEncoder: (Bitmap, Bitmap.CompressFormat, Int, OutputStream) -> Boolean,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(
        context = context,
        bitmapEncoder = { bitmap, format, quality, out ->
            bitmap.compress(format, quality, out)
        },
    )

    data class CompressedImage(
        val bytes: ByteArray,
        val mimeType: String = WEBP_MIME_TYPE,
        val fileExtension: String = WEBP_EXTENSION,
        val width: Int,
        val height: Int,
    )

    suspend fun compress(uri: Uri): Result<CompressedImage> = withContext(Dispatchers.IO) {
        try {
            val exifOrientation = readExifOrientation(uri)

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image."))
            boundsStream.use { stream ->
                decodeBounds(stream, boundsOptions)
            }

            val srcWidth = boundsOptions.outWidth
            val srcHeight = boundsOptions.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Unsupported or corrupted image file."))
            }

            val sampleSize = calculateInSampleSize(srcWidth, srcHeight, AppConfig.MAX_PHOTO_EDGE_PX)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext Result.failure(IllegalArgumentException("Failed to decode selected image."))

            val scaled = scaleDownIfNeeded(sampled, AppConfig.MAX_PHOTO_EDGE_PX)
            if (scaled !== sampled) {
                sampled.recycle()
            }

            val oriented = applyExifOrientation(scaled, exifOrientation)
            if (oriented !== scaled) {
                scaled.recycle()
            }

            val finalWidth = oriented.width
            val finalHeight = oriented.height
            var quality = 82
            var bytes: ByteArray
            val webpFormat = resolveWebpCompressFormat()

            try {
                do {
                    val out = ByteArrayOutputStream()
                    val encoded = bitmapEncoder(oriented, webpFormat, quality, out)
                    if (!encoded) {
                        return@withContext Result.failure(
                            IllegalStateException("Failed to encode image as WebP.")
                        )
                    }
                    bytes = out.toByteArray()
                    quality -= 12
                } while (bytes.size > AppConfig.MAX_PHOTO_BYTES && quality >= 40)
            } finally {
                oriented.recycle()
            }

            if (bytes.isEmpty() || bytes.size > AppConfig.MAX_PHOTO_BYTES) {
                return@withContext Result.failure(
                    IllegalStateException("Image exceeds maximum 5 MB upload limit after compression.")
                )
            }

            Result.success(
                CompressedImage(
                    bytes = bytes,
                    mimeType = WEBP_MIME_TYPE,
                    fileExtension = WEBP_EXTENSION,
                    width = finalWidth,
                    height = finalHeight,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val WEBP_MIME_TYPE = "image/webp"
        const val WEBP_EXTENSION = "webp"

        internal fun resolveWebpCompressFormat(sdkInt: Int = Build.VERSION.SDK_INT): Bitmap.CompressFormat {
            return if (sdkInt >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        }
    }

    private fun readExifOrientation(uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var inSampleSize = 1
        var longest = max(width, height)
        while (longest / 2 >= maxEdge) {
            inSampleSize *= 2
            longest /= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxEdge) return bitmap
        val scale = maxEdge.toFloat() / longest.toFloat()
        val targetWidth = max(1, (bitmap.width * scale).roundToInt())
        val targetHeight = max(1, (bitmap.height * scale).roundToInt())
        return bitmap.scale(targetWidth, targetHeight)
    }
}
