package com.example.data.dto

import com.example.domain.model.BlockedUser
import com.google.firebase.Timestamp

data class BlockedUserDto(
    val blockedUid: String? = null,
    val blockedDisplayName: String? = null,
    val createdAt: Timestamp? = null,
) {
    fun toDomain(documentId: String): BlockedUser = BlockedUser(
        blockedUid = blockedUid?.takeIf { it.isNotBlank() } ?: documentId,
        blockedDisplayName = blockedDisplayName?.trim().orEmpty().ifBlank { "Blocked neighbor" },
        createdAtEpochMillis = createdAt?.toDate()?.time,
    )
}
