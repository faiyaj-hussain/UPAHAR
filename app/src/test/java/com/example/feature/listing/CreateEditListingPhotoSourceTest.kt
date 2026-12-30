package com.example.feature.listing

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.domain.model.GiftCategory
import com.example.domain.model.ListingPhotoInput
import com.example.ui.theme.UpaharTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class CreateEditListingPhotoSourceTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `tapping Add photo opens sheet with Take photo and Choose from gallery and handles no camera app`() {
        composeRule.setContent {
            UpaharTheme {
                CreateEditListingScreen(
                    uiState = CreateEditListingUiState(),
                    categories = GiftCategory.DefaultCatalog,
                    onTitleChange = {},
                    onDescriptionChange = {},
                    onCategorySelect = {},
                    onConditionSelect = {},
                    onPhotosPicked = {},
                    onRemovePhoto = {},
                    onOpenAreaSheet = {},
                    onDismissAreaSheet = {},
                    onRequestCurrentLocation = {},
                    onLocationPermissionDenied = {},
                    onSelectAreaPreset = {},
                    onSubmit = {},
                    onNavigateBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("listing_add_photo_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("listing_photo_source_camera").assertIsDisplayed()
        composeRule.onNodeWithTag("listing_photo_source_gallery").assertIsDisplayed()

        // Default Robolectric environment has no camera app; tapping Take photo should show friendly error
        composeRule.onNodeWithTag("listing_photo_source_camera").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("listing_camera_error_text").assertIsDisplayed()
    }

    @Test
    fun `add photo button is hidden once 5 photo limit is reached`() {
        val fivePhotos = List(5) { idx -> ListingPhotoInput.ExistingUrl("https://example.com/p$idx.webp") }
        val state = CreateEditListingUiState(photos = fivePhotos)
        assertEquals(0, state.remainingPhotoSlots)

        composeRule.setContent {
            UpaharTheme {
                CreateEditListingScreen(
                    uiState = state,
                    categories = GiftCategory.DefaultCatalog,
                    onTitleChange = {},
                    onDescriptionChange = {},
                    onCategorySelect = {},
                    onConditionSelect = {},
                    onPhotosPicked = {},
                    onRemovePhoto = {},
                    onOpenAreaSheet = {},
                    onDismissAreaSheet = {},
                    onRequestCurrentLocation = {},
                    onLocationPermissionDenied = {},
                    onSelectAreaPreset = {},
                    onSubmit = {},
                    onNavigateBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("listing_add_photo_button").assertDoesNotExist()
    }
}
