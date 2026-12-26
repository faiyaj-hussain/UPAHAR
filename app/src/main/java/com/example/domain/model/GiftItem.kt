package com.example.domain.model

/**
 * Five-tier item condition confirmed by product owner (PRD F3).
 */
enum class ItemCondition(val wireValue: String) {
    NEW("new"),
    LIKE_NEW("like_new"),
    GOOD("good"),
    FAIR("fair"),
    NEEDS_REPAIR("needs_repair");

    companion object {
        fun fromWireValue(raw: String?): ItemCondition {
            return entries.firstOrNull { it.wireValue == raw } ?: GOOD
        }
    }
}

enum class ItemStatus(val wireValue: String) {
    AVAILABLE("available"),
    RESERVED("reserved"),
    GIVEN("given"),
    REMOVED("removed");

    companion object {
        fun fromWireValue(raw: String?): ItemStatus {
            return entries.firstOrNull { it.wireValue == raw } ?: AVAILABLE
        }
    }
}

data class GiftItem(
    val id: String,
    val ownerId: String,
    val ownerName: String,
    val ownerPhotoUrl: String?,
    val title: String,
    val titleLower: String,
    val searchTokens: List<String>,
    val description: String,
    val categoryId: String,
    val condition: ItemCondition,
    val areaLabel: String,
    val latitudeApprox: Double,
    val longitudeApprox: Double,
    val geohash: String,
    val photoUrls: List<String>,
    val status: ItemStatus,
    val selectedRequestId: String?,
    val selectedRecipientId: String?,
    val reservationExpiresAtEpochMillis: Long?,
    val requestCount: Int,
    val createdAtEpochMillis: Long?,
    val updatedAtEpochMillis: Long?,
) {
    val primaryPhotoUrl: String?
        get() = photoUrls.firstOrNull()

    val isEditableByOwner: Boolean
        get() = status == ItemStatus.AVAILABLE || status == ItemStatus.RESERVED
}

enum class DiscoverySortOrder {
    NEAREST,
    MOST_RECENT,
}

data class DiscoveryFilter(
    val centerLat: Double? = null,
    val centerLng: Double? = null,
    val areaLabel: String = "",
    val radiusKm: Int? = 5,
    val categoryId: String? = null,
    val condition: ItemCondition? = null,
    val query: String = "",
    val sortOrder: DiscoverySortOrder = DiscoverySortOrder.NEAREST,
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            categoryId,
            condition,
            query.trim().takeIf { it.isNotEmpty() },
        ).size
}

data class DiscoveredGiftItem(
    val item: GiftItem,
    val distanceKm: Double?,
)

sealed interface ListingPhotoInput {
    data class ExistingUrl(val url: String) : ListingPhotoInput
    data class LocalUri(val uriString: String) : ListingPhotoInput
}

data class SaveListingDraft(
    val title: String,
    val description: String,
    val categoryId: String,
    val condition: ItemCondition,
    val areaLabel: String,
    val latitudeApprox: Double,
    val longitudeApprox: Double,
    val photos: List<ListingPhotoInput>,
)

data class PhotoUploadProgress(
    val currentIndex: Int,
    val totalCount: Int,
    val currentFileFraction: Float,
)
