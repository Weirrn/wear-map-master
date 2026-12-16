package com.stillecho.wearmap.data.real

import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.domain.repository.*
import kotlinx.coroutines.flow.*

/** 仅消费新的、可信的定位点；暂停、断点和定位丢失后不连接跨段距离。 */
class RealTrackRecorder(
    private val location: LocationProvider,
    private val now: () -> Long = System::currentTimeMillis,
    private val monotonic: () -> Long = { System.nanoTime() / 1_000_000 },
) : TrackRecorder {
    private val mutable = MutableStateFlow(RecordingState())
    override val state = mutable.asStateFlow()
    private var previous: LocationState? = null
    private var lastSeen = 0L
    private var lastTick = 0L
    private var remainder = 0L

    override fun start(activityType: ActivityType) {
        mutable.value = RecordingState(startedAtEpochMillis = now(), phase = RecordingPhase.Recording, activityType = activityType)
        previous = null; lastSeen = 0; lastTick = monotonic(); remainder = 0
    }
    override fun restore(activityType: ActivityType, durationSeconds: Long, distanceMeters: Double, paused: Boolean) {
        restoreState(RecordingState(activityType = activityType, durationSeconds = durationSeconds,
            distanceMeters = distanceMeters, phase = RecordingPhase.Paused))
    }
    fun restoreState(recording: RecordingState) {
        mutable.value = recording.copy(phase = RecordingPhase.Paused, currentSpeedKmh = 0.0)
        previous = null; lastSeen = 0; lastTick = monotonic(); remainder = 0
    }
    override fun pause() {
        if (state.value.phase != RecordingPhase.Recording) return
        tick()
        mutable.update { it.copy(phase = RecordingPhase.Paused, currentSpeedKmh = 0.0) }
        previous = null
    }
    override fun resume() {
        if (state.value.phase != RecordingPhase.Paused) return
        previous = null; lastTick = monotonic()
        mutable.update { it.copy(phase = RecordingPhase.Recording) }
    }
    override fun tick(seconds: Int) {
        val current = state.value
        if (current.phase != RecordingPhase.Recording) return
        val tickTime = monotonic()
        val elapsed = (tickTime - lastTick).coerceAtLeast(0) + remainder
        lastTick = tickTime; remainder = elapsed % 1_000
        val duration = current.durationSeconds + elapsed / 1_000
        var updated = current.copy(durationSeconds = duration,
            averageSpeedKmh = if (duration > 0) current.distanceMeters / duration * 3.6 else 0.0)
        val fix = location.state.value
        if (!fix.isFresh(now()) || !fix.accuracyMeters.isFinite() || fix.accuracyMeters > 40) {
            previous = null
            mutable.value = updated.copy(currentSpeedKmh = 0.0)
            return
        }
        if (fix.lastUpdateEpochMillis <= lastSeen) {
            mutable.value = if (now() - fix.lastUpdateEpochMillis > 5_000) updated.copy(currentSpeedKmh = 0.0) else updated
            return
        }
        lastSeen = fix.lastUpdateEpochMillis
        val last = previous
        val gap = if (last == null) 0L else fix.lastUpdateEpochMillis - last.lastUpdateEpochMillis
        val delta = if (last == null) 0.0 else geoDistance(last.point, fix.point)
        val threshold = maxOf(3.0, fix.accuracyMeters.toDouble() * 0.4, (last?.accuracyMeters ?: 0f) * 0.4)
        if (last != null && gap in 1..30_000 && delta / (gap / 1_000.0) > 20) { mutable.value = updated; return }
        if (last != null && gap in 1..30_000 && delta < threshold) {
            mutable.value = updated.copy(currentSpeedKmh = 0.0)
            return
        }
        val connected = last != null && gap in 1..30_000
        val distance = updated.distanceMeters + if (connected) delta else 0.0
        val altitude = fix.point.altitudeMeters
        val altitudeDelta = if (connected && altitude.isFinite() && last!!.point.altitudeMeters.isFinite()) altitude - last.point.altitudeMeters else 0.0
        // 用非有限点分隔中断的轨迹段，地图绘制层不会跨段连线。
        val breakPoint = if (!connected && updated.trackPoints.isNotEmpty()) listOf(GeoPoint(Double.NaN, Double.NaN)) else emptyList()
        updated = updated.copy(
            distanceMeters = distance,
            currentSpeedKmh = if (connected) fix.speedKmh.coerceAtLeast(0.0) else 0.0,
            averageSpeedKmh = if (updated.durationSeconds > 0) distance / updated.durationSeconds * 3.6 else 0.0,
            maxSpeedKmh = maxOf(updated.maxSpeedKmh, if (connected) fix.speedKmh else 0.0),
            altitudeMeters = altitude,
            minAltitudeMeters = if (altitude.isFinite()) minOf(updated.minAltitudeMeters.takeIf { it.isFinite() } ?: altitude, altitude) else updated.minAltitudeMeters,
            maxAltitudeMeters = if (altitude.isFinite()) maxOf(updated.maxAltitudeMeters.takeIf { it.isFinite() } ?: altitude, altitude) else updated.maxAltitudeMeters,
            elevationGainMeters = updated.elevationGainMeters + if (altitudeDelta > 3) altitudeDelta else 0.0,
            elevationLossMeters = updated.elevationLossMeters + if (altitudeDelta < -3) -altitudeDelta else 0.0,
            trackPoints = updated.trackPoints + breakPoint + fix.point,
        )
        previous = fix
        mutable.value = updated
    }
    override fun addMarker() {
        val fix = location.state.value
        if (!fix.isFresh(now()) || !fix.accuracyMeters.isFinite() || fix.accuracyMeters > 40 ||
            state.value.phase !in setOf(RecordingPhase.Recording, RecordingPhase.Paused)) return
        mutable.update { it.copy(markerCount = it.markerCount + 1, markerPoints = it.markerPoints + fix.point) }
    }
    override fun finish() {
        if (state.value.phase !in setOf(RecordingPhase.Recording, RecordingPhase.Paused)) return
        pause(); mutable.update { it.copy(phase = RecordingPhase.Completed) }
    }
    override fun discard() { previous = null; mutable.value = RecordingState() }
}
