package com.example.data.media

import android.net.Uri

/**
 * Storage abstraction for UPAHAR listing photos.
 *
 * Default implementation uses private Supabase Storage (`upahar-gifts`) authenticated via
 * Firebase Third-Party Auth ID tokens, while retaining a Firebase Storage fallback until
 * on-device migration verification is complete.
 */
interface ListingStorageDataSource {

    data class UploadedPhoto(
        val downloadUrl: String,
        val storagePath: String,
    )

    suspend fun uploadListingPhoto(
        ownerId: String,
        itemId: String,
        localUri: Uri,
        onProgress: (Float) -> Unit = {},
    ): Result<UploadedPhoto>

    suspend fun deleteByStoragePaths(paths: List<String>)

    suspend fun deleteByDownloadUrls(urls: List<String>)

    /**
     * Deletes all listing photos owned by [ownerId] and verifies deletion completed without
     * silent RLS filtering. Used before Firebase Auth account deletion so orphaned images
     * cannot remain after the user's ID token becomes invalid.
     */
    suspend fun deleteAllPhotosForUser(
        ownerId: String,
        knownUrls: List<String> = emptyList(),
    ): Result<Int>
}
