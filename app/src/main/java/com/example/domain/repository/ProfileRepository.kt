package com.example.domain.repository

import com.example.domain.model.ContactMethod
import com.example.domain.model.PrivateContact
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    suspend fun ensureUserProfileExists(
        uid: String,
        defaultDisplayName: String,
        defaultPhotoUrl: String?,
    ): Result<UserProfile>

    fun observePublicProfile(uid: String): Flow<UserProfile?>

    suspend fun updatePublicProfile(
        uid: String,
        displayName: String,
        areaLabel: String,
    ): Result<Unit>

    fun observePrivateContact(uid: String): Flow<PrivateContact?>

    suspend fun savePrivateContact(
        uid: String,
        phoneE164: String,
        preferredMethod: ContactMethod,
    ): Result<Unit>

    suspend fun removePrivateContact(uid: String): Result<Unit>
}
