package com.example.data.media

import android.net.Uri
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles owner-scoped Firebase Cloud Storage uploads for listing photos:
 * path = items/{ownerId}/{itemId}/{photoUuid}.jpg
 */
@Singleton
class ListingStorageDataSource @Inject constructor(
    private val storage: FirebaseStorage,
    private val imageCompressor: ImageCompressor,
) {
    data class UploadedPhoto(
        val downloadUrl: String,
        val storagePath: String,
    )

    suspend fun uploadListingPhoto(
        ownerId: String,
        itemId: String,
        localUri: Uri,
        onProgress: (Float) -> Unit = {},
    ): Result<UploadedPhoto> {
        return try {
            val compressed = imageCompressor.compress(localUri).getOrElse { error ->
                return Result.failure(error)
            }

            val fileName = "${UUID.randomUUID()}.jpg"
            val path = "items/$ownerId/$itemId/$fileName"
            val ref = storage.reference.child(path)
            val metadata = StorageMetadata.Builder()
                .setContentType(compressed.mimeType)
                .build()

            val uploadTask = ref.putBytes(compressed.bytes, metadata)
            uploadTask.addOnProgressListener { snapshot ->
                val total = snapshot.totalByteCount
                if (total > 0L) {
                    onProgress((snapshot.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                }
            }
            uploadTask.await()
            val downloadUrl = ref.downloadUrl.await().toString()
            onProgress(1f)
            Result.success(UploadedPhoto(downloadUrl = downloadUrl, storagePath = path))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Listing photo upload failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteByStoragePaths(paths: List<String>) {
        for (path in paths) {
            try {
                storage.reference.child(path).delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Best-effort orphan cleanup failed for $path: ${e.message}")
            }
        }
    }

    suspend fun deleteByDownloadUrls(urls: List<String>) {
        for (url in urls) {
            try {
                storage.getReferenceFromUrl(url).delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Best-effort photo cleanup failed for removed image: ${e.message}")
            }
        }
    }

    private companion object {
        const val TAG = "ListingStorage"
    }
}
