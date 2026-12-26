package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeohashUtilsTest {

    @Test
    fun `coarsenCoordinate rounds to 2 decimal places for neighborhood privacy`() {
        assertEquals(27.43, GeohashUtils.coarsenCoordinate(27.428876), 0.000001)
        assertEquals(85.03, GeohashUtils.coarsenCoordinate(85.032149), 0.000001)
    }

    @Test
    fun `encode and decodeBounds bracket original coordinate`() {
        val lat = 27.43
        val lng = 85.03
        val hash = GeohashUtils.encode(lat, lng)
        assertEquals(AppConfig.GEOHASH_STORE_PRECISION, hash.length)

        val bounds = GeohashUtils.decodeBounds(hash)
        assertTrue(lat in bounds.minLat..bounds.maxLat)
        assertTrue(lng in bounds.minLng..bounds.maxLng)
    }

    @Test
    fun `queryBoundsForRadius covers listings across a geohash cell boundary`() {
        // Compute a precision-5 cell and pick a center right next to its northern edge
        val baseHash5 = GeohashUtils.encode(27.429, 85.032, precision = 5)
        val cell = GeohashUtils.decodeBounds(baseHash5)

        val centerLat = cell.maxLat - 0.002 // ~220 m south of boundary
        val centerLng = (cell.minLng + cell.maxLng) / 2.0

        val crossBoundaryLat = cell.maxLat + 0.005 // ~550 m north of boundary (adjacent cell!)
        val crossBoundaryLng = centerLng

        val centerPrefix = GeohashUtils.encode(centerLat, centerLng, precision = 5)
        val listingHash = GeohashUtils.encode(crossBoundaryLat, crossBoundaryLng, precision = 7)

        // Confirm the listing actually sits in a DIFFERENT precision-5 cell
        assertFalse(listingHash.startsWith(centerPrefix))

        val distanceKm = GeohashUtils.haversineDistanceKm(
            centerLat, centerLng, crossBoundaryLat, crossBoundaryLng,
        )
        assertTrue("Expected cross-boundary item within 3 km, was $distanceKm km", distanceKm < 3.0)

        val ranges = GeohashUtils.queryBoundsForRadius(centerLat, centerLng, radiusKm = 3.0)
        val covered = ranges.any { range ->
            listingHash >= range.startHash && listingHash <= range.endHash
        }
        assertTrue("Geohash query ranges must cover adjacent cell across boundary", covered)
    }

    @Test
    fun `queryBoundsForRadius covers diagonal neighbor across corner boundary`() {
        val baseHash5 = GeohashUtils.encode(27.673, 85.325, precision = 5)
        val cell = GeohashUtils.decodeBounds(baseHash5)

        val centerLat = cell.maxLat - 0.001
        val centerLng = cell.maxLng - 0.001

        val diagonalLat = cell.maxLat + 0.004
        val diagonalLng = cell.maxLng + 0.004
        val listingHash = GeohashUtils.encode(diagonalLat, diagonalLng, precision = 7)

        val distanceKm = GeohashUtils.haversineDistanceKm(centerLat, centerLng, diagonalLat, diagonalLng)
        assertTrue(distanceKm < 2.0)

        val ranges = GeohashUtils.queryBoundsForRadius(centerLat, centerLng, radiusKm = 5.0)
        assertTrue(ranges.any { listingHash >= it.startHash && listingHash <= it.endHash })
    }

    @Test
    fun `haversineDistanceKm excludes points outside selected radius`() {
        val centerLat = 27.429
        val centerLng = 85.032
        // ~6.6 km north
        val farLat = 27.489
        val farLng = 85.032

        val distance = GeohashUtils.haversineDistanceKm(centerLat, centerLng, farLat, farLng)
        assertTrue("Expected distance > 5 km, was $distance km", distance > 5.0)
        assertTrue("Expected distance < 10 km, was $distance km", distance < 10.0)
    }

    @Test
    fun `formatApproxDistance avoids exposing overly precise meter distances`() {
        assertEquals("< 1 km away", GeohashUtils.formatApproxDistance(0.05))
        assertEquals("< 1 km away", GeohashUtils.formatApproxDistance(0.85))
        assertEquals("1.2 km away", GeohashUtils.formatApproxDistance(1.23))
        assertEquals("12 km away", GeohashUtils.formatApproxDistance(12.4))
    }
}
