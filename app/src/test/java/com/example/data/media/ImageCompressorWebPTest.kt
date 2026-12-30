package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import android.os.Build
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImageCompressorWebPTest {

    @Test
    fun `compress requests WebP encoding, downscales over 1080px, enforces 5MB cap, and strips GPS EXIF`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File.createTempFile("upahar_exif_test_", ".jpg", context.cacheDir)
        try {
            val bitmap = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(15, 118, 110))
            }
            FileOutputStream(tempFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            bitmap.recycle()

            // Inject GPS and camera EXIF metadata into source JPEG
            val exif = ExifInterface(tempFile.absolutePath)
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, "23/1,48/1,0/1")
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
            exif.setAttribute(ExifInterface.TAG_MAKE, "TestCamera")
            exif.saveAttributes()

            val requestedFormats = mutableListOf<Bitmap.CompressFormat>()
            val compressor = ImageCompressor(context) { bmp, format, quality, out ->
                requestedFormats.add(format)
                bmp.compress(format, quality, out)
            }
            val result = compressor.compress(tempFile.toUri())

            assertTrue("Compression should succeed: ${result.exceptionOrNull()}", result.isSuccess)
            val compressed = result.getOrThrow()
            assertEquals("image/webp", compressed.mimeType)
            assertEquals("webp", compressed.fileExtension)
            assertTrue("Must encode using WEBP_LOSSY on API 30+", requestedFormats.isNotEmpty())
            assertTrue(
                "All encode passes must request WEBP_LOSSY",
                requestedFormats.all { it == Bitmap.CompressFormat.WEBP_LOSSY },
            )
            assertTrue("Compressed bytes must be non-empty", compressed.bytes.isNotEmpty())
            assertTrue("Compressed bytes must be <= 5 MB", compressed.bytes.size <= AppConfig.MAX_PHOTO_BYTES)
            assertEquals(1080, compressed.width)
            assertEquals(810, compressed.height)

            // Verify GPS and camera EXIF tags are stripped from re-encoded output bytes
            val outputExif = runCatching { ExifInterface(ByteArrayInputStream(compressed.bytes)) }.getOrNull()
            assertNull("GPS latitude must be stripped", outputExif?.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
            assertNull("Camera make must be stripped", outputExif?.getAttribute(ExifInterface.TAG_MAKE))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `resolveWebpCompressFormat selects WEBP_LOSSY on API 30+ and legacy WEBP on API 24-29`() {
        assertEquals(
            Bitmap.CompressFormat.WEBP_LOSSY,
            ImageCompressor.resolveWebpCompressFormat(Build.VERSION_CODES.R),
        )
        assertEquals(
            Bitmap.CompressFormat.WEBP_LOSSY,
            ImageCompressor.resolveWebpCompressFormat(36),
        )
        @Suppress("DEPRECATION")
        assertEquals(
            Bitmap.CompressFormat.WEBP,
            ImageCompressor.resolveWebpCompressFormat(Build.VERSION_CODES.Q),
        )
        @Suppress("DEPRECATION")
        assertEquals(
            Bitmap.CompressFormat.WEBP,
            ImageCompressor.resolveWebpCompressFormat(Build.VERSION_CODES.N),
        )
    }

    @Test
    fun `compress succeeds when decodeStream returns null for inJustDecodeBounds true as on real Android`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File.createTempFile("upahar_bounds_null_test_", ".jpg", context.cacheDir)
        try {
            val bitmap = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(3, 98, 50))
            }
            FileOutputStream(tempFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            bitmap.recycle()

            val compressor = ImageCompressor(
                context = context,
                bitmapEncoder = { bmp, format, quality, out -> bmp.compress(format, quality, out) },
                decodeBounds = { _, options ->
                    // Real Android BitmapFactory.decodeStream always returns null when inJustDecodeBounds = true
                    assertTrue("inJustDecodeBounds must be true during bounds pass", options.inJustDecodeBounds)
                    options.outWidth = 1200
                    options.outHeight = 800
                    null
                },
            )

            val result = compressor.compress(tempFile.toUri())

            assertTrue(
                "Compression must succeed even when inJustDecodeBounds returns null: ${result.exceptionOrNull()}",
                result.isSuccess,
            )
            val compressed = result.getOrThrow()
            assertEquals("image/webp", compressed.mimeType)
            assertEquals(1080, compressed.width)
            assertEquals(720, compressed.height)
            assertTrue(compressed.bytes.isNotEmpty())
        } finally {
            tempFile.delete()
        }
    }
}
