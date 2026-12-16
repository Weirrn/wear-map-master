package com.stillecho.wearmap.data.fake

import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.GpsState
import com.stillecho.wearmap.domain.model.LocationState
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.MapMode
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.MapRenderState
import com.stillecho.wearmap.domain.model.NavigationPhase
import com.stillecho.wearmap.domain.model.NavigationState
import com.stillecho.wearmap.domain.model.NavigationStep
import com.stillecho.wearmap.domain.model.PlaceSuggestion
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.domain.model.RecordingState
import com.stillecho.wearmap.domain.model.RoutePlan
import com.stillecho.wearmap.domain.repository.DestinationRepository
import com.stillecho.wearmap.domain.repository.LocationProvider
import com.stillecho.wearmap.domain.repository.MapController
import com.stillecho.wearmap.domain.repository.NavigationEngine
import com.stillecho.wearmap.domain.repository.PlaceSearchProvider
import com.stillecho.wearmap.domain.repository.TrackRecorder
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FakeLocationProvider(
    private val scope: CoroutineScope,
) : LocationProvider {
    private val mutableState = MutableStateFlow(LocationState())
    override val state: StateFlow<LocationState> = mutableState.asStateFlow()
    private var job: Job? = null
    private var tick = 0

    override fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                delay(1_000)
                tick += 1
                val previous = mutableState.value
                mutableState.value = previous.copy(
                    point = previous.point.copy(
                        latitude = previous.point.latitude + 0.000012,
                        longitude = previous.point.longitude + 0.000009,
                        altitudeMeters = 42.0 + (tick % 4),
                    ),
                    speedKmh = if (tick % 8 == 0) 0.0 else 5.2,
                    bearingDegrees = ((tick * 7) % 360).toFloat(),
                    lastUpdateEpochMillis = System.currentTimeMillis(),
                )
            }
        }
    }

    override fun stop() {
        job?.cancel()
        job = null
    }

    override fun simulateGpsCycle() {
        val next = when (mutableState.value.gpsState) {
            GpsState.Good -> GpsState.Moderate
            GpsState.Moderate -> GpsState.Weak
            GpsState.Weak -> GpsState.Lost
            GpsState.Lost -> GpsState.Searching
            GpsState.Searching -> GpsState.Good
        }
        mutableState.value = mutableState.value.copy(
            gpsState = next,
            accuracyMeters = when (next) {
                GpsState.Good -> 3f
                GpsState.Moderate -> 8f
                GpsState.Weak -> 25f
                GpsState.Lost -> 99f
                GpsState.Searching -> 50f
            },
        )
    }
}

class FakePlaceSearchProvider : PlaceSearchProvider, DestinationRepository {
    private val places = listOf(
        PlaceSuggestion(
            id = "guangzhou-east",
            name = "广州东站",
            address = "天河区林和西路 · 距离 2.4 km",
            point = GeoPoint(23.1497, 113.3241),
            category = "车站",
        ),
        PlaceSuggestion(
            id = "home",
            name = "家",
            address = "体育西路 189 号",
            point = GeoPoint(23.1289, 113.3261),
            category = "快捷地点",
        ),
        PlaceSuggestion(
            id = "office",
            name = "公司",
            address = "天河北路 · 距离 1.8 km",
            point = GeoPoint(23.1426, 113.3278),
            category = "快捷地点",
        ),
        PlaceSuggestion(
            id = "tianhe-sports",
            name = "天河体育中心",
            address = "天河路 299 号",
            point = GeoPoint(23.1346, 113.3298),
            category = "最近地点",
        ),
        PlaceSuggestion(
            id = "huacheng-square",
            name = "花城广场",
            address = "珠江新城核心区",
            point = GeoPoint(23.1198, 113.3246),
            category = "收藏地点",
        ),
    )

    override suspend fun search(query: String): List<PlaceSuggestion> =
        if (query.isBlank()) places else places.filter {
            it.name.contains(query, ignoreCase = true) || it.address.contains(query, ignoreCase = true)
        }

    override suspend fun recentPlaces(): List<PlaceSuggestion> =
        places.filter { it.category == "最近地点" || it.id == "guangzhou-east" }

    override suspend fun favoritePlaces(): List<PlaceSuggestion> =
        places.filter { it.category == "收藏地点" || it.id in setOf("home", "office") }

    override suspend fun getDetails(id: String): Destination? = places.firstOrNull { it.id == id }?.toDestination()

    override suspend fun shortcuts(): List<PlaceSuggestion> = places

    override suspend fun remember(destination: Destination) = Unit

    private fun PlaceSuggestion.toDestination() = Destination(id, name, address, point)
}

class FakeNavigationEngine : NavigationEngine {
    private val mutableState = MutableStateFlow(NavigationState())
    override val state: StateFlow<NavigationState> = mutableState.asStateFlow()

    override suspend fun calculateWalkingRoute(destination: Destination): RoutePlan {
        val plan = RoutePlan(
            destination = destination,
            distanceMeters = 2_400,
            durationMinutes = 18,
            estimatedArrival = "10:23",
            steps = listOf(
                NavigationStep("step-1", Maneuver.Straight, 450, "体育西路", "沿体育西路向北直行"),
                NavigationStep("step-2", Maneuver.TurnRight, 150, "中山大道", "右转进入中山大道"),
                NavigationStep("step-3", Maneuver.Straight, 800, "中山大道", "继续直行"),
                NavigationStep("step-4", Maneuver.TurnLeft, 1_000, "林和西路", "左转进入林和西路"),
                NavigationStep("step-5", Maneuver.Arrive, 0, destination.name, "到达${destination.name}"),
            ),
            routePoints = listOf(
                GeoPoint(23.1327, 113.3268),
                GeoPoint(23.1362, 113.3270),
                GeoPoint(23.1384, 113.3301),
                GeoPoint(23.1446, 113.3280),
                destination.point,
            ),
        )
        mutableState.value = NavigationState(
            phase = NavigationPhase.Preview,
            route = plan,
            remainingDistanceMeters = plan.distanceMeters,
            remainingSeconds = plan.durationMinutes * 60,
            estimatedArrival = plan.estimatedArrival,
        )
        return plan
    }

    override fun previewRoute(route: RoutePlan) {
        mutableState.value = NavigationState(phase = NavigationPhase.Preview, route = route,
            remainingDistanceMeters = route.distanceMeters, remainingSeconds = route.durationSeconds,
            estimatedArrival = route.estimatedArrival)
    }

    override fun start(route: RoutePlan) {
        mutableState.value = NavigationState(
            phase = NavigationPhase.Navigating,
            route = route,
            remainingDistanceMeters = route.distanceMeters,
            remainingSeconds = route.durationMinutes * 60,
            estimatedArrival = route.estimatedArrival,
        )
    }

    override fun restore(
        route: RoutePlan,
        currentStepIndex: Int,
        remainingDistanceMeters: Int,
        remainingSeconds: Int,
        isOffRoute: Boolean,
    ) {
        val restoredIndex = currentStepIndex.coerceIn(0, route.steps.lastIndex)
        val hasArrived = route.steps.getOrNull(restoredIndex)?.maneuver == Maneuver.Arrive
        mutableState.value = NavigationState(
            phase = when {
                hasArrived -> NavigationPhase.Completed
                isOffRoute -> NavigationPhase.Rerouting
                else -> NavigationPhase.Navigating
            },
            route = route,
            currentStepIndex = restoredIndex,
            remainingDistanceMeters = remainingDistanceMeters.coerceAtLeast(0),
            remainingSeconds = remainingSeconds.coerceAtLeast(0),
            estimatedArrival = route.estimatedArrival,
            isOffRoute = isOffRoute,
            rerouteMessage = if (isOffRoute) "已偏离路线 · 正在重新规划" else null,
        )
    }

    override fun pause() {
        if (mutableState.value.phase == NavigationPhase.Navigating) {
            mutableState.value = mutableState.value.copy(phase = NavigationPhase.Paused)
        }
    }

    override fun resume() {
        if (mutableState.value.phase == NavigationPhase.Paused) {
            mutableState.value = mutableState.value.copy(phase = NavigationPhase.Navigating)
        }
    }

    override fun advanceStep() {
        val state = mutableState.value
        val lastIndex = state.route?.steps?.lastIndex ?: return
        if (state.currentStepIndex >= lastIndex) {
            complete()
            return
        }
        mutableState.value = state.copy(
            currentStepIndex = state.currentStepIndex + 1,
            remainingDistanceMeters = max(0, state.remainingDistanceMeters - (state.currentStep?.distanceMeters ?: 0)),
        )
    }

    override fun tick(seconds: Int) {
        val state = mutableState.value
        if (state.phase != NavigationPhase.Navigating) return
        if (state.currentStep?.maneuver == Maneuver.Arrive) {
            complete()
            return
        }
        val stepDistance = state.currentStep?.distanceMeters ?: 0
        val distanceDelta = max(1, seconds * 2)
        val updatedRoute = state.route?.let { route ->
            val steps = route.steps.toMutableList()
            val index = state.currentStepIndex
            val current = steps.getOrNull(index)
            if (current != null && current.distanceMeters > 0) {
                steps[index] = current.copy(distanceMeters = max(0, current.distanceMeters - distanceDelta))
            }
            route.copy(steps = steps)
        }
        mutableState.value = state.copy(
            route = updatedRoute,
            remainingSeconds = max(0, state.remainingSeconds - seconds),
            remainingDistanceMeters = max(0, state.remainingDistanceMeters - distanceDelta),
        )
        if (stepDistance in 1..distanceDelta) advanceStep()
    }

    override fun simulateOffRoute() {
        mutableState.value = mutableState.value.copy(
            phase = NavigationPhase.Rerouting,
            isOffRoute = true,
            rerouteMessage = "已偏离路线 · 正在重新规划",
        )
    }

    override fun reroute() {
        mutableState.value = mutableState.value.copy(
            phase = NavigationPhase.Navigating,
            isOffRoute = false,
            rerouteMessage = "已找到新路线",
            remainingDistanceMeters = mutableState.value.remainingDistanceMeters + 120,
            remainingSeconds = mutableState.value.remainingSeconds + 90,
        )
    }

    override fun setVoiceEnabled(enabled: Boolean) {
        mutableState.value = mutableState.value.copy(voiceEnabled = enabled)
    }

    override fun setVibrationEnabled(enabled: Boolean) {
        mutableState.value = mutableState.value.copy(vibrationEnabled = enabled)
    }

    override fun complete() {
        mutableState.value = mutableState.value.copy(
            phase = NavigationPhase.Completed,
            remainingDistanceMeters = 0,
            remainingSeconds = 0,
        )
    }

    override fun stop() {
        mutableState.value = NavigationState()
    }
}

class FakeTrackRecorder(
    private val locationProvider: LocationProvider,
) : TrackRecorder {
    private val mutableState = MutableStateFlow(RecordingState())
    override val state: StateFlow<RecordingState> = mutableState.asStateFlow()

    override fun start(activityType: ActivityType) {
        val location = locationProvider.state.value
        mutableState.value = RecordingState(
            phase = RecordingPhase.Recording,
            activityType = activityType,
            currentSpeedKmh = 5.2,
            averageSpeedKmh = 4.8,
            maxSpeedKmh = 5.2,
            altitudeMeters = location.point.altitudeMeters,
            minAltitudeMeters = location.point.altitudeMeters,
            maxAltitudeMeters = location.point.altitudeMeters,
            trackPoints = listOf(location.point),
        )
    }

    override fun restore(
        activityType: ActivityType,
        durationSeconds: Long,
        distanceMeters: Double,
        paused: Boolean,
    ) {
        val location = locationProvider.state.value
        val safeDuration = durationSeconds.coerceAtLeast(0)
        val safeDistance = distanceMeters.coerceAtLeast(0.0)
        val averageSpeed = if (safeDuration == 0L) 0.0 else safeDistance / safeDuration * 3.6
        mutableState.value = RecordingState(
            phase = if (paused) RecordingPhase.Paused else RecordingPhase.Recording,
            activityType = activityType,
            durationSeconds = safeDuration,
            distanceMeters = safeDistance,
            currentSpeedKmh = if (paused) 0.0 else 5.2,
            averageSpeedKmh = averageSpeed,
            maxSpeedKmh = maxOf(5.2, averageSpeed),
            altitudeMeters = location.point.altitudeMeters,
            minAltitudeMeters = location.point.altitudeMeters,
            maxAltitudeMeters = location.point.altitudeMeters,
            trackPoints = listOf(location.point),
        )
    }

    override fun pause() {
        if (mutableState.value.phase == RecordingPhase.Recording) {
            mutableState.value = mutableState.value.copy(
                phase = RecordingPhase.Paused,
                currentSpeedKmh = 0.0,
            )
        }
    }

    override fun resume() {
        if (mutableState.value.phase == RecordingPhase.Paused) {
            mutableState.value = mutableState.value.copy(
                phase = RecordingPhase.Recording,
                currentSpeedKmh = 5.2,
            )
        }
    }

    override fun tick(seconds: Int) {
        val state = mutableState.value
        if (state.phase != RecordingPhase.Recording) return
        val location = locationProvider.state.value
        val distanceDelta = state.currentSpeedKmh / 3.6 * seconds
        val newDistance = state.distanceMeters + distanceDelta
        val newDuration = state.durationSeconds + seconds
        val average = if (newDuration == 0L) 0.0 else newDistance / newDuration * 3.6
        val altitude = location.point.altitudeMeters
        mutableState.value = state.copy(
            durationSeconds = newDuration,
            distanceMeters = newDistance,
            currentSpeedKmh = location.speedKmh.coerceAtLeast(4.4),
            averageSpeedKmh = average,
            maxSpeedKmh = maxOf(state.maxSpeedKmh, location.speedKmh.coerceAtLeast(5.2)),
            altitudeMeters = altitude,
            minAltitudeMeters = minOf(state.minAltitudeMeters, altitude),
            maxAltitudeMeters = maxOf(state.maxAltitudeMeters, altitude),
            elevationGainMeters = state.elevationGainMeters + 0.04 * seconds,
            elevationLossMeters = state.elevationLossMeters + 0.015 * seconds,
            trackPoints = (state.trackPoints + location.point).takeLast(240),
        )
    }

    override fun addMarker() {
        if (mutableState.value.phase != RecordingPhase.Idle) {
            val currentPoint = locationProvider.state.value.point
            mutableState.value = mutableState.value.copy(
                markerCount = mutableState.value.markerCount + 1,
                markerPoints = mutableState.value.markerPoints + currentPoint,
            )
        }
    }

    override fun finish() {
        mutableState.value = mutableState.value.copy(
            phase = RecordingPhase.Completed,
            currentSpeedKmh = 0.0,
        )
    }

    override fun discard() {
        mutableState.value = RecordingState()
    }
}

class FakeMapController : MapController {
    private val mutableState = MutableStateFlow(MapRenderState())
    override val state: StateFlow<MapRenderState> = mutableState.asStateFlow()

    override fun setMode(mode: MapMode) {
        mutableState.value = mutableState.value.copy(mode = mode)
    }

    override fun setVisibility(isVisible: Boolean, isRenderingEnabled: Boolean) {
        mutableState.value = mutableState.value.copy(
            isVisible = isVisible,
            isRenderingEnabled = isVisible && isRenderingEnabled,
        )
    }

    override fun onUserInteraction() {
        mutableState.value = mutableState.value.copy(cameraMode = MapCameraState.FreeExplore)
    }

    override fun beginReturnToNavigation(seconds: Int) {
        mutableState.value = mutableState.value.copy(
            cameraMode = MapCameraState.ReturningToNavigation(seconds.coerceAtLeast(1)),
        )
    }

    override fun returnToNavigation() {
        mutableState.value = mutableState.value.copy(cameraMode = MapCameraState.FollowNavigation)
    }

    override fun zoomBy(delta: Float) {
        mutableState.value = mutableState.value.copy(
            zoomLevel = (mutableState.value.zoomLevel + delta).coerceIn(12f, 20f),
            cameraMode = MapCameraState.FreeExplore,
        )
    }

    override fun requestCameraFit() {
        mutableState.value = mutableState.value.copy(
            cameraMode = MapCameraState.FreeExplore,
            cameraRequestId = mutableState.value.cameraRequestId + 1,
        )
    }

    override fun toggleOrientation() {
        mutableState.value = mutableState.value.copy(
            orientation = if (mutableState.value.orientation == MapOrientation.HeadingUp) {
                MapOrientation.NorthUp
            } else {
                MapOrientation.HeadingUp
            },
        )
    }

    override fun updateAutoReturn(enabled: Boolean) {
        mutableState.value = mutableState.value.copy(autoReturnEnabled = enabled)
    }

    override fun updateDefaultOrientation(orientation: MapOrientation) {
        mutableState.value = mutableState.value.copy(orientation = orientation)
    }
}
