package com.example.data.dto

import androidx.annotation.Keep
import com.example.domain.model.GiftCategory
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class CategoryDto(
    @DocumentId val id: String = "",
    val name: String = "",
    val iconKey: String = "other",
    val sortOrder: Long = 99L,
    val active: Boolean = true,
) {
    fun toDomain(): GiftCategory = GiftCategory(
        id = id,
        name = name.ifBlank { "Other" },
        iconKey = iconKey.ifBlank { "other" },
        sortOrder = sortOrder.toInt(),
        active = active,
    )
}
