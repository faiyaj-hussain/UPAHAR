package com.example.domain.model

import com.example.core.PhoneValidator
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class ContactShareStatus(val wireValue: String) {
    NOT_STARTED("not_started"),
    WAITING_FOR_CONSENT("waiting_for_consent"),
    READY("ready"),
    CLOSED("closed"),
    REVOKED("revoked");

    val isTerminal: Boolean
        get() = this == CLOSED || this == REVOKED

    companion object {
        fun fromWireValue(raw: String?): ContactShareStatus =
            entries.firstOrNull { it.wireValue == raw } ?: WAITING_FOR_CONSENT
    }
}

/**
 * Mutual consent state document for a selected gift request (contactShares/{requestId}).
 * Contains ZERO phone numbers or emails.
 */
data class ContactShare(
    val requestId: String,
    val itemId: String,
    val itemTitle: String,
    val itemPhotoUrl: String?,
    val ownerId: String,
    val ownerName: String,
    val requesterId: String,
    val requesterName: String,
    val ownerConsent: Boolean,
    val requesterConsent: Boolean,
    val ownerHasContact: Boolean,
    val requesterHasContact: Boolean,
    val status: ContactShareStatus,
    val readyAtEpochMillis: Long?,
    val closedAtEpochMillis: Long?,
    val createdAtEpochMillis: Long?,
    val updatedAtEpochMillis: Long?,
) {
    fun isOwner(uid: String): Boolean = uid.isNotBlank() && ownerId == uid
    fun isRequester(uid: String): Boolean = uid.isNotBlank() && requesterId == uid
    fun isParticipant(uid: String): Boolean = isOwner(uid) || isRequester(uid)

    fun callerHasConsented(uid: String): Boolean = when {
        isOwner(uid) -> ownerConsent
        isRequester(uid) -> requesterConsent
        else -> false
    }

    fun otherHasConsented(uid: String): Boolean = when {
        isOwner(uid) -> requesterConsent
        isRequester(uid) -> ownerConsent
        else -> false
    }

    fun callerHasSavedContact(uid: String): Boolean = when {
        isOwner(uid) -> ownerHasContact
        isRequester(uid) -> requesterHasContact
        else -> false
    }

    fun otherParticipantName(uid: String): String = when {
        isOwner(uid) -> requesterName.ifBlank { "Selected recipient" }
        isRequester(uid) -> ownerName.ifBlank { "Gift owner" }
        else -> ""
    }
}

/**
 * In-memory authorized contact delivered exclusively by the `getAuthorizedContact`
 * Cloud Function after server-side validation of mutual consent, active accounts,
 * reserved item status, and absence of blocks. Never persisted locally.
 */
data class AuthorizedContact(
    val phoneE164: String,
    val preferredMethod: ContactMethod,
    val participantName: String,
    val participantRole: String,
)

data class ContactConsentUpdateResult(
    val status: ContactShareStatus,
    val ownerConsent: Boolean,
    val requesterConsent: Boolean,
    val becameReady: Boolean,
)

class MissingPrivateContactException(
    message: String = "Please add a private phone number before consenting to share contact.",
) : IllegalStateException(message)

/**
 * Pure domain rules for mutual contact sharing and zero-permission external handoff URIs.
 */
object ContactExchangeRules {

    fun canTransition(from: ContactShareStatus, to: ContactShareStatus): Boolean {
        if (from == to) return true
        return when (from) {
            ContactShareStatus.NOT_STARTED -> to in setOf(
                ContactShareStatus.WAITING_FOR_CONSENT,
                ContactShareStatus.CLOSED,
                ContactShareStatus.REVOKED,
            )
            ContactShareStatus.WAITING_FOR_CONSENT -> to in setOf(
                ContactShareStatus.READY,
                ContactShareStatus.CLOSED,
                ContactShareStatus.REVOKED,
            )
            ContactShareStatus.READY -> to in setOf(
                ContactShareStatus.CLOSED,
                ContactShareStatus.REVOKED,
            )
            ContactShareStatus.CLOSED,
            ContactShareStatus.REVOKED -> false
        }
    }

    fun canGiveConsent(share: ContactShare, callerUid: String): Boolean {
        if (!share.isParticipant(callerUid)) return false
        if (share.status != ContactShareStatus.NOT_STARTED &&
            share.status != ContactShareStatus.WAITING_FOR_CONSENT
        ) {
            return false
        }
        return !share.callerHasConsented(callerUid)
    }

    /**
     * Consent withdrawal is only supported BEFORE mutual consent reaches `ready`.
     * Once both parties consent and contact is revealed, the data has left the app boundary.
     */
    fun canWithdrawConsent(share: ContactShare, callerUid: String): Boolean {
        if (!share.isParticipant(callerUid)) return false
        return share.status == ContactShareStatus.WAITING_FOR_CONSENT &&
            share.callerHasConsented(callerUid)
    }

    fun sanitizePhoneForWhatsApp(phoneE164: String): String? {
        val valid = PhoneValidator.normalizeAndValidate(phoneE164)
        return when (valid) {
            is PhoneValidator.ValidationResult.Valid -> valid.e164.removePrefix("+")
            PhoneValidator.ValidationResult.Invalid -> null
        }
    }

    fun buildDialUriString(phoneE164: String): String? {
        val valid = PhoneValidator.normalizeAndValidate(phoneE164)
        return when (valid) {
            is PhoneValidator.ValidationResult.Valid -> "tel:${valid.e164}"
            PhoneValidator.ValidationResult.Invalid -> null
        }
    }

    fun buildSmsUriString(phoneE164: String): String? {
        val valid = PhoneValidator.normalizeAndValidate(phoneE164)
        return when (valid) {
            is PhoneValidator.ValidationResult.Valid -> "smsto:${valid.e164}"
            PhoneValidator.ValidationResult.Invalid -> null
        }
    }

    fun buildWhatsAppUriString(phoneE164: String, prefilledText: String? = null): String? {
        val digits = sanitizePhoneForWhatsApp(phoneE164) ?: return null
        val base = "https://wa.me/$digits"
        val cleanText = prefilledText?.trim().orEmpty()
        return if (cleanText.isEmpty()) {
            base
        } else {
            val encoded = URLEncoder.encode(cleanText, StandardCharsets.UTF_8.name())
                .replace("+", "%20")
            "$base?text=$encoded"
        }
    }

    fun formatDisplayPhone(phoneE164: String): String {
        val trimmed = phoneE164.trim()
        return if (trimmed.startsWith("+977") && trimmed.length == 14) {
            "+977 ${trimmed.substring(4, 8)}-${trimmed.substring(8)}"
        } else {
            trimmed
        }
    }
}
