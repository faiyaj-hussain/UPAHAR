package com.example.data.repository

import android.util.Log
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.dto.NotificationPreferencesDto
import com.example.data.preferences.NotificationPreferencesDataStore
import com.example.domain.model.NotificationPreferences
import com.example.domain.repository.NotificationRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.FirebaseMessaging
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
class NotificationRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val messaging: FirebaseMessaging,
    private val localStore: NotificationPreferencesDataStore,
) : NotificationRepository {

    override suspend fun syncCurrentDeviceToken(): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val token = messaging.token.await()
            if (token.isBlank()) return Result.success(Unit)
            writeDeviceToken(uid, token)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Unable to sync FCM device token: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    override suspend fun saveDeviceToken(fcmToken: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val trimmed = fcmToken.trim()
            if (trimmed.length < 16) return Result.success(Unit)
            writeDeviceToken(uid, trimmed)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Unable to save refreshed FCM token: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    override suspend fun clearCurrentDeviceToken(uid: String): Result<Unit> {
        if (uid.isBlank()) return Result.success(Unit)
        var docPath = "$USERS_COLLECTION/$uid/$DEVICES_SUBCOLLECTION"
        return try {
            val deviceId = localStore.getStoredDeviceId() ?: return Result.success(Unit)
            val ref = db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(DEVICES_SUBCOLLECTION)
                .document(deviceId)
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

    override fun observeNotificationPreferences(uid: String): Flow<NotificationPreferences> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(NotificationPreferences())
            return@flow
        }
        val path = "$USERS_COLLECTION/$uid/$SETTINGS_SUBCOLLECTION/$NOTIFICATIONS_DOC"
        emitAll(
            db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(SETTINGS_SUBCOLLECTION)
                .document(NOTIFICATIONS_DOC)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        NotificationPreferences()
                    } else {
                        snapshot.toObject(
                            NotificationPreferencesDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )?.toDomain() ?: NotificationPreferences()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    emit(NotificationPreferences())
                }
        )
    }

    override suspend fun updateNotificationPreferences(
        uid: String,
        newGiftRequestsEnabled: Boolean,
        contactConsentUpdatesEnabled: Boolean,
    ): Result<Unit> {
        val docPath = "$USERS_COLLECTION/$uid/$SETTINGS_SUBCOLLECTION/$NOTIFICATIONS_DOC"
        return try {
            val currentUid = auth.currentUser?.uid
            require(!currentUid.isNullOrBlank() && currentUid == uid) {
                "Signed-in account mismatch."
            }
            val payload = mapOf(
                "newGiftRequestsEnabled" to newGiftRequestsEnabled,
                "contactConsentUpdatesEnabled" to contactConsentUpdatesEnabled,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(SETTINGS_SUBCOLLECTION)
                .document(NOTIFICATIONS_DOC)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun writeDeviceToken(uid: String, fcmToken: String) {
        val deviceId = localStore.getOrCreateDeviceId()
        val ref = db.collection(USERS_COLLECTION)
            .document(uid)
            .collection(DEVICES_SUBCOLLECTION)
            .document(deviceId)

        val payload = mapOf(
            "deviceId" to deviceId,
            "fcmToken" to fcmToken,
            "platform" to "android",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        try {
            ref.set(payload).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    private companion object {
        const val TAG = "NotificationRepo"
        const val USERS_COLLECTION = "users"
        const val DEVICES_SUBCOLLECTION = "devices"
        const val SETTINGS_SUBCOLLECTION = "settings"
        const val NOTIFICATIONS_DOC = "notifications"
    }
}
