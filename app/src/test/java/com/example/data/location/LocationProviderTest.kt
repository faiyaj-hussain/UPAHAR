package com.example.data.location

import android.app.Application
import android.location.Location
import com.example.core.GeohashUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class LocationProviderTest {

    @Test
    fun `returns PERMISSION_DENIED and logs reason without coordinates when coarse permission is missing`() = runTest {
        val logs = mutableListOf<String>()
        var locationFetchInvoked = false
        val provider = LocationProvider(
            permissionChecker = { false },
            locationEnabledChecker = { true },
            fetchCurrentLocation = {
                locationFetchInvoked = true
                null
            },
            fetchLastKnownLocation = { null },
            reverseGeocode = { _, _ -> "Hetauda" },
            debugLogger = { logs.add(it) },
        )

        val result = provider.fetchApproximateLocation()

        assertTrue(result.isFailure)
        assertEquals(LocationFailureReason.PERMISSION_DENIED, result.exceptionOrNull()!!.toLocationFailureReason())
        assertFalse("Should not invoke location fetch without permission", locationFetchInvoked)
        assertTrue(logs.any { it.contains("PERMISSION_DENIED") })
    }

    @Test
    fun `returns LOCATION_SERVICES_OFF when device location toggle is disabled`() = runTest {
        val logs = mutableListOf<String>()
        var locationFetchInvoked = false
        val provider = LocationProvider(
            permissionChecker = { true },
            locationEnabledChecker = { false },
            fetchCurrentLocation = {
                locationFetchInvoked = true
                null
            },
            fetchLastKnownLocation = { null },
            reverseGeocode = { _, _ -> "Hetauda" },
            debugLogger = { logs.add(it) },
        )

        val result = provider.fetchApproximateLocation()

        assertTrue(result.isFailure)
        assertEquals(LocationFailureReason.LOCATION_SERVICES_OFF, result.exceptionOrNull()!!.toLocationFailureReason())
        assertFalse("Should not invoke location fetch when device location is off", locationFetchInvoked)
        assertTrue(logs.any { it.contains("LOCATION_SERVICES_OFF") })
    }

    @Test
    fun `times out after configured duration, cancels token, and returns TIMEOUT when no fallback fix exists`() = runTest {
        val logs = mutableListOf<String>()
        var capturedToken: com.google.android.gms.tasks.CancellationToken? = null
        val provider = LocationProvider(
            permissionChecker = { true },
            locationEnabledChecker = { true },
            fetchCurrentLocation = { token ->
                capturedToken = token
                delay(LocationProvider.LOCATION_TIMEOUT_MS + 5_000L)
                null
            },
            fetchLastKnownLocation = { null },
            reverseGeocode = { _, _ -> "Hetauda" },
            timeoutMs = LocationProvider.LOCATION_TIMEOUT_MS,
            debugLogger = { logs.add(it) },
        )

        val result = provider.fetchApproximateLocation()

        assertTrue(result.isFailure)
        assertEquals(LocationFailureReason.TIMEOUT, result.exceptionOrNull()!!.toLocationFailureReason())
        assertTrue("CancellationToken must be cancelled on timeout", capturedToken?.isCancellationRequested == true)
        assertTrue(logs.any { it.contains("TIMEOUT") })
    }

    @Test
    fun `falls back to last known location after timeout and coarsens coordinates`() = runTest {
        val rawLat = 27.4287654
        val rawLng = 85.0324981
        val fallbackLocation = Location("network").apply {
            latitude = rawLat
            longitude = rawLng
        }
        val provider = LocationProvider(
            permissionChecker = { true },
            locationEnabledChecker = { true },
            fetchCurrentLocation = {
                delay(LocationProvider.LOCATION_TIMEOUT_MS + 5_000L)
                null
            },
            fetchLastKnownLocation = { fallbackLocation },
            reverseGeocode = { _, _ -> "Hetauda" },
            timeoutMs = LocationProvider.LOCATION_TIMEOUT_MS,
            debugLogger = {},
        )

        val result = provider.fetchApproximateLocation()

        assertTrue("Should succeed via last-known fallback: ${result.exceptionOrNull()}", result.isSuccess)
        val fix = result.getOrThrow()
        assertEquals(GeohashUtils.coarsenCoordinate(rawLat), fix.latitudeApprox, 0.0)
        assertEquals(GeohashUtils.coarsenCoordinate(rawLng), fix.longitudeApprox, 0.0)
        assertEquals("Hetauda", fix.areaLabel)
    }

    @Test
    fun `returns NO_FIX without logging coordinates when both current and fallback return null`() = runTest {
        val logs = mutableListOf<String>()
        val provider = LocationProvider(
            permissionChecker = { true },
            locationEnabledChecker = { true },
            fetchCurrentLocation = { null },
            fetchLastKnownLocation = { null },
            reverseGeocode = { _, _ -> "Hetauda" },
            debugLogger = { logs.add(it) },
        )

        val result = provider.fetchApproximateLocation()

        assertTrue(result.isFailure)
        assertEquals(LocationFailureReason.NO_FIX, result.exceptionOrNull()!!.toLocationFailureReason())
        assertTrue(logs.any { it.contains("NO_FIX") })
        assertTrue(
            "Debug logs must never contain coordinate fields",
            logs.none { it.contains("lat", ignoreCase = true) || it.contains("lng", ignoreCase = true) },
        )
    }

    @Test
    fun `coarsens coordinates immediately and falls back to default label if geocoder times out`() = runTest {
        val rawLat = 27.7172453
        val rawLng = 85.3239605
        val rawLocation = Location("fused").apply {
            latitude = rawLat
            longitude = rawLng
        }
        val logs = mutableListOf<String>()
        val provider = LocationProvider(
            permissionChecker = { true },
            locationEnabledChecker = { true },
            fetchCurrentLocation = { rawLocation },
            fetchLastKnownLocation = { null },
            reverseGeocode = { _, _ ->
                delay(10_000L)
                "Should Time Out"
            },
            geocoderTimeoutMs = 1_000L,
            debugLogger = { logs.add(it) },
        )

        val result = provider.fetchApproximateLocation()

        assertTrue(result.isSuccess)
        val fix = result.getOrThrow()
        assertEquals(GeohashUtils.coarsenCoordinate(rawLat), fix.latitudeApprox, 0.0)
        assertEquals(GeohashUtils.coarsenCoordinate(rawLng), fix.longitudeApprox, 0.0)
        assertEquals(LocationProvider.DEFAULT_AREA_LABEL, fix.areaLabel)
        assertTrue("Successful lookup should not log coordinates", logs.isEmpty())
    }
}
