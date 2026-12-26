package com.example.domain.repository

import com.example.domain.model.NotificationPreferences
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    suspend fun syncCurrentDeviceToken(): Result<Unit>
    suspend fun saveDeviceToken(fcmToken: String): Result<Unit>
    suspend fun clearCurrentDeviceToken(uid: String): Result<Unit>
    fun observeNotificationPreferences(uid: String): Flow<NotificationPreferences>
    suspend fun updateNotificationPreferences(
        uid: String,
        newGiftRequestsEnabled: Boolean,
        contactConsentUpdatesEnabled: Boolean,
    ): Result<Unit>
}
