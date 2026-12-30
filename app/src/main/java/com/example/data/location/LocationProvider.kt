package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.BuildConfig
import com.example.core.GeohashUtils
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationToken
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class CoarseLocationFix(
    val latitudeApprox: Double,
    val longitudeApprox: Double,
    val areaLabel: String,
)

enum class LocationFailureReason {
    PERMISSION_DENIED,
    PERMISSION_PERMANENTLY_DENIED,
    LOCATION_SERVICES_OFF,
    TIMEOUT,
    NO_FIX,
}

class ApproximateLocationException(
    val reason: LocationFailureReason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

fun Throwable.toLocationFailureReason(): LocationFailureReason = when (this) {
    is ApproximateLocationException -> reason
    is SecurityException -> LocationFailureReason.PERMISSION_DENIED
    is TimeoutCancellationException -> LocationFailureReason.TIMEOUT
    else -> LocationFailureReason.NO_FIX
}

/**
 * Foreground approximate location helper (ACCESS_COARSE_LOCATION only).
 * Never stores raw GPS history, never requests background location, never logs coordinates,
 * enforces a strict timeout, and coarsens coordinates immediately.
 */
@Singleton
class LocationProvider internal constructor(
    private val permissionChecker: () -> Boolean,
    private val locationEnabledChecker: () -> Boolean,
    private val fetchCurrentLocation: suspend (CancellationToken) -> Location?,
    private val fetchLastKnownLocation: suspend () -> Location?,
    private val reverseGeocode: suspend (Double, Double) -> String,
    private val timeoutMs: Long = LOCATION_TIMEOUT_MS,
    private val lastKnownTimeoutMs: Long = LAST_KNOWN_TIMEOUT_MS,
    private val geocoderTimeoutMs: Long = GEOCODER_TIMEOUT_MS,
    private val debugLogger: (String) -> Unit = { message ->
        if (BuildConfig.DEBUG) {
            runCatching { Log.w(TAG, message) }
        }
    },
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(
        permissionChecker = {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        },
        locationEnabledChecker = {
            val manager = context.getSystemService(LocationManager::class.java)
            manager != null && LocationManagerCompat.isLocationEnabled(manager)
        },
        fetchCurrentLocation = { token ->
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val request = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
                .setDurationMillis(LOCATION_TIMEOUT_MS)
                .setMaxUpdateAgeMillis(MAX_CACHED_FIX_AGE_MS)
                .build()
            fusedClient.getCurrentLocation(request, token).await()
        },
        fetchLastKnownLocation = {
            resolveLastKnownLocation(context)
        },
        reverseGeocode = { coarseLat, coarseLng ->
            resolveCoarseAreaLabel(context, coarseLat, coarseLng)
        },
    )

    fun hasCoarseLocationPermission(): Boolean = permissionChecker()

    fun isLocationEnabled(): Boolean = locationEnabledChecker()

    suspend fun fetchApproximateLocation(): Result<CoarseLocationFix> {
        if (!hasCoarseLocationPermission()) {
            debugLogger("Approximate location failed: reason=PERMISSION_DENIED")
            return Result.failure(
                ApproximateLocationException(
                    reason = LocationFailureReason.PERMISSION_DENIED,
                    message = "Approximate location permission not granted.",
                )
            )
        }

        if (!isLocationEnabled()) {
            debugLogger("Approximate location failed: reason=LOCATION_SERVICES_OFF")
            return Result.failure(
                ApproximateLocationException(
                    reason = LocationFailureReason.LOCATION_SERVICES_OFF,
                    message = "Device location services are turned off.",
                )
            )
        }

        val tokenSource = CancellationTokenSource()
        var timedOut = false
        var currentErrorType: String? = null

        val currentFix: Location? = try {
            withTimeout(timeoutMs) {
                fetchCurrentLocation(tokenSource.token)
            }
        } catch (_: TimeoutCancellationException) {
            timedOut = true
            tokenSource.cancel()
            null
        } catch (e: CancellationException) {
            tokenSource.cancel()
            throw e
        } catch (e: SecurityException) {
            tokenSource.cancel()
            debugLogger("Approximate location failed: reason=PERMISSION_DENIED, source=currentLocation")
            return Result.failure(
                ApproximateLocationException(
                    reason = LocationFailureReason.PERMISSION_DENIED,
                    message = "Approximate location permission revoked.",
                    cause = e,
                )
            )
        } catch (e: Exception) {
            currentErrorType = e.javaClass.simpleName
            tokenSource.cancel()
            null
        } finally {
            tokenSource.cancel()
        }

        var fallbackErrorType: String? = null
        val resolvedLocation: Location? = currentFix ?: try {
            withTimeoutOrNull(lastKnownTimeoutMs) {
                fetchLastKnownLocation()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            debugLogger("Approximate location failed: reason=PERMISSION_DENIED, source=lastKnown")
            return Result.failure(
                ApproximateLocationException(
                    reason = LocationFailureReason.PERMISSION_DENIED,
                    message = "Approximate location permission revoked.",
                    cause = e,
                )
            )
        } catch (e: Exception) {
            fallbackErrorType = e.javaClass.simpleName
            null
        }

        if (resolvedLocation == null) {
            // Re-check location services in case the user toggled Location off mid-request
            if (!isLocationEnabled()) {
                debugLogger("Approximate location failed: reason=LOCATION_SERVICES_OFF (post-request)")
                return Result.failure(
                    ApproximateLocationException(
                        reason = LocationFailureReason.LOCATION_SERVICES_OFF,
                        message = "Device location services are turned off.",
                    )
                )
            }
            val reason = if (timedOut) LocationFailureReason.TIMEOUT else LocationFailureReason.NO_FIX
            debugLogger(
                "Approximate location failed: reason=$reason, timeoutMs=$timeoutMs, currentError=${currentErrorType ?: "none"}, fallbackError=${fallbackErrorType ?: "none"}",
            )
            return Result.failure(
                ApproximateLocationException(
                    reason = reason,
                    message = if (timedOut) {
                        "Approximate location lookup timed out."
                    } else {
                        "Could not obtain an approximate location fix."
                    },
                )
            )
        }

        val coarseLat = GeohashUtils.coarsenCoordinate(resolvedLocation.latitude)
        val coarseLng = GeohashUtils.coarsenCoordinate(resolvedLocation.longitude)
        val areaLabel = withTimeoutOrNull(geocoderTimeoutMs) {
            reverseGeocode(coarseLat, coarseLng)
        } ?: DEFAULT_AREA_LABEL

        return Result.success(
            CoarseLocationFix(
                latitudeApprox = coarseLat,
                longitudeApprox = coarseLng,
                areaLabel = areaLabel,
            )
        )
    }

    companion object {
        private const val TAG = "LocationProvider"
        const val LOCATION_TIMEOUT_MS = 10_000L
        private const val LAST_KNOWN_TIMEOUT_MS = 2_000L
        private const val GEOCODER_TIMEOUT_MS = 3_000L
        private const val MAX_CACHED_FIX_AGE_MS = 120_000L
        const val DEFAULT_AREA_LABEL = "Nearby neighborhood"

        @SuppressLint("MissingPermission")
        private suspend fun resolveLastKnownLocation(context: Context): Location? {
            val fusedLast = runCatching {
                LocationServices.getFusedLocationProviderClient(context).lastLocation.await()
            }.getOrNull()
            if (fusedLast != null) return fusedLast

            val manager = context.getSystemService(LocationManager::class.java) ?: return null
            val candidateProviders = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
                LocationManager.GPS_PROVIDER,
            )
            return candidateProviders
                .mapNotNull { provider ->
                    runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
                }
                .maxByOrNull { it.time }
        }

        @Suppress("DEPRECATION")
        private suspend fun resolveCoarseAreaLabel(context: Context, lat: Double, lng: Double): String =
            withContext(Dispatchers.IO) {
                if (!Geocoder.isPresent()) return@withContext DEFAULT_AREA_LABEL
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
                    if (parts.isNotEmpty()) parts.joinToString(", ") else DEFAULT_AREA_LABEL
                } catch (_: Exception) {
                    DEFAULT_AREA_LABEL
                }
            }
    }
}
