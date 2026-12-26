package com.example.data.dto

import com.example.domain.model.NotificationPreferences
import com.google.firebase.Timestamp

data class NotificationPreferencesDto(
    val newGiftRequestsEnabled: Boolean = true,
    val contactConsentUpdatesEnabled: Boolean = true,
    val updatedAt: Timestamp? = null,
) {
    fun toDomain(): NotificationPreferences = NotificationPreferences(
        newGiftRequestsEnabled = newGiftRequestsEnabled,
        contactConsentUpdatesEnabled = contactConsentUpdatesEnabled,
        updatedAtEpochMillis = updatedAt?.toDate()?.time,
    )
}
