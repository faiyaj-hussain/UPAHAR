package com.example.data.dto

import androidx.annotation.Keep
import com.example.domain.model.ContactMethod
import com.example.domain.model.PrivateContact
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class PrivateContactDto(
    val uid: String = "",
    val phoneE164: String = "",
    val preferredMethod: String = ContactMethod.WHATSAPP.wireValue,
    val updatedAt: Timestamp? = null,
) {
    fun toDomain(fallbackUid: String): PrivateContact = PrivateContact(
        uid = uid.ifBlank { fallbackUid },
        phoneE164 = phoneE164,
        preferredMethod = ContactMethod.fromWireValue(preferredMethod),
        updatedAtEpochMillis = updatedAt?.toDate()?.time,
    )
}
