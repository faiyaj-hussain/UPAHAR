package com.example.data.media

import com.example.data.auth.FirebaseIdTokenProvider
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseListingStorageDataSourceTest {

    private val testConfig = SupabaseStorageConfig(
        baseUrl = "https://fwdindydefocmzllluvu.supabase.co",
        host = "fwdindydefocmzllluvu.supabase.co",
        port = 443,
        bucket = "upahar-gifts",
        publishableKey = "sb_publishable_test_key_1234567890",
    )

    // Minimal 20-byte RIFF/WEBP VP8L header valid for header validation
    private val sampleWebpBytes = byteArrayOf(
        'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
        12, 0, 0, 0,
        'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
        'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), 'L'.code.toByte(),
        0, 0, 0, 0,
    )

    private class FakeTokenProvider(
        override val currentUserId: String? = "uidOwnerA",
        private val tokens: ArrayDeque<Result<String>>,
    ) : FirebaseIdTokenProvider {
        val forceRefreshCalls = mutableListOf<Boolean>()

        override suspend fun getIdToken(forceRefresh: Boolean): Result<String> {
            forceRefreshCalls.add(forceRefresh)
            return if (tokens.isNotEmpty()) tokens.removeFirst() else Result.failure(IllegalStateException("No token"))
        }
    }

    private fun buildClient(handler: (Request) -> Response): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()

    private fun jsonResponse(request: Request, code: Int, body: String): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("HTTP $code")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    @Test
    fun `successful WebP upload uses private authenticated URL, x-upsert false, and Firebase JWT`() = runTest {
        var capturedRequest: Request? = null
        var capturedContentType: String? = null
        val progressUpdates = mutableListOf<Float>()

        val client = buildClient { req ->
            capturedRequest = req
            capturedContentType = req.body?.contentType()?.toString()
            // Drain body to trigger progress callback
            val sink = Buffer()
            req.body?.writeTo(sink)
            jsonResponse(req, 200, """{"Key":"upahar-gifts/uidOwnerA/item42/photo1.webp"}""")
        }
        val tokens = FakeTokenProvider(tokens = ArrayDeque(listOf(Result.success("firebase_jwt_token_A"))))
        val dataSource = SupabaseListingStorageDataSource(
            config = testConfig,
            httpClient = client,
            tokenProvider = tokens,
            compressPhoto = { error("Unused in direct uploadWebpBytes test") },
        )

        val result = dataSource.uploadWebpBytes(
            ownerId = "uidOwnerA",
            itemId = "item42",
            imageId = "photo1",
            webpBytes = sampleWebpBytes,
            onProgress = { progressUpdates.add(it) },
        )

        assertTrue("Upload should succeed", result.isSuccess)
        val uploaded = result.getOrThrow()
        assertEquals("uidOwnerA/item42/photo1.webp", uploaded.storagePath)
        assertEquals(
            "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwnerA/item42/photo1.webp",
            uploaded.downloadUrl,
        )
        assertFalse("Public URL must never be returned", uploaded.downloadUrl.contains("/public/"))

        val req = capturedRequest!!
        assertEquals("POST", req.method)
        assertEquals(
            "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/upahar-gifts/uidOwnerA/item42/photo1.webp",
            req.url.toString(),
        )
        assertEquals(testConfig.publishableKey, req.header("apikey"))
        assertEquals("Bearer firebase_jwt_token_A", req.header("Authorization"))
        assertEquals("false", req.header("x-upsert"))
        assertTrue("Content-Type should be image/webp", capturedContentType?.startsWith("image/webp") == true)
        assertEquals(1f, progressUpdates.last(), 0.001f)
    }

    @Test
    fun `upload rejection for another users folder returns PermissionDenied`() = runTest {
        val client = buildClient { req ->
            jsonResponse(
                req,
                403,
                """{"statusCode":"403","error":"Unauthorized","message":"new row violates row-level security policy"}""",
            )
        }
        val tokens = FakeTokenProvider(
            currentUserId = "uidUserB",
            tokens = ArrayDeque(listOf(Result.success("firebase_jwt_token_B"))),
        )
        val dataSource = SupabaseListingStorageDataSource(
            config = testConfig,
            httpClient = client,
            tokenProvider = tokens,
            compressPhoto = { error("Unused") },
        )

        val result = dataSource.uploadWebpBytes(
            ownerId = "uidOwnerA",
            itemId = "item42",
            imageId = "intruder",
            webpBytes = sampleWebpBytes,
        )

        assertTrue("Cross-user upload must fail", result.isFailure)
        assertTrue(
            "Expected PermissionDenied, got ${result.exceptionOrNull()}",
            result.exceptionOrNull() is SupabaseStorageException.PermissionDenied,
        )
    }

    @Test
    fun `owner image deletion succeeds when Supabase returns matching deleted entry`() = runTest {
        var capturedMethod: String? = null
        var capturedUrl: String? = null
        var capturedBody: String? = null

        val client = buildClient { req ->
            capturedMethod = req.method
            capturedUrl = req.url.toString()
            val sink = Buffer()
            req.body?.writeTo(sink)
            capturedBody = sink.readUtf8()
            jsonResponse(req, 200, """[{"name":"uidOwnerA/item42/photo1.webp"}]""")
        }
        val tokens = FakeTokenProvider(tokens = ArrayDeque(listOf(Result.success("firebase_jwt_token_A"))))
        val dataSource = SupabaseListingStorageDataSource(
            config = testConfig,
            httpClient = client,
            tokenProvider = tokens,
            compressPhoto = { error("Unused") },
        )

        val result = dataSource.deleteByStoragePathsVerified(listOf("uidOwnerA/item42/photo1.webp"))

        assertTrue("Owner delete should succeed", result.isSuccess)
        assertEquals(1, result.getOrThrow())
        assertEquals("DELETE", capturedMethod)
        assertEquals("https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/upahar-gifts", capturedUrl)
        assertEquals("""{"prefixes":["uidOwnerA/item42/photo1.webp"]}""", capturedBody)
    }

    @Test
    fun `deletion rejection for another user rejects HTTP 200 empty array when object still exists`() = runTest {
        val requests = mutableListOf<String>()
        val client = buildClient { req ->
            requests.add("${req.method} ${req.url.encodedPath}")
            when (req.method) {
                // Supabase RLS silently filters non-owner rows and returns 200 []
                "DELETE" -> jsonResponse(req, 200, "[]")
                // Follow-up verification probe confirms the object still exists (HTTP 200)
                "GET" -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(sampleWebpBytes.toResponseBody("image/webp".toMediaType()))
                    .build()
                else -> error("Unexpected method ${req.method}")
            }
        }
        val tokens = FakeTokenProvider(
            currentUserId = "uidUserB",
            tokens = ArrayDeque(
                listOf(
                    Result.success("firebase_jwt_token_B"),
                    Result.success("firebase_jwt_token_B"),
                )
            ),
        )
        val dataSource = SupabaseListingStorageDataSource(
            config = testConfig,
            httpClient = client,
            tokenProvider = tokens,
            compressPhoto = { error("Unused") },
        )

        val result = dataSource.deleteByStoragePathsVerified(listOf("uidOwnerA/item42/photo1.webp"))

        assertTrue("HTTP 200 [] must NOT be treated as successful delete when object still exists", result.isFailure)
        assertTrue(
            "Expected PermissionDenied, got ${result.exceptionOrNull()}",
            result.exceptionOrNull() is SupabaseStorageException.PermissionDenied,
        )
        assertEquals(2, requests.size)
        assertEquals("DELETE /storage/v1/object/upahar-gifts", requests[0])
        assertEquals("GET /storage/v1/object/authenticated/upahar-gifts/uidOwnerA/item42/photo1.webp", requests[1])
    }

    @Test
    fun `missing image during delete is handled cleanly without crashing`() = runTest {
        val client = buildClient { req ->
            when (req.method) {
                "DELETE" -> jsonResponse(req, 200, "[]")
                "GET" -> jsonResponse(req, 400, """{"statusCode":"404","error":"not_found","message":"Object not found"}""")
                else -> error("Unexpected method ${req.method}")
            }
        }
        val tokens = FakeTokenProvider(
            tokens = ArrayDeque(
                listOf(
                    Result.success("firebase_jwt_token_A"),
                    Result.success("firebase_jwt_token_A"),
                )
            ),
        )
        val dataSource = SupabaseListingStorageDataSource(
            config = testConfig,
            httpClient = client,
            tokenProvider = tokens,
            compressPhoto = { error("Unused") },
        )

        val result = dataSource.deleteByStoragePathsVerified(listOf("uidOwnerA/item42/missing.webp"))

        assertTrue("Already-missing object should complete idempotently", result.isSuccess)
        assertEquals(0, result.getOrThrow())
    }

    @Test
    fun `expired Firebase ID token triggers single force-refresh and retries upload successfully`() = runTest {
        val authHeadersSeen = mutableListOf<String?>()
        val client = buildClient { req ->
            authHeadersSeen.add(req.header("Authorization"))
            if (authHeadersSeen.size == 1) {
                jsonResponse(req, 401, """{"statusCode":"401","error":"Unauthorized","message":"JWT expired"}""")
            } else {
                jsonResponse(req, 200, """{"Key":"upahar-gifts/uidOwnerA/item42/photo1.webp"}""")
            }
        }
        val tokens = FakeTokenProvider(
            tokens = ArrayDeque(
                listOf(
                    Result.success("expired_token_1"),
                    Result.success("fresh_token_2"),
                )
            ),
        )
        val dataSource = SupabaseListingStorageDataSource(
            config = testConfig,
            httpClient = client,
            tokenProvider = tokens,
            compressPhoto = { error("Unused") },
        )

        val result = dataSource.uploadWebpBytes(
            ownerId = "uidOwnerA",
            itemId = "item42",
            imageId = "photo1",
            webpBytes = sampleWebpBytes,
        )

        assertTrue("Upload should succeed after forced token refresh", result.isSuccess)
        assertEquals(listOf(false, true), tokens.forceRefreshCalls)
        assertEquals(listOf("Bearer expired_token_1", "Bearer fresh_token_2"), authHeadersSeen)
    }

    @Test
    fun `deleteAllPhotosForUser merges Firestore URLs and bucket prefix listing and deletes all owner photos`() = runTest {
        val deletedPrefixesReceived = mutableListOf<String>()
        val client = buildClient { req ->
            val path = req.url.encodedPath
            when {
                req.method == "POST" && path == "/storage/v1/object/list/upahar-gifts" -> {
                    val sink = Buffer()
                    req.body?.writeTo(sink)
                    val body = sink.readUtf8()
                    when {
                        body.contains("\"prefix\":\"uidOwnerA\"") ->
                            jsonResponse(req, 200, """[{"name":"itemOrphan","id":null}]""")
                        body.contains("\"prefix\":\"uidOwnerA/itemOrphan\"") ->
                            jsonResponse(req, 200, """[{"name":"orphan1.webp","id":"obj-1"}]""")
                        else -> jsonResponse(req, 200, "[]")
                    }
                }
                req.method == "DELETE" && path == "/storage/v1/object/upahar-gifts" -> {
                    val sink = Buffer()
                    req.body?.writeTo(sink)
                    deletedPrefixesReceived.add(sink.readUtf8())
                    jsonResponse(
                        req,
                        200,
                        """[{"name":"uidOwnerA/item1/photo1.webp"},{"name":"uidOwnerA/itemOrphan/orphan1.webp"}]""",
                    )
                }
                else -> error("Unexpected request: ${req.method} $path")
            }
        }
        val tokens = FakeTokenProvider(
            tokens = ArrayDeque(
                listOf(
                    Result.success("jwt_1"),
                    Result.success("jwt_2"),
                    Result.success("jwt_3"),
                )
            ),
        )
        val dataSource = SupabaseListingStorageDataSource(
            config = testConfig,
            httpClient = client,
            tokenProvider = tokens,
            compressPhoto = { error("Unused") },
        )

        val knownUrls = listOf(
            "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOwnerA/item1/photo1.webp",
            // Unrelated Google avatar URL or another user's URL must be ignored safely
            "https://lh3.googleusercontent.com/a/avatar123",
            "https://fwdindydefocmzllluvu.supabase.co/storage/v1/object/authenticated/upahar-gifts/uidOther/item9/other.webp",
        )

        val result = dataSource.deleteAllPhotosForUser(ownerId = "uidOwnerA", knownUrls = knownUrls)

        assertTrue("Account photo cleanup should succeed", result.isSuccess)
        assertEquals(2, result.getOrThrow())
        assertEquals(1, deletedPrefixesReceived.size)
        assertTrue(deletedPrefixesReceived[0].contains("uidOwnerA/item1/photo1.webp"))
        assertTrue(deletedPrefixesReceived[0].contains("uidOwnerA/itemOrphan/orphan1.webp"))
        assertFalse(deletedPrefixesReceived[0].contains("uidOther"))
    }
}
