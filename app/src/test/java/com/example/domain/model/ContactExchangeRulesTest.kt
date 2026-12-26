package com.example.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactExchangeRulesTest {

    private fun sampleShare(
        status: ContactShareStatus = ContactShareStatus.WAITING_FOR_CONSENT,
        ownerConsent: Boolean = false,
        requesterConsent: Boolean = false,
    ) = ContactShare(
        requestId = "item1_req1",
        itemId = "item1",
        itemTitle = "Story books (set of 5)",
        itemPhotoUrl = null,
        ownerId = "owner1",
        ownerName = "Ananya Sharma",
        requesterId = "req1",
        requesterName = "Rohan Kulkarni",
        ownerConsent = ownerConsent,
        requesterConsent = requesterConsent,
        ownerHasContact = true,
        requesterHasContact = true,
        status = status,
        readyAtEpochMillis = null,
        closedAtEpochMillis = null,
        createdAtEpochMillis = 1_700_000_000_000L,
        updatedAtEpochMillis = 1_700_000_000_000L,
    )

    @Test
    fun contactShareStatusTransitions_areStrictlyMonotonic() {
        assertTrue(ContactExchangeRules.canTransition(ContactShareStatus.NOT_STARTED, ContactShareStatus.WAITING_FOR_CONSENT))
        assertTrue(ContactExchangeRules.canTransition(ContactShareStatus.WAITING_FOR_CONSENT, ContactShareStatus.READY))
        assertTrue(ContactExchangeRules.canTransition(ContactShareStatus.READY, ContactShareStatus.CLOSED))
        assertTrue(ContactExchangeRules.canTransition(ContactShareStatus.READY, ContactShareStatus.REVOKED))

        // No regression out of READY or terminal states
        assertFalse(ContactExchangeRules.canTransition(ContactShareStatus.READY, ContactShareStatus.WAITING_FOR_CONSENT))
        assertFalse(ContactExchangeRules.canTransition(ContactShareStatus.CLOSED, ContactShareStatus.READY))
        assertFalse(ContactExchangeRules.canTransition(ContactShareStatus.REVOKED, ContactShareStatus.WAITING_FOR_CONSENT))
    }

    @Test
    fun consentGivingAndWithdrawal_allowedOnlyBeforeReadyForParticipants() {
        val initial = sampleShare(
            status = ContactShareStatus.WAITING_FOR_CONSENT,
            ownerConsent = false,
            requesterConsent = false,
        )
        assertTrue(ContactExchangeRules.canGiveConsent(initial, "owner1"))
        assertTrue(ContactExchangeRules.canGiveConsent(initial, "req1"))
        assertFalse(ContactExchangeRules.canGiveConsent(initial, "outsider"))
        assertFalse(ContactExchangeRules.canWithdrawConsent(initial, "owner1"))

        val ownerConsented = sampleShare(
            status = ContactShareStatus.WAITING_FOR_CONSENT,
            ownerConsent = true,
            requesterConsent = false,
        )
        assertFalse(ContactExchangeRules.canGiveConsent(ownerConsented, "owner1"))
        assertTrue(ContactExchangeRules.canWithdrawConsent(ownerConsented, "owner1"))
        assertTrue(ContactExchangeRules.canGiveConsent(ownerConsented, "req1"))
        assertFalse(ContactExchangeRules.canWithdrawConsent(ownerConsented, "req1"))

        val ready = sampleShare(
            status = ContactShareStatus.READY,
            ownerConsent = true,
            requesterConsent = true,
        )
        assertFalse(ContactExchangeRules.canGiveConsent(ready, "owner1"))
        assertFalse(ContactExchangeRules.canWithdrawConsent(ready, "owner1"))
        assertFalse(ContactExchangeRules.canWithdrawConsent(ready, "req1"))

        val closed = sampleShare(
            status = ContactShareStatus.CLOSED,
            ownerConsent = true,
            requesterConsent = false,
        )
        assertFalse(ContactExchangeRules.canGiveConsent(closed, "req1"))
        assertFalse(ContactExchangeRules.canWithdrawConsent(closed, "owner1"))
    }

    @Test
    fun externalContactUriBuilders_produceValidZeroPermissionUris() {
        assertEquals("9779841000001", ContactExchangeRules.sanitizePhoneForWhatsApp("+9779841000001"))
        assertEquals("tel:+9779841000001", ContactExchangeRules.buildDialUriString("+9779841000001"))
        assertEquals("smsto:+9779841000001", ContactExchangeRules.buildSmsUriString("+9779841000001"))
        assertEquals(
            "https://wa.me/9779841000001",
            ContactExchangeRules.buildWhatsAppUriString("+9779841000001"),
        )
        assertEquals(
            "https://wa.me/9779841000001?text=Hi%20Ananya",
            ContactExchangeRules.buildWhatsAppUriString("+9779841000001", "Hi Ananya"),
        )
        assertEquals("+977 9841-000001", ContactExchangeRules.formatDisplayPhone("+9779841000001"))
    }

    @Test
    fun externalContactUriBuilders_rejectInvalidPhoneNumbers() {
        assertNull(ContactExchangeRules.sanitizePhoneForWhatsApp("not-a-phone"))
        assertNull(ContactExchangeRules.buildDialUriString("123"))
        assertNull(ContactExchangeRules.buildSmsUriString(""))
        assertNull(ContactExchangeRules.buildWhatsAppUriString("+97712"))
    }
}
