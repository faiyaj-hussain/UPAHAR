package com.example.data.repository

import com.example.core.AppConfig
import com.example.core.OperationType
import com.example.core.PhoneValidator
import com.example.core.handleFirestoreError
import com.example.data.dto.ContactShareDto
import com.example.domain.model.AuthorizedContact
import com.example.domain.model.ContactConsentUpdateResult
import com.example.domain.model.ContactMethod
import com.example.domain.model.ContactShare
import com.example.domain.model.ContactShareStatus
import com.example.domain.model.ItemStatus
import com.example.domain.model.MissingPrivateContactException
import com.example.domain.model.RequestStatus
import com.example.domain.repository.ContactExchangeRepository
import com.google.firebase.auth.FirebaseAuth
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
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactExchangeRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) : ContactExchangeRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing contact sharing.")

    override fun observeContactShare(requestId: String): Flow<ContactShare?> = flow {
        val currentUid = auth.currentUser?.uid
        if (requestId.isBlank() || currentUid.isNullOrBlank()) {
            emit(null)
            return@flow
        }
        val path = "$CONTACT_SHARES_COLLECTION/$requestId"
        emitAll(
            db.collection(CONTACT_SHARES_COLLECTION)
                .document(requestId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            ContactShareDto::class.java,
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
                    if (ex != null && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Atomically updates ONLY the caller's own consent flag on contactShares/{requestId}
     * and deposits/removes their own snapshot under contactShares/{requestId}/sharedContacts/{uid}.
     * Firestore Rules enforce mutual consent, active accounts, reservation expiry, and blocks.
     */
    override suspend fun updateContactConsent(
        requestId: String,
        consent: Boolean,
    ): Result<ContactConsentUpdateResult> {
        val docPath = "$CONTACT_SHARES_COLLECTION/$requestId"
        return try {
            val callerUid = requireUserId()
            require(requestId.isNotBlank()) { "Request ID is required." }

            val shareRef = db.collection(CONTACT_SHARES_COLLECTION).document(requestId)
            val reqRef = db.collection(REQUESTS_COLLECTION).document(requestId)
            val callerUserRef = db.collection(USERS_COLLECTION).document(callerUid)
            val callerContactRef = db.collection(PRIVATE_CONTACTS_COLLECTION).document(callerUid)
            val sharedContactRef = shareRef.collection(SHARED_CONTACTS_SUBCOLLECTION).document(callerUid)

            val result = db.runTransaction { tx ->
                // All reads precede writes.
                val shareSnap = tx.get(shareRef)
                val reqSnap = tx.get(reqRef)
                val callerUserSnap = tx.get(callerUserRef)
                val callerContactSnap = tx.get(callerContactRef)

                if (!callerUserSnap.exists() || callerUserSnap.getString("status") != ACTIVE_USER_STATUS) {
                    throw FirebaseFirestoreException(
                        "Account must be active to share contact details.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }
                if (!reqSnap.exists() || !shareSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Contact share not found.",
                        FirebaseFirestoreException.Code.NOT_FOUND,
                    )
                }

                val ownerId = shareSnap.getString("ownerId")?.trim().orEmpty()
                val requesterId = shareSnap.getString("requesterId")?.trim().orEmpty()
                val itemId = shareSnap.getString("itemId")?.trim().orEmpty()

                val isOwner = callerUid == ownerId
                val isRequester = callerUid == requesterId
                if (!isOwner && !isRequester) {
                    throw FirebaseFirestoreException(
                        "Only the listing owner or selected recipient can update contact consent.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }

                val otherUid = if (isOwner) requesterId else ownerId
                val itemRef = db.collection(ITEMS_COLLECTION).document(itemId)
                val callerBlockRef = db.collection(USERS_COLLECTION)
                    .document(callerUid)
                    .collection(BLOCKS_SUBCOLLECTION)
                    .document(otherUid)

                val itemSnap = tx.get(itemRef)
                val callerBlockSnap = tx.get(callerBlockRef)

                if (callerBlockSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Contact sharing is unavailable because a block exists between these accounts.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                }
                if (!itemSnap.exists() ||
                    itemSnap.getString("status") != ItemStatus.RESERVED.wireValue ||
                    itemSnap.getString("selectedRequestId") != requestId ||
                    reqSnap.getString("status") != RequestStatus.SELECTED.wireValue
                ) {
                    throw FirebaseFirestoreException(
                        "Contact sharing is only available for an actively reserved gift.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }

                val expiresAt = itemSnap.getTimestamp("reservationExpiresAt")
                if (expiresAt != null && expiresAt.toDate().time <= System.currentTimeMillis()) {
                    throw FirebaseFirestoreException(
                        "Contact sharing is closed because this reservation has expired.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }

                val currentStatus = ContactShareStatus.fromWireValue(shareSnap.getString("status"))
                if (currentStatus.isTerminal) {
                    throw FirebaseFirestoreException(
                        "This contact share has been closed.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                }
                if (currentStatus == ContactShareStatus.READY) {
                    if (!consent) {
                        throw FirebaseFirestoreException(
                            "Consent cannot be withdrawn once contact details are already ready.",
                            FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                        )
                    }
                    return@runTransaction ContactConsentUpdateResult(
                        status = ContactShareStatus.READY,
                        ownerConsent = shareSnap.getBoolean("ownerConsent") == true,
                        requesterConsent = shareSnap.getBoolean("requesterConsent") == true,
                        becameReady = false,
                    )
                }

                val rawPhone = callerContactSnap.getString("phoneE164")?.trim().orEmpty()
                val rawMethod = callerContactSnap.getString("preferredMethod")?.trim().orEmpty()
                val normalizedPhone = when (val res = PhoneValidator.normalizeAndValidate(rawPhone)) {
                    is PhoneValidator.ValidationResult.Valid -> res.e164
                    PhoneValidator.ValidationResult.Invalid -> null
                }
                val validMethod = rawMethod.takeIf { it in VALID_CONTACT_METHODS }
                val callerHasValidContact = callerContactSnap.exists() &&
                    normalizedPhone != null &&
                    validMethod != null

                if (consent && !callerHasValidContact) {
                    throw MissingPrivateContactException()
                }

                val prevOwnerConsent = shareSnap.getBoolean("ownerConsent") == true
                val prevRequesterConsent = shareSnap.getBoolean("requesterConsent") == true
                val prevOwnerHasContact = shareSnap.getBoolean("ownerHasContact") == true
                val prevRequesterHasContact = shareSnap.getBoolean("requesterHasContact") == true

                val nextOwnerConsent = if (isOwner) consent else prevOwnerConsent
                val nextRequesterConsent = if (isRequester) consent else prevRequesterConsent
                val nextOwnerHasContact = if (isOwner) callerHasValidContact else prevOwnerHasContact
                val nextRequesterHasContact = if (isRequester) callerHasValidContact else prevRequesterHasContact

                val shouldBeReady = nextOwnerConsent &&
                    nextRequesterConsent &&
                    nextOwnerHasContact &&
                    nextRequesterHasContact
                val nextStatus = if (shouldBeReady) {
                    ContactShareStatus.READY
                } else {
                    ContactShareStatus.WAITING_FOR_CONSENT
                }
                val becameReady = nextStatus == ContactShareStatus.READY

                val serverNow = FieldValue.serverTimestamp()
                if (consent && normalizedPhone != null && validMethod != null) {
                    val participantName = callerUserSnap.getString("displayName")
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
                        ?: (if (isOwner) shareSnap.getString("ownerName") else shareSnap.getString("requesterName"))
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?.take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
                        ?: "UPAHAR Neighbor"

                    tx.set(
                        sharedContactRef,
                        mapOf(
                            "uid" to callerUid,
                            "phoneE164" to normalizedPhone,
                            "preferredMethod" to validMethod,
                            "participantName" to participantName,
                            "participantRole" to (if (isOwner) ROLE_OWNER else ROLE_RECIPIENT),
                            "updatedAt" to serverNow,
                        ),
                    )
                } else {
                    tx.delete(sharedContactRef)
                }

                val updatePayload = mutableMapOf<String, Any>(
                    "status" to nextStatus.wireValue,
                    "updatedAt" to serverNow,
                )
                if (isOwner) {
                    updatePayload["ownerConsent"] = nextOwnerConsent
                    updatePayload["ownerHasContact"] = nextOwnerHasContact
                } else {
                    updatePayload["requesterConsent"] = nextRequesterConsent
                    updatePayload["requesterHasContact"] = nextRequesterHasContact
                }
                if (becameReady) {
                    updatePayload["readyAt"] = serverNow
                }

                tx.update(shareRef, updatePayload)

                ContactConsentUpdateResult(
                    status = nextStatus,
                    ownerConsent = nextOwnerConsent,
                    requesterConsent = nextRequesterConsent,
                    becameReady = becameReady,
                )
            }.await()

            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: MissingPrivateContactException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Reads the other participant's authorized contact snapshot from
     * contactShares/{requestId}/sharedContacts/{otherUid}, strictly gated by Firestore Rules
     * requiring mutual consent, status == 'ready', active non-expired reservation, active
     * accounts, and absence of bidirectional blocks. /privateContacts/{uid} stays owner-only.
     */
    override suspend fun getAuthorizedContact(requestId: String): Result<AuthorizedContact> {
        var docPath = "$CONTACT_SHARES_COLLECTION/$requestId"
        return try {
            val callerUid = requireUserId()
            require(requestId.isNotBlank()) { "Request ID is required." }

            val shareSnap = db.collection(CONTACT_SHARES_COLLECTION)
                .document(requestId)
                .get()
                .await()
            if (!shareSnap.exists()) {
                return Result.failure(
                    FirebaseFirestoreException(
                        "Contact share not found.",
                        FirebaseFirestoreException.Code.NOT_FOUND,
                    )
                )
            }

            val ownerId = shareSnap.getString("ownerId")?.trim().orEmpty()
            val requesterId = shareSnap.getString("requesterId")?.trim().orEmpty()
            val isOwner = callerUid == ownerId
            val isRequester = callerUid == requesterId
            if (!isOwner && !isRequester) {
                return Result.failure(
                    FirebaseFirestoreException(
                        "Only participants of this selected request can view shared contact details.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    )
                )
            }

            val status = ContactShareStatus.fromWireValue(shareSnap.getString("status"))
            val ownerConsent = shareSnap.getBoolean("ownerConsent") == true
            val requesterConsent = shareSnap.getBoolean("requesterConsent") == true
            if (status != ContactShareStatus.READY || !ownerConsent || !requesterConsent) {
                return Result.failure(
                    FirebaseFirestoreException(
                        "Both people must consent before contact details are shared.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                    )
                )
            }

            val otherUid = if (isOwner) requesterId else ownerId
            val sharedContactRef = db.collection(CONTACT_SHARES_COLLECTION)
                .document(requestId)
                .collection(SHARED_CONTACTS_SUBCOLLECTION)
                .document(otherUid)
            docPath = sharedContactRef.path

            val sharedSnap = sharedContactRef.get().await()
            if (!sharedSnap.exists()) {
                return Result.failure(
                    IllegalStateException("Contact details are temporarily unavailable. Please try again.")
                )
            }

            val phoneE164 = sharedSnap.getString("phoneE164")?.trim().orEmpty()
            if (phoneE164.isBlank()) {
                return Result.failure(IllegalStateException("Contact phone number is unavailable."))
            }

            val method = ContactMethod.fromWireValue(sharedSnap.getString("preferredMethod"))
            val fallbackName = if (isOwner) {
                shareSnap.getString("requesterName")
            } else {
                shareSnap.getString("ownerName")
            }
            val participantName = sharedSnap.getString("participantName")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: fallbackName?.trim()?.takeIf { it.isNotEmpty() }
                ?: "UPAHAR Neighbor"
            val participantRole = sharedSnap.getString("participantRole")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: if (isOwner) ROLE_RECIPIENT else ROLE_OWNER

            Result.success(
                AuthorizedContact(
                    phoneE164 = phoneE164,
                    preferredMethod = method,
                    participantName = participantName,
                    participantRole = participantRole,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    private companion object {
        const val CONTACT_SHARES_COLLECTION = "contactShares"
        const val SHARED_CONTACTS_SUBCOLLECTION = "sharedContacts"
        const val REQUESTS_COLLECTION = "requests"
        const val ITEMS_COLLECTION = "items"
        const val USERS_COLLECTION = "users"
        const val PRIVATE_CONTACTS_COLLECTION = "privateContacts"
        const val BLOCKS_SUBCOLLECTION = "blocks"
        const val ACTIVE_USER_STATUS = "active"
        const val ROLE_OWNER = "owner"
        const val ROLE_RECIPIENT = "recipient"
        val VALID_CONTACT_METHODS = setOf("whatsapp", "call", "sms")
    }
}
