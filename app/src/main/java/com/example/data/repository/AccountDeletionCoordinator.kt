package com.example.data.repository

import com.example.data.media.ListingStorageDataSource
import com.example.domain.model.SafetyRules
import kotlinx.coroutines.CancellationException

/**
 * Coordinates account deletion so all user-owned Supabase Storage objects are verified deleted
 * BEFORE Firebase Authentication deletes the account (which would permanently invalidate the
 * user's Firebase ID token needed for Supabase RLS DELETE authorization).
 */
internal object AccountDeletionCoordinator {

    suspend fun execute(
        callerUid: String,
        confirmationText: String,
        fetchOwnerListingPhotoUrls: suspend (ownerId: String) -> List<String>,
        storageDataSource: ListingStorageDataSource,
        invokeDeleteAccountBackend: suspend (trimmedConfirmation: String) -> Unit,
    ): Result<Unit> {
        return try {
            require(callerUid.isNotBlank()) {
                "User must be signed in before deleting their account."
            }
            require(SafetyRules.isDeleteConfirmationValid(confirmationText)) {
                "Please type DELETE to confirm."
            }

            // Step 1: Discover and purge all Supabase Storage listing photos while still authenticated
            val knownPhotoUrls = fetchOwnerListingPhotoUrls(callerUid)
            storageDataSource.deleteAllPhotosForUser(
                ownerId = callerUid,
                knownUrls = knownPhotoUrls,
            ).getOrElse { storageError ->
                return Result.failure(
                    IllegalStateException(
                        "Unable to finish removing uploaded photos before account deletion. Please retry.",
                        storageError,
                    )
                )
            }

            // Step 2: Only after Supabase Storage cleanup succeeds, invoke backend account deletion
            invokeDeleteAccountBackend(confirmationText.trim())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
