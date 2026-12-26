package com.example.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyRulesTest {

    @Test
    fun canReportTarget_allowsValidItemAndOtherUser_blocksSelfUserReport() {
        assertTrue(SafetyRules.canReportTarget("uid_a", ReportTargetType.ITEM, "item_123"))
        assertTrue(SafetyRules.canReportTarget("uid_a", ReportTargetType.USER, "uid_b"))

        assertFalse(SafetyRules.canReportTarget("uid_a", ReportTargetType.USER, "uid_a"))
        assertFalse(SafetyRules.canReportTarget("", ReportTargetType.ITEM, "item_123"))
        assertFalse(SafetyRules.canReportTarget("uid_a", ReportTargetType.ITEM, "   "))
    }

    @Test
    fun canBlockUser_preventsSelfBlockAndBlankUids() {
        assertTrue(SafetyRules.canBlockUser("uid_a", "uid_b"))
        assertFalse(SafetyRules.canBlockUser("uid_a", "uid_a"))
        assertFalse(SafetyRules.canBlockUser("uid_a", ""))
        assertFalse(SafetyRules.canBlockUser("  ", "uid_b"))
    }

    @Test
    fun isReportDetailsValid_enforces500CharMaxAfterTrim() {
        assertTrue(SafetyRules.isReportDetailsValid(""))
        assertTrue(SafetyRules.isReportDetailsValid("a".repeat(SafetyRules.REPORT_DETAILS_MAX_LENGTH)))
        assertTrue(SafetyRules.isReportDetailsValid("  " + "a".repeat(SafetyRules.REPORT_DETAILS_MAX_LENGTH) + "  "))
        assertFalse(SafetyRules.isReportDetailsValid("a".repeat(SafetyRules.REPORT_DETAILS_MAX_LENGTH + 1)))
    }

    @Test
    fun isDeleteConfirmationValid_requiresExactUppercaseDelete() {
        assertTrue(SafetyRules.isDeleteConfirmationValid("DELETE"))
        assertTrue(SafetyRules.isDeleteConfirmationValid("  DELETE  "))
        assertFalse(SafetyRules.isDeleteConfirmationValid("delete"))
        assertFalse(SafetyRules.isDeleteConfirmationValid("Delete"))
        assertFalse(SafetyRules.isDeleteConfirmationValid("DEL"))
        assertFalse(SafetyRules.isDeleteConfirmationValid(""))
    }

    @Test
    fun reportReason_fromWireValue_mapsKnownAndFallsBackToOther() {
        assertEquals(ReportReason.MONEY_OR_SELLING, ReportReason.fromWireValue("money_or_selling"))
        assertEquals(ReportReason.PROHIBITED_ITEM, ReportReason.fromWireValue("prohibited_item"))
        assertEquals(ReportReason.HARASSMENT_OR_SAFETY, ReportReason.fromWireValue("harassment_or_safety"))
        assertEquals(ReportReason.SPAM_OR_FAKE, ReportReason.fromWireValue("spam_or_fake"))
        assertEquals(ReportReason.NO_SHOW_OR_MISLEADING, ReportReason.fromWireValue("no_show_or_misleading"))
        assertEquals(ReportReason.OTHER, ReportReason.fromWireValue("other"))
        assertEquals(ReportReason.OTHER, ReportReason.fromWireValue("unknown_reason"))
        assertEquals(ReportReason.OTHER, ReportReason.fromWireValue(null))
    }
}
