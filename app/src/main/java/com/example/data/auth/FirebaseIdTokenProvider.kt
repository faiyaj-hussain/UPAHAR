package com.example.data.auth

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runtime provider for Firebase Authentication ID tokens used to authenticate private
 * Supabase Storage REST requests without ever caching tokens on disk or logging credentials.
 */
interface FirebaseIdTokenProvider {
    val currentUserId: String?

    suspend fun getIdToken(forceRefresh: Boolean = false): Result<String>
}

@Singleton
class FirebaseAuthIdTokenProvider @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : FirebaseIdTokenProvider {

    override val currentUserId: String?
        get() = firebaseAuth.currentUser?.uid

    override suspend fun getIdToken(forceRefresh: Boolean): Result<String> {
        val user = firebaseAuth.currentUser
            ?: return Result.failure(IllegalStateException("User must be signed in before accessing private photos."))
        return try {
            val token = user.getIdToken(forceRefresh).await().token
            if (token.isNullOrBlank()) {
                Result.failure(IllegalStateException("Unable to obtain a valid Firebase authentication token."))
            } else {
                Result.success(token)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Firebase authentication token refresh failed.", e))
        }
    }
}
