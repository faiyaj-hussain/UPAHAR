package com.example.core

import com.example.BuildConfig
import com.example.data.media.SupabaseStorageConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

/**
 * Resolves environment-specific configuration injected via BuildConfig (.env / .env.example).
 *
 * Prevents staging and production builds from silently diverging in Cloud Functions region
 * or embedding hardcoded development project URLs.
 */
object EnvironmentConfig {
    const val UNCONFIGURED_SENTINEL = "UNCONFIGURED"
    private val VALID_GCP_REGION_REGEX = Regex("^[a-z]+-[a-z]+[0-9]$")
    private val lenientJson = Json { ignoreUnknownKeys = true }

    private fun isUnconfigured(value: String): Boolean =
        value.isEmpty() || value.equals(UNCONFIGURED_SENTINEL, ignoreCase = true)

    /**
     * Resolves the canonical Cloud Functions region.
     *
     * - Returns the validated GCP region when explicitly configured (e.g. "us-central1", "asia-south1").
     * - Rejects malformed or placeholder strings in both debug and release builds.
     * - Fails fast on blank/UNCONFIGURED values in release builds so staging/production cannot silently diverge.
     * - Returns null in debug builds when unconfigured so local development without a .env file does not crash.
     */
    fun resolveFunctionsRegion(
        rawRegion: String = BuildConfig.UPAHAR_FUNCTIONS_REGION,
        isDebug: Boolean = BuildConfig.DEBUG,
    ): String? {
        val trimmed = rawRegion.trim()
        if (isUnconfigured(trimmed)) {
            if (!isDebug) {
                throw IllegalStateException(
                    "UPAHAR_FUNCTIONS_REGION must be configured in .env for release builds to match your Firestore database and Cloud Functions region."
                )
            }
            return null
        }
        if (!VALID_GCP_REGION_REGEX.matches(trimmed)) {
            throw IllegalStateException(
                "Invalid UPAHAR_FUNCTIONS_REGION '$trimmed'. Expected a valid GCP region identifier matching the deployed Cloud Functions region."
            )
        }
        return trimmed
    }

    /**
     * Builds a hosted HTTPS legal document URL when [rawBaseUrl] is configured cleanly,
     * or returns null when unconfigured (in-app legal text remains available offline).
     */
    fun resolveLegalDocumentUrl(
        relativePath: String,
        rawBaseUrl: String = BuildConfig.UPAHAR_LEGAL_BASE_URL,
    ): String? {
        val base = rawBaseUrl.trim().trimEnd('/')
        if (isUnconfigured(base)) return null
        if (!base.startsWith("https://", ignoreCase = false)) return null
        if (base.contains('<') || base.contains('>') || base.contains(' ')) return null
        val hostPart = base.removePrefix("https://")
        if (hostPart.isBlank() || !hostPart.contains('.')) return null
        val cleanPath = relativePath.trim().trimStart('/')
        return "$base/$cleanPath"
    }

    /**
     * Resolves and validates Supabase Storage configuration injected from AI Studio Secrets (.env).
     *
     * - Enforces HTTPS scheme and clean host with no embedded credentials.
     * - Actively rejects Supabase secret keys (`sb_secret_*`) and legacy `service_role` JWTs.
     * - Fails fast in release builds if unconfigured; returns null in debug builds when unconfigured.
     */
    fun resolveSupabaseConfig(
        rawUrl: String = BuildConfig.SUPABASE_URL,
        rawPublishableKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
        bucket: String = AppConfig.SUPABASE_STORAGE_BUCKET,
        isDebug: Boolean = BuildConfig.DEBUG,
    ): SupabaseStorageConfig? {
        val trimmedUrl = rawUrl.trim().trimEnd('/')
        val trimmedKey = rawPublishableKey.trim()

        if (isUnconfigured(trimmedUrl) || isUnconfigured(trimmedKey)) {
            if (!isDebug) {
                throw IllegalStateException(
                    "SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY must be configured via Secrets (.env) for release builds."
                )
            }
            return null
        }

        if (trimmedUrl.contains('<') || trimmedUrl.contains('>') || trimmedUrl.any { it.isWhitespace() }) {
            throw IllegalStateException("Invalid SUPABASE_URL format.")
        }

        val parsedUrl = trimmedUrl.toHttpUrlOrNull()
            ?: throw IllegalStateException("SUPABASE_URL must be a valid HTTPS URL.")
        if (!parsedUrl.scheme.equals("https", ignoreCase = true)) {
            throw IllegalStateException("SUPABASE_URL must use HTTPS.")
        }
        if (parsedUrl.host.isBlank() || !parsedUrl.host.contains('.')) {
            throw IllegalStateException("SUPABASE_URL must include a valid host.")
        }
        if (parsedUrl.username.isNotEmpty() || parsedUrl.password.isNotEmpty()) {
            throw IllegalStateException("SUPABASE_URL must not contain embedded credentials.")
        }

        if (trimmedKey.any { it.isWhitespace() } || trimmedKey.length < 16) {
            throw IllegalStateException("SUPABASE_PUBLISHABLE_KEY is invalid.")
        }
        if (trimmedKey.startsWith("sb_secret_", ignoreCase = true)) {
            throw IllegalStateException(
                "Supabase secret key (sb_secret_*) is strictly prohibited in Android builds. Use only the publishable key."
            )
        }
        if (isLegacyServiceRoleJwt(trimmedKey)) {
            throw IllegalStateException(
                "Supabase service_role JWT is strictly prohibited in Android builds. Use only the publishable key."
            )
        }

        val normalizedBucket = bucket.trim()
        require(normalizedBucket.isNotEmpty() && !normalizedBucket.contains('/')) {
            "Invalid Supabase Storage bucket name."
        }

        val normalizedBaseUrl = buildString {
            append("https://")
            append(parsedUrl.host.lowercase(Locale.ROOT))
            if (parsedUrl.port != 443) {
                append(':')
                append(parsedUrl.port)
            }
        }

        return SupabaseStorageConfig(
            baseUrl = normalizedBaseUrl,
            host = parsedUrl.host.lowercase(Locale.ROOT),
            port = parsedUrl.port,
            bucket = normalizedBucket,
            publishableKey = trimmedKey,
        )
    }

    private fun isLegacyServiceRoleJwt(candidateKey: String): Boolean {
        val parts = candidateKey.split('.')
        if (parts.size != 3 || parts.any { it.isBlank() }) return false
        val payloadBytes = decodeBase64Url(parts[1]) ?: return false
        val payloadObj = runCatching {
            lenientJson.parseToJsonElement(payloadBytes.decodeToString()) as? JsonObject
        }.getOrNull() ?: return false
        val role = (payloadObj["role"] as? JsonPrimitive)?.contentOrNull
        return role.equals("service_role", ignoreCase = true)
    }

    private fun decodeBase64Url(input: String): ByteArray? {
        val out = ArrayList<Byte>((input.length * 3) / 4)
        var buffer = 0
        var bitsCollected = 0
        for (ch in input) {
            if (ch == '=') break
            val value = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in 'a'..'z' -> ch - 'a' + 26
                in '0'..'9' -> ch - '0' + 52
                '-', '+' -> 62
                '_', '/' -> 63
                else -> return null
            }
            buffer = (buffer shl 6) or value
            bitsCollected += 6
            if (bitsCollected >= 8) {
                bitsCollected -= 8
                out.add(((buffer ushr bitsCollected) and 0xFF).toByte())
            }
        }
        return out.toByteArray()
    }

    val privacyPolicyUrl: String?
        get() = resolveLegalDocumentUrl(AppConfig.PRIVACY_POLICY_PATH)

    val termsOfServiceUrl: String?
        get() = resolveLegalDocumentUrl(AppConfig.TERMS_OF_SERVICE_PATH)

    val accountDeletionUrl: String?
        get() = resolveLegalDocumentUrl(AppConfig.ACCOUNT_DELETION_PATH)
}
