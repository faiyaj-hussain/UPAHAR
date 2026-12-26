package com.example.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestRulesTest {

    @Test
    fun buildDeterministicRequestId_joinsTrimmedItemAndRequester() {
        assertEquals(
            "item_42_user_abc",
            RequestRules.buildDeterministicRequestId(" item_42 ", " user_abc "),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildDeterministicRequestId_rejectsBlankItemId() {
        RequestRules.buildDeterministicRequestId("   ", "user_abc")
    }

    @Test
    fun validateNote_enforcesPrd10To300CharBounds() {
        assertEquals(RequestNoteValidation.TOO_SHORT, RequestRules.validateNote(""))
        assertEquals(RequestNoteValidation.TOO_SHORT, RequestRules.validateNote("   123456789   "))
        assertEquals(RequestNoteValidation.VALID, RequestRules.validateNote("1234567890"))
        assertEquals(RequestNoteValidation.VALID, RequestRules.validateNote("a".repeat(300)))
        assertEquals(RequestNoteValidation.TOO_LONG, RequestRules.validateNote("a".repeat(301)))
    }

    @Test
    fun canTransitionRequest_enforcesPrdStateMachineInvariants() {
        // Pending transitions
        assertTrue(RequestRules.canTransitionRequest(RequestStatus.PENDING, RequestStatus.SELECTED))
        assertTrue(RequestRules.canTransitionRequest(RequestStatus.PENDING, RequestStatus.DECLINED))
        assertTrue(RequestRules.canTransitionRequest(RequestStatus.PENDING, RequestStatus.CANCELLED))
        assertFalse(RequestRules.canTransitionRequest(RequestStatus.PENDING, RequestStatus.COMPLETED))
        assertFalse(RequestRules.canTransitionRequest(RequestStatus.PENDING, RequestStatus.EXPIRED))

        // Selected transitions — notably NEVER back to PENDING
        assertTrue(RequestRules.canTransitionRequest(RequestStatus.SELECTED, RequestStatus.COMPLETED))
        assertTrue(RequestRules.canTransitionRequest(RequestStatus.SELECTED, RequestStatus.CANCELLED))
        assertTrue(RequestRules.canTransitionRequest(RequestStatus.SELECTED, RequestStatus.EXPIRED))
        assertFalse(RequestRules.canTransitionRequest(RequestStatus.SELECTED, RequestStatus.PENDING))
        assertFalse(RequestRules.canTransitionRequest(RequestStatus.SELECTED, RequestStatus.DECLINED))

        // Terminal states never transition
        val terminals = listOf(
            RequestStatus.DECLINED,
            RequestStatus.CANCELLED,
            RequestStatus.COMPLETED,
            RequestStatus.EXPIRED,
        )
        for (terminal in terminals) {
            for (target in RequestStatus.entries) {
                assertFalse("$terminal should never transition to $target", RequestRules.canTransitionRequest(terminal, target))
            }
        }
    }

    @Test
    fun canTransitionItem_enforcesTerminalGivenAndRemoved() {
        assertTrue(RequestRules.canTransitionItem(ItemStatus.AVAILABLE, ItemStatus.RESERVED))
        assertTrue(RequestRules.canTransitionItem(ItemStatus.AVAILABLE, ItemStatus.REMOVED))
        assertFalse(RequestRules.canTransitionItem(ItemStatus.AVAILABLE, ItemStatus.GIVEN))

        assertTrue(RequestRules.canTransitionItem(ItemStatus.RESERVED, ItemStatus.GIVEN))
        assertTrue(RequestRules.canTransitionItem(ItemStatus.RESERVED, ItemStatus.AVAILABLE))
        assertTrue(RequestRules.canTransitionItem(ItemStatus.RESERVED, ItemStatus.REMOVED))

        for (target in ItemStatus.entries) {
            assertFalse(RequestRules.canTransitionItem(ItemStatus.GIVEN, target))
            assertFalse(RequestRules.canTransitionItem(ItemStatus.REMOVED, target))
        }
    }

    @Test
    fun formatReservationRemaining_formatsDaysHoursMinutesAndNullWhenExpired() {
        val now = 1_700_000_000_000L
        assertNull(RequestRules.formatReservationRemaining(now, now))
        assertNull(RequestRules.formatReservationRemaining(now - 5_000L, now))
        assertEquals("45m left", RequestRules.formatReservationRemaining(now + 45 * 60_000L, now))
        assertEquals("2h 30m left", RequestRules.formatReservationRemaining(now + 150 * 60_000L, now))
        assertEquals("3d left", RequestRules.formatReservationRemaining(now + 72 * 3_600_000L, now))
        assertEquals("2d 5h left", RequestRules.formatReservationRemaining(now + 53 * 3_600_000L, now))
    }

    @Test
    fun giftRequest_cancellableHelper_matchesPendingAndSelectedOnly() {
        fun sample(status: RequestStatus) = GiftRequest(
            id = "i_u",
            itemId = "i",
            itemTitle = "Study lamp",
            ownerId = "owner",
            requesterId = "u",
            requesterName = "Rohan",
            message = "Can pick up tomorrow evening.",
            status = status,
        )
        assertTrue(sample(RequestStatus.PENDING).isCancellableByRequester)
        assertTrue(sample(RequestStatus.SELECTED).isCancellableByRequester)
        assertFalse(sample(RequestStatus.DECLINED).isCancellableByRequester)
        assertFalse(sample(RequestStatus.CANCELLED).isCancellableByRequester)
        assertFalse(sample(RequestStatus.COMPLETED).isCancellableByRequester)
        assertFalse(sample(RequestStatus.EXPIRED).isCancellableByRequester)
    }
}
