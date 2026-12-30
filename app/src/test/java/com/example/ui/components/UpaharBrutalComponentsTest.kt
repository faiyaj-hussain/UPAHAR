package com.example.ui.components

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class UpaharBrutalComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `primary and secondary buttons preserve full 52dp and 48dp body heights outside shadow space`() {
        var primaryClicks = 0
        var secondaryClicks = 0

        composeRule.setContent {
            UpaharTheme {
                androidx.compose.foundation.layout.Column {
                    UpaharButtonPrimary(
                        text = "Publish gift",
                        onClick = { primaryClicks++ },
                        modifier = Modifier.testTag("test_primary_btn"),
                    )
                    UpaharButtonSecondary(
                        text = "Cancel draft",
                        onClick = { secondaryClicks++ },
                        modifier = Modifier.testTag("test_secondary_btn"),
                    )
                    UpaharButtonPrimary(
                        text = "Disabled action",
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.testTag("test_disabled_btn"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Outer height includes 4dp shadow clearance + full 52dp / 48dp button body
        composeRule.onNodeWithTag("test_primary_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(UpaharDimens.PrimaryButtonHeight + UpaharDimens.BrutalShadowOffset)
            .performClick()

        composeRule.onNodeWithTag("test_secondary_btn")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(UpaharDimens.MinTouchTarget + UpaharDimens.BrutalShadowOffset)
            .performClick()

        composeRule.onNodeWithTag("test_disabled_btn")
            .assertIsDisplayed()
            .assertIsNotEnabled()

        assertEquals(1, primaryClicks)
        assertEquals(1, secondaryClicks)
    }

    @Test
    fun `selectable chip preserves at least 48dp touch target and reports selected semantics`() {
        var clicks = 0

        composeRule.setContent {
            UpaharTheme {
                UpaharSelectableChip(
                    label = "Books",
                    selected = true,
                    onClick = { clicks++ },
                    modifier = Modifier.testTag("test_chip_books"),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("test_chip_books")
            .assertIsDisplayed()
            .assertIsSelected()
            .assertHeightIsAtLeast(UpaharDimens.MinTouchTarget)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `bottom nav bar preserves 48dp touch targets, testTags, and selected state`() {
        var selectedTab = "home"

        composeRule.setContent {
            UpaharTheme {
                UpaharBottomNavBar(
                    items = listOf(
                        UpaharBottomNavItem(
                            label = "Home",
                            icon = Icons.Outlined.Home,
                            selected = selectedTab == "home",
                            testTag = "nav_tab_home",
                            onClick = { selectedTab = "home" },
                        ),
                        UpaharBottomNavItem(
                            label = "Profile",
                            icon = Icons.Outlined.Person,
                            selected = selectedTab == "profile",
                            testTag = "nav_tab_profile",
                            onClick = { selectedTab = "profile" },
                        ),
                    ),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_tab_home")
            .assertIsDisplayed()
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag("nav_tab_profile")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals("profile", selectedTab)
    }

    @Test
    fun `confirm dialog displays title, message, confirm, and cancel actions`() {
        var confirmed = false
        var dismissed = false

        composeRule.setContent {
            UpaharTheme {
                UpaharConfirmDialog(
                    title = "Remove gift?",
                    message = "This hides the listing from nearby neighbors.",
                    confirmLabel = "Remove",
                    onConfirm = { confirmed = true },
                    onDismiss = { dismissed = true },
                    isDestructive = true,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Remove gift?").assertIsDisplayed()
        composeRule.onNodeWithText("This hides the listing from nearby neighbors.").assertIsDisplayed()
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        assertEquals(true, confirmed)
        assertEquals(true, dismissed)
    }
}
