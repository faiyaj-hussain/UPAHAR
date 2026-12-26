package com.example.data.repository

import android.util.Log
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.dto.ContactShareDto
import com.example.domain.model.AuthorizedContact
import com.example.domain.model.ContactConsentUpdateResult
import com.example.domain.model.ContactMethod
import com.example.domain.model.ContactShare
import com.example.domain.model.ContactShareStatus
import com.example.domain.model.MissingPrivateContactException
import com.example.domain.repository.ContactExchangeRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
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
class ContactExchangeRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val functions: FirebaseFunctions,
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

    override suspend fun updateContactConsent(
        requestId: String,
        consent: Boolean,
    ): Result<ContactConsentUpdateResult> {
        return try {
            requireUserId()
            require(requestId.isNotBlank()) { "Request ID is required." }

            val callableResult = functions
                .getHttpsCallable(FN_UPDATE_CONTACT_CONSENT)
                .call(
                    mapOf(
                        "requestId" to requestId,
                        "consent" to consent,
                    )
                )
                .await()

            val data = callableResult.getData() as? Map<*, *>
            val status = ContactShareStatus.fromWireValue(data?.get("status") as? String)
            val ownerConsent = data?.get("ownerConsent") as? Boolean ?: false
            val requesterConsent = data?.get("requesterConsent") as? Boolean ?: false
            val becameReady = data?.get("becameReady") as? Boolean ?: false

            Result.success(
                ContactConsentUpdateResult(
                    status = status,
                    ownerConsent = ownerConsent,
                    requesterConsent = requesterConsent,
                    becameReady = becameReady,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if (msg.contains("PRIVATE_CONTACT_REQUIRED")) {
                Result.failure(MissingPrivateContactException())
            } else {
                Log.e(TAG, "Cloud Function '$FN_UPDATE_CONTACT_CONSENT' failed: ${e.javaClass.simpleName}")
                Result.failure(e)
            }
        }
    }

    override suspend fun getAuthorizedContact(requestId: String): Result<AuthorizedContact> {
        return try {
            requireUserId()
            require(requestId.isNotBlank()) { "Request ID is required." }

            val callableResult = functions
                .getHttpsCallable(FN_GET_AUTHORIZED_CONTACT)
                .call(mapOf("requestId" to requestId))
                .await()

            val data = callableResult.getData() as? Map<*, *>
                ?: return Result.failure(IllegalStateException("Authorized contact payload was empty."))

            val phoneE164 = (data["phoneE164"] as? String)?.trim().orEmpty()
            if (phoneE164.isBlank()) {
                return Result.failure(IllegalStateException("Contact phone number is unavailable."))
            }

            val method = ContactMethod.fromWireValue(data["preferredMethod"] as? String)
            val participantName = (data["participantName"] as? String)?.trim().orEmpty()
                .ifBlank { "UPAHAR Neighbor" }
            val participantRole = (data["participantRole"] as? String)?.trim().orEmpty()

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
            Log.e(TAG, "Cloud Function '$FN_GET_AUTHORIZED_CONTACT' failed: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "ContactExchangeRepo"
        const val CONTACT_SHARES_COLLECTION = "contactShares"
        const val FN_UPDATE_CONTACT_CONSENT = "updateContactConsent"
        const val FN_GET_AUTHORIZED_CONTACT = "getAuthorizedContact"
    }
}
