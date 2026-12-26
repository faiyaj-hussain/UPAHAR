package com.example.data.repository

import android.util.Log
import com.example.core.AppConfig
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.dto.GiftRequestDto
import com.example.domain.model.CreateRequestDraft
import com.example.domain.model.GiftRequest
import com.example.domain.model.RequestNoteValidation
import com.example.domain.model.RequestRules
import com.example.domain.model.RequestStatus
import com.example.domain.repository.RequestRepository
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
class RequestRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val functions: FirebaseFunctions,
) : RequestRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing requests.")

    override fun observeMyRequests(requesterId: String): Flow<List<GiftRequest>> = flow {
        if (requesterId.isBlank() || auth.currentUser?.uid != requesterId) {
            emit(emptyList())
            return@flow
        }
        val path = "$REQUESTS_COLLECTION?requesterId=$requesterId"
        emitAll(
            db.collection(REQUESTS_COLLECTION)
                .whereEqualTo("requesterId", requesterId)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                GiftRequestDto::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                            )?.toDomain(doc.id)
                        }
                        .sortedByDescending { it.updatedAtEpochMillis ?: it.createdAtEpochMillis ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == requesterId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeOwnerRequests(ownerId: String): Flow<List<GiftRequest>> = flow {
        if (ownerId.isBlank() || auth.currentUser?.uid != ownerId) {
            emit(emptyList())
            return@flow
        }
        val path = "$REQUESTS_COLLECTION?ownerId=$ownerId"
        emitAll(
            db.collection(REQUESTS_COLLECTION)
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                GiftRequestDto::class.java,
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
                    if (ex != null && auth.currentUser?.uid == ownerId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeIncomingRequestsForItem(
        itemId: String,
        ownerId: String,
    ): Flow<List<GiftRequest>> = observeOwnerRequests(ownerId).map { allOwnerRequests ->
        allOwnerRequests
            .filter { it.itemId == itemId }
            .sortedWith(
                compareBy<GiftRequest> { statusDisplayRank(it.status) }
                    .thenByDescending { it.createdAtEpochMillis ?: 0L }
            )
    }

    override fun observeUserRequestForItem(
        itemId: String,
        requesterId: String,
    ): Flow<GiftRequest?> = flow {
        if (itemId.isBlank() || requesterId.isBlank() || auth.currentUser?.uid != requesterId) {
            emit(null)
            return@flow
        }
        val requestId = RequestRules.buildDeterministicRequestId(itemId, requesterId)
        val path = "$REQUESTS_COLLECTION/$requestId"
        emitAll(
            db.collection(REQUESTS_COLLECTION).document(requestId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            GiftRequestDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )?.toDomain(snapshot.id)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == requesterId) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createRequest(
        draft: CreateRequestDraft,
        requesterName: String,
        requesterPhotoUrl: String?,
    ): Result<String> {
        var docPath = REQUESTS_COLLECTION
        return try {
            val requesterId = requireUserId()
            require(draft.ownerId != requesterId) { "You cannot request your own listing." }
            require(RequestRules.validateNote(draft.message) == RequestNoteValidation.VALID) {
                "Request note must be ${AppConfig.REQUEST_NOTE_MIN_LENGTH}–${AppConfig.REQUEST_NOTE_MAX_LENGTH} characters."
            }

            val requestId = RequestRules.buildDeterministicRequestId(draft.itemId, requesterId)
            val docRef = db.collection(REQUESTS_COLLECTION).document(requestId)
            docPath = docRef.path

            val safeRequesterName = requesterName.trim()
                .take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
                .ifBlank { "UPAHAR Neighbor" }
            val safeItemTitle = draft.itemTitle.trim().take(AppConfig.LISTING_TITLE_MAX_LENGTH)
            val safeItemPhoto = draft.itemPhotoUrl?.trim()?.takeIf { it.isNotEmpty() && it.length <= 1024 }
            val safeRequesterPhoto = requesterPhotoUrl?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 }

            val payload = mutableMapOf<String, Any>(
                "itemId" to draft.itemId,
                "itemTitle" to safeItemTitle,
                "ownerId" to draft.ownerId,
                "requesterId" to requesterId,
                "requesterName" to safeRequesterName,
                "message" to draft.message.trim(),
                "status" to RequestStatus.PENDING.wireValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (safeItemPhoto != null) {
                payload["itemPhotoUrl"] = safeItemPhoto
            }
            if (safeRequesterPhoto != null) {
                payload["requesterPhotoUrl"] = safeRequesterPhoto
            }

            docRef.set(payload).await()
            Result.success(requestId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun cancelPendingRequest(requestId: String): Result<Unit> {
        val docPath = "$REQUESTS_COLLECTION/$requestId"
        return try {
            requireUserId()
            require(requestId.isNotBlank()) { "Request ID is required." }
            db.collection(REQUESTS_COLLECTION).document(requestId)
                .update(
                    mapOf(
                        "status" to RequestStatus.CANCELLED.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun selectRecipient(itemId: String, requestId: String): Result<Unit> =
        invokeCallable(
            functionName = FN_SELECT_RECIPIENT,
            payload = mapOf("itemId" to itemId, "requestId" to requestId),
        )

    override suspend fun declineRequest(requestId: String): Result<Unit> =
        invokeCallable(
            functionName = FN_DECLINE_REQUEST,
            payload = mapOf("requestId" to requestId),
        )

    override suspend fun cancelOrReleaseReservation(itemId: String, requestId: String): Result<Unit> =
        invokeCallable(
            functionName = FN_CANCEL_OR_RELEASE,
            payload = mapOf("itemId" to itemId, "requestId" to requestId),
        )

    override suspend fun completeHandoff(itemId: String, requestId: String): Result<Unit> =
        invokeCallable(
            functionName = FN_COMPLETE_HANDOFF,
            payload = mapOf("itemId" to itemId, "requestId" to requestId),
        )

    private suspend fun invokeCallable(
        functionName: String,
        payload: Map<String, Any>,
    ): Result<Unit> {
        return try {
            requireUserId()
            functions.getHttpsCallable(functionName)
                .call(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud Function '$functionName' failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    private fun statusDisplayRank(status: RequestStatus): Int = when (status) {
        RequestStatus.SELECTED -> 0
        RequestStatus.PENDING -> 1
        RequestStatus.COMPLETED -> 2
        RequestStatus.DECLINED -> 3
        RequestStatus.CANCELLED -> 4
        RequestStatus.EXPIRED -> 5
    }

    private companion object {
        const val TAG = "RequestRepository"
        const val REQUESTS_COLLECTION = "requests"
        const val FN_SELECT_RECIPIENT = "selectRecipient"
        const val FN_DECLINE_REQUEST = "declineRequest"
        const val FN_CANCEL_OR_RELEASE = "cancelOrReleaseReservation"
        const val FN_COMPLETE_HANDOFF = "completeHandoff"
    }
}
