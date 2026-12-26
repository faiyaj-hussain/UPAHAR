package com.example.data.dto

import androidx.annotation.Keep
import com.example.domain.model.GiftItem
import com.example.domain.model.ItemCondition
import com.example.domain.model.ItemStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class GiftItemDto(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerPhotoUrl: String? = null,
    val title: String = "",
    val titleLower: String = "",
    val searchTokens: List<String> = emptyList(),
    val description: String = "",
    val categoryId: String = "other",
    val condition: String = ItemCondition.GOOD.wireValue,
    val areaLabel: String = "",
    val latitudeApprox: Double = 0.0,
    val longitudeApprox: Double = 0.0,
    val geohash: String = "",
    val photoUrls: List<String> = emptyList(),
    val status: String = ItemStatus.AVAILABLE.wireValue,
    val selectedRequestId: String? = null,
    val selectedRecipientId: String? = null,
    val reservationExpiresAt: Timestamp? = null,
    val requestCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(fallbackId: String = id): GiftItem = GiftItem(
        id = id.ifBlank { fallbackId },
        ownerId = ownerId,
        ownerName = ownerName.ifBlank { "UPAHAR Neighbor" },
        ownerPhotoUrl = ownerPhotoUrl?.takeIf { it.isNotBlank() },
        title = title,
        titleLower = titleLower,
        searchTokens = searchTokens,
        description = description,
        categoryId = categoryId.ifBlank { "other" },
        condition = ItemCondition.fromWireValue(condition),
        areaLabel = areaLabel,
        latitudeApprox = latitudeApprox,
        longitudeApprox = longitudeApprox,
        geohash = geohash,
        photoUrls = photoUrls.filter { it.isNotBlank() },
        status = ItemStatus.fromWireValue(status),
        selectedRequestId = selectedRequestId?.takeIf { it.isNotBlank() },
        selectedRecipientId = selectedRecipientId?.takeIf { it.isNotBlank() },
        reservationExpiresAtEpochMillis = reservationExpiresAt?.toDate()?.time,
        requestCount = requestCount.toInt().coerceAtLeast(0),
        createdAtEpochMillis = createdAt?.toDate()?.time,
        updatedAtEpochMillis = updatedAt?.toDate()?.time,
    )
}
