package com.stillecho.wearmap.tracking

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackPointFilterTest {
    private val filter = TrackPointFilter()

    @Test
    fun rejectsPoorAccuracy() {
        val candidate = point(39.9, 116.4, 0, accuracy = 120f)
        assertEquals(
            PointDecision.Reject(PointRejectionReason.PoorAccuracy),
            filter.evaluate(null, candidate, isRecording = true),
        )
    }

    @Test
    fun rejectsImplausibleJump() {
        val previous = point(39.9, 116.4, 0)
        val candidate = point(40.0, 116.5, 1_000)
        assertEquals(
            PointDecision.Reject(PointRejectionReason.ImplausibleJump),
            filter.evaluate(previous, candidate, isRecording = true),
        )
    }

    @Test
    fun rejectsDuplicatePoint() {
        val previous = point(39.9, 116.4, 0)
        val candidate = point(39.9, 116.400001, 5_000)
        assertEquals(
            PointDecision.Reject(PointRejectionReason.Duplicate),
            filter.evaluate(previous, candidate, isRecording = true),
        )
    }

    private fun point(
        latitude: Double,
        longitude: Double,
        timestamp: Long,
        accuracy: Float = 5f,
    ) = TrackPointSample(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracy,
        timestampEpochMillis = timestamp,
    )
}
