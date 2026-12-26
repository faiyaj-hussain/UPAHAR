package com.example.domain.repository

import com.example.domain.model.BlockedUser
import com.example.domain.model.ReportDraft
import kotlinx.coroutines.flow.Flow

interface SafetyRepository {
    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>>
    fun observeBlockedUserIds(uid: String): Flow<Set<String>>
    suspend fun submitReport(draft: ReportDraft): Result<String>
    suspend fun blockUser(targetUid: String, targetDisplayName: String? = null): Result<Unit>
    suspend fun unblockUser(targetUid: String): Result<Unit>
    suspend fun deleteMyAccount(confirmationText: String): Result<Unit>
}
