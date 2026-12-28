package com.example.data.repository

import android.net.Uri
import com.example.data.media.ListingStorageDataSource
import com.example.data.media.SupabaseStorageException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDeletionStorageCleanupTest {

    private class FakeListingStorageDataSource(
        private val deleteAllResult: Result<Int>,
        private val onDeleteAll: (ownerId: String, knownUrls: List<String>) -> Unit = { _, _ -> },
    ) : ListingStorageDataSource {
        override suspend fun uploadListingPhoto(
            ownerId: String,
            itemId: String,
            localUri: Uri,
            onProgress: (Float) -> Unit,
        ): Result<ListingStorageDataSource.UploadedPhoto> = error("Unused")

        override suspend fun deleteByStoragePaths(paths: List<String>) = Unit

        override suspend fun deleteByDownloadUrls(urls: List<String>) = Unit

        override suspend fun deleteAllPhotosForUser(
            ownerId: String,
            knownUrls: List<String>,
        ): Result<Int> {
            onDeleteAll(ownerId, knownUrls)
            return deleteAllResult
        }
    }

    @Test
    fun `account deletion purges Supabase Storage objects BEFORE invoking backend Auth deletion`() = runTest {
        val executionOrder = mutableListOf<String>()
        var capturedOwnerId: String? = null
        var capturedKnownUrls: List<String> = emptyList()

        val fakeStorage = FakeListingStorageDataSource(
            deleteAllResult = Result.success(2),
            onDeleteAll = { uid, urls ->
                executionOrder.add("supabase_storage_cleanup")
                capturedOwnerId = uid
                capturedKnownUrls = urls
            },
        )

        val userPhotoUrls = listOf(
            "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwnerA/item1/p1.webp",
            "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwnerA/item2/p2.webp",
        )

        val result = AccountDeletionCoordinator.execute(
            callerUid = "uidOwnerA",
            confirmationText = "DELETE",
            fetchOwnerListingPhotoUrls = {
                executionOrder.add("fetch_firestore_photo_urls")
                userPhotoUrls
            },
            storageDataSource = fakeStorage,
            invokeDeleteAccountBackend = { confirmation ->
                executionOrder.add("backend_delete_account:$confirmation")
            },
        )

        assertTrue("Account deletion should succeed when storage cleanup and backend succeed", result.isSuccess)
        assertEquals("uidOwnerA", capturedOwnerId)
        assertEquals(userPhotoUrls, capturedKnownUrls)
        assertEquals(
            listOf(
                "fetch_firestore_photo_urls",
                "supabase_storage_cleanup",
                "backend_delete_account:DELETE",
            ),
            executionOrder,
        )
    }

    @Test
    fun `account deletion aborts BEFORE backend Auth deletion when Supabase Storage cleanup fails`() = runTest {
        var backendDeleteInvoked = false
        val fakeStorage = FakeListingStorageDataSource(
            deleteAllResult = Result.failure(
                SupabaseStorageException.RequestFailed(503, "Supabase unavailable")
            ),
        )

        val result = AccountDeletionCoordinator.execute(
            callerUid = "uidOwnerA",
            confirmationText = "DELETE",
            fetchOwnerListingPhotoUrls = {
                listOf("https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwnerA/item1/p1.webp")
            },
            storageDataSource = fakeStorage,
            invokeDeleteAccountBackend = {
                backendDeleteInvoked = true
            },
        )

        assertTrue("Account deletion must fail when Supabase cleanup fails", result.isFailure)
        assertFalse(
            "Backend Firebase Auth deletion MUST NOT run if Supabase image cleanup failed",
            backendDeleteInvoked,
        )
    }
}
