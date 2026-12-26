package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.core.content.ContextCompat
import com.example.core.GeohashUtils
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class CoarseLocationFix(
    val latitudeApprox: Double,
    val longitudeApprox: Double,
    val areaLabel: String,
)

/**
 * Foreground approximate location helper (ACCESS_COARSE_LOCATION only).
 * Never stores raw GPS history, never requests background location, and coarsens coordinates immediately.
 */
@Singleton
class LocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    fun hasCoarseLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchApproximateLocation(): Result<CoarseLocationFix> {
        if (!hasCoarseLocationPermission()) {
            return Result.failure(SecurityException("Approximate location permission not granted."))
        }
        return try {
            val tokenSource = CancellationTokenSource()
            val location = try {
                fusedClient.getCurrentLocation(
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    tokenSource.token,
                ).await()
            } catch (_: Exception) {
                null
            } ?: fusedClient.lastLocation.await()

            if (location == null) {
                return Result.failure(IllegalStateException("Could not determine approximate location."))
            }

            val coarseLat = GeohashUtils.coarsenCoordinate(location.latitude)
            val coarseLng = GeohashUtils.coarsenCoordinate(location.longitude)
            val areaLabel = resolveCoarseAreaLabel(coarseLat, coarseLng)

            Result.success(
                CoarseLocationFix(
                    latitudeApprox = coarseLat,
                    longitudeApprox = coarseLng,
                    areaLabel = areaLabel,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveCoarseAreaLabel(lat: Double, lng: Double): String =
        withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) return@withContext "Nearby neighborhood"
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val results = geocoder.getFromLocation(lat, lng, 1)
                val address = results?.firstOrNull()
                // Only use broad neighborhood/city parts — never street number or thoroughfare
                val parts = listOfNotNull(
                    address?.subLocality?.takeIf { it.isNotBlank() },
                    address?.locality?.takeIf { it.isNotBlank() },
                    address?.subAdminArea?.takeIf { it.isNotBlank() },
                ).distinct().take(2)
                if (parts.isNotEmpty()) parts.joinToString(", ") else "Nearby neighborhood"
            } catch (_: Exception) {
                "Nearby neighborhood"
            }
        }
}
