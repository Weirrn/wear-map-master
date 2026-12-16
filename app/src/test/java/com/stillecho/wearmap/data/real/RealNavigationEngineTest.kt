package com.stillecho.wearmap.data.real

import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.domain.repository.LocationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Test

class RealNavigationEngineTest {
    private val points = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.001), GeoPoint(0.001, 0.001))
    private val route = RoutePlan(Destination("测试", "测试终点", "测试地址", points.last()),
        222, 4, "12:00", listOf(
            NavigationStep("第一段", Maneuver.Straight, 111, "测试道路", "直行", points.take(2)),
            NavigationStep("第二段", Maneuver.TurnLeft, 111, "测试道路", "左转", points.drop(1)),
            NavigationStep("到达", Maneuver.Arrive, 0, "测试终点", "到达")), points, 240)
    private val location = object : LocationProvider {
        override val state = MutableStateFlow(LocationState())
        override fun start() = Unit
        override fun stop() = Unit
        override fun simulateGpsCycle() = Unit
    }
    private fun engine() = RealNavigationEngine({ route }, location, CoroutineScope(Job() + Dispatchers.Unconfined))

    @Test fun `恢复保留进度与偏航状态`() {
        val engine = engine()
        engine.restore(route, 1, 80, 90, true)
        assertEquals(1, engine.state.value.currentStepIndex)
        assertEquals(80, engine.state.value.remainingDistanceMeters)
        assertEquals(90, engine.state.value.remainingSeconds)
        assertTrue(engine.state.value.isOffRoute)
        assertEquals(NavigationPhase.Navigating, engine.state.value.phase)
    }
    @Test fun `新路线开始清理旧转向和偏航`() {
        val engine = engine()
        engine.restore(route, 1, 80, 90, true)
        engine.start(route)
        assertEquals(0, engine.state.value.currentStepIndex)
        assertFalse(engine.state.value.isOffRoute)
        assertNull(engine.state.value.rerouteMessage)
        assertEquals(route.estimatedArrival, engine.state.value.estimatedArrival)
    }
    @Test fun `暂停时不推进并且停止后不能恢复为空导航`() {
        val engine = engine()
        engine.start(route)
        engine.pause()
        val paused = engine.state.value
        engine.tick(60)
        assertEquals(paused, engine.state.value)
        engine.stop()
        engine.resume()
        assertEquals(NavigationPhase.Idle, engine.state.value.phase)
    }
    @Test fun `重规划取消后迟到结果不能重新启动导航`() = runBlocking {
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val response = CompletableDeferred<RoutePlan>()
        val engine = RealNavigationEngine({ withContext(NonCancellable) { response.await() } }, location, scope)
        engine.start(route)
        engine.reroute()
        assertEquals(NavigationPhase.Rerouting, engine.state.value.phase)
        engine.pause()
        response.complete(route)
        yield()
        assertEquals(NavigationPhase.Paused, engine.state.value.phase)
        scope.cancel()
    }
    @Test fun `缓存折线投影在弯道和重复点仍保持正确剩余距离`() {
        val geometry = RouteGeometry(listOf(points[0], points[0], points[1], points[2]))
        val projection = geometry.project(GeoPoint(0.0, 0.0005))
        assertEquals(166.79, projection.remainingMeters, 0.3)
        assertEquals(0.0, projection.distanceFromRoute, 0.001)
        assertEquals(222.39, geometry.totalMeters, 0.3)
        assertEquals(Double.POSITIVE_INFINITY, geometry.project(GeoPoint(Double.NaN, 0.0)).distanceFromRoute, 0.0)
    }
}
