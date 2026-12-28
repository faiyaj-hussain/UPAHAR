package com.example.data.media

import com.example.core.EnvironmentConfig
import com.example.data.auth.FirebaseIdTokenProvider
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class SupabaseStorageAuthInterceptorTest {

    private val testConfig = SupabaseStorageConfig(
        baseUrl = "https://fwdindydefocmzllluvu.supabase.co",
        host = "fwdindydefocmzllluvu.supabase.co",
        port = 443,
        bucket = "upahar-gifts",
        publishableKey = "sb_publishable_test_key_1234567890",
    )

    private class FakeTokenProvider(
        override val currentUserId: String? = "uidUserA",
        private val tokens: ArrayDeque<Result<String>>,
    ) : FirebaseIdTokenProvider {
        val forceRefreshCalls = mutableListOf<Boolean>()

        override suspend fun getIdToken(forceRefresh: Boolean): Result<String> {
            forceRefreshCalls.add(forceRefresh)
            return if (tokens.isNotEmpty()) {
                tokens.removeFirst()
            } else {
                Result.failure(IllegalStateException("Signed out"))
            }
        }
    }

    private fun buildCoilTestClient(
        tokenProvider: FirebaseIdTokenProvider,
        terminalHandler: (Request) -> Response,
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(SupabaseStorageAuthInterceptor(config = testConfig, tokenProvider = tokenProvider))
        .addInterceptor(SupabaseCredentialScopeNetworkInterceptor(config = testConfig))
        .addInterceptor(Interceptor { chain -> terminalHandler(chain.request()) })
        .build()

    @Test
    fun `authenticated image download attaches Firebase token and publishable key strictly on private bucket path`() {
        var capturedRequest: Request? = null
        val tokens = FakeTokenProvider(tokens = ArrayDeque(listOf(Result.success("valid_firebase_jwt"))))
        val client = buildCoilTestClient(tokens) { req ->
            capturedRequest = req
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(byteArrayOf(1, 2, 3, 4).toResponseBody("image/webp".toMediaType()))
                .build()
        }

        val url = "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwner/item1/photo1.webp"
        client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
            assertEquals(200, resp.code)
        }

        assertEquals(testConfig.publishableKey, capturedRequest?.header("apikey"))
        assertEquals("Bearer valid_firebase_jwt", capturedRequest?.header("Authorization"))
        assertEquals(listOf(false), tokens.forceRefreshCalls)
    }

    @Test
    fun `external Google avatar URL and public Supabase URL never receive Firebase tokens or Supabase keys`() {
        val capturedHeaders = mutableListOf<Pair<String?, String?>>()
        val tokens = FakeTokenProvider(tokens = ArrayDeque(listOf(Result.success("should_never_be_used"))))
        val client = buildCoilTestClient(tokens) { req ->
            capturedHeaders.add(req.header("Authorization") to req.header("apikey"))
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("ok".toResponseBody("image/jpeg".toMediaType()))
                .build()
        }

        val urls = listOf(
            "https://lh3.googleusercontent.com/a/ACg8ocAvatarExample",
            "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/public/upahar-gifts/uidOwner/item1/photo1.webp",
            "https://evil.example.com/storage/v1/object/authenticated/upahar-gifts/uidOwner/item1/photo1.webp",
            "http://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwner/item1/photo1.webp",
        )

        for (url in urls) {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                assertEquals(200, resp.code)
            }
        }

        assertEquals(urls.size, capturedHeaders.size)
        for ((auth, apiKey) in capturedHeaders) {
            assertNull("Authorization header leaked to non-scoped URL", auth)
            assertNull("apikey header leaked to non-scoped URL", apiKey)
        }
        assertTrue("Token provider should not even be invoked for non-scoped URLs", tokens.forceRefreshCalls.isEmpty())
    }

    @Test
    fun `unauthenticated download is rejected before network call when user is signed out`() {
        var networkCalled = false
        val tokens = FakeTokenProvider(
            currentUserId = null,
            tokens = ArrayDeque(listOf(Result.failure(IllegalStateException("Signed out")))),
        )
        val client = buildCoilTestClient(tokens) { req ->
            networkCalled = true
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(401)
                .message("Unauthorized")
                .body("{}".toResponseBody("application/json".toMediaType()))
                .build()
        }

        val url = "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwner/item1/photo1.webp"
        try {
            client.newCall(Request.Builder().url(url).get().build()).execute().close()
            fail("Expected IOException for unauthenticated private image download")
        } catch (e: IOException) {
            assertTrue(e.message?.contains("Authentication required") == true)
        }
        assertEquals(false, networkCalled)
    }

    @Test
    fun `expired token during image download refreshes once and succeeds`() {
        val seenTokens = mutableListOf<String?>()
        val tokens = FakeTokenProvider(
            tokens = ArrayDeque(
                listOf(
                    Result.success("stale_jwt_1"),
                    Result.success("refreshed_jwt_2"),
                )
            ),
        )
        val client = buildCoilTestClient(tokens) { req ->
            seenTokens.add(req.header("Authorization"))
            if (seenTokens.size == 1) {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body("""{"message":"JWT expired"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            } else {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(byteArrayOf(9, 8, 7).toResponseBody("image/webp".toMediaType()))
                    .build()
            }
        }

        val url = "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwner/item1/photo1.webp"
        client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
            assertEquals(200, resp.code)
        }

        assertEquals(listOf("Bearer stale_jwt_1", "Bearer refreshed_jwt_2"), seenTokens)
        assertEquals(listOf(false, true), tokens.forceRefreshCalls)
    }

    @Test
    fun `missing remote image returns 404 cleanly without retrying`() {
        var callCount = 0
        val tokens = FakeTokenProvider(tokens = ArrayDeque(listOf(Result.success("valid_jwt"))))
        val client = buildCoilTestClient(tokens) { req ->
            callCount += 1
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(404)
                .message("Not Found")
                .body("""{"statusCode":"404","error":"not_found"}""".toResponseBody("application/json".toMediaType()))
                .build()
        }

        val url = "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwner/item1/deleted.webp"
        client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
            assertEquals(404, resp.code)
        }
        assertEquals(1, callCount)
        assertEquals(listOf(false), tokens.forceRefreshCalls)
    }

    @Test
    fun `EnvironmentConfig rejects Supabase secret keys and legacy service_role JWTs`() {
        val valid = EnvironmentConfig.resolveSupabaseConfig(
            rawUrl = "https://fwdindydefocmzllluvu.supabase.co/",
            rawPublishableKey = "sb_publishable_valid_client_key_123456",
            isDebug = false,
        )
        assertEquals("https://fwdindydefocmzllluvu.supabase.co", valid?.baseUrl)
        assertEquals("fwdindydefocmzllluvu.supabase.co", valid?.host)

        try {
            EnvironmentConfig.resolveSupabaseConfig(
                rawUrl = "https://fwdindydefocmzllluvu.supabase.co",
                rawPublishableKey = "sb_secret_never_put_in_android_123456",
                isDebug = true,
            )
            fail("Expected sb_secret_* key to be rejected")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message?.contains("prohibited") == true)
        }

        // Payload {"role":"service_role"} base64url = eyJyb2xlIjoic2VydmljZV9yb2xlIn0
        val legacyServiceRoleJwt = "eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoic2VydmljZV9yb2xlIn0.sig1234567890"
        try {
            EnvironmentConfig.resolveSupabaseConfig(
                rawUrl = "https://fwdindydefocmzllluvu.supabase.co",
                rawPublishableKey = legacyServiceRoleJwt,
                isDebug = true,
            )
            fail("Expected legacy service_role JWT to be rejected")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message?.contains("service_role") == true)
        }
    }
}
