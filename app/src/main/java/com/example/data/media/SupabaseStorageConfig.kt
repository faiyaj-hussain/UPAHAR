package com.example.data.media

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Immutable, validated Supabase Storage configuration for the private UPAHAR listing bucket.
 *
 * Enforces strict HTTPS host and authenticated-path boundaries so Firebase ID tokens and
 * Supabase publishable keys are never sent to unrelated hosts or public endpoints.
 */
data class SupabaseStorageConfig(
    val baseUrl: String,
    val host: String,
    val port: Int = 443,
    val bucket: String,
    val publishableKey: String,
) {
    val authenticatedObjectPrefix: String
        get() = "/storage/v1/object/authenticated/$bucket/"

    fun buildUploadUrl(objectPath: String): String {
        val sanitized = normalizeObjectPath(objectPath)
            ?: throw IllegalArgumentException("Invalid Supabase object path.")
        val base = baseUrl.toHttpUrlOrNull()
            ?: throw IllegalStateException("Invalid Supabase base URL.")
        val builder = base.newBuilder()
            .addPathSegment("storage")
            .addPathSegment("v1")
            .addPathSegment("object")
            .addPathSegment(bucket)
        sanitized.split('/').forEach { segment ->
            builder.addPathSegment(segment)
        }
        return builder.build().toString()
    }

    fun buildAuthenticatedObjectUrl(objectPath: String): String {
        val sanitized = normalizeObjectPath(objectPath)
            ?: throw IllegalArgumentException("Invalid Supabase object path.")
        val base = baseUrl.toHttpUrlOrNull()
            ?: throw IllegalStateException("Invalid Supabase base URL.")
        val builder = base.newBuilder()
            .addPathSegment("storage")
            .addPathSegment("v1")
            .addPathSegment("object")
            .addPathSegment("authenticated")
            .addPathSegment(bucket)
        sanitized.split('/').forEach { segment ->
            builder.addPathSegment(segment)
        }
        return builder.build().toString()
    }

    fun buildDeleteBucketUrl(): String = "$baseUrl/storage/v1/object/$bucket"

    fun buildListBucketUrl(): String = "$baseUrl/storage/v1/object/list/$bucket"

    /**
     * Returns true ONLY when [url] targets this exact Supabase HTTPS host/port and the
     * private authenticated object endpoint for [bucket].
     */
    fun isAuthenticatedStorageUrl(url: HttpUrl): Boolean {
        if (!url.scheme.equals("https", ignoreCase = true)) return false
        if (!url.host.equals(host, ignoreCase = true)) return false
        if (url.port != port) return false
        if (!url.encodedPath.startsWith(authenticatedObjectPrefix)) return false
        val remaining = url.encodedPath.removePrefix(authenticatedObjectPrefix)
        return remaining.isNotBlank() && !remaining.contains("..")
    }

    /**
     * Extracts the bucket-relative object path (`{firebaseUid}/{itemId}/{imageId}.webp`) from
     * a canonical authenticated Supabase Storage URL, or returns null if the URL does not belong
     * to this Supabase host and private bucket.
     */
    fun extractObjectPathFromAuthenticatedUrl(urlString: String): String? {
        val parsed = urlString.trim().toHttpUrlOrNull() ?: return null
        if (!isAuthenticatedStorageUrl(parsed)) return null
        val segments = parsed.pathSegments
        // Expected segments: ["storage", "v1", "object", "authenticated", bucket, ...objectPathSegments]
        if (segments.size < 6) return null
        if (segments[0] != "storage" ||
            segments[1] != "v1" ||
            segments[2] != "object" ||
            segments[3] != "authenticated" ||
            segments[4] != bucket
        ) {
            return null
        }
        val objectSegments = segments.subList(5, segments.size)
        if (objectSegments.any { it.isBlank() || it == "." || it == ".." }) return null
        return objectSegments.joinToString("/")
    }

    override fun toString(): String =
        "SupabaseStorageConfig(host=$host, port=$port, bucket=$bucket, publishableKey=[REDACTED])"

    companion object {
        fun normalizeObjectPath(rawPath: String): String? {
            val trimmed = rawPath.trim().trimStart('/')
            if (trimmed.isEmpty()) return null
            val segments = trimmed.split('/')
            if (segments.any { it.isBlank() || it == "." || it == ".." }) return null
            return segments.joinToString("/")
        }
    }
}
