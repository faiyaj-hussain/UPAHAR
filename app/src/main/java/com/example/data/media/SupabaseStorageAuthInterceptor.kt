package com.example.data.media

import com.example.data.auth.FirebaseIdTokenProvider
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * Strictly scoped OkHttp interceptor for Coil 3 authenticated private image downloads.
 *
 * Authentication headers (`apikey` and `Authorization: Bearer <Firebase ID token>`) are attached
 * ONLY when the request matches ALL of:
 * 1. `https` scheme
 * 2. Exact configured Supabase host and port
 * 3. Path starting with `/storage/v1/object/authenticated/{bucket}/`
 *
 * Unrelated hosts (e.g. Google user avatar URLs, legacy URLs, or external CDNs) pass through
 * untouched and NEVER receive Firebase ID tokens or Supabase keys.
 *
 * On HTTP 401 or JWT-expiry rejection, force-refreshes the Firebase ID token once and retries.
 */
class SupabaseStorageAuthInterceptor(
    private val config: SupabaseStorageConfig?,
    private val tokenProvider: FirebaseIdTokenProvider,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val activeConfig = config ?: return chain.proceed(originalRequest)

        if (!activeConfig.isAuthenticatedStorageUrl(originalRequest.url)) {
            return chain.proceed(originalRequest)
        }

        val initialToken = runBlocking { tokenProvider.getIdToken(forceRefresh = false) }
            .getOrElse { error ->
                throw IOException("Authentication required to load private listing photo.", error)
            }

        val firstRequest = originalRequest.newBuilder()
            .header(HEADER_APIKEY, activeConfig.publishableKey)
            .header(HEADER_AUTHORIZATION, "Bearer $initialToken")
            .build()

        val firstResponse = chain.proceed(firstRequest)
        val shouldRetry = if (firstResponse.code == 401) {
            true
        } else if (firstResponse.code == 400 || firstResponse.code == 403) {
            val peekedBody = runCatching { firstResponse.peekBody(MAX_ERROR_PEEK_BYTES).string() }
                .getOrDefault("")
            SupabaseListingStorageDataSource.shouldRetryWithFreshToken(firstResponse.code, peekedBody)
        } else {
            false
        }

        if (!shouldRetry) {
            return firstResponse
        }

        val refreshedToken = runBlocking { tokenProvider.getIdToken(forceRefresh = true) }
            .getOrNull()
            ?: return firstResponse

        firstResponse.close()

        val retryRequest = originalRequest.newBuilder()
            .header(HEADER_APIKEY, activeConfig.publishableKey)
            .header(HEADER_AUTHORIZATION, "Bearer $refreshedToken")
            .build()

        return chain.proceed(retryRequest)
    }

    private companion object {
        const val HEADER_APIKEY = "apikey"
        const val HEADER_AUTHORIZATION = "Authorization"
        const val MAX_ERROR_PEEK_BYTES = 4096L
    }
}

/**
 * Defense-in-depth OkHttp network interceptor ensuring `Authorization` and `apikey` headers can
 * never be transmitted over the wire to any host/path outside the configured Supabase authenticated
 * object endpoint (for example, if a server ever returned a cross-host HTTP 302 redirect).
 */
class SupabaseCredentialScopeNetworkInterceptor(
    private val config: SupabaseStorageConfig?,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val activeConfig = config
        if (activeConfig != null && !activeConfig.isAuthenticatedStorageUrl(request.url)) {
            if (request.header("apikey") != null || request.header("Authorization") != null) {
                val stripped = request.newBuilder()
                    .removeHeader("apikey")
                    .removeHeader("Authorization")
                    .build()
                return chain.proceed(stripped)
            }
        }
        return chain.proceed(request)
    }
}
