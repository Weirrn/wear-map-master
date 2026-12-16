package com.stillecho.wearmap.tracking

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class TrackPointSample(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double = 0.0,
    val accuracyMeters: Float,
    val speedMetersPerSecond: Float = 0f,
    val bearingDegrees: Float = 0f,
    val timestampEpochMillis: Long,
)

object TrackMath {
    fun distanceMeters(first: TrackPointSample, second: TrackPointSample): Double {
        val lat1 = Math.toRadians(first.latitude)
        val lat2 = Math.toRadians(second.latitude)
        val deltaLat = lat2 - lat1
        val deltaLon = Math.toRadians(second.longitude - first.longitude)
        val value = sin(deltaLat / 2) * sin(deltaLat / 2) +
            cos(lat1) * cos(lat2) * sin(deltaLon / 2) * sin(deltaLon / 2)
        return 2 * EARTH_RADIUS_METERS * asin(sqrt(value.coerceIn(0.0, 1.0)))
    }

    private const val EARTH_RADIUS_METERS = 6_371_000.0
}

enum class PointRejectionReason {
    Paused,
    PoorAccuracy,
    Duplicate,
    ImplausibleJump,
    NonMonotonicTime,
}

sealed interface PointDecision {
    data object Accept : PointDecision
    data class Reject(val reason: PointRejectionReason) : PointDecision
}

class TrackPointFilter(
    private val maxAccuracyMeters: Float = 60f,
    private val duplicateDistanceMeters: Double = 1.5,
    private val maxPlausibleSpeedMetersPerSecond: Double = 12.0,
) {
    fun evaluate(
        previous: TrackPointSample?,
        candidate: TrackPointSample,
        isRecording: Boolean,
    ): PointDecision {
        if (!isRecording) return PointDecision.Reject(PointRejectionReason.Paused)
        if (!candidate.accuracyMeters.isFinite() || candidate.accuracyMeters > maxAccuracyMeters) {
            return PointDecision.Reject(PointRejectionReason.PoorAccuracy)
        }
        if (previous == null) return PointDecision.Accept

        val elapsedMillis = candidate.timestampEpochMillis - previous.timestampEpochMillis
        if (elapsedMillis <= 0) return PointDecision.Reject(PointRejectionReason.NonMonotonicTime)

        val distance = TrackMath.distanceMeters(previous, candidate)
        if (distance < duplicateDistanceMeters) {
            return PointDecision.Reject(PointRejectionReason.Duplicate)
        }

        val inferredSpeed = distance / (elapsedMillis / 1_000.0)
        if (inferredSpeed > maxPlausibleSpeedMetersPerSecond) {
            return PointDecision.Reject(PointRejectionReason.ImplausibleJump)
        }
        return PointDecision.Accept
    }
}

enum class TrackSessionState {
    Idle,
    Recording,
    Paused,
    Finished,
}

enum class TrackSessionEvent {
    Start,
    Pause,
    Resume,
    Finish,
}

object TrackSessionStateMachine {
    fun reduce(state: TrackSessionState, event: TrackSessionEvent): TrackSessionState = when (state) {
        TrackSessionState.Idle -> if (event == TrackSessionEvent.Start) TrackSessionState.Recording else state
        TrackSessionState.Recording -> when (event) {
            TrackSessionEvent.Pause -> TrackSessionState.Paused
            TrackSessionEvent.Finish -> TrackSessionState.Finished
            else -> state
        }

        TrackSessionState.Paused -> when (event) {
            TrackSessionEvent.Resume -> TrackSessionState.Recording
            TrackSessionEvent.Finish -> TrackSessionState.Finished
            else -> state
        }

        TrackSessionState.Finished -> state
    }
}

class TrackAccumulator(
    private val filter: TrackPointFilter = TrackPointFilter(),
) {
    var state: TrackSessionState = TrackSessionState.Idle
        private set
    var totalDistanceMeters: Double = 0.0
        private set
    var acceptedPointCount: Int = 0
        private set

    private var lastAcceptedPoint: TrackPointSample? = null

    fun dispatch(event: TrackSessionEvent) {
        state = TrackSessionStateMachine.reduce(state, event)
    }

    fun add(candidate: TrackPointSample): PointDecision {
        val decision = filter.evaluate(
            previous = lastAcceptedPoint,
            candidate = candidate,
            isRecording = state == TrackSessionState.Recording,
        )
        if (decision == PointDecision.Accept) {
            lastAcceptedPoint?.let { totalDistanceMeters += TrackMath.distanceMeters(it, candidate) }
            lastAcceptedPoint = candidate
            acceptedPointCount += 1
        }
        return decision
    }
}
