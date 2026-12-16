package com.stillecho.wearmap.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.foundation.LocalSwipeToDismissBackgroundScrimColor
import androidx.wear.compose.foundation.LocalSwipeToDismissContentScrimColor
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.stillecho.wearmap.app.JourneyViewModel
import com.stillecho.wearmap.domain.model.AppSessionState
import com.stillecho.wearmap.domain.model.HomePanelState
import com.stillecho.wearmap.domain.model.MapMode
import com.stillecho.wearmap.feature.aod.JourneyAodScreen
import com.stillecho.wearmap.feature.destination.DestinationPickerScreen
import com.stillecho.wearmap.feature.destination.DestinationMapPickerScreen
import com.stillecho.wearmap.feature.destination.RoutePreviewScreen
import com.stillecho.wearmap.feature.destination.RouteChoiceScreen
import com.stillecho.wearmap.feature.destination.TransitItineraryScreen
import com.stillecho.wearmap.feature.destination.PlaceDetailScreen
import com.stillecho.wearmap.feature.history.HistoryScreen
import com.stillecho.wearmap.feature.history.TrackDetailScreen
import com.stillecho.wearmap.feature.history.TrackHistoryMapScreen
import com.stillecho.wearmap.feature.home.HomeScreen
import com.stillecho.wearmap.feature.home.LaunchHomeScreen
import com.stillecho.wearmap.feature.home.ExploreMapScreen
import com.stillecho.wearmap.feature.location.LocationMapScreen
import com.stillecho.wearmap.feature.navigation.ArrivalScreen
import com.stillecho.wearmap.feature.navigation.EndNavigationConfirmScreen
import com.stillecho.wearmap.feature.navigation.NavigationInstructionScreen
import com.stillecho.wearmap.feature.navigation.NavigationMapScreen
import com.stillecho.wearmap.feature.navigation.JourneyNavigationMapScreen
import com.stillecho.wearmap.feature.navigation.NavigationMoreScreen
import com.stillecho.wearmap.feature.navigation.RouteOverviewMapScreen
import com.stillecho.wearmap.feature.navigation.TripDataScreen
import com.stillecho.wearmap.feature.recording.ActivityTypeScreen
import com.stillecho.wearmap.feature.recording.RecordingDashboardScreen
import com.stillecho.wearmap.feature.recording.SaveTrackScreen
import com.stillecho.wearmap.feature.recording.TrackCompleteScreen
import com.stillecho.wearmap.feature.recording.TrackMapScreen
import com.stillecho.wearmap.feature.settings.SettingsScreen
import com.stillecho.wearmap.ui.theme.WearMapTheme
import com.stillecho.wearmap.ui.map.JourneyMapHost
import com.stillecho.wearmap.ui.map.LocalJourneyMapHosted
import com.stillecho.wearmap.ui.map.MapScene
import com.stillecho.wearmap.ui.map.LocalMapPickerCenter
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.ui.map.LocalMapControlsVisible
import com.stillecho.wearmap.ui.map.LocalMapInteraction
import com.stillecho.wearmap.ui.map.LocalRevealMapControls
import com.stillecho.wearmap.ui.map.EdgeSwipeBackArea

private object Route {
    const val Home = "home"
    const val Explore = "explore"
    const val Location = "location"
    const val Destination = "destination"
    const val Place = "place"
    const val DestinationMap = "destination-map"
    const val RoutePreview = "route-preview"
    const val RouteChoices = "route-choices"
    const val TransitItinerary = "transit-itinerary"
    const val RouteOverview = "route-overview"
    const val Navigation = "navigation"
    const val NavigationMore = "navigation-more"
    const val NavigationEnd = "navigation-end"
    const val NavigationMap = "navigation-map"
    const val TripData = "trip-data"
    const val Arrival = "arrival"
    const val ActivityType = "activity-type"
    const val Recording = "recording"
    const val TrackMap = "track-map"
    const val TrackSave = "track-save"
    const val TrackComplete = "track-complete"
    const val History = "history"
    const val TrackDetail = "track-detail"
    const val TrackHistoryMap = "track-history-map"
    const val Settings = "settings"
}

@Composable
fun WearMapApp(
    isAmbientMode: Boolean = false,
    journeyViewModel: JourneyViewModel = viewModel(),
    onCloseApp: () -> Unit = {},
) {
    val state by journeyViewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberSwipeDismissableNavController()
    val currentBackStackEntry by navController.currentBackStackEntryFlow.collectAsStateWithLifecycle(
        initialValue = navController.currentBackStackEntry,
    )
    val currentRoute = currentBackStackEntry?.destination?.route
    val mapRouteActive = currentRoute in setOf(
        Route.Explore,
        Route.Location,
        Route.DestinationMap,
        Route.RoutePreview,
        Route.RouteOverview,
        Route.NavigationMap,
        Route.TrackMap,
        Route.TrackHistoryMap,
    )
    val context = LocalContext.current
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    LaunchedEffect(state.transientMessage) {
        state.transientMessage?.let {
            android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show()
            journeyViewModel.clearMessage()
        }
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        journeyViewModel.updateLocationPermission(
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true,
        )
    }

    LaunchedEffect(Unit) {
        journeyViewModel.updateLocationPermission(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    LaunchedEffect(state.isRestored, state.session.appState, currentRoute) {
        if (!state.isRestored) return@LaunchedEffect
        when (state.session.appState) {
            AppSessionState.RoutePreview -> {
                if (currentRoute in setOf(Route.Home, Route.Destination, Route.DestinationMap, Route.Place)) {
                    navController.navigateSingleTop(Route.RoutePreview)
                }
            }
            AppSessionState.NavigationCompleted -> {
                if (currentRoute in setOf(Route.Navigation, Route.NavigationMore, Route.NavigationMap, Route.RouteOverview)) {
                    journeyViewModel.hideMap()
                    if (state.session.isRecording && !state.settings.askToSaveOnArrival) {
                        journeyViewModel.completeArrival(keepRecording = true)
                        navController.navigateSingleTop(Route.Recording)
                    } else {
                        navController.navigateSingleTop(Route.Arrival)
                    }
                }
            }
            AppSessionState.TrackCompleted -> {
                if (currentRoute == Route.TrackSave) navController.navigateSingleTop(Route.TrackComplete)
            }
            else -> Unit
        }
    }

    LaunchedEffect(isAmbientMode, state.aodPreviewEnabled, state.session.map.isVisible) {
        journeyViewModel.updateMapRenderingAllowed(
            allowed = !isAmbientMode && !state.aodPreviewEnabled,
        )
    }

    WearMapTheme {
        // 首页和定位页面共用地图，搜索覆盖期间暂停渲染并保留镜头。
        var pickerCenter by remember { mutableStateOf(GeoPoint(Double.NaN, Double.NaN)) }
        var homeMenuCovered by remember { mutableStateOf(false) }
        var mapControlsVisible by remember(currentRoute) { mutableStateOf(true) }
        val homeMapScene = when (currentRoute) {
            Route.Explore -> MapScene.Home
            Route.Location -> MapScene.Location
            Route.DestinationMap -> MapScene.PickDestination
            Route.RoutePreview -> MapScene.Preview
            Route.RouteOverview -> MapScene.Overview
            Route.NavigationMap -> MapScene.Navigation
            Route.TrackMap -> MapScene.Recording
            Route.TrackHistoryMap -> MapScene.TrackHistory
            else -> null
        }
        // 首屏不初始化隐藏的高德 GL 地图；首次真正访问地图后保持单一宿主常驻。
        // 避免地图 SDK 初始化抢占首页、搜索和首轮菜单的主线程时间。
        var mapHostCreated by remember { mutableStateOf(false) }
        LaunchedEffect(homeMapScene) {
            if (homeMapScene != null) mapHostCreated = true
        }
        if (homeMapScene != null || mapHostCreated) {
        JourneyMapHost(
            session = state.session,
            scene = homeMapScene,
            renderingEnabled = state.isRestored && !isAmbientMode && !state.aodPreviewEnabled,
            renderSuppressed = (currentRoute == Route.Explore && homeMenuCovered) || (homeMapScene == null),
            historyTrack = state.history.firstOrNull { it.id == state.selectedTrackId },
            onPan = {
                mapControlsVisible = false
                if (currentRoute in setOf(Route.NavigationMap, Route.TrackMap)) journeyViewModel.onMapInteraction()
                else journeyViewModel.onPersistentMapInteraction()
            },
            // A single confirmed map tap toggles controls; dragging still hides them.
            onTap = { mapControlsVisible = !mapControlsVisible },
            onZoomChanged = journeyViewModel::onCameraZoomChanged,
            // 普通地图浏览时不需要目的地选点坐标，避免每次地图相机停下触发整棵导航树重组。
            onCenterChanged = { if (currentRoute == Route.DestinationMap && pickerCenter != it) pickerCenter = it },
        )
        }
        CompositionLocalProvider(
            LocalJourneyMapHosted provides (homeMapScene != null),
            LocalMapPickerCenter provides pickerCenter,
            LocalMapControlsVisible provides mapControlsVisible,
            LocalMapInteraction provides { mapControlsVisible = false },
            LocalRevealMapControls provides { mapControlsVisible = true },
            // 地图自身需透明覆盖层；非地图页面使用不透明背景避免转场露出上一帧地图。
            LocalSwipeToDismissBackgroundScrimColor provides if (mapRouteActive) Color.Transparent else Color.Black,
            LocalSwipeToDismissContentScrimColor provides if (mapRouteActive) Color.Transparent else Color.Black,
        ) {
            if (!state.isRestored) {
                Box(modifier = Modifier.fillMaxSize())
            } else if ((isAmbientMode && state.settings.aodEnabled && (state.session.isNavigating || state.session.isRecording)) || state.aodPreviewEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (state.aodPreviewEnabled && !isAmbientMode) {
                                Modifier.clickable(onClick = journeyViewModel::toggleAodPreview)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    JourneyAodScreen(state.session)
                }
            } else {
                val restoredStartDestination = remember(state.isRestored) {
                    state.session.appState.initialRoute()
                }
                Box(Modifier.fillMaxSize().background(if (mapRouteActive) Color.Transparent else Color.Black)) {
                SwipeDismissableNavHost(
                    navController = navController,
                    startDestination = restoredStartDestination,
                    // 地图只允许显式点击 X 返回；其他页面保留从左边缘向右滑返回。
                    userSwipeEnabled = !mapRouteActive && !state.isSavingTrack,
                ) {
                    composable(Route.Home) {
                        LaunchHomeScreen(
                            isNavigating = state.session.isNavigating,
                            isRecording = state.session.isRecording,
                            onOpenMap = { navController.navigateSingleTop(Route.Explore) },
                            onSearch = {
                                journeyViewModel.showDestinationPicker()
                                navController.navigate(Route.Destination)
                            },
                            onCategory = { category ->
                                journeyViewModel.showDestinationPicker()
                                journeyViewModel.searchPlaces(category)
                                navController.navigate(Route.Destination)
                            },
                            onContinueNavigation = {
                                journeyViewModel.showMap(MapMode.NavigationMap)
                                navController.navigateSingleTop(Route.NavigationMap)
                            },
                            onContinueRecording = { navController.navigateSingleTop(Route.Recording) },
                            onStartRecording = { navController.navigate(Route.ActivityType) },
                            onHistory = { navController.navigate(Route.History) },
                            onSettings = { navController.navigate(Route.Settings) },
                        )
                    }
                    composable(Route.Explore) {
                        ExploreMapScreen(
                            session = state.session,
                            locationPermissionGranted = state.locationPermissionGranted,
                            onZoom = journeyViewModel::zoomPersistentMap,
                            onReturnToUser = journeyViewModel::returnMapToUser,
                            onClose = { navController.popBackStack() },
                            onRequestLocationPermission = {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            },
                        )
                    }
                    composable(Route.Location) {
                        LocationMapScreen(
                            session = state.session,
                            onPan = journeyViewModel::onPersistentMapInteraction,
                            onZoom = journeyViewModel::zoomPersistentMap,
                            onReturnToUser = journeyViewModel::returnMapToUser,
                            onCycleGps = journeyViewModel::cycleGpsState,
                            onBack = {
                                journeyViewModel.hideMap()
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(Route.Destination) {
                        DestinationPickerScreen(
                            suggestions = state.suggestions,
                            currentLocation = state.session.location.point,
                            onSearch = journeyViewModel::searchPlaces,
                            isSearching = state.isSearching,
                            isPlanningRoute = state.isPlanningRoute,
                            query = state.searchQuery,
                            onMessage = journeyViewModel::showMessage,
                            onSelect = { id ->
                                if (journeyViewModel.openSearchResultForRoutes(id)) {
                                    navController.navigateSingleTop(Route.RouteChoices)
                                }
                            },
                            onMapPick = {
                                journeyViewModel.showMap(MapMode.LocationMap)
                                navController.navigate(Route.DestinationMap)
                            },
                        )
                    }
                    composable(Route.DestinationMap) {
                        DestinationMapPickerScreen(
                            session = state.session,
                            onPan = journeyViewModel::onPersistentMapInteraction,
                            onZoom = journeyViewModel::zoomPersistentMap,
                            onReturnToUser = journeyViewModel::returnMapToUser,
                            onConfirm = { point ->
                                journeyViewModel.hideMap()
                                navController.popBackStack()
                                journeyViewModel.prepareMapRouteChoices(point)
                                navController.navigateSingleTop(Route.RouteChoices)
                            },
                            onBack = {
                                journeyViewModel.hideMap()
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(Route.Place) {
                        PlaceDetailScreen(state.selectedPlace, state.isLoadingPlace, state.isPlanningRoute,
                            onPlan = {
                                journeyViewModel.planSelectedPlace()
                                navController.navigateSingleTop(Route.RouteChoices)
                            }, onBack = { journeyViewModel.cancelPlacePlanning(); navController.popBackStack() })
                    }
                    composable(Route.RouteChoices) {
                        RouteChoiceScreen(
                            destination = state.selectedPlace,
                            selectedMode = state.routeMode,
                            options = state.routeOptions,
                            loading = state.isPlanningRoute,
                            error = state.routeError,
                            onMode = { mode -> journeyViewModel.selectRouteMode(mode) },
                            onChoose = { index ->
                                if (journeyViewModel.chooseRouteOption(index)) {
                                    navController.navigateSingleTop(Route.RoutePreview)
                                }
                            },
                            onBack = {
                                journeyViewModel.leaveRouteChoices()
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(Route.TransitItinerary) {
                        TransitItineraryScreen(
                            route = state.session.navigation.route,
                            onViewMap = {
                                journeyViewModel.showMap(MapMode.RouteOverviewMap)
                                navController.navigate(Route.RouteOverview)
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(Route.RoutePreview) {
                        RoutePreviewScreen(
                            session = state.session,
                            autoRecordDefault = state.settings.autoRecordDuringNavigation,
                            onBack = {
                                journeyViewModel.returnToRouteChoices()
                                if (!navController.popBackStack()) navController.navigateRoot(Route.Destination)
                            },
                            onZoom = journeyViewModel::zoomPersistentMap,
                            onViewTransitSteps = { navController.navigateSingleTop(Route.TransitItinerary) },
                            onStart = { record ->
                                if (journeyViewModel.startNavigation(record)) {
                                    journeyViewModel.showMap(MapMode.NavigationMap)
                                    navController.navigateSingleTop(Route.NavigationMap)
                                }
                            },
                            onViewRoute = {
                                journeyViewModel.showMap(MapMode.RouteOverviewMap)
                                navController.navigate(Route.RouteOverview)
                            },
                        )
                    }
                    composable(Route.RouteOverview) {
                        RouteOverviewMapScreen(
                            session = state.session,
                            onPan = journeyViewModel::onPersistentMapInteraction,
                            onZoom = journeyViewModel::zoomPersistentMap,
                            onFitRoute = journeyViewModel::fitMapContent,
                            onBack = {
                                journeyViewModel.hideMap()
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(Route.Navigation) {
                        NavigationInstructionScreen(
                            session = state.session,
                            onOpenMap = {
                                journeyViewModel.showMap(MapMode.NavigationMap)
                                navController.navigate(Route.NavigationMap)
                            },
                            onOpenMore = { navController.navigate(Route.NavigationMore) },
                            onOpenRecordingSummary = { navController.navigate(Route.TripData) },
                        )
                    }
                    composable(Route.NavigationMore) {
                        NavigationMoreScreen(
                            session = state.session,
                            onTripData = { navController.navigate(Route.TripData) },
                            onRouteOverview = {
                                journeyViewModel.showMap(MapMode.RouteOverviewMap)
                                navController.navigate(Route.RouteOverview)
                            },
                            onToggleVoice = journeyViewModel::toggleNavigationVoice,
                            onToggleHaptics = journeyViewModel::toggleNavigationHaptics,
                            onPauseResume = {
                                journeyViewModel.pauseOrResumeNavigation()
                                navController.popBackStack()
                            },
                            onAdvanceStep = journeyViewModel::advanceNavigationStep,
                            onSimulateOffRoute = journeyViewModel::simulateOffRoute,
                            onEnd = { navController.navigate(Route.NavigationEnd) },
                        )
                    }
                    composable(Route.NavigationEnd) {
                        EndNavigationConfirmScreen(
                            isRecording = state.session.isRecording,
                            onBack = { navController.popBackStack() },
                            onEndNavigationOnly = {
                                journeyViewModel.endNavigation(keepRecording = state.session.isRecording)
                                navController.navigateRoot(if (state.session.isRecording) Route.Recording else Route.Home)
                            },
                            onEndAndSave = {
                                journeyViewModel.endNavigation(keepRecording = true)
                                journeyViewModel.prepareTrackFinish()
                                navController.navigateSingleTop(Route.TrackSave)
                            },
                        )
                    }
                    composable(Route.NavigationMap) {
                        JourneyNavigationMapScreen(
                            session = state.session,
                            onZoom = journeyViewModel::zoomMap,
                            onLocate = journeyViewModel::onMapLocationTool,
                            onClose = {
                                journeyViewModel.hideMap()
                                navController.navigateRoot(Route.Navigation)
                            },
                            onMore = { navController.navigateSingleTop(Route.NavigationMore) },
                        )
                    }
                    composable(Route.TripData) { TripDataScreen(state.session) }
                    composable(Route.Arrival) {
                        ArrivalScreen(
                            session = state.session,
                            onFinish = {
                                journeyViewModel.endNavigation(keepRecording = false)
                                navController.navigateRoot(Route.Home)
                            },
                            onContinueRecording = {
                                journeyViewModel.completeArrival(keepRecording = true)
                                navController.navigateSingleTop(Route.Recording)
                            },
                            onSaveTrack = {
                                journeyViewModel.prepareTrackFinish()
                                navController.navigateSingleTop(Route.TrackSave)
                            },
                        )
                    }
                    composable(Route.ActivityType) {
                        ActivityTypeScreen(state.settings.defaultActivityType) { activity ->
                            if (journeyViewModel.startRecording(activity)) navController.navigateSingleTop(Route.Recording)
                        }
                    }
                    composable(Route.Recording) {
                        RecordingDashboardScreen(
                            session = state.session,
                            showPaceInsteadOfSpeed = state.settings.showPaceInsteadOfSpeed,
                            onPauseResume = journeyViewModel::pauseOrResumeRecording,
                            onFinish = {
                                journeyViewModel.prepareTrackFinish()
                                navController.navigate(Route.TrackSave)
                            },
                            onOpenMap = {
                                journeyViewModel.showMap(MapMode.TrackRecordingMap)
                                navController.navigate(Route.TrackMap)
                            },
                        )
                    }
                    composable(Route.TrackMap) {
                        TrackMapScreen(
                            session = state.session,
                            onPan = journeyViewModel::onMapInteraction,
                            onZoom = journeyViewModel::zoomMap,
                            onLocationTool = journeyViewModel::onMapLocationTool,
                            onAddMarker = journeyViewModel::addTrackMarker,
                            onPauseResume = journeyViewModel::pauseOrResumeRecording,
                            onHideMap = {
                                journeyViewModel.hideMap()
                                navController.popBackStack()
                            },
                            onBack = {
                                journeyViewModel.hideMap()
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(Route.TrackSave) {
                        SaveTrackScreen(
                            isSaving = state.isSavingTrack,
                            session = state.session,
                            onSave = {
                                journeyViewModel.saveTrack()
                            },
                            onContinue = {
                                journeyViewModel.continueRecording()
                                navController.navigateSingleTop(Route.Recording)
                            },
                            onDiscard = {
                                journeyViewModel.discardTrack()
                                navController.navigateRoot(Route.Home)
                            },
                        )
                    }
                    composable(Route.TrackComplete) {
                        TrackCompleteScreen(
                            session = state.session,
                            onHome = {
                                journeyViewModel.showHome()
                                navController.navigateRoot(Route.Home)
                            },
                            onDetails = {
                                state.selectedTrackId?.let(journeyViewModel::selectTrack)
                                navController.navigate(Route.TrackDetail)
                            },
                        )
                    }
                    composable(Route.History) {
                        HistoryScreen(state.history) { id ->
                            journeyViewModel.selectTrack(id)
                            navController.navigate(Route.TrackDetail)
                        }
                    }
                    composable(Route.TrackDetail) {
                        val track = state.history.firstOrNull { it.id == state.selectedTrackId }
                        TrackDetailScreen(
                            track = track,
                            onOpenMap = track?.let {
                                {
                                    journeyViewModel.showMap(MapMode.TrackHistoryMap)
                                    navController.navigate(Route.TrackHistoryMap)
                                }
                            },
                            onDelete = track?.let { selected ->
                                {
                                    journeyViewModel.deleteTrack(selected.id)
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                    composable(Route.TrackHistoryMap) {
                        val track = state.history.firstOrNull { it.id == state.selectedTrackId }
                        TrackHistoryMapScreen(
                            track = track,
                            mapState = state.session.map,
                            onPan = journeyViewModel::onPersistentMapInteraction,
                            onZoom = journeyViewModel::zoomPersistentMap,
                            onFitTrack = journeyViewModel::fitMapContent,
                            onBack = {
                                journeyViewModel.hideMap()
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(Route.Settings) {
                        SettingsScreen(
                            settings = state.settings,
                            onUpdate = journeyViewModel::updateSettings,
                            onPreviewAod = journeyViewModel::toggleAodPreview,
                            onCycleGps = journeyViewModel::cycleGpsState,
                        )
                    }
                }
                if (currentRoute != null && currentRoute != Route.Home && !mapRouteActive && !state.isSavingTrack) {
                    EdgeSwipeBackArea(
                        onBack = { backDispatcher?.onBackPressed() },
                        modifier = Modifier.align(androidx.compose.ui.Alignment.CenterStart),
                    )
                }
                }
            }
        }
    }
}

private fun AppSessionState.initialRoute(): String = when (this) {
    AppSessionState.RoutePreview -> Route.RoutePreview
    AppSessionState.Navigating,
    AppSessionState.NavigatingAndRecording,
    AppSessionState.OffRoute,
    -> Route.NavigationMap
    AppSessionState.Recording,
    AppSessionState.RecordingPaused,
    -> Route.Recording
    AppSessionState.NavigationCompleted -> Route.Arrival
    AppSessionState.TrackCompleted -> Route.TrackComplete
    else -> Route.Home
}

private fun androidx.navigation.NavHostController.navigateSingleTop(route: String) {
    navigate(route) {
        launchSingleTop = true
        restoreState = true
    }
}

/** 任务结束后清除旧导航页面，避免系统返回重新进入已结束的路线。 */
private fun androidx.navigation.NavHostController.navigateRoot(route: String) {
    navigate(route) {
        popUpTo(graph.id)
        launchSingleTop = true
    }
}
