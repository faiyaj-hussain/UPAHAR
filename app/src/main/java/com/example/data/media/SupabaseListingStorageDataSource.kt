package com.example.data.media

import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.example.core.AppConfig
import com.example.data.auth.FirebaseIdTokenProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import java.io.IOException
import java.util.UUID

sealed class SupabaseStorageException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    class NotConfigured(message: String) : SupabaseStorageException(message)
    class Unauthenticated(
        message: String,
        cause: Throwable? = null,
        val httpCode: Int? = null,
        val errorCode: String? = null,
    ) : SupabaseStorageException(message, cause)
    class PermissionDenied(
        message: String,
        val httpCode: Int? = null,
        val errorCode: String? = null,
    ) : SupabaseStorageException(message)
    class InvalidInput(message: String) : SupabaseStorageException(message)
    class ImageProcessingFailed(
        message: String,
        cause: Throwable? = null,
    ) : SupabaseStorageException(message, cause)
    class RequestFailed(
        val httpCode: Int,
        message: String,
        val errorCode: String? = null,
    ) : SupabaseStorageException(message)
}

/**
 * Direct OkHttp REST implementation of [ListingStorageDataSource] for private Supabase Storage
 * (`upahar-gifts`) authenticated via runtime Firebase Third-Party Auth ID tokens.
 *
 * Security & correctness guarantees:
 * - Object path is strictly `{firebaseUid}/{itemId}/{imageId}.webp`.
 * - Uploads enforce `Content-Type: image/webp`, `x-upsert: false`, and <= 5 MB WebP payload.
 * - Never generates or uses public URLs; always stores the authenticated object URL.
 * - Refreshes expired Firebase ID tokens (`getIdToken(true)`) and retries once automatically.
 * - Never classifies an RLS-filtered `HTTP 200 []` response as a successful deletion; verifies
 *   object absence before accepting empty delete responses.
 * - Never logs Firebase ID tokens, Supabase keys, or sensitive headers.
 */
class SupabaseListingStorageDataSource(
    private val config: SupabaseStorageConfig?,
    private val httpClient: OkHttpClient,
    private val tokenProvider: FirebaseIdTokenProvider,
    private val compressPhoto: suspend (Uri) -> Result<ImageCompressor.CompressedImage>,
) : ListingStorageDataSource {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun uploadListingPhoto(
        ownerId: String,
        itemId: String,
        localUri: Uri,
        onProgress: (Float) -> Unit,
    ): Result<ListingStorageDataSource.UploadedPhoto> {
        return try {
            val compressed = compressPhoto(localUri).getOrElse { error ->
                if (BuildConfig.DEBUG) {
                    runCatching {
                        Log.w(TAG, "Listing photo processing failed: ${error.javaClass.simpleName}")
                    }
                }
                return Result.failure(
                    SupabaseStorageException.ImageProcessingFailed(
                        message = "Image processing failed (${error.javaClass.simpleName}).",
                        cause = error,
                    )
                )
            }
            val imageId = UUID.randomUUID().toString()
            uploadWebpBytes(
                ownerId = ownerId,
                itemId = itemId,
                imageId = imageId,
                webpBytes = compressed.bytes,
                mimeType = compressed.mimeType,
                onProgress = onProgress,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { Log.e(TAG, "Listing photo upload failed: ${e.javaClass.simpleName}") }
            Result.failure(e)
        }
    }

    /**
     * Uploads pre-validated WebP bytes to `{ownerId}/{itemId}/{imageId}.webp` using `x-upsert: false`.
     * Exposed internally for deterministic JVM HTTP unit testing.
     */
    internal suspend fun uploadWebpBytes(
        ownerId: String,
        itemId: String,
        imageId: String,
        webpBytes: ByteArray,
        mimeType: String = ImageCompressor.WEBP_MIME_TYPE,
        onProgress: (Float) -> Unit = {},
    ): Result<ListingStorageDataSource.UploadedPhoto> = withContext(Dispatchers.IO) {
        try {
            val activeConfig = requireConfig()
            validatePathSegment(ownerId, "ownerId")
            validatePathSegment(itemId, "itemId")
            validatePathSegment(imageId, "imageId")

            if (!mimeType.equals(ImageCompressor.WEBP_MIME_TYPE, ignoreCase = true)) {
                return@withContext Result.failure(
                    SupabaseStorageException.InvalidInput("Only WebP listing images are supported.")
                )
            }
            if (webpBytes.isEmpty() || webpBytes.size > AppConfig.MAX_PHOTO_BYTES) {
                return@withContext Result.failure(
                    SupabaseStorageException.InvalidInput("Image must be between 1 byte and 5 MB.")
                )
            }
            if (!isValidWebpHeader(webpBytes)) {
                return@withContext Result.failure(
                    SupabaseStorageException.InvalidInput("Image bytes do not have a valid WebP header.")
                )
            }

            val objectPath = "$ownerId/$itemId/$imageId.webp"
            val uploadUrl = activeConfig.buildUploadUrl(objectPath)

            val outcome = executeWithTokenRefresh(activeConfig) { token ->
                val body = ProgressByteArrayRequestBody(
                    bytes = webpBytes,
                    contentType = WEBP_MEDIA_TYPE,
                    onProgress = onProgress,
                )
                Request.Builder()
                    .url(uploadUrl)
                    .header(HEADER_APIKEY, activeConfig.publishableKey)
                    .header(HEADER_AUTHORIZATION, "Bearer $token")
                    .header(HEADER_X_UPSERT, "false")
                    .post(body)
                    .build()
            }

            when (outcome.code) {
                200, 201 -> {
                    onProgress(1f)
                    val authenticatedUrl = activeConfig.buildAuthenticatedObjectUrl(objectPath)
                    Result.success(
                        ListingStorageDataSource.UploadedPhoto(
                            downloadUrl = authenticatedUrl,
                            storagePath = objectPath,
                        )
                    )
                }
                401 -> {
                    val errorCode = extractSupabaseErrorCode(outcome.bodyText)
                    logDebugHttpError("upload", 401, errorCode)
                    Result.failure(
                        SupabaseStorageException.Unauthenticated(
                            message = "Storage authentication failed (HTTP 401).",
                            httpCode = 401,
                            errorCode = errorCode,
                        )
                    )
                }
                403 -> {
                    val errorCode = extractSupabaseErrorCode(outcome.bodyText)
                    logDebugHttpError("upload", 403, errorCode)
                    Result.failure(
                        SupabaseStorageException.PermissionDenied(
                            message = "Storage upload rejected by access policy (HTTP 403).",
                            httpCode = 403,
                            errorCode = errorCode,
                        )
                    )
                }
                400 -> {
                    val errorCode = extractSupabaseErrorCode(outcome.bodyText)
                    logDebugHttpError("upload", 400, errorCode)
                    when {
                        isAuthTokenErrorBody(outcome.bodyText) -> Result.failure(
                            SupabaseStorageException.Unauthenticated(
                                message = "Storage authentication failed (HTTP 400).",
                                httpCode = 400,
                                errorCode = errorCode,
                            )
                        )
                        isPolicyOrPermissionBody(outcome.bodyText) -> Result.failure(
                            SupabaseStorageException.PermissionDenied(
                                message = "Storage upload rejected by access policy (HTTP 400).",
                                httpCode = 400,
                                errorCode = errorCode,
                            )
                        )
                        else -> Result.failure(
                            SupabaseStorageException.RequestFailed(
                                httpCode = 400,
                                message = "Storage upload rejected (HTTP 400).",
                                errorCode = errorCode,
                            )
                        )
                    }
                }
                else -> {
                    val errorCode = extractSupabaseErrorCode(outcome.bodyText)
                    logDebugHttpError("upload", outcome.code, errorCode)
                    Result.failure(
                        SupabaseStorageException.RequestFailed(
                            httpCode = outcome.code,
                            message = "Storage upload failed (HTTP ${outcome.code}).",
                            errorCode = errorCode,
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SupabaseStorageException) {
            Result.failure(e)
        } catch (e: IOException) {
            runCatching { Log.e(TAG, "Storage upload network error: ${e.javaClass.simpleName}") }
            Result.failure(e)
        } catch (e: Exception) {
            runCatching { Log.e(TAG, "Storage upload unexpected error: ${e.javaClass.simpleName}") }
            Result.failure(e)
        }
    }

    override suspend fun deleteByStoragePaths(paths: List<String>) {
        if (paths.isEmpty()) return
        deleteByStoragePathsVerified(paths).onFailure { error ->
            Log.w(TAG, "Best-effort storage path cleanup failed: ${error.javaClass.simpleName}")
        }
    }

    override suspend fun deleteByDownloadUrls(urls: List<String>) {
        val activeConfig = config ?: return
        val extractedPaths = urls.mapNotNull { activeConfig.extractObjectPathFromAuthenticatedUrl(it) }
            .distinct()
        if (extractedPaths.isEmpty()) return
        deleteByStoragePaths(extractedPaths)
    }

    /**
     * Deletes [paths] via `DELETE /storage/v1/object/{bucket}` and verifies the objects were
     * genuinely removed. If Supabase returns `HTTP 200 []` (empty array), probes the object
     * endpoint to distinguish RLS-blocked non-owner deletion (returns [SupabaseStorageException.PermissionDenied])
     * from an already-missing object (returns success with 0 deleted).
     */
    suspend fun deleteByStoragePathsVerified(paths: List<String>): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val activeConfig = requireConfig()
            val normalizedPaths = paths.mapNotNull { SupabaseStorageConfig.normalizeObjectPath(it) }
                .distinct()
            if (normalizedPaths.isEmpty()) return@withContext Result.success(0)

            var totalDeleted = 0
            for (batch in normalizedPaths.chunked(DELETE_BATCH_SIZE)) {
                val payloadJson = json.encodeToString(DeletePrefixesRequest(prefixes = batch))
                val outcome = executeWithTokenRefresh(activeConfig) { token ->
                    Request.Builder()
                        .url(activeConfig.buildDeleteBucketUrl())
                        .header(HEADER_APIKEY, activeConfig.publishableKey)
                        .header(HEADER_AUTHORIZATION, "Bearer $token")
                        .delete(payloadJson.toRequestBody(JSON_MEDIA_TYPE))
                        .build()
                }

                when (outcome.code) {
                    200 -> {
                        val deletedNames = parseDeletedNames(outcome.bodyText)
                        val missingFromDeleteResponse = batch.filterNot { it in deletedNames }
                        totalDeleted += deletedNames.count { it in batch }

                        if (missingFromDeleteResponse.isNotEmpty()) {
                            // Never treat HTTP 200 [] as successful owner deletion:
                            // verify each unreturned path is actually absent (400/404).
                            for (unconfirmedPath in missingFromDeleteResponse) {
                                when (probeObjectPresence(activeConfig, unconfirmedPath)) {
                                    ObjectPresence.STILL_EXISTS -> {
                                        return@withContext Result.failure(
                                            SupabaseStorageException.PermissionDenied(
                                                "Storage delete was rejected by access policy; object still exists."
                                            )
                                        )
                                    }
                                    ObjectPresence.NOT_FOUND -> {
                                        // Object is already absent (idempotent cleanup).
                                    }
                                    ObjectPresence.AUTH_FAILED -> {
                                        return@withContext Result.failure(
                                            SupabaseStorageException.Unauthenticated(
                                                "Unable to verify storage object deletion due to authentication error."
                                            )
                                        )
                                    }
                                    ObjectPresence.ERROR -> {
                                        return@withContext Result.failure(
                                            SupabaseStorageException.RequestFailed(
                                                httpCode = 500,
                                                message = "Unable to verify whether storage object was deleted.",
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    401 -> return@withContext Result.failure(
                        SupabaseStorageException.Unauthenticated("Storage delete authentication failed (HTTP 401).")
                    )
                    403 -> return@withContext Result.failure(
                        SupabaseStorageException.PermissionDenied("Storage delete rejected by access policy (HTTP 403).")
                    )
                    400 -> {
                        if (isPolicyOrPermissionBody(outcome.bodyText)) {
                            return@withContext Result.failure(
                                SupabaseStorageException.PermissionDenied("Storage delete rejected by access policy (HTTP 400).")
                            )
                        }
                        return@withContext Result.failure(
                            SupabaseStorageException.RequestFailed(
                                httpCode = 400,
                                message = "Storage delete failed (HTTP 400).",
                            )
                        )
                    }
                    else -> return@withContext Result.failure(
                        SupabaseStorageException.RequestFailed(
                            httpCode = outcome.code,
                            message = "Storage delete failed (HTTP ${outcome.code}).",
                        )
                    )
                }
            }
            Result.success(totalDeleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SupabaseStorageException) {
            Result.failure(e)
        } catch (e: IOException) {
            Log.e(TAG, "Storage delete network error: ${e.javaClass.simpleName}")
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Storage delete unexpected error: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    override suspend fun deleteAllPhotosForUser(
        ownerId: String,
        knownUrls: List<String>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val activeConfig = requireConfig()
            validatePathSegment(ownerId, "ownerId")

            val ownerPrefix = "$ownerId/"
            val pathsToDelete = LinkedHashSet<String>()

            // 1. Collect paths referenced by Firestore listings owned by this user
            for (url in knownUrls) {
                val extracted = activeConfig.extractObjectPathFromAuthenticatedUrl(url)
                if (extracted != null && extracted.startsWith(ownerPrefix)) {
                    pathsToDelete.add(extracted)
                }
            }

            // 2. Discover any remaining objects stored under `{ownerId}/...` in Supabase Storage
            val listedPathsResult = listAllOwnerObjectPaths(activeConfig, ownerId)
            listedPathsResult.fold(
                onSuccess = { listed -> pathsToDelete.addAll(listed) },
                onFailure = { listError ->
                    // If listing fails due to network/auth error, fail fast so account deletion
                    // cannot proceed while orphaned Supabase photos might still exist.
                    return@withContext Result.failure(listError)
                },
            )

            if (pathsToDelete.isEmpty()) {
                return@withContext Result.success(0)
            }

            deleteByStoragePathsVerified(pathsToDelete.toList())
        } catch (e: CancellationException) {
            throw e
        } catch (e: SupabaseStorageException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun listAllOwnerObjectPaths(
        activeConfig: SupabaseStorageConfig,
        ownerId: String,
    ): Result<List<String>> {
        val discovered = mutableListOf<String>()
        val topLevel = listPrefixEntries(activeConfig, prefix = ownerId).getOrElse { return Result.failure(it) }
        for (entry in topLevel) {
            val name = entry.name?.trim()?.takeIf { it.isNotEmpty() && it != "." && it != ".." } ?: continue
            if (entry.id == null) {
                // Virtual folder (`{ownerId}/{itemId}`): list files inside it
                val nestedPrefix = "$ownerId/$name"
                val nested = listPrefixEntries(activeConfig, prefix = nestedPrefix).getOrElse {
                    return Result.failure(it)
                }
                for (child in nested) {
                    val childName = child.name?.trim()?.takeIf { it.isNotEmpty() && it != "." && it != ".." }
                        ?: continue
                    if (child.id != null) {
                        discovered.add("$nestedPrefix/$childName")
                    }
                }
            } else {
                discovered.add("$ownerId/$name")
            }
        }
        return Result.success(discovered)
    }

    private suspend fun listPrefixEntries(
        activeConfig: SupabaseStorageConfig,
        prefix: String,
    ): Result<List<SupabaseListEntry>> {
        val allEntries = mutableListOf<SupabaseListEntry>()
        var offset = 0
        while (true) {
            val payload = json.encodeToString(
                ListPrefixRequest(
                    prefix = prefix,
                    limit = LIST_PAGE_SIZE,
                    offset = offset,
                )
            )
            val outcome = executeWithTokenRefresh(activeConfig) { token ->
                Request.Builder()
                    .url(activeConfig.buildListBucketUrl())
                    .header(HEADER_APIKEY, activeConfig.publishableKey)
                    .header(HEADER_AUTHORIZATION, "Bearer $token")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }
            when (outcome.code) {
                200 -> {
                    val page = runCatching {
                        json.decodeFromString<List<SupabaseListEntry>>(outcome.bodyText)
                    }.getOrElse { emptyList() }
                    allEntries.addAll(page)
                    if (page.size < LIST_PAGE_SIZE) break
                    offset += page.size
                }
                404 -> break
                401 -> return Result.failure(
                    SupabaseStorageException.Unauthenticated("Storage list authentication failed (HTTP 401).")
                )
                403 -> return Result.failure(
                    SupabaseStorageException.PermissionDenied("Storage list rejected by access policy (HTTP 403).")
                )
                else -> return Result.failure(
                    SupabaseStorageException.RequestFailed(
                        httpCode = outcome.code,
                        message = "Unable to list user storage objects (HTTP ${outcome.code}).",
                    )
                )
            }
        }
        return Result.success(allEntries)
    }

    private enum class ObjectPresence {
        STILL_EXISTS,
        NOT_FOUND,
        AUTH_FAILED,
        ERROR,
    }

    private suspend fun probeObjectPresence(
        activeConfig: SupabaseStorageConfig,
        objectPath: String,
    ): ObjectPresence {
        val url = activeConfig.buildAuthenticatedObjectUrl(objectPath)
        val outcome = executeWithTokenRefresh(activeConfig) { token ->
            Request.Builder()
                .url(url)
                .header(HEADER_APIKEY, activeConfig.publishableKey)
                .header(HEADER_AUTHORIZATION, "Bearer $token")
                .get()
                .build()
        }
        return when (outcome.code) {
            200 -> ObjectPresence.STILL_EXISTS
            404 -> ObjectPresence.NOT_FOUND
            400 -> if (isNotFoundBody(outcome.bodyText)) ObjectPresence.NOT_FOUND else ObjectPresence.ERROR
            401 -> ObjectPresence.AUTH_FAILED
            else -> ObjectPresence.ERROR
        }
    }

    private data class HttpOutcome(
        val code: Int,
        val bodyText: String,
    )

    /**
     * Executes an authenticated Supabase Storage HTTP request using a cached Firebase ID token.
     * On HTTP 401 or JWT-expiry rejection, force-refreshes the Firebase ID token once and retries.
     */
    private suspend fun executeWithTokenRefresh(
        activeConfig: SupabaseStorageConfig,
        requestBuilder: (token: String) -> Request,
    ): HttpOutcome {
        val initialToken = tokenProvider.getIdToken(forceRefresh = false).getOrElse { error ->
            throw SupabaseStorageException.Unauthenticated("User must be signed in to access storage.", error)
        }
        val firstRequest = requestBuilder(initialToken)
        assertTargetsConfiguredSupabaseHost(activeConfig, firstRequest)

        val firstOutcome = executeCall(firstRequest)
        if (!shouldRetryWithFreshToken(firstOutcome.code, firstOutcome.bodyText)) {
            return firstOutcome
        }

        val refreshedToken = tokenProvider.getIdToken(forceRefresh = true).getOrElse { error ->
            throw SupabaseStorageException.Unauthenticated("Firebase authentication refresh failed.", error)
        }
        val retryRequest = requestBuilder(refreshedToken)
        assertTargetsConfiguredSupabaseHost(activeConfig, retryRequest)
        return executeCall(retryRequest)
    }

    private fun executeCall(request: Request): HttpOutcome {
        httpClient.newCall(request).execute().use { response: Response ->
            val bodyText = response.body?.string().orEmpty()
            return HttpOutcome(code = response.code, bodyText = bodyText)
        }
    }

    private fun assertTargetsConfiguredSupabaseHost(
        activeConfig: SupabaseStorageConfig,
        request: Request,
    ) {
        val url = request.url
        if (!url.scheme.equals("https", ignoreCase = true) ||
            !url.host.equals(activeConfig.host, ignoreCase = true) ||
            url.port != activeConfig.port
        ) {
            throw SupabaseStorageException.InvalidInput("Refusing to send storage credentials to unrelated host.")
        }
    }

    private fun requireConfig(): SupabaseStorageConfig =
        config ?: throw SupabaseStorageException.NotConfigured(
            "Supabase Storage is not configured. Set SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets."
        )

    private fun logDebugHttpError(operation: String, httpCode: Int, errorCode: String?) {
        if (!BuildConfig.DEBUG) return
        runCatching {
            Log.w(
                TAG,
                "Supabase Storage $operation failed: httpStatus=$httpCode, errorCode=${errorCode ?: "none"}",
            )
        }
    }

    private fun validatePathSegment(segment: String, fieldName: String) {
        if (!SAFE_SEGMENT_REGEX.matches(segment)) {
            throw SupabaseStorageException.InvalidInput("Invalid $fieldName for storage object path.")
        }
    }

    private fun parseDeletedNames(bodyText: String): Set<String> {
        val trimmed = bodyText.trim()
        if (trimmed.isEmpty() || trimmed == "[]") return emptySet()
        return runCatching {
            json.decodeFromString<List<SupabaseDeletedObject>>(trimmed)
                .mapNotNull { it.name?.trim()?.takeIf(String::isNotEmpty) }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private class ProgressByteArrayRequestBody(
        private val bytes: ByteArray,
        private val contentType: MediaType,
        private val onProgress: (Float) -> Unit,
    ) : RequestBody() {
        override fun contentType(): MediaType = contentType
        override fun contentLength(): Long = bytes.size.toLong()
        override fun writeTo(sink: BufferedSink) {
            val total = bytes.size.toLong().coerceAtLeast(1L)
            var offset = 0
            val chunkSize = 16 * 1024
            while (offset < bytes.size) {
                val toWrite = minOf(chunkSize, bytes.size - offset)
                sink.write(bytes, offset, toWrite)
                offset += toWrite
                val fraction = (offset.toFloat() / total.toFloat()).coerceIn(0f, 0.95f)
                onProgress(fraction)
            }
        }
    }

    @Serializable
    private data class DeletePrefixesRequest(
        val prefixes: List<String>,
    )

    @Serializable
    private data class SupabaseDeletedObject(
        @SerialName("name") val name: String? = null,
    )

    @Serializable
    private data class ListPrefixRequest(
        val prefix: String,
        val limit: Int,
        val offset: Int,
    )

    @Serializable
    private data class SupabaseListEntry(
        @SerialName("name") val name: String? = null,
        @SerialName("id") val id: String? = null,
    )

    companion object {
        private const val TAG = "SupabaseStorage"
        private const val HEADER_APIKEY = "apikey"
        private const val HEADER_AUTHORIZATION = "Authorization"
        private const val HEADER_X_UPSERT = "x-upsert"
        private const val DELETE_BATCH_SIZE = 50
        private const val LIST_PAGE_SIZE = 100
        private val WEBP_MEDIA_TYPE = "image/webp".toMediaType()
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val SAFE_SEGMENT_REGEX = Regex("^[a-zA-Z0-9_-]{1,128}$")

        internal fun isValidWebpHeader(bytes: ByteArray): Boolean {
            if (bytes.size < 16) return false
            val riff = bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte()
            val webp = bytes[8] == 'W'.code.toByte() &&
                bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() &&
                bytes[11] == 'P'.code.toByte()
            return riff && webp
        }

        internal fun shouldRetryWithFreshToken(httpCode: Int, bodyText: String): Boolean {
            if (httpCode == 401) return true
            if (httpCode != 400 && httpCode != 403) return false
            val lower = bodyText.lowercase()
            return lower.contains("jwt") ||
                lower.contains("token is expired") ||
                lower.contains("token expired") ||
                lower.contains("invalid token") ||
                lower.contains("no suitable key")
        }

        internal fun isAuthTokenErrorBody(bodyText: String): Boolean {
            val lower = bodyText.lowercase()
            return lower.contains("invalidjwt") ||
                lower.contains("jwt") ||
                lower.contains("token is expired") ||
                lower.contains("token expired") ||
                lower.contains("invalid token") ||
                lower.contains("no suitable key") ||
                lower.contains("\"statuscode\":\"401\"") ||
                lower.contains("\"statuscode\":401")
        }

        internal fun isPolicyOrPermissionBody(bodyText: String): Boolean {
            val lower = bodyText.lowercase()
            return lower.contains("row-level security") ||
                lower.contains("unauthorized") ||
                lower.contains("forbidden") ||
                lower.contains("\"statuscode\":\"403\"") ||
                lower.contains("\"statuscode\":403")
        }

        internal fun extractSupabaseErrorCode(bodyText: String): String? {
            val trimmed = bodyText.trim()
            if (trimmed.isEmpty()) return null
            val root = runCatching { Json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull() ?: return null
            val rawCode = (root["error"] as? JsonPrimitive)?.contentOrNull
                ?: (root["code"] as? JsonPrimitive)?.contentOrNull
                ?: (root["statusCode"] as? JsonPrimitive)?.contentOrNull
            return rawCode
                ?.replace(Regex("[\\r\\n\\t]+"), " ")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.take(64)
        }

        internal fun isNotFoundBody(bodyText: String): Boolean {
            val lower = bodyText.lowercase()
            return lower.contains("not_found") ||
                lower.contains("object not found") ||
                lower.contains("\"statuscode\":\"404\"") ||
                lower.contains("\"statuscode\":404")
        }
    }
}
