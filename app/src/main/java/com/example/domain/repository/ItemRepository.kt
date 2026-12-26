package com.example.domain.repository

import com.example.domain.model.DiscoveredGiftItem
import com.example.domain.model.DiscoveryFilter
import com.example.domain.model.GiftItem
import com.example.domain.model.PhotoUploadProgress
import com.example.domain.model.SaveListingDraft
import kotlinx.coroutines.flow.Flow

interface ItemRepository {
    suspend fun fetchNearbyItems(
        filter: DiscoveryFilter,
        limit: Int = 60,
    ): Result<List<DiscoveredGiftItem>>

    fun observeItem(itemId: String): Flow<GiftItem?>

    fun observeOwnerItems(ownerId: String): Flow<List<GiftItem>>

    suspend fun createListing(
        draft: SaveListingDraft,
        ownerName: String,
        ownerPhotoUrl: String?,
        onUploadProgress: (PhotoUploadProgress) -> Unit = {},
    ): Result<String>

    suspend fun updateListing(
        itemId: String,
        draft: SaveListingDraft,
        existingPhotoUrls: List<String>,
        ownerName: String,
        ownerPhotoUrl: String?,
        onUploadProgress: (PhotoUploadProgress) -> Unit = {},
    ): Result<Unit>

    suspend fun softRemoveListing(itemId: String): Result<Unit>
}
