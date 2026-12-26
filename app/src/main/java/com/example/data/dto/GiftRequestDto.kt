package com.example.data.dto

import androidx.annotation.Keep
import com.example.domain.model.GiftRequest
import com.example.domain.model.RequestStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class GiftRequestDto(
    @DocumentId val id: String = "",
    val itemId: String = "",
    val itemTitle: String = "",
    val itemPhotoUrl: String? = null,
    val ownerId: String = "",
    val requesterId: String = "",
    val requesterName: String = "",
    val requesterPhotoUrl: String? = null,
    val message: String = "",
    val status: String = RequestStatus.PENDING.wireValue,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(documentId: String = id): GiftRequest = GiftRequest(
        id = documentId.ifBlank { id },
        itemId = itemId,
        itemTitle = itemTitle,
        itemPhotoUrl = itemPhotoUrl?.takeIf { it.isNotBlank() },
        ownerId = ownerId,
        requesterId = requesterId,
        requesterName = requesterName.ifBlank { "UPAHAR Neighbor" },
        requesterPhotoUrl = requesterPhotoUrl?.takeIf { it.isNotBlank() },
        message = message,
        status = RequestStatus.fromWire(status),
        createdAtEpochMillis = createdAt?.toDate()?.time,
        updatedAtEpochMillis = updatedAt?.toDate()?.time,
    )
}
