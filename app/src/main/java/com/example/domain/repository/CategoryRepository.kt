package com.example.domain.repository

import com.example.domain.model.GiftCategory
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    fun observeActiveCategories(): Flow<List<GiftCategory>>
}
