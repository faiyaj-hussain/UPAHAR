package com.example.data.dto

import androidx.annotation.Keep
import com.example.domain.model.AccountStatus
import com.example.domain.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserProfileDto(
    val uid: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val areaLabel: String = "",
    val givenCount: Long = 0L,
    val receivedCount: Long = 0L,
    val status: String = AccountStatus.ACTIVE.wireValue,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toDomain(fallbackUid: String): UserProfile = UserProfile(
        uid = uid.ifBlank { fallbackUid },
        displayName = displayName,
        photoUrl = photoUrl?.takeIf { it.isNotBlank() },
        areaLabel = areaLabel,
        givenCount = givenCount.toInt().coerceAtLeast(0),
        receivedCount = receivedCount.toInt().coerceAtLeast(0),
        status = AccountStatus.fromWireValue(status),
        createdAtEpochMillis = createdAt?.toDate()?.time,
        updatedAtEpochMillis = updatedAt?.toDate()?.time,
    )
}
