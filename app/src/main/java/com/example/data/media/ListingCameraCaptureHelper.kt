package com.example.data.media

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

sealed interface CameraCaptureOutcome {
    data class Success(val uri: Uri) : CameraCaptureOutcome
    data object Cancelled : CameraCaptureOutcome
    data object Failed : CameraCaptureOutcome
}

/**
 * Manages temporary cache-subfolder files and FileProvider content URIs for
 * [androidx.activity.result.contract.ActivityResultContracts.TakePicture] without
 * requiring the runtime CAMERA permission.
 */
object ListingCameraCaptureHelper {

    const val CAMERA_CACHE_SUBDIR = "camera_photos"

    fun authority(context: Context): String = "${context.packageName}.fileprovider"

    fun cameraCacheDir(context: Context): File = File(context.cacheDir, CAMERA_CACHE_SUBDIR)

    fun hasCameraApp(context: Context): Boolean {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        return intent.resolveActivity(context.packageManager) != null
    }

    /**
     * Creates a unique temporary JPEG file inside `<cacheDir>/camera_photos/` and
     * returns its FileProvider `content://` URI ready for `TakePicture`.
     */
    fun createCaptureUri(context: Context): Uri? {
        return runCatching {
            val dir = cameraCacheDir(context)
            if (!dir.exists() && !dir.mkdirs()) {
                return null
            }
            val file = File(dir, "upahar_capture_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg")
            if (!file.exists()) {
                file.createNewFile()
            }
            FileProvider.getUriForFile(context, authority(context), file)
        }.getOrNull()
    }

    /**
     * Evaluates the result of `ActivityResultContracts.TakePicture`:
     * - If cancelled (`captured == false`), removes the unused temp file and returns [CameraCaptureOutcome.Cancelled].
     * - If captured (`captured == true`), verifies readable non-empty content before returning [CameraCaptureOutcome.Success].
     * - Otherwise cleans up the temp file and returns [CameraCaptureOutcome.Failed].
     */
    fun handleCaptureResult(
        context: Context,
        captured: Boolean,
        pendingUriString: String?,
    ): CameraCaptureOutcome {
        val uri = pendingUriString?.takeIf { it.isNotBlank() }?.let(Uri::parse)
        if (!captured) {
            if (uri != null) {
                deleteTempFileForUri(context, uri)
            }
            return CameraCaptureOutcome.Cancelled
        }
        if (uri == null) {
            return CameraCaptureOutcome.Failed
        }
        val hasBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.read() != -1
            } == true
        }.getOrDefault(false)

        return if (hasBytes) {
            CameraCaptureOutcome.Success(uri)
        } else {
            deleteTempFileForUri(context, uri)
            CameraCaptureOutcome.Failed
        }
    }

    /**
     * Safely deletes a temporary capture file if and only if it resolves inside `<cacheDir>/camera_photos/`.
     */
    fun deleteTempFileForUri(context: Context, uri: Uri): Boolean {
        val fileName = uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: return false
        return runCatching {
            val dir = cameraCacheDir(context).canonicalFile
            val target = File(dir, fileName).canonicalFile
            val expectedPrefix = dir.path + File.separator
            if (target.path.startsWith(expectedPrefix) && target.exists()) {
                target.delete()
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
