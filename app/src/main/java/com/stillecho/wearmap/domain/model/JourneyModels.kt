package com.stillecho.wearmap.domain.model

import java.time.LocalDateTime

enum class ActivityType(val label: String) {
    Walking("步行"),
    Running("跑步"),
    Cycling("骑行"),
    Hiking("徒步"),
    Other("其他"),
}

enum class GpsState {
    Searching,
    Good,
    Moderate,
    Weak,
    Lost,
}

enum class Maneuver {
    Straight,
    TurnRight,
    TurnLeft,
    Arrive,
    OffRoute,
}

enum class MapMode {
    LocationMap,
    RouteOverviewMap,
    NavigationMap,
    TrackRecordingMap,
    TrackHistoryMap,
}

enum class MapOrientation {
    HeadingUp,
    NorthUp,
}

enum class NavigationDisplayMode {
    INSTRUCTION,
    MAP,
}

enum class RecordingDisplayMode {
    METRICS,
    MAP,
}

sealed interface MapCameraState {
    data object FollowNavigation : MapCameraState
    data object FreeExplore : MapCameraState
    data class ReturningToNavigation(val secondsRemaining: Int) : MapCameraState
}

sealed interface AppSessionState {
    data object Idle : AppSessionState
    data object Locating : AppSessionState
    data object ViewingLocation : AppSessionState
    data object SelectingDestination : AppSessionState
    data object RoutePreview : AppSessionState
    data object Navigating : AppSessionState
    data object Recording : AppSessionState
    data object NavigatingAndRecording : AppSessionState
    data object RecordingPaused : AppSessionState
    data object NavigationCompleted : AppSessionState
    data object TrackCompleted : AppSessionState
    data object GPSUnavailable : AppSessionState
    data object OffRoute : AppSessionState
}

sealed interface HomePanelState {
    data object Collapsed : HomePanelState
    data object ActionsVisible : HomePanelState
    data object PlacesVisible : HomePanelState
}

fun HomePanelState.expandOneLevel(): HomePanelState = when (this) {
    HomePanelState.Collapsed -> HomePanelState.ActionsVisible
    HomePanelState.ActionsVisible -> HomePanelState.PlacesVisible
    HomePanelState.PlacesVisible -> HomePanelState.PlacesVisible
}

/** Only supported transport modes. Transit is an itinerary, not automated turn-by-turn navigation. */
enum class RouteMode(val label: String, val symbol: String) {
    Walking("步行", "↟"),
    Cycling("骑行", "◇"),
    Transit("公交地铁", "▤"),
}

enum class NavigationPhase {
    Idle,
    Preview,
    Navigating,
    Paused,
    Rerouting,
    Completed,
    Failed,
}

enum class RecordingPhase {
    Idle,
    Recording,
    Paused,
    Saving,
    Completed,
}

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double = 0.0,
)

data class PlaceSuggestion(
    val id: String,
    val name: String,
    val address: String,
    val point: GeoPoint,
    val category: String = "地点",
)

data class Destination(
    val id: String,
    val name: String,
    val address: String,
    val point: GeoPoint,
)

data class NavigationStep(
    val id: String,
    val maneuver: Maneuver,
    val distanceMeters: Int,
    val roadName: String,
    val instruction: String,
    val routePoints: List<GeoPoint> = emptyList(),
)

data class RoutePlan(
    val destination: Destination,
    val distanceMeters: Int,
    val durationMinutes: Int,
    val estimatedArrival: String,
    val steps: List<NavigationStep>,
    val routePoints: List<GeoPoint>,
    val durationSeconds: Int = durationMinutes * 60,
    val mode: RouteMode = RouteMode.Walking,
    val summary: String = "",
    val fareYuan: Float? = null,
    val transfers: Int? = null,
    val walkingMeters: Int? = null,
)

data class LocationState(
    val point: GeoPoint = GeoPoint(Double.NaN, Double.NaN, Double.NaN),
    val areaName: String = "等待真实定位",
    val speedKmh: Double = 0.0,
    val bearingDegrees: Float = 0f,
    val accuracyMeters: Float = Float.NaN,
    val gpsState: GpsState = GpsState.Searching,
    val lastUpdateEpochMillis: Long = 0L,
    val errorMessage: String? = null,
) {
    val hasFix: Boolean get() = point.latitude.isFinite() && point.longitude.isFinite() && lastUpdateEpochMillis > 0
    fun isFresh(now: Long = System.currentTimeMillis()): Boolean = hasFix &&
        now - lastUpdateEpochMillis in 0..30_000 && gpsState !in setOf(GpsState.Searching, GpsState.Lost)
}

data class NavigationState(
    val phase: NavigationPhase = NavigationPhase.Idle,
    val route: RoutePlan? = null,
    val currentStepIndex: Int = 0,
    val remainingDistanceMeters: Int = 0,
    val remainingSeconds: Int = 0,
    val estimatedArrival: String = "--:--",
    val isOffRoute: Boolean = false,
    val rerouteMessage: String? = null,
    val voiceEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
) {
    val currentStep: NavigationStep?
        get() = route?.steps?.getOrNull(currentStepIndex)

    val nextStep: NavigationStep?
        get() = route?.steps?.getOrNull(currentStepIndex + 1)
}

data class RecordingState(
    val startedAtEpochMillis: Long = 0L,
    val phase: RecordingPhase = RecordingPhase.Idle,
    val activityType: ActivityType = ActivityType.Walking,
    val durationSeconds: Long = 0,
    val distanceMeters: Double = 0.0,
    val currentSpeedKmh: Double = 0.0,
    val averageSpeedKmh: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    val altitudeMeters: Double = Double.NaN,
    val minAltitudeMeters: Double = Double.NaN,
    val maxAltitudeMeters: Double = Double.NaN,
    val elevationGainMeters: Double = 0.0,
    val elevationLossMeters: Double = 0.0,
    val markerCount: Int = 0,
    val markerPoints: List<GeoPoint> = emptyList(),
    val trackPoints: List<GeoPoint> = emptyList(),
)

data class MapRenderState(
    val mode: MapMode = MapMode.LocationMap,
    val isVisible: Boolean = false,
    val isRenderingEnabled: Boolean = false,
    val cameraMode: MapCameraState = MapCameraState.FollowNavigation,
    val orientation: MapOrientation = MapOrientation.HeadingUp,
    val zoomLevel: Float = 16f,
    val autoReturnEnabled: Boolean = true,
    val cameraRequestId: Int = 0,
)

data class JourneySession(
    val appState: AppSessionState = AppSessionState.Idle,
    val location: LocationState = LocationState(),
    val destination: Destination? = null,
    val navigation: NavigationState = NavigationState(),
    val recording: RecordingState = RecordingState(),
    val map: MapRenderState = MapRenderState(),
) {
    val isNavigating: Boolean
        get() = navigation.phase in setOf(
            NavigationPhase.Navigating,
            NavigationPhase.Paused,
            NavigationPhase.Rerouting,
        )

    val isRecording: Boolean
        get() = recording.phase in setOf(RecordingPhase.Recording, RecordingPhase.Paused)
}

data class SettingsState(
    val autoRecordDuringNavigation: Boolean = true,
    val askToSaveOnArrival: Boolean = true,
    val voicePromptEnabled: Boolean = true,
    val turnHapticsEnabled: Boolean = true,
    val offRouteHapticsEnabled: Boolean = true,
    val autoReturnMap: Boolean = true,
    val defaultMapOrientation: MapOrientation = MapOrientation.HeadingUp,
    val useMetricUnits: Boolean = true,
    val showPaceInsteadOfSpeed: Boolean = false,
    val defaultActivityType: ActivityType = ActivityType.Walking,
    val aodEnabled: Boolean = true,
)

data class TrackSummary(
    val id: Long,
    val activityType: ActivityType,
    val startedAt: LocalDateTime,
    val durationSeconds: Long,
    val movingSeconds: Long,
    val distanceMeters: Double,
    val averageSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val minAltitudeMeters: Double,
    val maxAltitudeMeters: Double,
    val elevationGainMeters: Double,
    val trackPoints: List<GeoPoint>,
    val markerPoints: List<GeoPoint> = emptyList(),
)

data class JourneyUiState(
    val session: JourneySession = JourneySession(),
    val homePanelState: HomePanelState = HomePanelState.Collapsed,
    val navigationDisplayMode: NavigationDisplayMode = NavigationDisplayMode.INSTRUCTION,
    val recordingDisplayMode: RecordingDisplayMode = RecordingDisplayMode.METRICS,
    val suggestions: List<PlaceSuggestion> = emptyList(),
    val history: List<TrackSummary> = emptyList(),
    val selectedTrackId: Long? = null,
    val settings: SettingsState = SettingsState(),
    val isRestored: Boolean = false,
    val aodPreviewEnabled: Boolean = false,
    val locationPermissionGranted: Boolean = false,
    val transientMessage: String? = null,
    val isSearching: Boolean = false,
    val isPlanningRoute: Boolean = false,
    val searchQuery: String = "",
    val selectedPlace: Destination? = null,
    val isLoadingPlace: Boolean = false,
    val isSavingTrack: Boolean = false,
    val routeMode: RouteMode = RouteMode.Walking,
    val routeOptions: List<RoutePlan> = emptyList(),
    val selectedRouteIndex: Int = 0,
    val routeError: String? = null,
)

data class SessionSnapshot(
    val sourceVersion: Int = 0,
    val appStateName: String = AppSessionState.Idle::class.simpleName.orEmpty(),
    val destinationId: String? = null,
    val destinationName: String? = null,
    val destinationAddress: String? = null,
    val currentStepIndex: Int = 0,
    val remainingDistanceMeters: Int = 0,
    val remainingSeconds: Int = 0,
    val recordingPhaseName: String = RecordingPhase.Idle.name,
    val recordingActivityName: String = ActivityType.Walking.name,
    val recordingDurationSeconds: Long = 0,
    val recordingDistanceMeters: Double = 0.0,
    val routeModeName: String = RouteMode.Walking.name,
)
