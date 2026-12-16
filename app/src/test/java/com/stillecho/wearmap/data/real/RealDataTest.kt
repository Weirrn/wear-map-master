package com.stillecho.wearmap.data.real

import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.domain.repository.LocationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Test

class RealDataTest {
    private class Location : LocationProvider {
        override val state = MutableStateFlow(LocationState())
        override fun start() = Unit
        override fun stop() = Unit
        override fun simulateGpsCycle() = Unit
    }
    private var clock = 100_000L
    private val provider = Location()
    private val recorder = RealTrackRecorder(provider, now = { clock }, monotonic = { clock })
    private fun fix(lat: Double = 30.0, lon: Double = 120.0, accuracy: Float = 5f) {
        provider.state.value = LocationState(point = GeoPoint(lat, lon, Double.NaN), accuracyMeters = accuracy,
            lastUpdateEpochMillis = clock, gpsState = GpsState.Good)
    }
    private fun tick(seconds: Long = 2) { clock += seconds * 1_000; recorder.tick() }

    @Test fun `没有定位时只计时且没有轨迹或里程`() {
        recorder.start(ActivityType.Walking)
        tick(20)
        assertEquals(20, recorder.state.value.durationSeconds)
        assertEquals(0.0, recorder.state.value.distanceMeters, 0.0)
        assertTrue(recorder.state.value.trackPoints.isEmpty())
        assertFalse(LocationState().hasFix)
    }
    @Test fun `同一定位点不会重复产生里程`() {
        recorder.start(ActivityType.Walking); fix(); tick()
        repeat(8) { tick() }
        assertEquals(1, recorder.state.value.trackPoints.size)
        assertEquals(0.0, recorder.state.value.distanceMeters, 0.0)
    }
    @Test fun `里程来自有效点之间的实际距离`() {
        recorder.start(ActivityType.Walking); fix(); recorder.tick()
        clock += 10_000; fix(lat = 30.0001); recorder.tick()
        assertEquals(11.12, recorder.state.value.distanceMeters, 0.1)
        assertTrue(recorder.state.value.altitudeMeters.isNaN())
        assertEquals(0.0, recorder.state.value.elevationGainMeters, 0.0)
    }
    @Test fun `低精度与不合理跳点不计入距离`() {
        recorder.start(ActivityType.Walking); fix(); recorder.tick()
        clock += 2_000; fix(lat = 31.0); recorder.tick()
        assertEquals(0.0, recorder.state.value.distanceMeters, 0.0)
        clock += 2_000; fix(lat = 30.0001, accuracy = 150f); recorder.tick()
        assertEquals(1, recorder.state.value.trackPoints.size)
    }
    @Test fun `暂停期间移动不会跨段累计`() {
        recorder.start(ActivityType.Walking); fix(); recorder.tick(); recorder.pause()
        clock += 60_000; fix(lat = 31.0); recorder.resume(); recorder.tick()
        assertEquals(0.0, recorder.state.value.distanceMeters, 0.0)
        assertTrue(recorder.state.value.trackPoints[1].latitude.isNaN())
        assertEquals(0, recorder.state.value.durationSeconds)
    }
    @Test fun `过期定位不会继续累计且恢复时分段`() {
        recorder.start(ActivityType.Walking); fix(); recorder.tick(); tick(40)
        fix(lat = 30.005); recorder.tick()
        assertEquals(0.0, recorder.state.value.distanceMeters, 0.0)
        assertEquals(3, recorder.state.value.trackPoints.size)
    }
    @Test fun `恢复记录保持真实折线并暂停等待用户继续`() {
        val points = listOf(GeoPoint(30.0, 120.0), GeoPoint(30.001, 120.0))
        recorder.restoreState(RecordingState(trackPoints = points, distanceMeters = 111.0, durationSeconds = 90))
        assertEquals(points, recorder.state.value.trackPoints)
        assertEquals(RecordingPhase.Paused, recorder.state.value.phase)
        tick(20)
        assertEquals(90, recorder.state.value.durationSeconds)
    }
    @Test fun `没有定位时不能添加标记`() {
        recorder.start(ActivityType.Walking); recorder.addMarker()
        assertEquals(0, recorder.state.value.markerCount)
    }
    @Test fun `折线投影按位置计算剩余长度`() {
        val route = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.001))
        val projection = projectToRoute(GeoPoint(0.0, 0.0005), route)
        assertEquals(55.6, projection.remainingMeters, 0.2)
        assertEquals(0.0, projection.distanceFromRoute, 0.001)
        assertEquals(projection, projectToRoute(GeoPoint(0.0, 0.0005), route))
    }
    @Test fun `远离路线的点有真实横向距离`() {
        val projection = projectToRoute(GeoPoint(0.001, 0.0005), listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.001)))
        assertEquals(111.2, projection.distanceFromRoute, 0.2)
    }
    @Test fun `低精度位置不能添加轨迹标记`() {
        recorder.start(ActivityType.Walking)
        fix(accuracy = 100f)
        recorder.addMarker()
        assertEquals(0, recorder.state.value.markerCount)
        fix(accuracy = 5f)
        recorder.addMarker()
        assertEquals(listOf(provider.state.value.point), recorder.state.value.markerPoints)
    }
    @Test fun `暂停前后保留不足一秒的有效记录时间`() {
        recorder.start(ActivityType.Walking)
        clock += 400
        recorder.pause()
        clock += 60_000
        recorder.resume()
        clock += 600
        recorder.tick()
        assertEquals(1, recorder.state.value.durationSeconds)
    }
    @Test fun `空闲状态结束不会产生已完成记录`() {
        recorder.finish()
        assertEquals(RecordingPhase.Idle, recorder.state.value.phase)
    }
}
