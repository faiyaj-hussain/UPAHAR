package com.example.data.dto

import androidx.annotation.Keep
import com.example.domain.model.ContactShare
import com.example.domain.model.ContactShareStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class ContactShareDto(
    val requestId: String? = null,
    val itemId: String? = null,
    val itemTitle: String? = null,
    val itemPhotoUrl: String? = null,
    val ownerId: String? = null,
    val ownerName: String? = null,
    val requesterId: String? = null,
    val requesterName: String? = null,
    val ownerConsent: Boolean = false,
    val requesterConsent: Boolean = false,
    val ownerHasContact: Boolean = false,
    val requesterHasContact: Boolean = false,
    val status: String? = null,
    val readyAt: Timestamp? = null,
    val closedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toDomain(documentId: String): ContactShare = ContactShare(
        requestId = requestId?.takeIf { it.isNotBlank() } ?: documentId,
        itemId = itemId.orEmpty(),
        itemTitle = itemTitle.orEmpty(),
        itemPhotoUrl = itemPhotoUrl?.takeIf { it.isNotBlank() },
        ownerId = ownerId.orEmpty(),
        ownerName = ownerName.orEmpty(),
        requesterId = requesterId.orEmpty(),
        requesterName = requesterName.orEmpty(),
        ownerConsent = ownerConsent,
        requesterConsent = requesterConsent,
        ownerHasContact = ownerHasContact,
        requesterHasContact = requesterHasContact,
        status = ContactShareStatus.fromWireValue(status),
        readyAtEpochMillis = readyAt?.toDate()?.time,
        closedAtEpochMillis = closedAt?.toDate()?.time,
        createdAtEpochMillis = createdAt?.toDate()?.time,
        updatedAtEpochMillis = updatedAt?.toDate()?.time,
    )
}
