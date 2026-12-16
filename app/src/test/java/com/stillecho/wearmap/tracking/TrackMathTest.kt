package com.stillecho.wearmap.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackMathTest {
    @Test
    fun distanceForKnownLongitudeDeltaIsReasonable() {
        val first = point(latitude = 39.9, longitude = 116.4, timestamp = 0)
        val second = point(latitude = 39.9, longitude = 116.401, timestamp = 10_000)

        val distance = TrackMath.distanceMeters(first, second)

        assertTrue(distance in 84.0..87.5)
    }

    @Test
    fun samePointHasZeroDistance() {
        val point = point(latitude = 31.2, longitude = 121.5, timestamp = 0)
        assertEquals(0.0, TrackMath.distanceMeters(point, point), 0.001)
    }

    private fun point(latitude: Double, longitude: Double, timestamp: Long) = TrackPointSample(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = 5f,
        timestampEpochMillis = timestamp,
    )
}
