package com.stillecho.wearmap.data.real

import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.domain.repository.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

class RealNavigationEngine(
    private val calculateRoute: suspend (Destination) -> RoutePlan,
    private val location: LocationProvider,
    private val scope: CoroutineScope,
) : NavigationEngine {
    constructor(routes: AmapRouteService, location: LocationProvider, scope: CoroutineScope) :
        this(routes::walking, location, scope) {
            recalculate = { destination, mode -> routes.routes(destination, mode).first() }
        }
    private val mutable = MutableStateFlow(NavigationState())
    override val state = mutable.asStateFlow()
    private var original: RoutePlan? = null
    private var recalculate: suspend (Destination, RouteMode) -> RoutePlan = { destination, _ -> calculateRoute(destination) }
    private var lastFix = 0L
    private var rerouteJob: Job? = null
    private var lastReroute = 0L
    private var geometry = RouteGeometry(emptyList())
    private var stepGeometry = emptyList<Pair<Int, RouteGeometry>>()

    private fun prepare(route: RoutePlan) {
        require(route.steps.isNotEmpty() && route.routePoints.size >= 2) { "路线数据不完整，请重新规划" }
        original = route
        geometry = RouteGeometry(route.routePoints)
        stepGeometry = route.steps.mapIndexedNotNull { index, step ->
            if (step.maneuver == Maneuver.Arrive || step.routePoints.size < 2) null
            else index to RouteGeometry(step.routePoints)
        }
        lastFix = 0
    }

    override suspend fun calculateWalkingRoute(destination: Destination): RoutePlan {
        val route = calculateRoute(destination)
        currentCoroutineContext().ensureActive()
        previewRoute(route)
        return route
    }
    override fun previewRoute(route: RoutePlan) {
        prepare(route)
        lastReroute = 0
        mutable.value = NavigationState(phase = NavigationPhase.Preview, route = route,
            remainingDistanceMeters = route.distanceMeters, remainingSeconds = route.durationSeconds,
            estimatedArrival = route.estimatedArrival)
    }

    override fun start(route: RoutePlan) {
        require(route.mode != RouteMode.Transit) { "公共交通仅支持换乘步骤引导" }
        prepare(route)
        mutable.update { it.copy(phase = NavigationPhase.Navigating, route = route,
            currentStepIndex = 0, isOffRoute = false, rerouteMessage = null,
            estimatedArrival = route.estimatedArrival,
            remainingDistanceMeters = route.distanceMeters, remainingSeconds = route.durationSeconds) }
    }
    override fun restore(route: RoutePlan, currentStepIndex: Int, remainingDistanceMeters: Int, remainingSeconds: Int, isOffRoute: Boolean) {
        prepare(route)
        val seconds = remainingSeconds.coerceIn(0, route.durationSeconds.coerceAtLeast(0))
        mutable.update { it.copy(phase = NavigationPhase.Navigating, route = route,
            currentStepIndex = currentStepIndex.coerceIn(0, route.steps.lastIndex),
            remainingDistanceMeters = remainingDistanceMeters.coerceIn(0, route.distanceMeters.coerceAtLeast(0)),
            remainingSeconds = seconds, estimatedArrival = arrivalTime(seconds),
            isOffRoute = isOffRoute, rerouteMessage = if (isOffRoute) "等待定位确认路线" else null) }
    }
    override fun pause() {
        if (state.value.phase !in setOf(NavigationPhase.Navigating, NavigationPhase.Rerouting)) return
        rerouteJob?.cancel()
        mutable.update { it.copy(phase = NavigationPhase.Paused, rerouteMessage = null) }
    }
    override fun resume() {
        if (state.value.phase == NavigationPhase.Paused) {
            lastFix = 0
            mutable.update { it.copy(phase = NavigationPhase.Navigating) }
        }
    }
    override fun advanceStep() = Unit
    override fun simulateOffRoute() = Unit
    override fun tick(seconds: Int) {
        val current = state.value
        if (current.phase != NavigationPhase.Navigating) return
        val fix = location.state.value
        val route = original ?: return
        if (!fix.isFresh() || !fix.accuracyMeters.isFinite() || fix.accuracyMeters > 60 || fix.lastUpdateEpochMillis == lastFix) return
        lastFix = fix.lastUpdateEpochMillis
        val projection = geometry.project(fix.point)
        if (projection.distanceFromRoute > maxOf(45.0, fix.accuracyMeters * 1.5)) {
            mutable.update { it.copy(isOffRoute = true, rerouteMessage = "已偏离路线") }
            reroute()
            return
        }
        val candidates = stepGeometry.map { (index, segment) -> index to segment.project(fix.point) }
        val step = candidates.minByOrNull { it.second.distanceFromRoute } ?: return
        val geometryLength = geometry.totalMeters.coerceAtLeast(1.0)
        val remaining = (route.distanceMeters * projection.remainingMeters / geometryLength).roundToInt()
        if (projection.remainingMeters < 25 && geoDistance(fix.point, route.destination.point) < 25 && fix.accuracyMeters <= 25) {
            complete(); return
        }
        val remainingSeconds = (route.durationSeconds * remaining.toDouble() / route.distanceMeters.coerceAtLeast(1)).roundToInt()
        val updatedSteps = route.steps.toMutableList()
        updatedSteps[step.first] = updatedSteps[step.first].copy(distanceMeters = step.second.remainingMeters.roundToInt())
        mutable.update { it.copy(route = route.copy(steps = updatedSteps), currentStepIndex = step.first,
            remainingDistanceMeters = remaining, remainingSeconds = remainingSeconds,
            estimatedArrival = arrivalTime(remainingSeconds),
            isOffRoute = false, rerouteMessage = null) }
    }
    override fun reroute() {
        if (state.value.phase != NavigationPhase.Navigating) return
        val destination = original?.destination ?: return
        if (rerouteJob?.isActive == true || System.currentTimeMillis() - lastReroute < 30_000) return
        lastReroute = System.currentTimeMillis()
        rerouteJob = scope.launch {
            mutable.update { it.copy(phase = NavigationPhase.Rerouting, rerouteMessage = "正在请求真实路线") }
            try {
                val route = recalculate(destination, original?.mode ?: RouteMode.Walking)
                currentCoroutineContext().ensureActive()
                start(route)
                mutable.update { it.copy(isOffRoute = false, rerouteMessage = null) }
            } catch (cancel: CancellationException) { throw cancel
            } catch (_: Exception) {
                mutable.update { it.copy(phase = NavigationPhase.Navigating, isOffRoute = true, rerouteMessage = "重规划失败，等待定位或网络恢复") }
            }
        }
    }
    override fun setVoiceEnabled(enabled: Boolean) { mutable.update { it.copy(voiceEnabled = enabled) } }
    override fun setVibrationEnabled(enabled: Boolean) { mutable.update { it.copy(vibrationEnabled = enabled) } }
    override fun complete() { rerouteJob?.cancel(); mutable.update { it.copy(phase = NavigationPhase.Completed, currentStepIndex = it.route?.steps?.lastIndex ?: 0,
        remainingDistanceMeters = 0, remainingSeconds = 0, isOffRoute = false) } }
    override fun stop() { rerouteJob?.cancel(); original = null; stepGeometry = emptyList(); geometry = RouteGeometry(emptyList()); lastReroute = 0; mutable.value = NavigationState() }
    private fun arrivalTime(seconds: Int) = LocalTime.now().plusSeconds(seconds.toLong()).format(DateTimeFormatter.ofPattern("HH:mm"))
}
