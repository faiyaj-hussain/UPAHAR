package com.example.domain.repository

import com.example.domain.model.AuthorizedContact
import com.example.domain.model.ContactConsentUpdateResult
import com.example.domain.model.ContactShare
import kotlinx.coroutines.flow.Flow

interface ContactExchangeRepository {
    fun observeContactShare(requestId: String): Flow<ContactShare?>
    suspend fun updateContactConsent(requestId: String, consent: Boolean): Result<ContactConsentUpdateResult>
    suspend fun getAuthorizedContact(requestId: String): Result<AuthorizedContact>
}
