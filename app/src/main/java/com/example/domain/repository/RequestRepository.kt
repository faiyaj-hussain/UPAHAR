package com.example.domain.repository

import com.example.domain.model.CreateRequestDraft
import com.example.domain.model.GiftRequest
import kotlinx.coroutines.flow.Flow

interface RequestRepository {
    fun observeMyRequests(requesterId: String): Flow<List<GiftRequest>>

    fun observeOwnerRequests(ownerId: String): Flow<List<GiftRequest>>

    fun observeIncomingRequestsForItem(itemId: String, ownerId: String): Flow<List<GiftRequest>>

    fun observeUserRequestForItem(itemId: String, requesterId: String): Flow<GiftRequest?>

    suspend fun createRequest(
        draft: CreateRequestDraft,
        requesterName: String,
        requesterPhotoUrl: String?,
    ): Result<String>

    suspend fun cancelPendingRequest(requestId: String): Result<Unit>

    suspend fun selectRecipient(itemId: String, requestId: String): Result<Unit>

    suspend fun declineRequest(requestId: String): Result<Unit>

    suspend fun cancelOrReleaseReservation(itemId: String, requestId: String): Result<Unit>

    suspend fun completeHandoff(itemId: String, requestId: String): Result<Unit>
}
