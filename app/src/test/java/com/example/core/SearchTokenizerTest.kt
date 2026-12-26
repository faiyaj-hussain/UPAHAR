package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTokenizerTest {

    @Test
    fun `tokenize normalizes lowercase and removes punctuation and duplicates`() {
        val tokens = SearchTokenizer.tokenize("Stainless-Steel Electric Kettle (1.5L) — kettle!")
        assertEquals(listOf("stainless", "steel", "electric", "kettle", "5l"), tokens)
    }

    @Test
    fun `tokenize preserves non-ASCII Unicode words`() {
        val tokens = SearchTokenizer.tokenize("किताब Study Book")
        assertTrue(tokens.contains("किताब"))
        assertTrue(tokens.contains("study"))
        assertTrue(tokens.contains("book"))
    }

    @Test
    fun `matchesQuery supports multi-word prefix matching and rejects mismatches`() {
        val titleLower = "wooden study desk lamp"
        val tokens = SearchTokenizer.tokenize(titleLower)

        assertTrue(SearchTokenizer.matchesQuery(titleLower, tokens, "desk lamp"))
        assertTrue(SearchTokenizer.matchesQuery(titleLower, tokens, "wood lam"))
        assertFalse(SearchTokenizer.matchesQuery(titleLower, tokens, "desk chair"))
    }
}
