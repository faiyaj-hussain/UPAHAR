package com.example.domain.model

enum class AccountStatus(val wireValue: String) {
    ACTIVE("active"),
    SUSPENDED("suspended"),
    DELETION_PENDING("deletion_pending");

    companion object {
        fun fromWireValue(raw: String?): AccountStatus =
            entries.firstOrNull { it.wireValue == raw } ?: ACTIVE
    }
}

/**
 * Public UPAHAR user profile (users/{uid}).
 * Contains ZERO PII: no email, no phone number, no exact address.
 */
data class UserProfile(
    val uid: String,
    val displayName: String,
    val photoUrl: String?,
    val areaLabel: String,
    val givenCount: Int,
    val receivedCount: Int,
    val status: AccountStatus,
    val createdAtEpochMillis: Long?,
    val updatedAtEpochMillis: Long?,
) {
    val isActive: Boolean
        get() = status == AccountStatus.ACTIVE
}
