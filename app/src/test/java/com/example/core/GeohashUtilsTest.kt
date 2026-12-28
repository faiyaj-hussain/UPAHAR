package com.example.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeohashUtilsTest {

    @Test
    fun `supported radius options exclude 1 km and keep 3 5 10 20 km`() {
        assertEquals(listOf(3, 5, 10, 20), AppConfig.RADIUS_OPTIONS_KM)
        assertFalse(1 in AppConfig.RADIUS_OPTIONS_KM)
        assertEquals(5, AppConfig.DEFAULT_RADIUS_KM)
    }

    @Test
    fun `coarsenCoordinate rounds to 2 decimal places for neighborhood privacy`() {
        assertEquals(27.43, GeohashUtils.coarsenCoordinate(27.428876), 0.000001)
        assertEquals(85.03, GeohashUtils.coarsenCoordinate(85.032149), 0.000001)
    }

    @Test
    fun `maxRelativeCoarseningErrorKm covers full 2-decimal cell diagonal`() {
        val nepalError = GeohashUtils.maxRelativeCoarseningErrorKm(27.43)
        val equatorError = GeohashUtils.maxRelativeCoarseningErrorKm(0.0)
        assertTrue("Expected ~1.48 km at 27.43°N, got $nepalError", nepalError in 1.45..1.52)
        assertTrue("Expected ~1.57 km at equator, got $equatorError", equatorError in 1.54..1.60)
    }

    @Test
    fun `two locations 200m apart across a 0_01 degree grid boundary are still discovered`() {
        // True points ~200 m apart straddling the 27.425° latitude rounding line
        val userRawLat = 27.4241
        val userRawLng = 85.0320
        val giftRawLat = 27.4259
        val giftRawLng = 85.0320

        val trueDistanceKm = GeohashUtils.haversineDistanceKm(userRawLat, userRawLng, giftRawLat, giftRawLng)
        assertTrue("Expected ~0.2 km true separation, was $trueDistanceKm km", trueDistanceKm in 0.18..0.22)

        val userCoarseLat = GeohashUtils.coarsenCoordinate(userRawLat) // 27.42
        val userCoarseLng = GeohashUtils.coarsenCoordinate(userRawLng) // 85.03
        val giftCoarseLat = GeohashUtils.coarsenCoordinate(giftRawLat) // 27.43
        val giftCoarseLng = GeohashUtils.coarsenCoordinate(giftRawLng) // 85.03
        val giftHash = GeohashUtils.encode(giftCoarseLat, giftCoarseLng)

        val coarseDistanceKm = GeohashUtils.haversineDistanceKm(
            userCoarseLat, userCoarseLng, giftCoarseLat, giftCoarseLng,
        )
        assertTrue("Coarse grid jump should be > 1.0 km, was $coarseDistanceKm", coarseDistanceKm > 1.0)

        for (radiusKm in AppConfig.RADIUS_OPTIONS_KM) {
            val ranges = GeohashUtils.queryBoundsForRadius(userCoarseLat, userCoarseLng, radiusKm.toDouble())
            assertTrue(
                "Geohash query for $radiusKm km must retrieve 200m neighbor across grid boundary",
                ranges.any { giftHash >= it.startHash && giftHash <= it.endHash },
            )
            assertTrue(
                "Approximate filter for $radiusKm km must include 200m neighbor across grid boundary",
                GeohashUtils.isWithinApproximateRadius(coarseDistanceKm, radiusKm.toDouble(), userCoarseLat),
            )
        }
    }

    @Test
    fun `two locations 200m apart across a diagonal grid corner are still discovered`() {
        // True points ~200 m apart straddling BOTH 27.425° lat and 85.035° lng boundaries
        val userRawLat = 27.4243
        val userRawLng = 85.0343
        val giftRawLat = 27.4257
        val giftRawLng = 85.0357

        val trueDistanceKm = GeohashUtils.haversineDistanceKm(userRawLat, userRawLng, giftRawLat, giftRawLng)
        assertTrue("Expected ~0.2 km diagonal separation, was $trueDistanceKm km", trueDistanceKm in 0.15..0.25)

        val userCoarseLat = GeohashUtils.coarsenCoordinate(userRawLat) // 27.42
        val userCoarseLng = GeohashUtils.coarsenCoordinate(userRawLng) // 85.03
        val giftCoarseLat = GeohashUtils.coarsenCoordinate(giftRawLat) // 27.43
        val giftCoarseLng = GeohashUtils.coarsenCoordinate(giftRawLng) // 85.04
        val giftHash = GeohashUtils.encode(giftCoarseLat, giftCoarseLng)

        val coarseDistanceKm = GeohashUtils.haversineDistanceKm(
            userCoarseLat, userCoarseLng, giftCoarseLat, giftCoarseLng,
        )
        assertTrue("Diagonal grid jump should be ~1.48 km, was $coarseDistanceKm", coarseDistanceKm in 1.40..1.55)

        val ranges = GeohashUtils.queryBoundsForRadius(userCoarseLat, userCoarseLng, 3.0)
        assertTrue(ranges.any { giftHash >= it.startHash && giftHash <= it.endHash })
        assertTrue(GeohashUtils.isWithinApproximateRadius(coarseDistanceKm, 3.0, userCoarseLat))
    }

    @Test
    fun `same rounded coordinate cell computes zero coarse distance and renders honest nearby label`() {
        // Two opposite corners inside the same 27.43, 85.03 rounding cell (~1.2 km true distance)
        val aLat = 27.426
        val aLng = 85.026
        val bLat = 27.434
        val bLng = 85.034

        val aCoarseLat = GeohashUtils.coarsenCoordinate(aLat)
        val aCoarseLng = GeohashUtils.coarsenCoordinate(aLng)
        val bCoarseLat = GeohashUtils.coarsenCoordinate(bLat)
        val bCoarseLng = GeohashUtils.coarsenCoordinate(bLng)

        assertEquals(aCoarseLat, bCoarseLat, 0.000001)
        assertEquals(aCoarseLng, bCoarseLng, 0.000001)

        val coarseDistanceKm = GeohashUtils.haversineDistanceKm(aCoarseLat, aCoarseLng, bCoarseLat, bCoarseLng)
        assertEquals(0.0, coarseDistanceKm, 0.000001)
        assertEquals("Nearby (~1–2 km)", GeohashUtils.formatApproxDistance(coarseDistanceKm))

        val bHash = GeohashUtils.encode(bCoarseLat, bCoarseLng)
        for (radiusKm in AppConfig.RADIUS_OPTIONS_KM) {
            val ranges = GeohashUtils.queryBoundsForRadius(aCoarseLat, aCoarseLng, radiusKm.toDouble())
            assertTrue(ranges.any { bHash >= it.startHash && bHash <= it.endHash })
            assertTrue(GeohashUtils.isWithinApproximateRadius(coarseDistanceKm, radiusKm.toDouble(), aCoarseLat))
        }
    }

    @Test
    fun `opposite corners of adjacent cells stay within worst-case error and are never dropped when true distance is within radius`() {
        // Case A (worst-case outward rounding inflation):
        // User near NE corner of (27.42, 85.03) rounds DOWN; gift just over SW corner of (27.45, 85.05) rounds UP.
        val userRawLat = 27.4249 // rounds DOWN to 27.42
        val userRawLng = 85.0349 // rounds DOWN to 85.03
        val giftRawLat = 27.4451 // rounds UP to 27.45
        val giftRawLng = 85.0451 // rounds UP to 85.05

        val trueDistanceKm = GeohashUtils.haversineDistanceKm(userRawLat, userRawLng, giftRawLat, giftRawLng)
        assertTrue("Expected true distance <= 3.0 km, was $trueDistanceKm km", trueDistanceKm <= 3.0)

        val userCoarseLat = GeohashUtils.coarsenCoordinate(userRawLat) // 27.42
        val userCoarseLng = GeohashUtils.coarsenCoordinate(userRawLng) // 85.03
        val giftCoarseLat = GeohashUtils.coarsenCoordinate(giftRawLat) // 27.45
        val giftCoarseLng = GeohashUtils.coarsenCoordinate(giftRawLng) // 85.05
        val giftHash = GeohashUtils.encode(giftCoarseLat, giftCoarseLng)

        val coarseDistanceKm = GeohashUtils.haversineDistanceKm(
            userCoarseLat, userCoarseLng, giftCoarseLat, giftCoarseLng,
        )
        val maxError = GeohashUtils.maxRelativeCoarseningErrorKm(userCoarseLat)
        assertTrue(
            "Coarse inflation (${coarseDistanceKm - trueDistanceKm}) must be <= maxError ($maxError)",
            coarseDistanceKm - trueDistanceKm <= maxError + 0.02,
        )
        assertTrue(
            "Coarse distance ($coarseDistanceKm) exceeds 3.0 km, proving strict filtering would hide this gift",
            coarseDistanceKm > 3.0,
        )

        val ranges = GeohashUtils.queryBoundsForRadius(userCoarseLat, userCoarseLng, 3.0)
        assertTrue(
            "Uncertainty-expanded geohash ranges must still retrieve this gift",
            ranges.any { giftHash >= it.startHash && giftHash <= it.endHash },
        )
        assertTrue(
            "Uncertainty-aware filter must include this genuinely within-3km gift",
            GeohashUtils.isWithinApproximateRadius(coarseDistanceKm, 3.0, userCoarseLat),
        )

        // Case B (opposite far corners of two diagonally adjacent cells (27.42, 85.03) and (27.43, 85.04)):
        val swCornerLat = 27.4151 // rounds UP to 27.42
        val swCornerLng = 85.0251 // rounds UP to 85.03
        val neCornerLat = 27.4349 // rounds DOWN to 27.43
        val neCornerLng = 85.0449 // rounds DOWN to 85.04
        val adjTrueDist = GeohashUtils.haversineDistanceKm(swCornerLat, swCornerLng, neCornerLat, neCornerLng)
        val adjCoarseDist = GeohashUtils.haversineDistanceKm(
            GeohashUtils.coarsenCoordinate(swCornerLat),
            GeohashUtils.coarsenCoordinate(swCornerLng),
            GeohashUtils.coarsenCoordinate(neCornerLat),
            GeohashUtils.coarsenCoordinate(neCornerLng),
        )
        assertTrue("Opposite-corner error (${adjTrueDist - adjCoarseDist}) must stay <= maxError ($maxError)",
            kotlin.math.abs(adjTrueDist - adjCoarseDist) <= maxError + 0.02)
        assertTrue(GeohashUtils.isWithinApproximateRadius(adjCoarseDist, 3.0, 27.42))
    }

    @Test
    fun `each supported radius retrieves genuinely inside gifts and excludes far-outside gifts`() {
        val centerLat = GeohashUtils.coarsenCoordinate(27.429)
        val centerLng = GeohashUtils.coarsenCoordinate(85.032)

        for (radiusKm in AppConfig.RADIUS_OPTIONS_KM) {
            // Point just inside nominal radius (R - 0.3 km north)
            val insideLatRaw = centerLat + ((radiusKm - 0.3) / 110.574)
            val insideLatCoarse = GeohashUtils.coarsenCoordinate(insideLatRaw)
            val insideHash = GeohashUtils.encode(insideLatCoarse, centerLng)
            val insideCoarseDist = GeohashUtils.haversineDistanceKm(centerLat, centerLng, insideLatCoarse, centerLng)

            val ranges = GeohashUtils.queryBoundsForRadius(centerLat, centerLng, radiusKm.toDouble())
            assertTrue(
                "Radius $radiusKm km must retrieve inside point via geohash",
                ranges.any { insideHash >= it.startHash && insideHash <= it.endHash },
            )
            assertTrue(
                "Radius $radiusKm km must include inside point",
                GeohashUtils.isWithinApproximateRadius(insideCoarseDist, radiusKm.toDouble(), centerLat),
            )

            // Point clearly outside radius + uncertainty margin (R + 3.5 km north)
            val outsideLatRaw = centerLat + ((radiusKm + 3.5) / 110.574)
            val outsideLatCoarse = GeohashUtils.coarsenCoordinate(outsideLatRaw)
            val outsideCoarseDist = GeohashUtils.haversineDistanceKm(centerLat, centerLng, outsideLatCoarse, centerLng)
            assertFalse(
                "Radius $radiusKm km must exclude point 3.5 km beyond nominal radius (dist=$outsideCoarseDist)",
                GeohashUtils.isWithinApproximateRadius(outsideCoarseDist, radiusKm.toDouble(), centerLat),
            )
        }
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
    fun `queryBoundsForRadius covers listings across cardinal and diagonal geohash boundaries`() {
        // Cardinal boundary crossing on precision-5 cell
        val baseHash5 = GeohashUtils.encode(27.43, 85.03, precision = 5)
        val cell = GeohashUtils.decodeBounds(baseHash5)

        val centerLat = GeohashUtils.coarsenCoordinate(cell.maxLat - 0.004)
        val centerLng = GeohashUtils.coarsenCoordinate((cell.minLng + cell.maxLng) / 2.0)

        val crossLat = GeohashUtils.coarsenCoordinate(cell.maxLat + 0.01)
        val crossLng = centerLng
        val centerPrefix = GeohashUtils.encode(centerLat, centerLng, precision = 5)
        val listingHash = GeohashUtils.encode(crossLat, crossLng, precision = AppConfig.GEOHASH_STORE_PRECISION)

        assertFalse("Expected listing in a different precision-5 cell", listingHash.startsWith(centerPrefix))

        val ranges3 = GeohashUtils.queryBoundsForRadius(centerLat, centerLng, radiusKm = 3.0)
        assertTrue(ranges3.any { listingHash >= it.startHash && listingHash <= it.endHash })

        // Diagonal corner crossing on precision-5 cell
        val diagCenterLat = GeohashUtils.coarsenCoordinate(cell.maxLat - 0.004)
        val diagCenterLng = GeohashUtils.coarsenCoordinate(cell.maxLng - 0.004)
        val diagGiftLat = GeohashUtils.coarsenCoordinate(cell.maxLat + 0.01)
        val diagGiftLng = GeohashUtils.coarsenCoordinate(cell.maxLng + 0.01)
        val diagHash = GeohashUtils.encode(diagGiftLat, diagGiftLng, precision = AppConfig.GEOHASH_STORE_PRECISION)

        val ranges5 = GeohashUtils.queryBoundsForRadius(diagCenterLat, diagCenterLng, radiusKm = 5.0)
        assertTrue(ranges5.any { diagHash >= it.startHash && diagHash <= it.endHash })
    }

    @Test
    fun `formatApproxDistance uses honest coarse proximity labels with no 0_1 km decimal precision`() {
        val samples = listOf(0.0, 0.25, 0.99, 1.11, 1.48, 1.99, 2.0, 2.5, 2.99, 3.0, 4.6, 9.4, 12.4)
        val decimalKmRegex = Regex("""\d+\.\d+\s*km""")
        for (sample in samples) {
            val label = GeohashUtils.formatApproxDistance(sample)
            assertFalse("Label '$label' for $sample km must not expose 0.1 km precision", decimalKmRegex.containsMatchIn(label))
        }

        assertEquals("Nearby (~1–2 km)", GeohashUtils.formatApproxDistance(0.0))
        assertEquals("Nearby (~1–2 km)", GeohashUtils.formatApproxDistance(1.48))
        assertEquals("About 2–3 km away", GeohashUtils.formatApproxDistance(2.4))
        assertEquals("About 3 km away", GeohashUtils.formatApproxDistance(3.1))
        assertEquals("About 5 km away", GeohashUtils.formatApproxDistance(4.6))
        assertEquals("About 12 km away", GeohashUtils.formatApproxDistance(12.4))
    }
}
