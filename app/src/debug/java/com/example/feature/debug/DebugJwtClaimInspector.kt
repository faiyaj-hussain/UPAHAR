package com.example.feature.debug

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Non-sensitive metadata extracted locally from a Firebase ID token JWT payload.
 * Never holds or exposes the raw JWT string.
 */
data class DebugTokenMetadata(
    val firebaseUid: String,
    val audience: String?,
    val issuer: String?,
    val hasRoleClaim: Boolean,
    val roleClaimValue: String?,
    val fetchedAtEpochMillis: Long,
)

/**
 * Pure local JWT payload inspector for the temporary DEBUG-only Supabase Storage PoC.
 * Decodes only the Base64URL payload segment in memory; never logs or transmits tokens.
 */
object DebugJwtClaimInspector {
    private val json = Json { ignoreUnknownKeys = true }

    fun inspect(
        firebaseUid: String,
        rawJwt: String,
        fetchedAtEpochMillis: Long = System.currentTimeMillis(),
    ): Result<DebugTokenMetadata> {
        return runCatching {
            val segments = rawJwt.trim().split('.')
            require(segments.size >= 2 && segments[1].isNotBlank()) {
                "Invalid JWT structure."
            }
            val payloadBytes = decodeBase64Url(segments[1])
            val payloadJson = String(payloadBytes, Charsets.UTF_8)
            val root = json.parseToJsonElement(payloadJson).jsonObject

            val audience = root["aud"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val issuer = root["iss"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

            val roleElement = root["role"]
            val roleValue = (roleElement as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            val hasRoleClaim = roleElement != null && roleValue != null

            DebugTokenMetadata(
                firebaseUid = firebaseUid,
                audience = audience,
                issuer = issuer,
                hasRoleClaim = hasRoleClaim,
                roleClaimValue = roleValue,
                fetchedAtEpochMillis = fetchedAtEpochMillis,
            )
        }
    }

    /**
     * Pure-Kotlin Base64URL decoder compatible with Android API 24+ and JVM unit tests.
     */
    internal fun decodeBase64Url(input: String): ByteArray {
        val clean = input.trim().trimEnd('=')
        val out = ByteArray((clean.length * 3) / 4)
        var outIdx = 0
        var buffer = 0
        var bitsCollected = 0

        for (ch in clean) {
            val value = when (ch) {
                in 'A'..'Z' -> ch.code - 'A'.code
                in 'a'..'z' -> ch.code - 'a'.code + 26
                in '0'..'9' -> ch.code - '0'.code + 52
                '-', '+' -> 62
                '_', '/' -> 63
                else -> throw IllegalArgumentException("Invalid Base64URL character.")
            }
            buffer = (buffer shl 6) or value
            bitsCollected += 6
            if (bitsCollected >= 8) {
                bitsCollected -= 8
                out[outIdx++] = ((buffer shr bitsCollected) and 0xFF).toByte()
            }
        }
        return if (outIdx == out.size) out else out.copyOf(outIdx)
    }
}
