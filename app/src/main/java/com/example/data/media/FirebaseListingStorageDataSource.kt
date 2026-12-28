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
 * Preserved Firebase Cloud Storage fallback implementation of [ListingStorageDataSource].
 * Retained until on-device Supabase Storage migration verification is complete.
 */
@Singleton
class FirebaseListingStorageDataSource @Inject constructor(
    private val storage: FirebaseStorage,
    private val imageCompressor: ImageCompressor,
) : ListingStorageDataSource {

    override suspend fun uploadListingPhoto(
        ownerId: String,
        itemId: String,
        localUri: Uri,
        onProgress: (Float) -> Unit,
    ): Result<ListingStorageDataSource.UploadedPhoto> {
        return try {
            val compressed = imageCompressor.compress(localUri).getOrElse { error ->
                return Result.failure(error)
            }

            val fileName = "${UUID.randomUUID()}.${compressed.fileExtension}"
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
            Result.success(
                ListingStorageDataSource.UploadedPhoto(
                    downloadUrl = downloadUrl,
                    storagePath = path,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase fallback photo upload failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    override suspend fun deleteByStoragePaths(paths: List<String>) {
        for (path in paths) {
            try {
                storage.reference.child(path).delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Best-effort Firebase fallback cleanup failed: ${e.javaClass.simpleName}")
            }
        }
    }

    override suspend fun deleteByDownloadUrls(urls: List<String>) {
        for (url in urls) {
            try {
                storage.getReferenceFromUrl(url).delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Best-effort Firebase fallback URL cleanup failed: ${e.javaClass.simpleName}")
            }
        }
    }

    override suspend fun deleteAllPhotosForUser(
        ownerId: String,
        knownUrls: List<String>,
    ): Result<Int> {
        return try {
            var deleted = 0
            for (url in knownUrls) {
                storage.getReferenceFromUrl(url).delete().await()
                deleted += 1
            }
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "FirebaseListingStorage"
    }
}
