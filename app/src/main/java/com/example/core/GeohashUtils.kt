package com.example.core

import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Self-contained Base32 Geohash + Haversine geospatial utilities for UPAHAR radius discovery.
 *
 * Strategy (PRD F4):
 * 1. Coordinates are coarsened to 2 decimal places (~1.1 km) before storage so exact addresses are never stored.
 * 2. Radius queries enumerate all geohash cells intersecting the circular search bounding box
 *    (covering all adjacent cells and cell boundaries) and merge contiguous prefixes into query ranges.
 * 3. Every candidate item returned from Firestore is filtered with exact Haversine distance <= radiusKm.
 */
object GeohashUtils {
    private const val BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz"
    private const val EARTH_RADIUS_KM = 6371.0088
    private const val KM_PER_LAT_DEGREE = 110.574
    private const val KM_PER_LNG_DEGREE_AT_EQUATOR = 111.320

    data class GeohashRange(
        val startHash: String,
        val endHash: String,
    )

    data class GeoBoundingBox(
        val minLat: Double,
        val maxLat: Double,
        val minLng: Double,
        val maxLng: Double,
    )

    /**
     * Coarsens a latitude or longitude to [decimals] decimal places (~1.1 km at 2 decimals)
     * so exact home coordinates are never persisted or exposed.
     */
    fun coarsenCoordinate(value: Double, decimals: Int = AppConfig.COORDINATE_COARSEN_DECIMALS): Double {
        val factor = 10.0.pow(decimals)
        return round(value * factor) / factor
    }

    /**
     * Encodes ([latitude], [longitude]) into a lowercase Base32 geohash of length [precision].
     */
    fun encode(
        latitude: Double,
        longitude: Double,
        precision: Int = AppConfig.GEOHASH_STORE_PRECISION,
    ): String {
        require(latitude in -90.0..90.0) { "Latitude out of range: $latitude" }
        require(longitude in -180.0..180.0) { "Longitude out of range: $longitude" }
        require(precision in 1..12) { "Geohash precision out of range: $precision" }

        var latMin = -90.0
        var latMax = 90.0
        var lngMin = -180.0
        var lngMax = 180.0

        var isEvenBit = true
        var bit = 0
        var ch = 0
        val hash = StringBuilder(precision)

        while (hash.length < precision) {
            if (isEvenBit) {
                val mid = (lngMin + lngMax) / 2.0
                if (longitude >= mid) {
                    ch = ch or (1 shl (4 - bit))
                    lngMin = mid
                } else {
                    lngMax = mid
                }
            } else {
                val mid = (latMin + latMax) / 2.0
                if (latitude >= mid) {
                    ch = ch or (1 shl (4 - bit))
                    latMin = mid
                } else {
                    latMax = mid
                }
            }
            isEvenBit = !isEvenBit
            if (bit < 4) {
                bit++
            } else {
                hash.append(BASE32[ch])
                bit = 0
                ch = 0
            }
        }
        return hash.toString()
    }

    /**
     * Decodes a geohash string into its geographic bounding box.
     */
    fun decodeBounds(geohash: String): GeoBoundingBox {
        var latMin = -90.0
        var latMax = 90.0
        var lngMin = -180.0
        var lngMax = 180.0
        var isEvenBit = true

        for (c in geohash.lowercase(Locale.US)) {
            val idx = BASE32.indexOf(c)
            require(idx >= 0) { "Invalid base32 character '$c' in geohash '$geohash'" }
            for (mask in intArrayOf(16, 8, 4, 2, 1)) {
                if (isEvenBit) {
                    val mid = (lngMin + lngMax) / 2.0
                    if ((idx and mask) != 0) lngMin = mid else lngMax = mid
                } else {
                    val mid = (latMin + latMax) / 2.0
                    if ((idx and mask) != 0) latMin = mid else latMax = mid
                }
                isEvenBit = !isEvenBit
            }
        }
        return GeoBoundingBox(latMin, latMax, lngMin, lngMax)
    }

    /**
     * Exact great-circle distance in kilometers via Haversine formula.
     */
    fun haversineDistanceKm(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val radLat1 = Math.toRadians(lat1)
        val radLat2 = Math.toRadians(lat2)

        val sinLat = sin(dLat / 2.0)
        val sinLng = sin(dLng / 2.0)
        val a = sinLat * sinLat + cos(radLat1) * cos(radLat2) * sinLng * sinLng
        val c = 2.0 * asin(min(1.0, sqrt(max(0.0, a))))
        return EARTH_RADIUS_KM * c
    }

    /**
     * Computes all geohash prefix query ranges covering the circle ([centerLat], [centerLng], [radiusKm]),
     * including every intersecting adjacent cell across geohash boundaries.
     */
    fun queryBoundsForRadius(
        centerLat: Double,
        centerLng: Double,
        radiusKm: Double,
    ): List<GeohashRange> {
        require(centerLat in -90.0..90.0) { "Center latitude out of range: $centerLat" }
        require(centerLng in -180.0..180.0) { "Center longitude out of range: $centerLng" }
        require(radiusKm > 0.0) { "Radius must be positive: $radiusKm" }

        // Select prefix precision whose cell dimensions keep total query ranges compact (typically 1..9)
        val precision = when {
            radiusKm <= 0.6 -> 6
            radiusKm <= 5.5 -> 5
            radiusKm <= 25.0 -> 4
            else -> 3
        }

        // Small 5% padding prevents floating-point edge misses on cell borders
        val paddedRadiusKm = radiusKm * 1.05
        val latDelta = paddedRadiusKm / KM_PER_LAT_DEGREE
        val cosLat = max(0.01, cos(Math.toRadians(centerLat)))
        val lngDelta = paddedRadiusKm / (KM_PER_LNG_DEGREE_AT_EQUATOR * cosLat)

        val minLat = max(-89.999, centerLat - latDelta)
        val maxLat = min(89.999, centerLat + latDelta)
        val minLng = max(-179.999, centerLng - lngDelta)
        val maxLng = min(179.999, centerLng + lngDelta)

        val centerCell = decodeBounds(encode(centerLat, centerLng, precision))
        val stepLat = max(0.0001, (centerCell.maxLat - centerCell.minLat) * 0.5)
        val stepLng = max(0.0001, (centerCell.maxLng - centerCell.minLng) * 0.5)

        val prefixes = sortedSetOf<String>()
        var lat = minLat
        while (true) {
            var lng = minLng
            while (true) {
                prefixes.add(encode(lat, lng, precision))
                if (lng >= maxLng) break
                lng = min(maxLng, lng + stepLng)
            }
            if (lat >= maxLat) break
            lat = min(maxLat, lat + stepLat)
        }
        // Guarantee center and all four corners are covered
        prefixes.add(encode(centerLat, centerLng, precision))
        prefixes.add(encode(minLat, minLng, precision))
        prefixes.add(encode(minLat, maxLng, precision))
        prefixes.add(encode(maxLat, minLng, precision))
        prefixes.add(encode(maxLat, maxLng, precision))

        return mergeAdjacentPrefixes(prefixes.toList())
    }

    /**
     * Merges consecutive base32 prefixes (e.g. "tuuz4", "tuuz5") into a single Firestore
     * orderBy("geohash").startAt(startHash).endAt(endHash) range to minimize query fan-out.
     */
    private fun mergeAdjacentPrefixes(sortedPrefixes: List<String>): List<GeohashRange> {
        if (sortedPrefixes.isEmpty()) return emptyList()
        val ranges = mutableListOf<GeohashRange>()
        var rangeStart = sortedPrefixes.first()
        var rangeEnd = rangeStart

        for (i in 1 until sortedPrefixes.size) {
            val current = sortedPrefixes[i]
            if (isImmediateNextPrefix(rangeEnd, current)) {
                rangeEnd = current
            } else {
                ranges.add(GeohashRange(startHash = rangeStart, endHash = "$rangeEnd~"))
                rangeStart = current
                rangeEnd = current
            }
        }
        ranges.add(GeohashRange(startHash = rangeStart, endHash = "$rangeEnd~"))
        return ranges
    }

    private fun isImmediateNextPrefix(prev: String, next: String): Boolean {
        if (prev.length != next.length || prev.isEmpty()) return false
        val prefixLen = prev.length - 1
        if (prev.substring(0, prefixLen) != next.substring(0, prefixLen)) return false
        val prevIdx = BASE32.indexOf(prev.last())
        val nextIdx = BASE32.indexOf(next.last())
        return prevIdx >= 0 && nextIdx == prevIdx + 1
    }

    /**
     * Formats an approximate distance label without implying sub-kilometer GPS precision.
     */
    fun formatApproxDistance(distanceKm: Double): String {
        return when {
            distanceKm < 1.0 -> "< 1 km away"
            distanceKm < 10.0 -> String.format(Locale.US, "%.1f km away", distanceKm)
            else -> String.format(Locale.US, "%d km away", round(distanceKm).toInt())
        }
    }
}
