package com.example.domain.repository

import kotlinx.coroutines.flow.Flow

data class AuthUser(
    val uid: String,
    val displayName: String?,
    val photoUrl: String?,
)

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data class Authenticated(val user: AuthUser) : AuthSessionState
}

interface AuthRepository {
    val authState: Flow<AuthSessionState>
    val currentUser: AuthUser?
    suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser>
    suspend fun signOut()
}
