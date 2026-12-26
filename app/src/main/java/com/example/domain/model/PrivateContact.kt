package com.example.domain.model

enum class ContactMethod(val wireValue: String) {
    WHATSAPP("whatsapp"),
    CALL("call"),
    SMS("sms");

    companion object {
        fun fromWireValue(raw: String?): ContactMethod =
            entries.firstOrNull { it.wireValue == raw } ?: WHATSAPP
    }
}

/**
 * Isolated private contact settings (privateContacts/{uid}).
 * Never readable publicly; unlocked for a specific request only after mutual consent in M4.
 */
data class PrivateContact(
    val uid: String,
    val phoneE164: String,
    val preferredMethod: ContactMethod,
    val updatedAtEpochMillis: Long?,
)
