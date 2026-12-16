package com.stillecho.wearmap.tracking

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackAccumulatorTest {
    @Test
    fun pausedPointsDoNotIncreaseDistanceOrCount() {
        val accumulator = TrackAccumulator()
        accumulator.dispatch(TrackSessionEvent.Start)
        accumulator.add(point(39.9, 116.4, 0))
        accumulator.dispatch(TrackSessionEvent.Pause)

        val decision = accumulator.add(point(39.9, 116.401, 10_000))

        assertEquals(PointDecision.Reject(PointRejectionReason.Paused), decision)
        assertEquals(0.0, accumulator.totalDistanceMeters, 0.001)
        assertEquals(1, accumulator.acceptedPointCount)
    }

    private fun point(latitude: Double, longitude: Double, timestamp: Long) = TrackPointSample(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = 5f,
        timestampEpochMillis = timestamp,
    )
}
