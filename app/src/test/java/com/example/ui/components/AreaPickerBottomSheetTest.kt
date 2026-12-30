package com.example.ui.components

import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.data.location.LocationFailureReason
import com.example.ui.theme.UpaharTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AreaPickerBottomSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `resolvePermissionDenialReason distinguishes ask-again from permanent denial`() {
        assertEquals(
            LocationFailureReason.PERMISSION_DENIED,
            resolvePermissionDenialReason(canAskAgain = true),
        )
        assertEquals(
            LocationFailureReason.PERMISSION_PERMANENTLY_DENIED,
            resolvePermissionDenialReason(canAskAgain = false),
        )
    }

    @Test
    fun `settings intents target app details and location source settings cleanly`() {
        val appIntent = buildAppSettingsIntent("com.aistudio.upahar.nxqtvk")
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appIntent.action)
        assertEquals("package:com.aistudio.upahar.nxqtvk", appIntent.dataString)
        assertEquals(0, appIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)

        val locIntent = buildLocationSettingsIntent()
        assertEquals(Settings.ACTION_LOCATION_SOURCE_SETTINGS, locIntent.action)
        assertEquals(0, locIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test
    fun `shows Allow permission action when permission is denied`() {
        renderSheet(LocationFailureReason.PERMISSION_DENIED)
        composeRule.onNodeWithTag("area_picker_error_card").assertIsDisplayed()
        composeRule.onNodeWithTag("area_picker_action_ask_again").assertIsDisplayed()
    }

    @Test
    fun `shows Open app settings action when permission is permanently denied`() {
        renderSheet(LocationFailureReason.PERMISSION_PERMANENTLY_DENIED)
        composeRule.onNodeWithTag("area_picker_error_card").assertIsDisplayed()
        composeRule.onNodeWithTag("area_picker_action_open_app_settings").assertIsDisplayed()
    }

    @Test
    fun `shows Open location settings action when phone location is off`() {
        renderSheet(LocationFailureReason.LOCATION_SERVICES_OFF)
        composeRule.onNodeWithTag("area_picker_error_card").assertIsDisplayed()
        composeRule.onNodeWithTag("area_picker_action_open_location_settings").assertIsDisplayed()
    }

    @Test
    fun `shows Retry action on timeout and no fix`() {
        renderSheet(LocationFailureReason.TIMEOUT)
        composeRule.onNodeWithTag("area_picker_error_card").assertIsDisplayed()
        composeRule.onNodeWithTag("area_picker_action_retry").assertIsDisplayed()
    }

    private fun renderSheet(reason: LocationFailureReason?) {
        composeRule.setContent {
            UpaharTheme {
                AreaPickerBottomSheet(
                    currentAreaLabel = "Hetauda Central",
                    currentRadiusKm = 5,
                    showRadiusPicker = true,
                    isLocating = false,
                    locationFailureReason = reason,
                    onDismiss = {},
                    onRequestCurrentLocation = {},
                    onPermissionDenied = {},
                    onSelectPreset = {},
                    onSelectRadius = {},
                )
            }
        }
        composeRule.waitForIdle()
    }
}
