package com.example.data.repository

import com.example.core.AppConfig
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.dto.PrivateContactDto
import com.example.data.dto.UserProfileDto
import com.example.domain.model.AccountStatus
import com.example.domain.model.ContactMethod
import com.example.domain.model.PrivateContact
import com.example.domain.model.UserProfile
import com.example.domain.repository.ProfileRepository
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
class ProfileRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) : ProfileRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override suspend fun ensureUserProfileExists(
        uid: String,
        defaultDisplayName: String,
        defaultPhotoUrl: String?,
    ): Result<UserProfile> {
        val docPath = "$USERS_COLLECTION/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Refusing to initialize profile for another user." }

            val docRef = db.collection(USERS_COLLECTION).document(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val dto = snapshot.toObject(
                    UserProfileDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: UserProfileDto(uid = uid)
                return Result.success(dto.toDomain(uid))
            }

            val sanitizedName = sanitizeDisplayName(defaultDisplayName)
            val sanitizedPhoto = defaultPhotoUrl?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 }

            val createPayload = mutableMapOf<String, Any>(
                "uid" to uid,
                "displayName" to sanitizedName,
                "areaLabel" to "",
                "givenCount" to 0,
                "receivedCount" to 0,
                "status" to AccountStatus.ACTIVE.wireValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (sanitizedPhoto != null) {
                createPayload["photoUrl"] = sanitizedPhoto
            }

            docRef.set(createPayload).await()
            val createdSnapshot = docRef.get().await()
            val createdDto = createdSnapshot.toObject(
                UserProfileDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: UserProfileDto(uid = uid, displayName = sanitizedName, photoUrl = sanitizedPhoto)
            Result.success(createdDto.toDomain(uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override fun observePublicProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank() || auth.currentUser == null) {
            emit(null)
            return@flow
        }
        val path = "$USERS_COLLECTION/$uid"
        emitAll(
            db.collection(USERS_COLLECTION).document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            UserProfileDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )?.toDomain(uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun updatePublicProfile(
        uid: String,
        displayName: String,
        areaLabel: String,
    ): Result<Unit> {
        val path = "$USERS_COLLECTION/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Refusing cross-user profile update." }

            val trimmedName = displayName.trim()
            val trimmedArea = areaLabel.trim()
            require(trimmedName.length in AppConfig.DISPLAY_NAME_MIN_LENGTH..AppConfig.DISPLAY_NAME_MAX_LENGTH) {
                "Display name must be between ${AppConfig.DISPLAY_NAME_MIN_LENGTH} and ${AppConfig.DISPLAY_NAME_MAX_LENGTH} characters."
            }
            require(trimmedArea.length <= AppConfig.AREA_LABEL_MAX_LENGTH) {
                "Area label must be at most ${AppConfig.AREA_LABEL_MAX_LENGTH} characters."
            }

            // Partial update strictly preserving immutable fields (uid, createdAt, givenCount, receivedCount, status)
            db.collection(USERS_COLLECTION).document(uid)
                .update(
                    mapOf(
                        "displayName" to trimmedName,
                        "areaLabel" to trimmedArea,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observePrivateContact(uid: String): Flow<PrivateContact?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "$PRIVATE_CONTACTS_COLLECTION/$uid"
        emitAll(
            db.collection(PRIVATE_CONTACTS_COLLECTION).document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            PrivateContactDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )?.toDomain(uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun savePrivateContact(
        uid: String,
        phoneE164: String,
        preferredMethod: ContactMethod,
    ): Result<Unit> {
        val path = "$PRIVATE_CONTACTS_COLLECTION/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Refusing cross-user private contact write." }

            val docRef = db.collection(PRIVATE_CONTACTS_COLLECTION).document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "phoneE164" to phoneE164,
                        "preferredMethod" to preferredMethod.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "uid" to uid,
                        "phoneE164" to phoneE164,
                        "preferredMethod" to preferredMethod.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun removePrivateContact(uid: String): Result<Unit> {
        val path = "$PRIVATE_CONTACTS_COLLECTION/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Refusing cross-user private contact removal." }
            db.collection(PRIVATE_CONTACTS_COLLECTION).document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeDisplayName(raw: String): String {
        val trimmed = raw.trim().take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
        return if (trimmed.length >= AppConfig.DISPLAY_NAME_MIN_LENGTH) trimmed else DEFAULT_DISPLAY_NAME
    }

    private companion object {
        const val USERS_COLLECTION = "users"
        const val PRIVATE_CONTACTS_COLLECTION = "privateContacts"
        const val DEFAULT_DISPLAY_NAME = "UPAHAR Neighbor"
    }
}
