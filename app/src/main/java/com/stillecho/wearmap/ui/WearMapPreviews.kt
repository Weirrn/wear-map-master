package com.stillecho.wearmap.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.stillecho.wearmap.domain.model.AppSessionState
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.HomePanelState
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.domain.model.NavigationPhase
import com.stillecho.wearmap.domain.model.NavigationState
import com.stillecho.wearmap.domain.model.NavigationStep
import com.stillecho.wearmap.domain.model.PlaceSuggestion
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.domain.model.RecordingState
import com.stillecho.wearmap.domain.model.RoutePlan
import com.stillecho.wearmap.feature.home.HomeScreen
import com.stillecho.wearmap.feature.navigation.NavigationInstructionScreen
import com.stillecho.wearmap.feature.recording.RecordingDashboardScreen
import com.stillecho.wearmap.ui.theme.WearMapTheme

private const val PIXEL_WATCH_2 = "spec:width=192dp,height=192dp,dpi=320,isRound=true"

private val previewDestination = Destination(
    id = "guangzhou-east",
    name = "广州东站",
    address = "天河区林和西路",
    point = GeoPoint(23.1497, 113.3241),
)

private val previewPlaces = listOf(
    PlaceSuggestion("home", "家", "体育西路 189 号", GeoPoint(23.1289, 113.3261), "快捷地点"),
    PlaceSuggestion("office", "公司", "天河北路", GeoPoint(23.1426, 113.3278), "快捷地点"),
    PlaceSuggestion("guangzhou-east", "广州东站", "林和西路", GeoPoint(23.1497, 113.3241), "车站"),
    PlaceSuggestion("tianhe-sports", "天河体育中心", "天河路 299 号", GeoPoint(23.1346, 113.3298), "最近地点"),
)

private val previewRoute = RoutePlan(
    destination = previewDestination,
    distanceMeters = 2_400,
    durationMinutes = 18,
    estimatedArrival = "10:27",
    steps = listOf(
        NavigationStep("step-1", Maneuver.TurnRight, 150, "中山大道", "右转进入中山大道"),
        NavigationStep("step-2", Maneuver.Straight, 800, "中山大道", "继续直行"),
    ),
    routePoints = emptyList(),
)

@Preview(name = "Pixel Watch 2 首页·地图", device = PIXEL_WATCH_2, showBackground = true)
@Composable
private fun HomeCollapsedPreview() {
    HomePreviewContent(HomePanelState.Collapsed)
}

@Preview(name = "Pixel Watch 2 首页·操作", device = PIXEL_WATCH_2, showBackground = true)
@Composable
private fun HomeActionsPreview() {
    HomePreviewContent(HomePanelState.ActionsVisible)
}

@Preview(name = "Pixel Watch 2 首页·地点", device = PIXEL_WATCH_2, showBackground = true)
@Composable
private fun HomePlacesPreview() {
    HomePreviewContent(HomePanelState.PlacesVisible)
}

@Composable
private fun HomePreviewContent(panelState: HomePanelState) {
    WearMapTheme {
        HomeScreen(
            session = JourneySession(),
            locationPermissionGranted = true,
            onZoom = {},
            onReturnToUser = {},
            onContinueNavigation = {},
            onContinueRecording = {},
            onOpenDestination = {},
            onStartRecording = {},
            onOpenHistory = {},
            onOpenSettings = {},
            onRequestLocationPermission = {},
        )
    }
}

@Preview(name = "Pixel Watch 2 导航", device = PIXEL_WATCH_2, showBackground = true)
@Composable
private fun NavigationPreview() {
    WearMapTheme {
        NavigationInstructionScreen(
            session = JourneySession(
                appState = AppSessionState.NavigatingAndRecording,
                destination = previewDestination,
                navigation = NavigationState(
                    phase = NavigationPhase.Navigating,
                    route = previewRoute,
                    remainingDistanceMeters = 2_400,
                    remainingSeconds = 18 * 60,
                    estimatedArrival = "10:27",
                ),
                recording = RecordingState(
                    phase = RecordingPhase.Recording,
                    durationSeconds = 32 * 60L + 15,
                    distanceMeters = 3_840.0,
                    currentSpeedKmh = 5.2,
                    averageSpeedKmh = 4.8,
                ),
            ),
            onOpenMap = {},
            onOpenMore = {},
            onOpenRecordingSummary = {},
        )
    }
}

@Preview(name = "Pixel Watch 2 轨迹", device = PIXEL_WATCH_2, showBackground = true)
@Composable
private fun RecordingPreview() {
    WearMapTheme {
        RecordingDashboardScreen(
            session = JourneySession(
                appState = AppSessionState.Recording,
                recording = RecordingState(
                    phase = RecordingPhase.Recording,
                    durationSeconds = 32 * 60L + 15,
                    distanceMeters = 3_840.0,
                    currentSpeedKmh = 5.2,
                    averageSpeedKmh = 4.8,
                    altitudeMeters = 42.0,
                    elevationGainMeters = 86.0,
                ),
            ),
            showPaceInsteadOfSpeed = false,
            onPauseResume = {},
            onFinish = {},
            onOpenMap = {},
        )
    }
}
