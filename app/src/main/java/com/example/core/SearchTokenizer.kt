package com.example.core

import java.util.Locale

/**
 * Normalizes listing titles and user search queries into lowercase keyword tokens.
 * MVP search is explicitly token-based (no full-text stemming, synonyms, or typo tolerance).
 */
object SearchTokenizer {
    // Include \p{M} (Unicode combining & spacing marks) so Devanagari/Indic vowel signs stay intact
    private val splitRegex = Regex("[^\\p{L}\\p{M}\\p{Nd}]+")

    fun tokenize(text: String, maxTokens: Int = AppConfig.MAX_SEARCH_TOKENS): List<String> {
        val normalized = text.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return emptyList()

        val rawParts = splitRegex.split(normalized)
            .map { it.trim().take(30) }
            .filter { it.length >= 2 }
            .distinct()

        return if (rawParts.isNotEmpty()) {
            rawParts.take(maxTokens)
        } else {
            // Fallback for very short titles (e.g. "A B C") so searchTokens always has >= 1 token
            listOf(normalized.take(30))
        }
    }

    fun matchesQuery(
        titleLower: String,
        searchTokens: List<String>,
        query: String,
    ): Boolean {
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return true
        return queryTokens.all { q ->
            titleLower.contains(q) || searchTokens.any { token -> token.startsWith(q) }
        }
    }
}
