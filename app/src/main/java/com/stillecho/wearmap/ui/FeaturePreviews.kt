package com.stillecho.wearmap.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.AppSessionState
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.domain.model.MapMode
import com.stillecho.wearmap.domain.model.MapRenderState
import com.stillecho.wearmap.domain.model.NavigationPhase
import com.stillecho.wearmap.domain.model.NavigationState
import com.stillecho.wearmap.domain.model.NavigationStep
import com.stillecho.wearmap.domain.model.PlaceSuggestion
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.domain.model.RecordingState
import com.stillecho.wearmap.domain.model.RoutePlan
import com.stillecho.wearmap.domain.model.SettingsState
import com.stillecho.wearmap.domain.model.TrackSummary
import com.stillecho.wearmap.feature.aod.JourneyAodScreen
import com.stillecho.wearmap.feature.destination.DestinationMapPickerScreen
import com.stillecho.wearmap.feature.destination.DestinationPickerScreen
import com.stillecho.wearmap.feature.destination.RoutePreviewScreen
import com.stillecho.wearmap.feature.history.HistoryScreen
import com.stillecho.wearmap.feature.history.TrackDetailScreen
import com.stillecho.wearmap.feature.history.TrackHistoryMapScreen
import com.stillecho.wearmap.feature.location.LocationMapScreen
import com.stillecho.wearmap.feature.navigation.ArrivalScreen
import com.stillecho.wearmap.feature.navigation.EndNavigationConfirmScreen
import com.stillecho.wearmap.feature.navigation.NavigationMapScreen
import com.stillecho.wearmap.feature.navigation.NavigationMoreScreen
import com.stillecho.wearmap.feature.navigation.RouteOverviewMapScreen
import com.stillecho.wearmap.feature.navigation.TripDataScreen
import com.stillecho.wearmap.feature.recording.ActivityTypeScreen
import com.stillecho.wearmap.feature.recording.SaveTrackScreen
import com.stillecho.wearmap.feature.recording.TrackCompleteScreen
import com.stillecho.wearmap.feature.recording.TrackMapScreen
import com.stillecho.wearmap.feature.settings.SettingsScreen
import com.stillecho.wearmap.ui.theme.WearMapTheme
import java.time.LocalDateTime

private const val PREVIEW_WATCH = "spec:width=192dp,height=192dp,dpi=320,isRound=true"

private val featurePreviewDestination = Destination(
    id = "guangzhou-east",
    name = "广州东站",
    address = "天河区林和西路",
    point = GeoPoint(23.1497, 113.3241),
)

private val featurePreviewPlaces = listOf(
    PlaceSuggestion("home", "家", "体育西路 189 号", GeoPoint(23.1289, 113.3261)),
    PlaceSuggestion("office", "公司", "天河北路", GeoPoint(23.1426, 113.3278)),
    PlaceSuggestion("guangzhou-east", "广州东站", "林和西路", GeoPoint(23.1497, 113.3241)),
    PlaceSuggestion("tianhe-sports", "天河体育中心", "天河路 299 号", GeoPoint(23.1346, 113.3298)),
)

private val featureRoutePoints = listOf(
    GeoPoint(23.1327, 113.3268),
    GeoPoint(23.1361, 113.3262),
    GeoPoint(23.1398, 113.3256),
    GeoPoint(23.1441, 113.3248),
    GeoPoint(23.1497, 113.3241),
)

private val featureTrackPoints = listOf(
    GeoPoint(23.1327, 113.3268, 42.0),
    GeoPoint(23.1350, 113.3280, 44.0),
    GeoPoint(23.1380, 113.3292, 48.0),
)

private val featurePreviewRoute = RoutePlan(
    destination = featurePreviewDestination,
    distanceMeters = 2_400,
    durationMinutes = 18,
    estimatedArrival = "10:27",
    steps = listOf(
        NavigationStep("1", Maneuver.Straight, 350, "体育西路", "继续直行"),
        NavigationStep("2", Maneuver.TurnRight, 150, "中山大道", "右转进入中山大道"),
        NavigationStep("3", Maneuver.Straight, 800, "中山大道", "继续直行"),
        NavigationStep("4", Maneuver.TurnLeft, 220, "林和西路", "左转进入林和西路"),
        NavigationStep("5", Maneuver.Arrive, 0, "广州东站", "到达目的地"),
    ),
    routePoints = featureRoutePoints,
)

private val featureNavigationSession = JourneySession(
    appState = AppSessionState.NavigatingAndRecording,
    destination = featurePreviewDestination,
    navigation = NavigationState(
        phase = NavigationPhase.Navigating,
        route = featurePreviewRoute,
        currentStepIndex = 1,
        remainingDistanceMeters = 2_050,
        remainingSeconds = 15 * 60,
        estimatedArrival = "10:27",
    ),
    recording = RecordingState(
        phase = RecordingPhase.Recording,
        durationSeconds = 1_935,
        distanceMeters = 3_840.0,
        currentSpeedKmh = 5.2,
        averageSpeedKmh = 4.8,
        maxSpeedKmh = 7.1,
        altitudeMeters = 42.0,
        elevationGainMeters = 86.0,
        trackPoints = featureTrackPoints,
    ),
)

private val featureRecordingSession = featureNavigationSession.copy(
    appState = AppSessionState.Recording,
    navigation = NavigationState(),
    destination = null,
)

private val featurePreviewTrack = TrackSummary(
    id = 1,
    activityType = ActivityType.Walking,
    startedAt = LocalDateTime.of(2026, 7, 30, 9, 42),
    durationSeconds = 1_935,
    movingSeconds = 1_820,
    distanceMeters = 3_840.0,
    averageSpeedKmh = 4.8,
    maxSpeedKmh = 7.1,
    minAltitudeMeters = 38.0,
    maxAltitudeMeters = 54.0,
    elevationGainMeters = 86.0,
    trackPoints = featureTrackPoints,
)

@Preview(name = "目的地选择", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun DestinationPickerPreview() = WearMapTheme {
    DestinationPickerScreen(featurePreviewPlaces, onSelect = {}, onMapPick = {})
}

@Preview(name = "地图选点", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun DestinationMapPreview() = WearMapTheme {
    DestinationMapPickerScreen(
        session = JourneySession(map = MapRenderState(isVisible = true, isRenderingEnabled = true)),
        onPan = {},
        onZoom = {},
        onReturnToUser = {},
        onConfirm = {},
        onBack = {},
    )
}

@Preview(name = "路线预览", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun RoutePreview() = WearMapTheme {
    RoutePreviewScreen(
        session = featureNavigationSession.copy(
            appState = AppSessionState.RoutePreview,
            navigation = featureNavigationSession.navigation.copy(phase = NavigationPhase.Preview),
        ),
        autoRecordDefault = true,
        onStart = {},
        onViewRoute = {},
        onBack = {},
        onZoom = {},
    )
}

@Preview(name = "当前位置地图", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun LocationMapPreview() = WearMapTheme {
    LocationMapScreen(
        session = JourneySession(map = MapRenderState(isVisible = true, isRenderingEnabled = true)),
        onPan = {},
        onZoom = {},
        onReturnToUser = {},
        onCycleGps = {},
        onBack = {},
    )
}

@Preview(name = "导航地图", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun NavigationMapPreview() = WearMapTheme {
    NavigationMapScreen(
        session = featureNavigationSession.copy(
            map = MapRenderState(
                mode = MapMode.NavigationMap,
                isVisible = true,
                isRenderingEnabled = true,
            ),
        ),
        onPan = {},
        onZoom = {},
        onLocationTool = {},
        onHideMap = {},
        onOpenMore = {},
        onBack = {},
    )
}

@Preview(name = "路线总览地图", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun RouteOverviewPreview() = WearMapTheme {
    RouteOverviewMapScreen(
        session = featureNavigationSession.copy(
            map = MapRenderState(
                mode = MapMode.RouteOverviewMap,
                isVisible = true,
                isRenderingEnabled = true,
            ),
        ),
        onPan = {},
        onZoom = {},
        onFitRoute = {},
        onBack = {},
    )
}

@Preview(name = "导航更多", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun NavigationMorePreview() = WearMapTheme {
    NavigationMoreScreen(
        session = featureNavigationSession,
        onTripData = {},
        onRouteOverview = {},
        onToggleVoice = {},
        onToggleHaptics = {},
        onPauseResume = {},
        onAdvanceStep = {},
        onSimulateOffRoute = {},
        onEnd = {},
    )
}

@Preview(name = "结束导航确认", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun EndNavigationPreview() = WearMapTheme {
    EndNavigationConfirmScreen(true, onBack = {}, onEndNavigationOnly = {}, onEndAndSave = {})
}

@Preview(name = "行程数据", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun TripDataPreview() = WearMapTheme { TripDataScreen(featureNavigationSession) }

@Preview(name = "到达目的地", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun ArrivalPreview() = WearMapTheme {
    ArrivalScreen(featureNavigationSession, onFinish = {}, onContinueRecording = {}, onSaveTrack = {})
}

@Preview(name = "活动类型", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun ActivityTypePreview() = WearMapTheme {
    ActivityTypeScreen(ActivityType.Walking, onSelect = {})
}

@Preview(name = "轨迹地图", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun TrackMapPreview() = WearMapTheme {
    TrackMapScreen(
        session = featureRecordingSession.copy(
            map = MapRenderState(
                mode = MapMode.TrackRecordingMap,
                isVisible = true,
                isRenderingEnabled = true,
            ),
        ),
        onPan = {},
        onZoom = {},
        onLocationTool = {},
        onAddMarker = {},
        onPauseResume = {},
        onHideMap = {},
        onBack = {},
    )
}

@Preview(name = "保存轨迹", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun SaveTrackPreview() = WearMapTheme {
    SaveTrackScreen(featureRecordingSession, onSave = {}, onContinue = {}, onDiscard = {})
}

@Preview(name = "轨迹完成", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun TrackCompletePreview() = WearMapTheme {
    TrackCompleteScreen(featureRecordingSession, onHome = {}, onDetails = {})
}

@Preview(name = "历史轨迹", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun HistoryPreview() = WearMapTheme {
    HistoryScreen(listOf(featurePreviewTrack), onSelect = {})
}

@Preview(name = "轨迹详情", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun TrackDetailPreview() = WearMapTheme {
    TrackDetailScreen(featurePreviewTrack)
}

@Preview(name = "历史轨迹地图", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun TrackHistoryMapPreview() = WearMapTheme {
    TrackHistoryMapScreen(
        track = featurePreviewTrack,
        mapState = MapRenderState(
            mode = MapMode.TrackHistoryMap,
            isVisible = true,
            isRenderingEnabled = true,
        ),
        onPan = {},
        onZoom = {},
        onFitTrack = {},
        onBack = {},
    )
}

@Preview(name = "设置", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun SettingsPreview() = WearMapTheme {
    SettingsScreen(SettingsState(), onUpdate = {}, onPreviewAod = {}, onCycleGps = {})
}

@Preview(name = "导航 AOD", device = PREVIEW_WATCH, showBackground = true)
@Composable
private fun AodPreview() = WearMapTheme { JourneyAodScreen(featureNavigationSession) }
