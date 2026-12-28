package com.example.feature.debug

import com.example.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class DebugJwtClaimInspectorTest {

    private fun buildSyntheticJwt(payloadJson: String): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"RS256","typ":"JWT"}""".toByteArray(Charsets.UTF_8))
        val payload = encoder.encodeToString(payloadJson.toByteArray(Charsets.UTF_8))
        return "$header.$payload.synthetic_signature"
    }

    @Test
    fun debugVariantEnablesDebugToolsEntry() {
        assertTrue(BuildConfig.DEBUG)
        assertTrue(DebugToolsEntry.isAvailable)
    }

    @Test
    fun parsesRoleLessFirebaseJwtClaimsWithoutExposingRawToken() {
        val rawJwt = buildSyntheticJwt(
            """
            {
              "iss": "https://securetoken.google.com/gen-lang-client-0520683513",
              "aud": "gen-lang-client-0520683513",
              "sub": "firebaseUidSample1234567890",
              "auth_time": 1735200000
            }
            """.trimIndent()
        )

        val result = DebugJwtClaimInspector.inspect(
            firebaseUid = "firebaseUidSample1234567890",
            rawJwt = rawJwt,
            fetchedAtEpochMillis = 123456789L,
        )

        assertTrue(result.isSuccess)
        val meta = result.getOrThrow()
        assertEquals("firebaseUidSample1234567890", meta.firebaseUid)
        assertEquals("gen-lang-client-0520683513", meta.audience)
        assertEquals("https://securetoken.google.com/gen-lang-client-0520683513", meta.issuer)
        assertFalse(meta.hasRoleClaim)
        assertNull(meta.roleClaimValue)
        assertFalse(meta.toString().contains("synthetic_signature"))
    }

    @Test
    fun detectsPresentRoleClaimInFirebaseJwt() {
        val rawJwt = buildSyntheticJwt(
            """
            {
              "iss": "https://securetoken.google.com/gen-lang-client-0520683513",
              "aud": "gen-lang-client-0520683513",
              "sub": "firebaseUidWithRole987654321",
              "role": "authenticated"
            }
            """.trimIndent()
        )

        val meta = DebugJwtClaimInspector.inspect(
            firebaseUid = "firebaseUidWithRole987654321",
            rawJwt = rawJwt,
        ).getOrThrow()

        assertTrue(meta.hasRoleClaim)
        assertEquals("authenticated", meta.roleClaimValue)
    }

    @Test
    fun rejectsMalformedJwtGracefully() {
        assertTrue(DebugJwtClaimInspector.inspect("uid123", "not-a-jwt").isFailure)
        assertTrue(DebugJwtClaimInspector.inspect("uid123", "header.!!!invalid!!!.sig").isFailure)
    }
}
