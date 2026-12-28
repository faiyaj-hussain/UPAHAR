package com.example.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.core.AppConfig
import com.example.core.GeohashUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persisted user discovery center and radius preferences.
 * When [radiusKm] is null, discovery queries the entire supported area.
 */
data class DiscoveryPreferences(
    val areaLabel: String = "",
    val latitudeApprox: Double? = null,
    val longitudeApprox: Double? = null,
    val radiusKm: Int? = AppConfig.DEFAULT_RADIUS_KM,
) {
    val hasCoordinates: Boolean
        get() = latitudeApprox != null && longitudeApprox != null
}

/**
 * Built-in selectable community areas for manual fallback when location permission is denied
 * or GPS is unavailable (configurable and non-exclusive; users can also use live coarse GPS
 * anywhere or browse the entire supported area).
 */
data class AreaPreset(
    val label: String,
    val latitudeApprox: Double,
    val longitudeApprox: Double,
)

object AreaCatalog {
    val presets: List<AreaPreset> = listOf(
        AreaPreset("Hetauda Central", 27.429, 85.032),
        AreaPreset("Hetauda Ward 4 & Huprachaur", 27.425, 85.039),
        AreaPreset("Hetauda Ward 2 & Manaschowk", 27.434, 85.028),
        AreaPreset("Kathmandu Valley — Patan", 27.673, 85.325),
        AreaPreset("Kathmandu Valley — Baneshwor", 27.692, 85.342),
        AreaPreset("Pokhara — Lakeside", 28.209, 83.959),
        AreaPreset("Bharatpur — Narayangadh", 27.700, 84.422),
    )
}

@Singleton
class DiscoveryPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val preferences: Flow<DiscoveryPreferences> = dataStore.data.map { prefs ->
        val rawRadius = prefs[KEY_RADIUS_KM] ?: AppConfig.DEFAULT_RADIUS_KM
        val resolvedRadius = if (rawRadius <= 0) {
            null
        } else if (rawRadius in AppConfig.RADIUS_OPTIONS_KM) {
            rawRadius
        } else {
            AppConfig.RADIUS_OPTIONS_KM.firstOrNull { it >= rawRadius } ?: AppConfig.DEFAULT_RADIUS_KM
        }
        DiscoveryPreferences(
            areaLabel = prefs[KEY_AREA_LABEL].orEmpty(),
            latitudeApprox = prefs[KEY_LAT_APPROX],
            longitudeApprox = prefs[KEY_LNG_APPROX],
            radiusKm = resolvedRadius,
        )
    }

    suspend fun updateArea(
        areaLabel: String,
        latitude: Double,
        longitude: Double,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_AREA_LABEL] = areaLabel.trim().take(AppConfig.AREA_LABEL_MAX_LENGTH)
            prefs[KEY_LAT_APPROX] = GeohashUtils.coarsenCoordinate(latitude)
            prefs[KEY_LNG_APPROX] = GeohashUtils.coarsenCoordinate(longitude)
        }
    }

    suspend fun updateRadiusKm(radiusKm: Int?) {
        dataStore.edit { prefs ->
            prefs[KEY_RADIUS_KM] = radiusKm ?: ENTIRE_AREA_SENTINEL
        }
    }

    private companion object {
        val KEY_AREA_LABEL = stringPreferencesKey("discovery_area_label")
        val KEY_LAT_APPROX = doublePreferencesKey("discovery_lat_approx")
        val KEY_LNG_APPROX = doublePreferencesKey("discovery_lng_approx")
        val KEY_RADIUS_KM = intPreferencesKey("discovery_radius_km")
        const val ENTIRE_AREA_SENTINEL = -1
    }
}
