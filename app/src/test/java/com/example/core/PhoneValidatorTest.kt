package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneValidatorTest {

    @Test
    fun `normalizes Nepal 10-digit mobile numbers to E164`() {
        val result = PhoneValidator.normalizeAndValidate("9841-234 567")
        assertEquals(PhoneValidator.ValidationResult.Valid("+9779841234567"), result)
    }

    @Test
    fun `normalizes Nepal mobile number with leading zero`() {
        val result = PhoneValidator.normalizeAndValidate("09741234567")
        assertEquals(PhoneValidator.ValidationResult.Valid("+9779741234567"), result)
    }

    @Test
    fun `accepts formatted Nepal +977 mobile and landline numbers`() {
        assertEquals(
            PhoneValidator.ValidationResult.Valid("+9779801234567"),
            PhoneValidator.normalizeAndValidate("+977 980-1234567"),
        )
        assertEquals(
            PhoneValidator.ValidationResult.Valid("+97757520123"),
            PhoneValidator.normalizeAndValidate("+977 57-520123"),
        )
    }

    @Test
    fun `accepts international E164 phone numbers`() {
        assertEquals(
            PhoneValidator.ValidationResult.Valid("+14155550199"),
            PhoneValidator.normalizeAndValidate("+1 (415) 555-0199"),
        )
    }

    @Test
    fun `rejects invalid, empty, or malformed phone numbers`() {
        assertTrue(PhoneValidator.normalizeAndValidate("") is PhoneValidator.ValidationResult.Invalid)
        assertTrue(PhoneValidator.normalizeAndValidate("12345") is PhoneValidator.ValidationResult.Invalid)
        assertTrue(PhoneValidator.normalizeAndValidate("+97798123") is PhoneValidator.ValidationResult.Invalid)
        assertTrue(PhoneValidator.normalizeAndValidate("abc9841234567") is PhoneValidator.ValidationResult.Invalid)
        assertTrue(PhoneValidator.normalizeAndValidate("+0123456789") is PhoneValidator.ValidationResult.Invalid)
    }

    @Test
    fun `masks stored Nepal E164 number cleanly`() {
        assertEquals("+977 9841 ••• 567", PhoneValidator.maskForDisplay("+9779841234567"))
    }
}
