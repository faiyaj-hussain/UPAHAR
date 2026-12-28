package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class EnvironmentConfigTest {

    @Test
    fun `resolveFunctionsRegion accepts valid GCP regions`() {
        assertEquals("asia-south1", EnvironmentConfig.resolveFunctionsRegion("asia-south1", isDebug = false))
        assertEquals("us-central1", EnvironmentConfig.resolveFunctionsRegion(" us-central1 ", isDebug = true))
        assertEquals("europe-west1", EnvironmentConfig.resolveFunctionsRegion("europe-west1", isDebug = false))
    }

    @Test
    fun `resolveFunctionsRegion fails fast on blank or UNCONFIGURED value in release builds`() {
        assertThrows(IllegalStateException::class.java) {
            EnvironmentConfig.resolveFunctionsRegion("", isDebug = false)
        }
        assertThrows(IllegalStateException::class.java) {
            EnvironmentConfig.resolveFunctionsRegion("UNCONFIGURED", isDebug = false)
        }
    }

    @Test
    fun `resolveFunctionsRegion returns null on blank or UNCONFIGURED value in debug builds without assuming a region`() {
        assertNull(EnvironmentConfig.resolveFunctionsRegion("", isDebug = true))
        assertNull(EnvironmentConfig.resolveFunctionsRegion("UNCONFIGURED", isDebug = true))
    }

    @Test
    fun `resolveFunctionsRegion rejects unreplaced placeholders and malformed strings`() {
        assertThrows(IllegalStateException::class.java) {
            EnvironmentConfig.resolveFunctionsRegion("<YOUR_FUNCTIONS_REGION>", isDebug = true)
        }
        assertThrows(IllegalStateException::class.java) {
            EnvironmentConfig.resolveFunctionsRegion("nam5", isDebug = false)
        }
    }

    @Test
    fun `resolveLegalDocumentUrl builds valid https URLs and rejects insecure or placeholder values`() {
        assertEquals(
            "https://upahar-staging.web.app/privacy.html",
            EnvironmentConfig.resolveLegalDocumentUrl("privacy.html", "https://upahar-staging.web.app/"),
        )
        assertNull(EnvironmentConfig.resolveLegalDocumentUrl("privacy.html", ""))
        assertNull(EnvironmentConfig.resolveLegalDocumentUrl("privacy.html", "UNCONFIGURED"))
        assertNull(EnvironmentConfig.resolveLegalDocumentUrl("privacy.html", "http://example.com"))
        assertNull(EnvironmentConfig.resolveLegalDocumentUrl("privacy.html", "https://<your-project>.web.app"))
    }
}
