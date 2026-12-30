package com.example.data.repository

import com.example.core.AppConfig
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.dto.GiftRequestDto
import com.example.domain.model.ContactShareStatus
import com.example.domain.model.CreateRequestDraft
import com.example.domain.model.GiftRequest
import com.example.domain.model.ItemStatus
import com.example.domain.model.RequestNoteValidation
import com.example.domain.model.RequestRules
import com.example.domain.model.RequestStatus
import com.example.domain.repository.RequestRepository
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RequestRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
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

    /**
     * Atomically reserves the listing for one pending requester, creates contactShares/{requestId}
     * in waiting_for_consent (zero phone numbers), and declines all other pending requests for the
     * same item. Works directly on Spark via Firestore Rules-enforced transactions.
     */
    override suspend fun selectRecipient(itemId: String, requestId: String): Result<Unit> {
        val docPath = "$ITEMS_COLLECTION/$itemId"
        return try {
            val callerUid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID is required." }
            require(requestId.isNotBlank()) { "Request ID is required." }

            // Query owner-scoped requests before entering the transaction (client SDK transactions
            // only support document reads, and allow list requires ownerId == auth.uid).
            val ownerRequestsSnap = db.collection(REQUESTS_COLLECTION)
                .whereEqualTo("ownerId", callerUid)
                .get()
                .await()
            val otherPendingRefs: List<DocumentReference> = ownerRequestsSnap.documents
                .filter { doc ->
                    doc.id != requestId &&
                        doc.getString("itemId") == itemId &&
                        doc.getString("status") == RequestStatus.PENDING.wireValue
                }
                .map { it.reference }

            val inTxDeclineRefs = otherPendingRefs.take(TX_DECLINE_LIMIT)
            val overflowDeclineRefs = otherPendingRefs.drop(TX_DECLINE_LIMIT)

            val itemRef = db.collection(ITEMS_COLLECTION).document(itemId)
            val reqRef = db.collection(REQUESTS_COLLECTION).document(requestId)
            val ownerRef = db.collection(USERS_COLLECTION).document(callerUid)
            val ownerContactRef = db.collection(PRIVATE_CONTACTS_COLLECTION).document(callerUid)
            val shareRef = db.collection(CONTACT_SHARES_COLLECTION).document(requestId)

            db.runTransaction { tx ->
                // All transaction reads must precede writes.
                val itemSnap = tx.get(itemRef)
                val reqSnap = tx.get(reqRef)
                val ownerSnap = tx.get(ownerRef)
                val ownerContactSnap = tx.get(ownerContactRef)

                if (!ownerSnap.exists() || ownerSnap.getString("status") != ACTIVE_USER_STATUS) {
                    throw FirebaseFirestoreException(
                        "Account must be active to select a recipient.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }
                if (!itemSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Gift listing not found.",
                        FirebaseFirestoreException.Code.NOT_FOUND,
                    )
                }
                if (itemSnap.getString("ownerId") != callerUid) {
                    throw FirebaseFirestoreException(
                        "Only the listing owner can select a recipient.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }
                if (itemSnap.getString("status") != ItemStatus.AVAILABLE.wireValue) {
                    throw FirebaseFirestoreException(
                        "This gift is no longer available for selection.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }
                if (!reqSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Request not found.",
                        FirebaseFirestoreException.Code.NOT_FOUND,
                    )
                }
                if (reqSnap.getString("itemId") != itemId || reqSnap.getString("ownerId") != callerUid) {
                    throw FirebaseFirestoreException(
                        "Request does not match this listing.",
                        FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                    )
                }
                if (reqSnap.getString("status") != RequestStatus.PENDING.wireValue) {
                    throw FirebaseFirestoreException(
                        "Only a pending request can be selected.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }

                val requesterId = reqSnap.getString("requesterId")?.trim().orEmpty()
                if (requesterId.isBlank() || requesterId == callerUid) {
                    throw FirebaseFirestoreException(
                        "Selected requester is invalid.",
                        FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                    )
                }

                val requesterRef = db.collection(USERS_COLLECTION).document(requesterId)
                val ownerBlockRef = db.collection(USERS_COLLECTION)
                    .document(callerUid)
                    .collection(BLOCKS_SUBCOLLECTION)
                    .document(requesterId)

                val requesterSnap = tx.get(requesterRef)
                val ownerBlockSnap = tx.get(ownerBlockRef)
                val otherPendingSnaps = inTxDeclineRefs.map { tx.get(it) }

                if (!requesterSnap.exists() || requesterSnap.getString("status") != ACTIVE_USER_STATUS) {
                    throw FirebaseFirestoreException(
                        "The selected requester is no longer eligible.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }
                if (ownerBlockSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Action is not allowed because a block exists between these accounts.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }

                val serverNow = FieldValue.serverTimestamp()
                val reservationExpiresAt = Timestamp(
                    Date(System.currentTimeMillis() + AppConfig.RESERVATION_EXPIRY_HOURS * 3_600_000L)
                )

                val itemTitle = itemSnap.getString("title")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.take(AppConfig.LISTING_TITLE_MAX_LENGTH)
                    ?: "Gift"
                val ownerName = ownerSnap.getString("displayName")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
                    ?: itemSnap.getString("ownerName")
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
                    ?: "Neighbor"
                val requesterName = requesterSnap.getString("displayName")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
                    ?: reqSnap.getString("requesterName")
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
                    ?: "Neighbor"

                val primaryPhoto = (itemSnap.get("photoUrls") as? List<*>)
                    ?.firstOrNull()
                    ?.let { it as? String }
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && it.length <= 1024 }
                    ?: reqSnap.getString("itemPhotoUrl")
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() && it.length <= 1024 }

                val sharePayload = mutableMapOf<String, Any>(
                    "requestId" to requestId,
                    "itemId" to itemId,
                    "itemTitle" to itemTitle,
                    "ownerId" to callerUid,
                    "ownerName" to ownerName,
                    "requesterId" to requesterId,
                    "requesterName" to requesterName,
                    "ownerConsent" to false,
                    "requesterConsent" to false,
                    "ownerHasContact" to ownerContactSnap.exists(),
                    "requesterHasContact" to false,
                    "status" to ContactShareStatus.WAITING_FOR_CONSENT.wireValue,
                    "createdAt" to serverNow,
                    "updatedAt" to serverNow,
                )
                if (primaryPhoto != null) {
                    sharePayload["itemPhotoUrl"] = primaryPhoto
                }

                tx.update(
                    itemRef,
                    mapOf(
                        "status" to ItemStatus.RESERVED.wireValue,
                        "selectedRequestId" to requestId,
                        "selectedRecipientId" to requesterId,
                        "reservationExpiresAt" to reservationExpiresAt,
                        "requestCount" to 1,
                        "updatedAt" to serverNow,
                    ),
                )
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to RequestStatus.SELECTED.wireValue,
                        "updatedAt" to serverNow,
                    ),
                )
                tx.set(shareRef, sharePayload)

                for (otherSnap in otherPendingSnaps) {
                    if (otherSnap.exists() && otherSnap.getString("status") == RequestStatus.PENDING.wireValue) {
                        tx.update(
                            otherSnap.reference,
                            mapOf(
                                "status" to RequestStatus.DECLINED.wireValue,
                                "updatedAt" to serverNow,
                            ),
                        )
                    }
                }
                null
            }.await()

            // Drain any overflow pending requests (> TX_DECLINE_LIMIT) in safe chunked batches.
            if (overflowDeclineRefs.isNotEmpty()) {
                overflowDeclineRefs.chunked(MAX_BATCH_OPS).forEach { chunk ->
                    val batch = db.batch()
                    val serverNow = FieldValue.serverTimestamp()
                    for (ref in chunk) {
                        batch.update(
                            ref,
                            mapOf(
                                "status" to RequestStatus.DECLINED.wireValue,
                                "updatedAt" to serverNow,
                            ),
                        )
                    }
                    runCatching { batch.commit().await() }
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Owner declines a pending request directly via atomic Firestore transaction.
     */
    override suspend fun declineRequest(requestId: String): Result<Unit> {
        val docPath = "$REQUESTS_COLLECTION/$requestId"
        return try {
            val callerUid = requireUserId()
            require(requestId.isNotBlank()) { "Request ID is required." }

            val reqRef = db.collection(REQUESTS_COLLECTION).document(requestId)
            val ownerRef = db.collection(USERS_COLLECTION).document(callerUid)

            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                val ownerSnap = tx.get(ownerRef)

                if (!ownerSnap.exists() || ownerSnap.getString("status") != ACTIVE_USER_STATUS) {
                    throw FirebaseFirestoreException(
                        "Account must be active to decline requests.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }
                if (!reqSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Request not found.",
                        FirebaseFirestoreException.Code.NOT_FOUND,
                    )
                }
                if (reqSnap.getString("ownerId") != callerUid) {
                    throw FirebaseFirestoreException(
                        "Only the listing owner can decline requests.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }
                if (reqSnap.getString("status") != RequestStatus.PENDING.wireValue) {
                    throw FirebaseFirestoreException(
                        "Only a pending request can be declined.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }

                val itemId = reqSnap.getString("itemId")?.trim().orEmpty()
                val itemRef = itemId.takeIf { it.isNotBlank() }
                    ?.let { db.collection(ITEMS_COLLECTION).document(it) }
                val itemSnap = itemRef?.let { tx.get(it) }

                val serverNow = FieldValue.serverTimestamp()
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to RequestStatus.DECLINED.wireValue,
                        "updatedAt" to serverNow,
                    ),
                )

                if (itemRef != null &&
                    itemSnap != null &&
                    itemSnap.exists() &&
                    itemSnap.getString("ownerId") == callerUid &&
                    itemSnap.getString("status") == ItemStatus.AVAILABLE.wireValue
                ) {
                    val currentCount = (itemSnap.get("requestCount") as? Number)?.toLong() ?: 0L
                    if (currentCount > 0L) {
                        tx.update(
                            itemRef,
                            mapOf(
                                "requestCount" to (currentCount - 1L),
                                "updatedAt" to serverNow,
                            ),
                        )
                    }
                }
                null
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Releases an active reservation (owner release OR selected recipient cancellation) atomically:
     * request -> cancelled, item -> available (clearing selection fields), contactShare -> closed.
     */
    override suspend fun cancelOrReleaseReservation(itemId: String, requestId: String): Result<Unit> {
        val docPath = "$ITEMS_COLLECTION/$itemId"
        return try {
            val callerUid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID is required." }
            require(requestId.isNotBlank()) { "Request ID is required." }

            val itemRef = db.collection(ITEMS_COLLECTION).document(itemId)
            val reqRef = db.collection(REQUESTS_COLLECTION).document(requestId)
            val callerRef = db.collection(USERS_COLLECTION).document(callerUid)
            val shareRef = db.collection(CONTACT_SHARES_COLLECTION).document(requestId)

            db.runTransaction { tx ->
                val itemSnap = tx.get(itemRef)
                val reqSnap = tx.get(reqRef)
                val callerSnap = tx.get(callerRef)
                val shareSnap = tx.get(shareRef)

                if (!callerSnap.exists() || callerSnap.getString("status") != ACTIVE_USER_STATUS) {
                    throw FirebaseFirestoreException(
                        "Account must be active.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }
                if (!itemSnap.exists() || !reqSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Listing or request not found.",
                        FirebaseFirestoreException.Code.NOT_FOUND,
                    )
                }

                val isOwner = itemSnap.getString("ownerId") == callerUid
                val isSelectedRequester = reqSnap.getString("requesterId") == callerUid
                if (!isOwner && !isSelectedRequester) {
                    throw FirebaseFirestoreException(
                        "Only the owner or selected recipient can release this reservation.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }
                if (itemSnap.getString("status") != ItemStatus.RESERVED.wireValue ||
                    itemSnap.getString("selectedRequestId") != requestId ||
                    reqSnap.getString("status") != RequestStatus.SELECTED.wireValue ||
                    reqSnap.getString("itemId") != itemId
                ) {
                    throw FirebaseFirestoreException(
                        "This reservation is no longer active.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }

                val serverNow = FieldValue.serverTimestamp()
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to RequestStatus.CANCELLED.wireValue,
                        "updatedAt" to serverNow,
                    ),
                )
                tx.update(
                    itemRef,
                    mapOf(
                        "status" to ItemStatus.AVAILABLE.wireValue,
                        "selectedRequestId" to FieldValue.delete(),
                        "selectedRecipientId" to FieldValue.delete(),
                        "reservationExpiresAt" to FieldValue.delete(),
                        "requestCount" to 0,
                        "updatedAt" to serverNow,
                    ),
                )
                if (shareSnap.exists() && shareSnap.getString("status") != ContactShareStatus.CLOSED.wireValue) {
                    tx.update(
                        shareRef,
                        mapOf(
                            "status" to ContactShareStatus.CLOSED.wireValue,
                            "closedAt" to serverNow,
                            "updatedAt" to serverNow,
                        ),
                    )
                }
                null
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Owner-only atomic and idempotent handoff confirmation:
     * item -> given, selected request -> completed, contactShare -> closed,
     * and verified +1 increment of owner.givenCount and recipient.receivedCount.
     */
    override suspend fun completeHandoff(itemId: String, requestId: String): Result<Unit> {
        val docPath = "$ITEMS_COLLECTION/$itemId"
        return try {
            val callerUid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID is required." }
            require(requestId.isNotBlank()) { "Request ID is required." }

            val itemRef = db.collection(ITEMS_COLLECTION).document(itemId)
            val reqRef = db.collection(REQUESTS_COLLECTION).document(requestId)
            val ownerRef = db.collection(USERS_COLLECTION).document(callerUid)
            val shareRef = db.collection(CONTACT_SHARES_COLLECTION).document(requestId)

            db.runTransaction { tx ->
                val itemSnap = tx.get(itemRef)
                val reqSnap = tx.get(reqRef)
                val ownerSnap = tx.get(ownerRef)
                val shareSnap = tx.get(shareRef)

                if (!ownerSnap.exists() || ownerSnap.getString("status") != ACTIVE_USER_STATUS) {
                    throw FirebaseFirestoreException(
                        "Account must be active.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }
                if (!itemSnap.exists() || !reqSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Listing or request not found.",
                        FirebaseFirestoreException.Code.NOT_FOUND,
                    )
                }
                if (itemSnap.getString("ownerId") != callerUid) {
                    throw FirebaseFirestoreException(
                        "Only the listing owner can confirm handoff.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }

                // Idempotent retry: already completed for this exact request.
                if (itemSnap.getString("status") == ItemStatus.GIVEN.wireValue &&
                    itemSnap.getString("selectedRequestId") == requestId &&
                    reqSnap.getString("status") == RequestStatus.COMPLETED.wireValue
                ) {
                    return@runTransaction null
                }

                if (itemSnap.getString("status") != ItemStatus.RESERVED.wireValue ||
                    itemSnap.getString("selectedRequestId") != requestId ||
                    reqSnap.getString("status") != RequestStatus.SELECTED.wireValue ||
                    reqSnap.getString("itemId") != itemId
                ) {
                    throw FirebaseFirestoreException(
                        "Only an actively reserved gift with a selected request can be marked as given.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }

                val expiresAt = itemSnap.getTimestamp("reservationExpiresAt")
                if (expiresAt != null && expiresAt.toDate().time <= System.currentTimeMillis()) {
                    throw FirebaseFirestoreException(
                        "This reservation has expired and can no longer be confirmed.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }

                val recipientId = reqSnap.getString("requesterId")?.trim().orEmpty()
                if (recipientId.isBlank()) {
                    throw FirebaseFirestoreException(
                        "Recipient information is missing.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }

                val recipientRef = db.collection(USERS_COLLECTION).document(recipientId)
                val ownerBlockRef = db.collection(USERS_COLLECTION)
                    .document(callerUid)
                    .collection(BLOCKS_SUBCOLLECTION)
                    .document(recipientId)

                val recipientSnap = tx.get(recipientRef)
                val ownerBlockSnap = tx.get(ownerBlockRef)
                if (ownerBlockSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Action is not allowed because a block exists between these accounts.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }

                val serverNow = FieldValue.serverTimestamp()
                tx.update(
                    itemRef,
                    mapOf(
                        "status" to ItemStatus.GIVEN.wireValue,
                        "updatedAt" to serverNow,
                    ),
                )
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to RequestStatus.COMPLETED.wireValue,
                        "updatedAt" to serverNow,
                    ),
                )
                tx.update(
                    ownerRef,
                    mapOf(
                        "givenCount" to FieldValue.increment(1L),
                        "lastHandoffItemId" to itemId,
                        "updatedAt" to serverNow,
                    ),
                )
                if (recipientSnap.exists() && recipientSnap.getString("status") == ACTIVE_USER_STATUS) {
                    tx.update(
                        recipientRef,
                        mapOf(
                            "receivedCount" to FieldValue.increment(1L),
                            "lastHandoffItemId" to itemId,
                            "updatedAt" to serverNow,
                        ),
                    )
                }
                if (shareSnap.exists() && shareSnap.getString("status") != ContactShareStatus.CLOSED.wireValue) {
                    tx.update(
                        shareRef,
                        mapOf(
                            "status" to ContactShareStatus.CLOSED.wireValue,
                            "closedAt" to serverNow,
                            "updatedAt" to serverNow,
                        ),
                    )
                }
                null
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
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
        const val REQUESTS_COLLECTION = "requests"
        const val ITEMS_COLLECTION = "items"
        const val USERS_COLLECTION = "users"
        const val PRIVATE_CONTACTS_COLLECTION = "privateContacts"
        const val CONTACT_SHARES_COLLECTION = "contactShares"
        const val BLOCKS_SUBCOLLECTION = "blocks"
        const val ACTIVE_USER_STATUS = "active"
        const val TX_DECLINE_LIMIT = 50
        const val MAX_BATCH_OPS = 400
    }
}
