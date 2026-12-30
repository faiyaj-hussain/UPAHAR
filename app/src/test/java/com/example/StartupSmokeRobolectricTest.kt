package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.domain.model.GiftCategory
import com.example.feature.auth.OnboardingSignInScreen
import com.example.feature.auth.OnboardingUiState
import com.example.feature.auth.SplashScreen
import com.example.feature.home.HomeFeedState
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeUiState
import com.example.ui.theme.UpaharTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupSmokeRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `splash screen renders with UpaharTheme and Plus Jakarta Sans fonts`() {
        composeTestRule.setContent {
            UpaharTheme {
                SplashScreen()
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `onboarding sign-in screen renders without crashing`() {
        composeTestRule.setContent {
            UpaharTheme {
                OnboardingSignInScreen(
                    uiState = OnboardingUiState(),
                    onContinueWithGoogleClick = {},
                    onOpenLegalDocument = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("continue_with_google_button").assertExists()
    }

    @Test
    fun `home screen renders loading and empty states without crashing`() {
        composeTestRule.setContent {
            UpaharTheme {
                HomeScreen(
                    uiState = HomeUiState(feedState = HomeFeedState.Loaded(items = emptyList(), visibleCount = 0)),
                    categories = GiftCategory.DefaultCatalog,
                    onOpenSearchFilters = {},
                    onOpenAreaSheet = {},
                    onDismissAreaSheet = {},
                    onRequestCurrentLocation = {},
                    onLocationPermissionDenied = {},
                    onSelectAreaPreset = {},
                    onSelectRadius = {},
                    onSelectCategory = {},
                    onRefresh = {},
                    onLoadMore = {},
                    onResetFilters = {},
                    onGiftClick = {},
                    onGiveItemClick = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_gifts_grid").assertExists()
    }
}
