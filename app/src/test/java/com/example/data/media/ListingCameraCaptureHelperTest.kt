package com.example.data.media

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ProviderInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ListingCameraCaptureHelperTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        clearFileProviderCache()
        val authority = ListingCameraCaptureHelper.authority(context)
        val providerInfo = ProviderInfo().apply {
            this.authority = authority
            this.packageName = context.packageName
            this.grantUriPermissions = true
        }
        val controller = Robolectric.buildContentProvider(FileProvider::class.java)
        controller.create(providerInfo)
    }

    @After
    fun tearDown() {
        ListingCameraCaptureHelper.cameraCacheDir(context).deleteRecursively()
        clearFileProviderCache()
    }

    @Test
    fun `createCaptureUri creates file strictly inside camera_photos cache subfolder with fileprovider authority`() {
        val uri = ListingCameraCaptureHelper.createCaptureUri(context)
        assertNotNull("Capture URI should be created", uri)
        uri!!

        assertEquals("content", uri.scheme)
        assertEquals("${context.packageName}.fileprovider", uri.authority)
        assertTrue(
            "URI path should reference listing_camera_photos alias: ${uri.path}",
            uri.path?.startsWith("/listing_camera_photos/") == true,
        )

        val backingFile = File(ListingCameraCaptureHelper.cameraCacheDir(context), uri.lastPathSegment!!)
        assertTrue("Backing file must exist inside cacheDir/camera_photos", backingFile.exists())
        assertEquals(
            ListingCameraCaptureHelper.cameraCacheDir(context).canonicalPath,
            backingFile.parentFile?.canonicalPath,
        )
    }

    @Test
    fun `handleCaptureResult returns Success for captured photo and ImageCompressor compresses FileProvider URI`() = runTest {
        val uri = ListingCameraCaptureHelper.createCaptureUri(context)
        assertNotNull("Capture URI should be created", uri)
        uri!!

        val bitmap = Bitmap.createBitmap(1400, 1000, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(1, 89, 36))
        }
        val backingFile = File(ListingCameraCaptureHelper.cameraCacheDir(context), uri.lastPathSegment!!)
        backingFile.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        bitmap.recycle()

        val outcome = ListingCameraCaptureHelper.handleCaptureResult(
            context = context,
            captured = true,
            pendingUriString = uri.toString(),
        )
        assertTrue("Expected Success outcome, got $outcome", outcome is CameraCaptureOutcome.Success)
        assertEquals(uri, (outcome as CameraCaptureOutcome.Success).uri)

        val compressor = ImageCompressor(context) { bmp, format, quality, out ->
            bmp.compress(format, quality, out)
        }
        val compressedResult = compressor.compress(outcome.uri)
        assertTrue(
            "ImageCompressor should compress FileProvider URI: ${compressedResult.exceptionOrNull()}",
            compressedResult.isSuccess,
        )
        val compressed = compressedResult.getOrThrow()
        assertEquals("image/webp", compressed.mimeType)
        assertEquals(1080, compressed.width)
        assertTrue(compressed.bytes.isNotEmpty())
    }

    @Test
    fun `handleCaptureResult deletes temp file and returns Cancelled when user cancels camera`() {
        val uri = ListingCameraCaptureHelper.createCaptureUri(context)
        assertNotNull("Capture URI should be created", uri)
        uri!!
        val backingFile = File(ListingCameraCaptureHelper.cameraCacheDir(context), uri.lastPathSegment!!)
        assertTrue(backingFile.exists())

        val outcome = ListingCameraCaptureHelper.handleCaptureResult(
            context = context,
            captured = false,
            pendingUriString = uri.toString(),
        )
        assertEquals(CameraCaptureOutcome.Cancelled, outcome)
        assertFalse("Temp file must be deleted on cancel", backingFile.exists())
    }

    @Test
    fun `handleCaptureResult deletes empty temp file and returns Failed when capture wrote zero bytes`() {
        val uri = ListingCameraCaptureHelper.createCaptureUri(context)
        assertNotNull("Capture URI should be created", uri)
        uri!!
        val backingFile = File(ListingCameraCaptureHelper.cameraCacheDir(context), uri.lastPathSegment!!)
        assertTrue(backingFile.exists())
        assertEquals(0L, backingFile.length())

        val outcome = ListingCameraCaptureHelper.handleCaptureResult(
            context = context,
            captured = true,
            pendingUriString = uri.toString(),
        )
        assertEquals(CameraCaptureOutcome.Failed, outcome)
        assertFalse("Empty temp file must be cleaned up on failure", backingFile.exists())

        val nullOutcome = ListingCameraCaptureHelper.handleCaptureResult(
            context = context,
            captured = true,
            pendingUriString = null,
        )
        assertEquals(CameraCaptureOutcome.Failed, nullOutcome)
    }

    @Test
    fun `hasCameraApp detects availability of IMAGE_CAPTURE activity`() {
        assertFalse("Default Robolectric env has no camera activity", ListingCameraCaptureHelper.hasCameraApp(context))

        val shadowPm = Shadows.shadowOf(context.packageManager)
        val cameraComponent = ComponentName("com.example.fakecamera", "com.example.fakecamera.CameraActivity")
        shadowPm.addActivityIfNotPresent(cameraComponent)
        shadowPm.addIntentFilterForActivity(
            cameraComponent,
            IntentFilter(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )

        assertTrue("Registered IMAGE_CAPTURE activity should be detected", ListingCameraCaptureHelper.hasCameraApp(context))
    }

    @Test
    fun `deleteTempFileForUri refuses deleting files outside camera_photos cache subfolder`() {
        val outsideFile = File(context.cacheDir, "outside_secret.txt").apply {
            writeText("keep")
        }
        try {
            val traversalUri = Uri.parse("content://${context.packageName}.fileprovider/listing_camera_photos/..%2Foutside_secret.txt")
            val deleted = ListingCameraCaptureHelper.deleteTempFileForUri(context, traversalUri)
            assertFalse("Must not delete file outside camera_photos", deleted)
            assertTrue("File outside camera_photos must remain intact", outsideFile.exists())
        } finally {
            outsideFile.delete()
        }
    }

    private fun clearFileProviderCache() {
        runCatching {
            val cacheField = FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            (cacheField.get(null) as? MutableMap<*, *>)?.clear()
        }
    }
}
