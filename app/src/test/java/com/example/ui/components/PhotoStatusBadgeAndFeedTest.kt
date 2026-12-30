package com.example.ui.components

import com.example.data.repository.ItemRepositoryImpl
import com.example.domain.model.DiscoveryFilter
import com.example.domain.model.DiscoverySortOrder
import com.example.domain.model.GiftItem
import com.example.domain.model.ItemCondition
import com.example.domain.model.ItemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoStatusBadgeAndFeedTest {

    private val nowMillis = 1_770_000_000_000L
    private val oneHourMillis = 60L * 60L * 1000L

    @Test
    fun `reserved item always resolves to RESERVED badge even when posted within 48 hours`() {
        val recentReserved = PhotoStatusBadgeRules.resolve(
            status = ItemStatus.RESERVED,
            createdAtEpochMillis = nowMillis - oneHourMillis,
            nowEpochMillis = nowMillis,
        )
        val olderReserved = PhotoStatusBadgeRules.resolve(
            status = ItemStatus.RESERVED,
            createdAtEpochMillis = nowMillis - (PhotoStatusBadgeRules.NEW_WINDOW_MILLIS + oneHourMillis),
            nowEpochMillis = nowMillis,
        )
        val nullTimestampReserved = PhotoStatusBadgeRules.resolve(
            status = ItemStatus.RESERVED,
            createdAtEpochMillis = null,
            nowEpochMillis = nowMillis,
        )

        assertEquals(PhotoStatusBadgeKind.RESERVED, recentReserved)
        assertEquals(PhotoStatusBadgeKind.RESERVED, olderReserved)
        assertEquals(PhotoStatusBadgeKind.RESERVED, nullTimestampReserved)
    }

    @Test
    fun `available item within 48 hours resolves to NEW badge including exact boundary`() {
        assertEquals(
            PhotoStatusBadgeKind.NEW,
            PhotoStatusBadgeRules.resolve(
                status = ItemStatus.AVAILABLE,
                createdAtEpochMillis = nowMillis,
                nowEpochMillis = nowMillis,
            ),
        )
        assertEquals(
            PhotoStatusBadgeKind.NEW,
            PhotoStatusBadgeRules.resolve(
                status = ItemStatus.AVAILABLE,
                createdAtEpochMillis = nowMillis - (PhotoStatusBadgeRules.NEW_WINDOW_MILLIS - oneHourMillis),
                nowEpochMillis = nowMillis,
            ),
        )
        assertEquals(
            PhotoStatusBadgeKind.NEW,
            PhotoStatusBadgeRules.resolve(
                status = ItemStatus.AVAILABLE,
                createdAtEpochMillis = nowMillis - PhotoStatusBadgeRules.NEW_WINDOW_MILLIS,
                nowEpochMillis = nowMillis,
            ),
        )
        // Slight future server clock skew should still treat freshly created item as New
        assertEquals(
            PhotoStatusBadgeKind.NEW,
            PhotoStatusBadgeRules.resolve(
                status = ItemStatus.AVAILABLE,
                createdAtEpochMillis = nowMillis + 30_000L,
                nowEpochMillis = nowMillis,
            ),
        )
    }

    @Test
    fun `available item older than 48 hours or missing timestamp has no photo badge`() {
        assertNull(
            PhotoStatusBadgeRules.resolve(
                status = ItemStatus.AVAILABLE,
                createdAtEpochMillis = nowMillis - PhotoStatusBadgeRules.NEW_WINDOW_MILLIS - 1L,
                nowEpochMillis = nowMillis,
            ),
        )
        assertNull(
            PhotoStatusBadgeRules.resolve(
                status = ItemStatus.AVAILABLE,
                createdAtEpochMillis = null,
                nowEpochMillis = nowMillis,
            ),
        )
    }

    @Test
    fun `given and removed items never resolve a photo badge even if recent`() {
        assertNull(
            PhotoStatusBadgeRules.resolve(
                status = ItemStatus.GIVEN,
                createdAtEpochMillis = nowMillis - oneHourMillis,
                nowEpochMillis = nowMillis,
            ),
        )
        assertNull(
            PhotoStatusBadgeRules.resolve(
                status = ItemStatus.REMOVED,
                createdAtEpochMillis = nowMillis - oneHourMillis,
                nowEpochMillis = nowMillis,
            ),
        )
    }

    @Test
    fun `below-photo status chip is suppressed only when Reserved badge is already on the photo`() {
        assertFalse(PhotoStatusBadgeRules.shouldShowBelowPhotoStatusChip(PhotoStatusBadgeKind.RESERVED))
        assertTrue(PhotoStatusBadgeRules.shouldShowBelowPhotoStatusChip(PhotoStatusBadgeKind.NEW))
        assertTrue(PhotoStatusBadgeRules.shouldShowBelowPhotoStatusChip(null))
    }

    @Test
    fun `home feed query wire statuses include only available and reserved`() {
        assertEquals(
            listOf("available", "reserved"),
            ItemRepositoryImpl.HOME_FEED_STATUS_WIRE_VALUES,
        )
    }

    @Test
    fun `home feed client filter keeps available and reserved items and hides given and removed`() {
        val rawItems = listOf(
            sampleItem(id = "avail-1", status = ItemStatus.AVAILABLE, createdAt = nowMillis - 1000L),
            sampleItem(id = "res-1", status = ItemStatus.RESERVED, createdAt = nowMillis - 2000L),
            sampleItem(id = "given-1", status = ItemStatus.GIVEN, createdAt = nowMillis - 500L),
            sampleItem(id = "removed-1", status = ItemStatus.REMOVED, createdAt = nowMillis - 200L),
        )

        val result = ItemRepositoryImpl.filterAndSortHomeFeedItems(
            rawItems = rawItems,
            filter = DiscoveryFilter(
                centerLat = 27.43,
                centerLng = 85.03,
                radiusKm = 10,
                sortOrder = DiscoverySortOrder.MOST_RECENT,
            ),
        )

        assertEquals(listOf("avail-1", "res-1"), result.map { it.item.id })
    }

    private fun sampleItem(
        id: String,
        status: ItemStatus,
        createdAt: Long,
    ): GiftItem = GiftItem(
        id = id,
        ownerId = "owner-1",
        ownerName = "Asha",
        ownerPhotoUrl = null,
        title = "Study Desk $id",
        titleLower = "study desk $id",
        searchTokens = listOf("study", "desk", id),
        description = "Clean wooden study desk",
        categoryId = "furniture",
        condition = ItemCondition.GOOD,
        areaLabel = "Hetauda Central",
        latitudeApprox = 27.43,
        longitudeApprox = 85.03,
        geohash = "tuut75",
        photoUrls = listOf("https://example.com/$id.webp"),
        status = status,
        selectedRequestId = if (status == ItemStatus.RESERVED) "req-1" else null,
        selectedRecipientId = if (status == ItemStatus.RESERVED) "rec-1" else null,
        reservationExpiresAtEpochMillis = if (status == ItemStatus.RESERVED) nowMillis + oneHourMillis else null,
        requestCount = 1,
        createdAtEpochMillis = createdAt,
        updatedAtEpochMillis = createdAt,
    )
}
