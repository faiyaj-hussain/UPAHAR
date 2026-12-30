package com.example.feature.listing

import android.app.Application
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.domain.model.DiscoveredGiftItem
import com.example.domain.model.GiftItem
import com.example.domain.model.ItemCondition
import com.example.domain.model.ItemStatus
import com.example.ui.components.PhotoStatusBadgeRules
import com.example.ui.components.UpaharGiftCard
import com.example.ui.theme.UpaharTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class PhotoTagsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val nowMillis = 1_770_000_000_000L
    private val oneHourMillis = 60L * 60L * 1000L

    @Test
    fun `home card for reserved item shows Reserved badge, dim overlay, distance pill, and no New badge`() {
        val item = sampleItem(
            id = "item_res",
            status = ItemStatus.RESERVED,
            createdAt = nowMillis - oneHourMillis,
        )

        composeRule.setContent {
            UpaharTheme {
                UpaharGiftCard(
                    entry = DiscoveredGiftItem(item = item, distanceKm = 1.4),
                    onClick = {},
                    nowEpochMillis = nowMillis,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gift_card_status_badge_item_res", useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText("Reserved")))
        composeRule.onNodeWithTag("gift_card_reserved_dim_item_res", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("gift_card_distance_pill_item_res", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("New", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `home card for new available item shows New badge without dim overlay and keeps distance pill`() {
        val item = sampleItem(
            id = "item_new",
            status = ItemStatus.AVAILABLE,
            createdAt = nowMillis - (12L * oneHourMillis),
        )

        composeRule.setContent {
            UpaharTheme {
                UpaharGiftCard(
                    entry = DiscoveredGiftItem(item = item, distanceKm = 2.0),
                    onClick = {},
                    nowEpochMillis = nowMillis,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gift_card_status_badge_item_new", useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText("New")))
        composeRule.onNodeWithTag("gift_card_reserved_dim_item_new", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag("gift_card_distance_pill_item_new", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `home card for older available item shows no status badge and no dim overlay`() {
        val item = sampleItem(
            id = "item_old",
            status = ItemStatus.AVAILABLE,
            createdAt = nowMillis - PhotoStatusBadgeRules.NEW_WINDOW_MILLIS - oneHourMillis,
        )

        composeRule.setContent {
            UpaharTheme {
                UpaharGiftCard(
                    entry = DiscoveredGiftItem(item = item, distanceKm = 3.2),
                    onClick = {},
                    nowEpochMillis = nowMillis,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gift_card_status_badge_item_old", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag("gift_card_reserved_dim_item_old", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag("gift_card_distance_pill_item_old", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `gift detail for reserved item shows photo badge and dim, hides duplicate chip below, and blocks requesting`() {
        val item = sampleItem(
            id = "detail_res",
            status = ItemStatus.RESERVED,
            createdAt = nowMillis - oneHourMillis,
        )

        composeRule.setContent {
            UpaharTheme {
                GiftDetailScreen(
                    uiState = GiftDetailUiState.Loaded(
                        item = item,
                        ownerProfile = null,
                        categoryName = "Books & Study",
                        distanceKm = 1.2,
                        isOwner = false,
                        userRequest = null,
                    ),
                    actionState = GiftDetailActionState(),
                    onRetry = {},
                    onEditClick = {},
                    onConfirmSoftRemove = {},
                    onRequestGiftClick = {},
                    onReviewRequestsClick = {},
                    onOpenContactExchange = { _, _ -> },
                    onCancelOwnRequest = {},
                    onConfirmHandoff = {},
                    onSubmitReport = { _, _ -> },
                    onBlockOwner = { _, _ -> },
                    onOpenBlockedUsers = {},
                    onNavigateBack = {},
                    nowEpochMillis = nowMillis,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gift_detail_photo_status_badge", useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText("Reserved")))
        composeRule.onNodeWithTag("gift_detail_reserved_dim", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("gift_detail_below_status_chip", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag("gift_detail_request_button").assertDoesNotExist()
        composeRule.onNodeWithTag("gift_detail_unavailable_notice").assertIsDisplayed()
    }

    @Test
    fun `gift detail for new available item shows New badge without dim and allows requesting`() {
        val item = sampleItem(
            id = "detail_new",
            status = ItemStatus.AVAILABLE,
            createdAt = nowMillis - (2L * oneHourMillis),
        )

        composeRule.setContent {
            UpaharTheme {
                GiftDetailScreen(
                    uiState = GiftDetailUiState.Loaded(
                        item = item,
                        ownerProfile = null,
                        categoryName = "Books & Study",
                        distanceKm = 1.2,
                        isOwner = false,
                        userRequest = null,
                    ),
                    actionState = GiftDetailActionState(),
                    onRetry = {},
                    onEditClick = {},
                    onConfirmSoftRemove = {},
                    onRequestGiftClick = {},
                    onReviewRequestsClick = {},
                    onOpenContactExchange = { _, _ -> },
                    onCancelOwnRequest = {},
                    onConfirmHandoff = {},
                    onSubmitReport = { _, _ -> },
                    onBlockOwner = { _, _ -> },
                    onOpenBlockedUsers = {},
                    onNavigateBack = {},
                    nowEpochMillis = nowMillis,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gift_detail_photo_status_badge", useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText("New")))
        composeRule.onNodeWithTag("gift_detail_reserved_dim", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag("gift_detail_below_status_chip", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("gift_detail_request_button").assertIsDisplayed()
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
        title = "Physics Textbook",
        titleLower = "physics textbook",
        searchTokens = listOf("physics", "textbook"),
        description = "Clean textbook with no torn pages.",
        categoryId = "books",
        condition = ItemCondition.GOOD,
        areaLabel = "Hetauda Central",
        latitudeApprox = 27.43,
        longitudeApprox = 85.03,
        geohash = "tuut75",
        photoUrls = emptyList(),
        status = status,
        selectedRequestId = if (status == ItemStatus.RESERVED) "req-1" else null,
        selectedRecipientId = if (status == ItemStatus.RESERVED) "rec-1" else null,
        reservationExpiresAtEpochMillis = if (status == ItemStatus.RESERVED) nowMillis + (24L * oneHourMillis) else null,
        requestCount = 1,
        createdAtEpochMillis = createdAt,
        updatedAtEpochMillis = createdAt,
    )
}
