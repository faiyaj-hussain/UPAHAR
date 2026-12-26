package com.example.domain.model

data class GiftCategory(
    val id: String,
    val name: String,
    val iconKey: String,
    val sortOrder: Int,
    val active: Boolean = true,
) {
    companion object {
        /**
         * PRD §6.6 seeded 8-category catalog.
         * Used as an immediate fallback if /categories has not yet been seeded on Firestore.
         */
        val DefaultCatalog: List<GiftCategory> = listOf(
            GiftCategory(id = "books", name = "Books & Study", iconKey = "books", sortOrder = 1),
            GiftCategory(id = "clothing", name = "Clothing", iconKey = "clothing", sortOrder = 2),
            GiftCategory(id = "electronics", name = "Electronics", iconKey = "electronics", sortOrder = 3),
            GiftCategory(id = "home_kitchen", name = "Home & Kitchen", iconKey = "home_kitchen", sortOrder = 4),
            GiftCategory(id = "furniture", name = "Furniture", iconKey = "furniture", sortOrder = 5),
            GiftCategory(id = "toys_kids", name = "Toys & Kids", iconKey = "toys_kids", sortOrder = 6),
            GiftCategory(id = "sports_outdoor", name = "Sports & Outdoor", iconKey = "sports_outdoor", sortOrder = 7),
            GiftCategory(id = "other", name = "Other", iconKey = "other", sortOrder = 8),
        )

        fun nameForId(id: String, categories: List<GiftCategory> = DefaultCatalog): String {
            return categories.firstOrNull { it.id == id }?.name
                ?: DefaultCatalog.firstOrNull { it.id == id }?.name
                ?: "Other"
        }
    }
}
