package com.example.core

/**
 * Centralized, configurable product defaults from UPAHAR_PRD.md.
 * Kept configurable so pilot validation can adjust radius, coarsening, or expiry cleanly without schema changes.
 */
object AppConfig {
    const val DEFAULT_RADIUS_KM: Int = 5
    val RADIUS_OPTIONS_KM: List<Int> = listOf(1, 3, 5, 10, 20)

    const val COORDINATE_COARSEN_DECIMALS: Int = 2
    const val GEOHASH_STORE_PRECISION: Int = 6

    const val RESERVATION_EXPIRY_HOURS: Int = 72

    // Public legal & account deletion pages (hosted via Firebase Hosting public/ directory)
    const val PRIVACY_POLICY_URL: String = "https://gen-lang-client-0520683513.web.app/privacy.html"
    const val TERMS_OF_SERVICE_URL: String = "https://gen-lang-client-0520683513.web.app/terms.html"
    const val ACCOUNT_DELETION_URL: String = "https://gen-lang-client-0520683513.web.app/account-deletion.html"
    const val DISPLAY_NAME_MIN_LENGTH: Int = 2
    const val DISPLAY_NAME_MAX_LENGTH: Int = 60
    const val AREA_LABEL_MAX_LENGTH: Int = 80
    const val REQUEST_NOTE_MIN_LENGTH: Int = 10
    const val REQUEST_NOTE_MAX_LENGTH: Int = 300

    const val LISTING_TITLE_MIN_LENGTH: Int = 3
    const val LISTING_TITLE_MAX_LENGTH: Int = 80
    const val LISTING_DESCRIPTION_MIN_LENGTH: Int = 10
    const val LISTING_DESCRIPTION_MAX_LENGTH: Int = 1000
    const val LISTING_AREA_MIN_LENGTH: Int = 2
    const val LISTING_AREA_MAX_LENGTH: Int = 80

    const val MIN_LISTING_PHOTOS: Int = 1
    const val MAX_LISTING_PHOTOS: Int = 5
    const val MAX_PHOTO_EDGE_PX: Int = 1080
    const val MAX_PHOTO_BYTES: Int = 5 * 1024 * 1024
    const val MAX_SEARCH_TOKENS: Int = 20
    const val FEED_PAGE_SIZE: Int = 20
}
