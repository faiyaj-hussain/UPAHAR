package com.example.domain.model

import com.example.core.AppConfig

/**
 * Six PRD F5/§7.2 request lifecycle states.
 */
enum class RequestStatus(val wireValue: String) {
    PENDING("pending"),
    SELECTED("selected"),
    DECLINED("declined"),
    CANCELLED("cancelled"),
    COMPLETED("completed"),
    EXPIRED("expired");

    val isTerminal: Boolean
        get() = this == DECLINED || this == CANCELLED || this == COMPLETED || this == EXPIRED

    companion object {
        fun fromWire(value: String?): RequestStatus =
            entries.firstOrNull { it.wireValue == value } ?: PENDING
    }
}

data class GiftRequest(
    val id: String,
    val itemId: String,
    val itemTitle: String,
    val itemPhotoUrl: String? = null,
    val ownerId: String,
    val requesterId: String,
    val requesterName: String,
    val requesterPhotoUrl: String? = null,
    val message: String,
    val status: RequestStatus,
    val createdAtEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long? = null,
) {
    val canRequesterCancelDirectly: Boolean
        get() = status == RequestStatus.PENDING

    val canCancelOrReleaseReservation: Boolean
        get() = status == RequestStatus.SELECTED

    val isCancellableByRequester: Boolean
        get() = canRequesterCancelDirectly || canCancelOrReleaseReservation
}

data class CreateRequestDraft(
    val itemId: String,
    val itemTitle: String,
    val itemPhotoUrl: String?,
    val ownerId: String,
    val message: String,
)

enum class RequestNoteValidation {
    VALID,
    TOO_SHORT,
    TOO_LONG,
}

/**
 * Pure Kotlin business invariants and state-machine helpers for UPAHAR M3.
 */
object RequestRules {
    fun buildDeterministicRequestId(itemId: String, requesterId: String): String {
        require(itemId.isNotBlank() && requesterId.isNotBlank()) {
            "itemId and requesterId must be non-blank."
        }
        return "${itemId.trim()}_${requesterId.trim()}"
    }

    fun validateNote(rawNote: String): RequestNoteValidation {
        val trimmed = rawNote.trim()
        return when {
            trimmed.length < AppConfig.REQUEST_NOTE_MIN_LENGTH -> RequestNoteValidation.TOO_SHORT
            trimmed.length > AppConfig.REQUEST_NOTE_MAX_LENGTH -> RequestNoteValidation.TOO_LONG
            else -> RequestNoteValidation.VALID
        }
    }

    /**
     * PRD §7.2 Request State Machine invariants.
     * Notably: selected NEVER transitions back to pending; terminal states never transition.
     */
    fun canTransitionRequest(from: RequestStatus, to: RequestStatus): Boolean = when (from) {
        RequestStatus.PENDING -> to == RequestStatus.SELECTED ||
            to == RequestStatus.DECLINED ||
            to == RequestStatus.CANCELLED
        RequestStatus.SELECTED -> to == RequestStatus.COMPLETED ||
            to == RequestStatus.CANCELLED ||
            to == RequestStatus.EXPIRED
        RequestStatus.DECLINED,
        RequestStatus.CANCELLED,
        RequestStatus.COMPLETED,
        RequestStatus.EXPIRED,
        -> false
    }

    /**
     * PRD §7.1 Item State Machine invariants.
     * Notably: given and removed are terminal.
     */
    fun canTransitionItem(from: ItemStatus, to: ItemStatus): Boolean = when (from) {
        ItemStatus.AVAILABLE -> to == ItemStatus.RESERVED || to == ItemStatus.REMOVED
        ItemStatus.RESERVED -> to == ItemStatus.GIVEN ||
            to == ItemStatus.AVAILABLE ||
            to == ItemStatus.REMOVED
        ItemStatus.GIVEN,
        ItemStatus.REMOVED,
        -> false
    }

    /**
     * Formats remaining reservation time into a concise human-readable label.
     * Returns null when already expired (<= 0 ms remaining).
     */
    fun formatReservationRemaining(expiresAtEpochMillis: Long, nowEpochMillis: Long): String? {
        val remainingMillis = expiresAtEpochMillis - nowEpochMillis
        if (remainingMillis <= 0L) return null
        val totalMinutes = (remainingMillis / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours >= 24L -> {
                val days = hours / 24L
                val remHours = hours % 24L
                if (remHours > 0L) "${days}d ${remHours}h left" else "${days}d left"
            }
            hours >= 1L -> {
                if (minutes > 0L) "${hours}h ${minutes}m left" else "${hours}h left"
            }
            else -> "${minutes}m left"
        }
    }
}
