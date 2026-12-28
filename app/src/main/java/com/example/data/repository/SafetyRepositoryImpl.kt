package com.example.data.repository

import android.util.Log
import com.example.core.AppConfig
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.dto.BlockedUserDto
import com.example.data.dto.GiftItemDto
import com.example.data.media.ListingStorageDataSource
import com.example.domain.model.BlockedUser
import com.example.domain.model.ReportDraft
import com.example.domain.model.SafetyRules
import com.example.domain.repository.SafetyRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SafetyRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val functions: FirebaseFunctions,
    private val storageDataSource: ListingStorageDataSource,
) : SafetyRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before using safety controls.")

    override fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "$USERS_COLLECTION/$uid/$BLOCKS_SUBCOLLECTION"
        emitAll(
            db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(BLOCKS_SUBCOLLECTION)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                BlockedUserDto::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                            )?.toDomain(doc.id)
                        }
                        .sortedByDescending { it.createdAtEpochMillis ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    override fun observeBlockedUserIds(uid: String): Flow<Set<String>> =
        observeBlockedUsers(uid).map { list -> list.map { it.blockedUid }.toSet() }

    override suspend fun submitReport(draft: ReportDraft): Result<String> {
        var docPath = REPORTS_COLLECTION
        return try {
            val reporterUid = requireUserId()
            require(SafetyRules.canReportTarget(reporterUid, draft.targetType, draft.targetId)) {
                "Invalid report target."
            }
            require(SafetyRules.isReportDetailsValid(draft.details)) {
                "Report details must be ${SafetyRules.REPORT_DETAILS_MAX_LENGTH} characters or fewer."
            }

            val docRef = db.collection(REPORTS_COLLECTION).document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "reporterId" to reporterUid,
                "targetType" to draft.targetType.wireValue,
                "targetId" to draft.targetId.trim(),
                "reason" to draft.reason.wireValue,
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
            )
            draft.targetOwnerId?.trim()?.takeIf { it.isNotEmpty() }?.let {
                payload["targetOwnerId"] = it
            }
            draft.targetTitle?.trim()?.take(AppConfig.LISTING_TITLE_MAX_LENGTH)?.takeIf { it.isNotEmpty() }?.let {
                payload["targetTitle"] = it
            }
            draft.details.trim().take(SafetyRules.REPORT_DETAILS_MAX_LENGTH).takeIf { it.isNotEmpty() }?.let {
                payload["details"] = it
            }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun blockUser(
        targetUid: String,
        targetDisplayName: String?,
    ): Result<Unit> {
        return try {
            val callerUid = requireUserId()
            require(SafetyRules.canBlockUser(callerUid, targetUid)) {
                "Cannot block this account."
            }
            val payload = mutableMapOf<String, Any>(
                "targetUid" to targetUid.trim(),
            )
            targetDisplayName?.trim()?.take(AppConfig.DISPLAY_NAME_MAX_LENGTH)?.takeIf { it.isNotEmpty() }?.let {
                payload["targetDisplayName"] = it
            }

            functions.getHttpsCallable(FN_BLOCK_USER)
                .call(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud Function '$FN_BLOCK_USER' failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    override suspend fun unblockUser(targetUid: String): Result<Unit> {
        var docPath = USERS_COLLECTION
        return try {
            val callerUid = requireUserId()
            require(targetUid.isNotBlank()) { "Target user ID is required." }
            val ref = db.collection(USERS_COLLECTION)
                .document(callerUid)
                .collection(BLOCKS_SUBCOLLECTION)
                .document(targetUid.trim())
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteMyAccount(confirmationText: String): Result<Unit> {
        val callerUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        return AccountDeletionCoordinator.execute(
            callerUid = callerUid,
            confirmationText = confirmationText,
            fetchOwnerListingPhotoUrls = { uid ->
                val snapshot = db.collection(ITEMS_COLLECTION)
                    .whereEqualTo("ownerId", uid)
                    .get()
                    .await()
                snapshot.documents.flatMap { doc ->
                    doc.toObject(GiftItemDto::class.java)
                        ?.photoUrls
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                }
            },
            storageDataSource = storageDataSource,
            invokeDeleteAccountBackend = { trimmedConfirmation ->
                functions.getHttpsCallable(FN_DELETE_MY_ACCOUNT)
                    .call(mapOf("confirmationText" to trimmedConfirmation))
                    .await()
            },
        ).onFailure { error ->
            Log.e(TAG, "Account deletion workflow failed: ${error.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "SafetyRepository"
        const val USERS_COLLECTION = "users"
        const val ITEMS_COLLECTION = "items"
        const val BLOCKS_SUBCOLLECTION = "blocks"
        const val REPORTS_COLLECTION = "reports"
        const val FN_BLOCK_USER = "blockUser"
        const val FN_DELETE_MY_ACCOUNT = "deleteMyAccount"
    }
}
