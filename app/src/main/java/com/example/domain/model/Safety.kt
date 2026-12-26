package com.example.domain.model

enum class ReportTargetType(val wireValue: String) {
    ITEM("item"),
    USER("user");
}

enum class ReportReason(val wireValue: String) {
    MONEY_OR_SELLING("money_or_selling"),
    PROHIBITED_ITEM("prohibited_item"),
    HARASSMENT_OR_SAFETY("harassment_or_safety"),
    SPAM_OR_FAKE("spam_or_fake"),
    NO_SHOW_OR_MISLEADING("no_show_or_misleading"),
    OTHER("other");

    companion object {
        fun fromWireValue(raw: String?): ReportReason =
            entries.firstOrNull { it.wireValue == raw } ?: OTHER
    }
}

data class ReportDraft(
    val targetType: ReportTargetType,
    val targetId: String,
    val targetOwnerId: String? = null,
    val targetTitle: String? = null,
    val reason: ReportReason,
    val details: String = "",
)

data class BlockedUser(
    val blockedUid: String,
    val blockedDisplayName: String,
    val createdAtEpochMillis: Long?,
)

/**
 * Pure domain validation rules for reporting, user blocking, and account deletion confirmation.
 */
object SafetyRules {
    const val REPORT_DETAILS_MAX_LENGTH = 500
    const val DELETE_CONFIRMATION_PHRASE = "DELETE"

    fun canReportTarget(
        reporterUid: String,
        targetType: ReportTargetType,
        targetId: String,
    ): Boolean {
        if (reporterUid.isBlank() || targetId.isBlank()) return false
        if (targetType == ReportTargetType.USER && targetId == reporterUid) return false
        return true
    }

    fun canBlockUser(callerUid: String, targetUid: String): Boolean =
        callerUid.isNotBlank() && targetUid.isNotBlank() && callerUid != targetUid

    fun isReportDetailsValid(details: String): Boolean =
        details.trim().length <= REPORT_DETAILS_MAX_LENGTH

    fun isDeleteConfirmationValid(input: String): Boolean =
        input.trim().equals(DELETE_CONFIRMATION_PHRASE, ignoreCase = false)
}
