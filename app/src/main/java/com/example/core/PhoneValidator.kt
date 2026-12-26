package com.example.core

/**
 * Normalizes and validates phone numbers to E.164 format.
 * Prioritizes Nepal (+977) local and international formats while supporting general E.164 numbers
 * per UPAHAR_PRD.md F2.3.
 */
object PhoneValidator {

    private val E164_REGEX = Regex("^\\+[1-9][0-9]{6,14}$")
    private val NEPAL_MOBILE_LOCAL_REGEX = Regex("^(96|97|98)[0-9]{8}$")
    private val NEPAL_E164_REGEX = Regex("^\\+977(9[678][0-9]{8}|[1-9][0-9]{7,8})$")

    sealed interface ValidationResult {
        data class Valid(val e164: String) : ValidationResult
        data object Invalid : ValidationResult
    }

    fun normalizeAndValidate(rawInput: String): ValidationResult {
        val cleaned = rawInput.trim()
            .replace(" ", "")
            .replace("-", "")
            .replace("(", "")
            .replace(")", "")

        if (cleaned.isEmpty()) return ValidationResult.Invalid

        val normalized = when {
            cleaned.startsWith("+") -> cleaned
            cleaned.startsWith("00") && cleaned.length > 2 -> "+${cleaned.substring(2)}"
            cleaned.startsWith("977") && cleaned.length in 11..13 -> "+$cleaned"
            cleaned.startsWith("0") && NEPAL_MOBILE_LOCAL_REGEX.matches(cleaned.substring(1)) -> {
                "+977${cleaned.substring(1)}"
            }
            NEPAL_MOBILE_LOCAL_REGEX.matches(cleaned) -> "+977$cleaned"
            else -> return ValidationResult.Invalid
        }

        if (!E164_REGEX.matches(normalized)) return ValidationResult.Invalid

        if (normalized.startsWith("+977") && !NEPAL_E164_REGEX.matches(normalized)) {
            return ValidationResult.Invalid
        }

        return ValidationResult.Valid(normalized)
    }

    /**
     * Masks middle digits of a stored E.164 phone number for calm display on the owner's Profile screen.
     */
    fun maskForDisplay(phoneE164: String): String {
        val trimmed = phoneE164.trim()
        if (trimmed.length <= 6) return trimmed
        return if (trimmed.startsWith("+977") && trimmed.length == 14) {
            val prefix = trimmed.substring(4, 8)
            val suffix = trimmed.takeLast(3)
            "+977 $prefix ••• $suffix"
        } else {
            val head = trimmed.take(trimmed.length - 6)
            val tail = trimmed.takeLast(3)
            "$head ••• $tail"
        }
    }
}
