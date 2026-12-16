package com.stillecho.wearmap.app

import android.app.Application
import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.stillecho.wearmap.core.haptics.AndroidHapticFeedbackManager
import com.stillecho.wearmap.ui.map.MapInteractionController
import com.stillecho.wearmap.data.real.*
import com.stillecho.wearmap.data.local.WearMapDatabase
import com.stillecho.wearmap.data.location.AmapLocationProvider
import com.stillecho.wearmap.data.repository.DataStoreSessionStore
import com.stillecho.wearmap.data.repository.DataStoreSettingsRepository
import com.stillecho.wearmap.data.repository.RoomTrackHistoryRepository
import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.AppSessionState
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.GpsState
import com.stillecho.wearmap.domain.model.HomePanelState
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.JourneyUiState
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.MapMode
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.NavigationDisplayMode
import com.stillecho.wearmap.domain.model.NavigationPhase
import com.stillecho.wearmap.domain.model.RecordingDisplayMode
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.domain.model.RouteMode
import com.stillecho.wearmap.domain.model.RoutePlan
import com.stillecho.wearmap.domain.model.SessionSnapshot
import com.stillecho.wearmap.domain.model.SettingsState
import com.stillecho.wearmap.domain.repository.HapticFeedbackManager
import com.stillecho.wearmap.domain.repository.LocationProvider
import com.stillecho.wearmap.service.TrackingForegroundService
import kotlin.math.max
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

class JourneyViewModel(application: Application) : AndroidViewModel(application) {
    private val locationProvider = AmapLocationProvider(application, viewModelScope)
    private val placeProvider = AmapPlaceProvider(application, locationProvider)
    private val routeService = AmapRouteService(application, locationProvider)
    private val navigationEngine = RealNavigationEngine(routeService, locationProvider, viewModelScope)
    private val trackRecorder = RealTrackRecorder(locationProvider)
    private val recordingStore = RealRecordingStore(application)
    private val mapController = MapInteractionController()
    private val haptics: HapticFeedbackManager = AndroidHapticFeedbackManager(application)
    private val settingsRepository = DataStoreSettingsRepository(application, viewModelScope)
    private val sessionStore = DataStoreSessionStore(application)
    private val database = Room.databaseBuilder(
        application,
        WearMapDatabase::class.java,
        "wearmap.db",
    ).build()
    private val historyRepository = RoomTrackHistoryRepository(database.trackDao(), viewModelScope)

    private val mutableUiState = MutableStateFlow(
        JourneyUiState(
            locationPermissionGranted = ContextCompat.checkSelfPermission(
                application,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                application,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED,
        ),
    )
    val uiState: StateFlow<JourneyUiState> = mutableUiState.asStateFlow()

    private var mapReturnJob: Job? = null
    private var heartbeatSeconds = 0L
    private var appInForeground = false
    private var searchJob: Job? = null
    private var routeJob: Job? = null
    private var placeJob: Job? = null
    private var searchRequestId = 0

    init {
        observeProviders()
        viewModelScope.launch {
            mutableUiState.update { it.copy(suggestions = placeProvider.shortcuts()) }
            val snapshot = sessionStore.load()
            // 只恢复有来源标识的真实会话，旧版演示摘要不参与恢复。
            recordingStore.load()?.let { trackRecorder.restoreState(it) }
            mutableUiState.update { it.copy(isRestored = true) }
            if (snapshot.sourceVersion == 1 && snapshot.appStateName in setOf("Navigating", "NavigatingAndRecording", "OffRoute")) {
                val destination = snapshot.destinationId?.let { placeProvider.getDetails(it) }
                if (destination != null) {
                    showMessage("等待定位后重新规划上次导航")
                    val fix = withTimeoutOrNull(60_000) { locationProvider.state.first { it.isFresh() } }
                    if (fix != null && routeJob?.isActive != true && uiState.value.session.appState == AppSessionState.Idle) {
                        val mode = RouteMode.entries.firstOrNull { it.name == snapshot.routeModeName }
                            ?.takeIf { it != RouteMode.Transit } ?: RouteMode.Walking
                        calculateRouteTo(destination, mode)
                    }
                }
            } else if (snapshot.sourceVersion != 1) sessionStore.clear()
        }
        viewModelScope.launch {
            while (isActive) {
                delay(1_000)
                navigationEngine.tick()
                trackRecorder.tick()
                heartbeatSeconds += 1
                val session = uiState.value.session
                if (heartbeatSeconds % SESSION_PERSIST_INTERVAL_SECONDS == 0L &&
                    (session.isNavigating || session.isRecording)) {
                    persistActiveSession()
                }
            }
        }
    }

    fun showHome() {
        setHomePanelState(HomePanelState.Collapsed, withHaptic = false)
        setPassiveState(AppSessionState.Idle)
    }

    fun setHomePanelState(
        panelState: HomePanelState,
        withHaptic: Boolean = true,
    ) {
        if (uiState.value.homePanelState == panelState) return
        mutableUiState.update { it.copy(homePanelState = panelState) }
        if (withHaptic) haptics.uiTick()
    }

    fun homeListTick() = haptics.uiTick()

    fun onCameraZoomChanged(zoom: Float) = mapController.onCameraZoomChanged(zoom)

    fun showLocation() {
        mapController.setMode(MapMode.LocationMap)
        setPassiveState(AppSessionState.ViewingLocation)
    }

    fun showDestinationPicker() {
        val requestId = ++searchRequestId
        searchJob?.cancel()
        setPassiveState(AppSessionState.SelectingDestination)
        mutableUiState.update { it.copy(searchQuery = "", suggestions = emptyList(), isSearching = true, transientMessage = null) }
        searchJob = viewModelScope.launch {
            try {
                val recent = placeProvider.recentPlaces()
                if (requestId == searchRequestId) mutableUiState.update { it.copy(suggestions = recent) }
            } catch (cancel: CancellationException) { throw cancel
            } catch (error: Exception) { reportServiceError("最近地点加载失败", error)
            } finally { if (requestId == searchRequestId) mutableUiState.update { it.copy(isSearching = false) } }
        }
    }

    fun searchPlaces(query: String) {
        val requestId = ++searchRequestId
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            mutableUiState.update { it.copy(isSearching = true, searchQuery = query, suggestions = emptyList()) }
            try {
                val results = placeProvider.search(query)
                if (requestId == searchRequestId) mutableUiState.update { it.copy(suggestions = results, transientMessage = if (results.isEmpty()) "没有找到匹配地点" else null) }
            } catch (cancel: CancellationException) { throw cancel
            } catch (error: Exception) { reportServiceError("搜索失败", error)
            } finally { if (requestId == searchRequestId) mutableUiState.update { it.copy(isSearching = false) } }
        }
    }

    private fun reportServiceError(prefix: String, error: Exception) {
        val detail = if (error is com.amap.api.services.core.AMapException) "高德错误 ${error.errorCode}，请检查服务授权与网络"
            else error.message ?: "请检查定位与网络"
        mutableUiState.update { it.copy(transientMessage = "$prefix：$detail") }
    }

    fun showMessage(message: String) { mutableUiState.update { it.copy(transientMessage = message) } }

    fun selectDestination(id: String) {
        routeJob?.cancel()
        routeJob = viewModelScope.launch {
            val destination = placeProvider.getDetails(id) ?: return@launch
            calculateRouteTo(destination)
        }
    }

    /** POI search already supplies the real destination coordinate.
     * Open mode selection immediately instead of detouring through the walking-only detail page.
     */
    fun openSearchResultForRoutes(id: String): Boolean {
        if (uiState.value.session.isNavigating) {
            showMessage("请先结束当前导航，再选择新路线")
            return false
        }
        val poi = uiState.value.suggestions.firstOrNull { it.id == id }
        if (poi == null || !poi.point.latitude.isFinite() || !poi.point.longitude.isFinite()) {
            showMessage("地点信息暂不可用，请重新搜索")
            return false
        }
        placeJob?.cancel()
        selectRouteMode(RouteMode.Walking,
            Destination(poi.id, poi.name, poi.address, poi.point))
        return true
    }

    fun openPlace(id: String) {
        placeJob?.cancel()
        mutableUiState.update { it.copy(selectedPlace = null, isLoadingPlace = true) }
        placeJob = viewModelScope.launch {
            try {
                val destination = placeProvider.getDetails(id)
                mutableUiState.update { it.copy(selectedPlace = destination, isLoadingPlace = false) }
                if (destination == null) showMessage("地点信息不可用，请重新搜索")
            } catch (cancel: CancellationException) { throw cancel
            } catch (error: Exception) {
                mutableUiState.update { it.copy(isLoadingPlace = false) }
                reportServiceError("地点加载失败", error)
            }
        }
    }

    /** Opens real mode/alternative selection. Do not start navigation on a mode chip tap. */
    fun planSelectedPlace() {
        val destination = mutableUiState.value.selectedPlace ?: return
        selectRouteMode(RouteMode.Walking, destination)
    }

    fun selectRouteMode(mode: RouteMode, destination: Destination? = uiState.value.selectedPlace) {
        if (destination == null) return
        routeJob?.cancel()
        mutableUiState.update {
            it.copy(routeMode = mode, routeOptions = emptyList(), selectedRouteIndex = 0,
                routeError = null, isPlanningRoute = true, selectedPlace = destination,
                session = if (it.session.isNavigating || it.session.isRecording) it.session
                    else it.session.copy(appState = AppSessionState.SelectingDestination))
        }
        routeJob = viewModelScope.launch {
            try {
                val plans = routeService.routes(destination, mode)
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                mutableUiState.update { it.copy(routeOptions = plans, isPlanningRoute = false) }
            } catch (cancel: CancellationException) { throw cancel
            } catch (error: Exception) {
                val message = if (error is com.amap.api.services.core.AMapException)
                    "高德服务错误 ${error.errorCode}，请检查服务权限和网络"
                    else error.message ?: "暂无可用方案，请切换交通方式"
                mutableUiState.update { it.copy(isPlanningRoute = false, routeError = message) }
            }
        }
    }

    fun chooseRouteOption(index: Int): Boolean {
        val state = mutableUiState.value
        if (state.session.isNavigating) {
            showMessage("请先结束当前导航，再切换路线")
            return false
        }
        val route = state.routeOptions.getOrNull(index) ?: return false
        navigationEngine.previewRoute(route)
        mutableUiState.update {
            it.copy(
                selectedRouteIndex = index, routeMode = route.mode, routeError = null,
                session = it.session.copy(appState = AppSessionState.RoutePreview,
                    destination = route.destination, navigation = navigationEngine.state.value),
            )
        }
        viewModelScope.launch {
            placeProvider.remember(route.destination)
            persistActiveSession()
        }
        return true
    }

    /** Returning to mode selection must not keep an active preview route in app state. */
    fun returnToRouteChoices() {
        if (navigationEngine.state.value.phase == NavigationPhase.Preview &&
            !uiState.value.session.isNavigating) {
            navigationEngine.stop()
            mutableUiState.update { state ->
                state.copy(
                    session = state.session.copy(
                        appState = AppSessionState.SelectingDestination,
                        navigation = navigationEngine.state.value,
                    ),
                )
            }
        }
    }

    /** Leaving the mode picker discards only previews, never an active journey or track. */
    fun leaveRouteChoices() {
        routeJob?.cancel()
        returnToRouteChoices()
        mutableUiState.update { state ->
            state.copy(
                routeOptions = emptyList(), routeError = null,
                isPlanningRoute = false,
                session = if (state.session.isNavigating || state.session.isRecording) state.session
                    else state.session.copy(
                        appState = AppSessionState.SelectingDestination,
                        navigation = navigationEngine.state.value,
                    ),
            )
        }
    }

    fun cancelPlacePlanning() {
        placeJob?.cancel()
        routeJob?.cancel()
        mutableUiState.update { it.copy(isLoadingPlace = false, isPlanningRoute = false,
            routeOptions = emptyList(), routeError = null) }
    }

    fun cancelRoutePreview() {
        if (navigationEngine.state.value.phase != NavigationPhase.Preview) return
        routeJob?.cancel()
        mutableUiState.update { state ->
            state.copy(
                session = state.session.copy(appState = AppSessionState.SelectingDestination, destination = null),
                isPlanningRoute = false,
            )
        }
        navigationEngine.stop()
        updateDerivedSessionState()
        viewModelScope.launch { persistActiveSession() }
    }

    fun prepareMapRouteChoices(point: GeoPoint) {
        val destination = Destination(
            id = "map-${point.latitude}-${point.longitude}",
            name = "地图选点",
            address = "北纬 %.5f · 东经 %.5f".format(point.latitude, point.longitude),
            point = point,
        )
        selectRouteMode(RouteMode.Walking, destination)
    }

    fun selectMapDestination(point: GeoPoint) {
        routeJob?.cancel()
        routeJob = viewModelScope.launch {
            calculateRouteTo(
                Destination(
                    id = "map-${point.latitude}-${point.longitude}",
                    name = "地图选点",
                    address = "北纬 %.5f · 东经 %.5f".format(point.latitude, point.longitude),
                    point = point,
                ),
            )
        }
    }

    private suspend fun calculateRouteTo(destination: Destination, mode: RouteMode = RouteMode.Walking) {
        mutableUiState.update { it.copy(isPlanningRoute = true, transientMessage = null) }
        try {
        val route = routeService.routes(destination, mode).first()
        navigationEngine.previewRoute(route)
        placeProvider.remember(destination)
        mutableUiState.update { state ->
            state.copy(
                session = state.session.copy(
                    appState = AppSessionState.RoutePreview,
                    destination = destination,
                    navigation = navigationEngine.state.value,
                ),
                routeMode = mode, routeOptions = listOf(route), selectedPlace = destination,
                transientMessage = null,
            )
        }
        persistActiveSession()
        } catch (cancel: CancellationException) { throw cancel
        } catch (error: Exception) { reportServiceError("路线规划失败", error)
        } finally { if (kotlinx.coroutines.currentCoroutineContext().isActive) mutableUiState.update { it.copy(isPlanningRoute = false) } }
    }

    fun startNavigation(recordTrack: Boolean): Boolean {
        if (!locationProvider.state.value.isFresh()) {
            showMessage("定位已过期，请获取定位后重新规划路线")
            return false
        }
        val route = navigationEngine.state.value.route ?: return false
        if (route.mode == RouteMode.Transit) {
            showMessage("公交方案提供换乘步骤，不能启动自动转向导航")
            return false
        }
        mapReturnJob?.cancel()
        mapController.returnToNavigation()
        mapController.setVisibility(isVisible = false, isRenderingEnabled = false)
        mutableUiState.update {
            it.copy(navigationDisplayMode = NavigationDisplayMode.INSTRUCTION)
        }
        navigationEngine.start(route)
        navigationEngine.setVoiceEnabled(uiState.value.settings.voicePromptEnabled)
        navigationEngine.setVibrationEnabled(uiState.value.settings.turnHapticsEnabled)
        if (recordTrack && trackRecorder.state.value.phase == RecordingPhase.Idle) {
            val activity = if (route.mode == RouteMode.Cycling) ActivityType.Cycling else ActivityType.Walking
            trackRecorder.start(activity)
        }
        startForegroundJourney()
        if (uiState.value.settings.turnHapticsEnabled) haptics.imminentTurn()
        updateDerivedSessionState()
        viewModelScope.launch { persistActiveSession() }
        return true
    }

    fun pauseOrResumeNavigation() {
        when (navigationEngine.state.value.phase) {
            NavigationPhase.Paused -> navigationEngine.resume()
            NavigationPhase.Navigating -> navigationEngine.pause()
            else -> Unit
        }
        updateDerivedSessionState()
    }

    fun toggleNavigationVoice() {
        navigationEngine.setVoiceEnabled(!navigationEngine.state.value.voiceEnabled)
    }

    fun toggleNavigationHaptics() {
        navigationEngine.setVibrationEnabled(!navigationEngine.state.value.vibrationEnabled)
    }

    fun advanceNavigationStep() {
        val step = navigationEngine.state.value.currentStep
        if (uiState.value.settings.turnHapticsEnabled) {
            if (step?.distanceMeters != null && step.distanceMeters <= 150) haptics.imminentTurn() else haptics.earlyTurn()
        }
        navigationEngine.advanceStep()
        if (navigationEngine.state.value.phase == NavigationPhase.Completed) {
            haptics.arrival()
            mutableUiState.update { state ->
                state.copy(session = state.session.copy(appState = AppSessionState.NavigationCompleted))
            }
        }
    }

    fun simulateOffRoute() {
        if (!uiState.value.session.isNavigating) return
        navigationEngine.simulateOffRoute()
        if (uiState.value.settings.offRouteHapticsEnabled) haptics.offRoute()
        updateDerivedSessionState()
        viewModelScope.launch {
            delay(2_200)
            navigationEngine.reroute()
            mutableUiState.update { it.copy(transientMessage = "路线已重新规划") }
            updateDerivedSessionState()
        }
    }

    fun endNavigation(keepRecording: Boolean) {
        navigationEngine.stop()
        if (!keepRecording && trackRecorder.state.value.phase != RecordingPhase.Idle) {
            trackRecorder.finish()
        }
        updateDerivedSessionState()
        if (!trackRecorder.state.value.phase.isActiveRecording()) stopForegroundJourney()
        viewModelScope.launch {
            if (!keepRecording) sessionStore.clear() else persistActiveSession()
        }
    }

    fun completeArrival(keepRecording: Boolean) {
        if (keepRecording) {
            navigationEngine.stop()
            updateDerivedSessionState()
        } else {
            endNavigation(keepRecording = false)
        }
    }

    fun startRecording(activityType: ActivityType): Boolean {
        if (trackRecorder.state.value.phase.isActiveRecording()) {
            showMessage("已有轨迹正在记录，请继续或结束当前记录")
            return false
        }
        if (!uiState.value.locationPermissionGranted) {
            showMessage("请先在首页允许定位权限")
            return false
        }
        mapReturnJob?.cancel()
        mapController.returnToNavigation()
        mapController.setVisibility(isVisible = false, isRenderingEnabled = false)
        mutableUiState.update {
            it.copy(recordingDisplayMode = RecordingDisplayMode.METRICS)
        }
        trackRecorder.start(activityType)
        startForegroundJourney()
        haptics.recordingToggle()
        updateDerivedSessionState()
        viewModelScope.launch { persistActiveSession() }
        return true
    }

    fun pauseOrResumeRecording() {
        when (trackRecorder.state.value.phase) {
            RecordingPhase.Recording -> trackRecorder.pause()
            RecordingPhase.Paused -> trackRecorder.resume()
            else -> Unit
        }
        haptics.recordingToggle()
        updateDerivedSessionState()
        viewModelScope.launch { persistActiveSession() }
    }

    fun addTrackMarker() {
        if (!locationProvider.state.value.isFresh()) { showMessage("等待有效定位，暂时无法添加标记"); return }
        val previousCount = trackRecorder.state.value.markerCount
        trackRecorder.addMarker()
        if (trackRecorder.state.value.markerCount == previousCount) {
            showMessage("定位精度不足，暂时无法添加标记")
            return
        }
        haptics.uiTick()
        mutableUiState.update { it.copy(transientMessage = "已添加标记") }
        viewModelScope.launch { persistActiveSession() }
    }

    fun prepareTrackFinish() {
        if (trackRecorder.state.value.phase == RecordingPhase.Recording) trackRecorder.pause()
        updateDerivedSessionState()
        viewModelScope.launch { persistActiveSession() }
    }

    fun continueRecording() {
        if (uiState.value.isSavingTrack) return
        trackRecorder.resume()
        updateDerivedSessionState()
        viewModelScope.launch { persistActiveSession() }
    }

    fun saveTrack() {
        if (uiState.value.isSavingTrack || !trackRecorder.state.value.phase.isActiveRecording()) return
        mutableUiState.update { it.copy(isSavingTrack = true) }
        prepareTrackFinish()
        viewModelScope.launch {
            try {
            val recording = trackRecorder.state.value
            val id = historyRepository.save(recording)
            trackRecorder.finish()
            mutableUiState.update { state ->
                state.copy(
                    selectedTrackId = id,
                    session = state.session.copy(
                        appState = AppSessionState.TrackCompleted,
                        recording = trackRecorder.state.value,
                    ),
                    transientMessage = "轨迹已保存",
                )
            }
            if (!uiState.value.session.isNavigating) stopForegroundJourney()
            if (uiState.value.session.isNavigating) persistActiveSession() else sessionStore.clear()
            recordingStore.save(trackRecorder.state.value)
            } catch (cancel: CancellationException) { throw cancel
            } catch (error: Exception) { reportServiceError("保存失败", error)
            } finally { mutableUiState.update { it.copy(isSavingTrack = false) } }
        }
    }

    fun discardTrack() {
        if (uiState.value.isSavingTrack) return
        trackRecorder.discard()
        updateDerivedSessionState()
        if (!uiState.value.session.isNavigating) stopForegroundJourney()
        viewModelScope.launch {
            if (uiState.value.session.isNavigating) persistActiveSession() else sessionStore.clear()
            recordingStore.save(trackRecorder.state.value)
        }
    }

    fun selectTrack(id: Long) {
        mutableUiState.update { it.copy(selectedTrackId = id) }
        mapController.setMode(MapMode.TrackHistoryMap)
    }

    fun deleteTrack(id: Long) {
        viewModelScope.launch { historyRepository.delete(id) }
    }

    fun showMap(mode: MapMode) {
        mapReturnJob?.cancel()
        mapController.setMode(mode)
        if (mode in setOf(MapMode.RouteOverviewMap, MapMode.TrackHistoryMap)) {
            mapController.onUserInteraction()
            mapController.requestCameraFit()
        } else {
            mapController.returnToNavigation()
        }
        mapController.setVisibility(isVisible = true, isRenderingEnabled = true)
        mutableUiState.update { state ->
            when (mode) {
                MapMode.NavigationMap -> state.copy(navigationDisplayMode = NavigationDisplayMode.MAP)
                MapMode.TrackRecordingMap -> state.copy(recordingDisplayMode = RecordingDisplayMode.MAP)
                else -> state
            }
        }
    }

    fun hideMap() {
        val mode = mapController.state.value.mode
        mapReturnJob?.cancel()
        mapController.setVisibility(isVisible = false, isRenderingEnabled = false)
        mutableUiState.update { state ->
            when (mode) {
                MapMode.NavigationMap -> state.copy(navigationDisplayMode = NavigationDisplayMode.INSTRUCTION)
                MapMode.TrackRecordingMap -> state.copy(recordingDisplayMode = RecordingDisplayMode.METRICS)
                else -> state
            }
        }
    }

    fun updateMapRenderingAllowed(allowed: Boolean) {
        val map = mapController.state.value
        mapController.setVisibility(
            isVisible = map.isVisible,
            isRenderingEnabled = map.isVisible && allowed,
        )
    }

    fun onMapInteraction() {
        mapController.onUserInteraction()
        scheduleMapAutoReturn()
    }

    private fun scheduleMapAutoReturn() {
        mapReturnJob?.cancel()
        if (!uiState.value.settings.autoReturnMap) return
        mapReturnJob = viewModelScope.launch {
            delay(MAP_FREE_EXPLORE_MILLIS)
            mapController.beginReturnToNavigation(seconds = 2)
            delay(MAP_RETURN_COUNTDOWN_STEP_MILLIS)
            mapController.beginReturnToNavigation(seconds = 1)
            delay(MAP_RETURN_COUNTDOWN_STEP_MILLIS)
            mapController.returnToNavigation()
        }
    }

    fun onPersistentMapInteraction() {
        mapReturnJob?.cancel()
        mapController.onUserInteraction()
    }

    fun zoomMap(delta: Float) {
        val before = mapController.state.value.zoomLevel.toInt()
        mapController.zoomBy(delta)
        if (before != mapController.state.value.zoomLevel.toInt()) haptics.uiTick()
        scheduleMapAutoReturn()
    }

    fun zoomPersistentMap(delta: Float) {
        mapReturnJob?.cancel()
        val before = mapController.state.value.zoomLevel.toInt()
        mapController.zoomBy(delta)
        if (before != mapController.state.value.zoomLevel.toInt()) haptics.uiTick()
    }

    fun fitMapContent() {
        mapReturnJob?.cancel()
        mapController.requestCameraFit()
        haptics.uiTick()
    }

    fun returnMapToUser() {
        if (!locationProvider.state.value.isFresh() && uiState.value.locationPermissionGranted) {
            locationProvider.stop()
            updateLocationCollection()
        }
        mapReturnJob?.cancel()
        mapController.returnToNavigation()
        haptics.uiTick()
    }

    fun toggleMapOrientation() {
        mapController.toggleOrientation()
        haptics.uiTick()
    }

    fun onMapLocationTool() {
        if (mapController.state.value.cameraMode == MapCameraState.FollowNavigation) {
            toggleMapOrientation()
        } else {
            returnMapToUser()
        }
    }

    fun cycleGpsState() {
        locationProvider.simulateGpsCycle()
        if (locationProvider.state.value.gpsState in setOf(GpsState.Weak, GpsState.Lost)) haptics.gpsWarning()
    }

    fun toggleAodPreview() {
        mutableUiState.update { it.copy(aodPreviewEnabled = !it.aodPreviewEnabled) }
    }

    fun updateLocationPermission(granted: Boolean) {
        mutableUiState.update { it.copy(locationPermissionGranted = granted) }
        updateLocationCollection()
        if (granted && (uiState.value.session.isNavigating || uiState.value.session.isRecording)) {
            startForegroundJourney()
        } else if (!granted) {
            stopForegroundJourney()
        }
    }

    fun onAppForegroundChanged(isForeground: Boolean) {
        appInForeground = isForeground
        updateLocationCollection()
    }

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    fun clearMessage() {
        mutableUiState.update { it.copy(transientMessage = null) }
    }

    private fun observeProviders() {
        viewModelScope.launch {
            locationProvider.state.collect { location ->
                mutableUiState.update { state ->
                    state.copy(session = state.session.copy(location = location))
                }
            }
        }
        viewModelScope.launch {
            navigationEngine.state.collect { navigation ->
                mutableUiState.update { state ->
                    state.copy(session = state.session.copy(navigation = navigation))
                }
                updateDerivedSessionState()
            }
        }
        viewModelScope.launch {
            trackRecorder.state.collect { recording ->
                mutableUiState.update { state ->
                    state.copy(session = state.session.copy(recording = recording))
                }
                updateDerivedSessionState()
            }
        }
        viewModelScope.launch {
            mapController.state.collect { map ->
                mutableUiState.update { state -> state.copy(session = state.session.copy(map = map)) }
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                mapController.updateAutoReturn(settings.autoReturnMap)
                mapController.updateDefaultOrientation(settings.defaultMapOrientation)
                if (!settings.autoReturnMap) mapReturnJob?.cancel()
                mutableUiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            historyRepository.tracks.collect { tracks ->
                mutableUiState.update { state -> state.copy(history = tracks) }
            }
        }
    }

    private fun updateDerivedSessionState() {
        mutableUiState.update { state ->
            val session = state.session.copy(
                navigation = navigationEngine.state.value,
                recording = trackRecorder.state.value,
                map = mapController.state.value,
                location = locationProvider.state.value,
            )
            val derived = when {
                session.navigation.isOffRoute -> AppSessionState.OffRoute
                session.navigation.phase == NavigationPhase.Completed -> AppSessionState.NavigationCompleted
                session.isNavigating && session.isRecording -> AppSessionState.NavigatingAndRecording
                session.isNavigating -> AppSessionState.Navigating
                session.recording.phase == RecordingPhase.Paused -> AppSessionState.RecordingPaused
                session.recording.phase == RecordingPhase.Recording -> AppSessionState.Recording
                session.recording.phase == RecordingPhase.Completed -> AppSessionState.TrackCompleted
                session.navigation.phase == NavigationPhase.Preview -> AppSessionState.RoutePreview
                else -> state.session.appState.takeIf { it.isPassiveState() } ?: AppSessionState.Idle
            }
            state.copy(session = session.copy(appState = derived))
        }
        updateLocationCollection()
    }

    private fun updateLocationCollection() {
        val shouldCollect = uiState.value.locationPermissionGranted &&
            (appInForeground || uiState.value.session.isNavigating || uiState.value.session.isRecording)
        if (shouldCollect) locationProvider.start() else locationProvider.stop()
    }

    private fun setPassiveState(appState: AppSessionState) {
        if (uiState.value.session.isNavigating || uiState.value.session.isRecording) return
        mutableUiState.update { state -> state.copy(session = state.session.copy(appState = appState)) }
    }

    private suspend fun persistActiveSession() {
        recordingStore.save(trackRecorder.state.value)
        val session = uiState.value.session
        if (!session.isNavigating && !session.isRecording) {
            sessionStore.clear()
            return
        }
        sessionStore.save(
            SessionSnapshot(
                sourceVersion = 1,
                appStateName = if (session.isNavigating) {
                    if (session.navigation.isOffRoute) "OffRoute"
                    else if (session.isRecording) "NavigatingAndRecording" else "Navigating"
                } else session.appState.persistenceName(),
                destinationId = session.destination?.id,
                destinationName = session.destination?.name,
                destinationAddress = session.destination?.address,
                currentStepIndex = session.navigation.currentStepIndex,
                remainingDistanceMeters = session.navigation.remainingDistanceMeters,
                remainingSeconds = session.navigation.remainingSeconds,
                recordingPhaseName = session.recording.phase.name,
                recordingActivityName = session.recording.activityType.name,
                recordingDurationSeconds = session.recording.durationSeconds,
                recordingDistanceMeters = session.recording.distanceMeters,
                routeModeName = session.navigation.route?.mode?.name ?: RouteMode.Walking.name,
            ),
        )
    }

    private fun startForegroundJourney() {
        if (!uiState.value.locationPermissionGranted) {
            mutableUiState.update {
                it.copy(transientMessage = "请允许定位后启用后台持续活动")
            }
            return
        }
        val intent = Intent(getApplication(), TrackingForegroundService::class.java).apply {
            action = TrackingForegroundService.ACTION_START
            val session = uiState.value.session
            when {
                session.isNavigating -> {
                    putExtra(TrackingForegroundService.EXTRA_TITLE, "步行导航中")
                    putExtra(
                        TrackingForegroundService.EXTRA_TEXT,
                        buildString {
                            append(session.navigation.currentStep?.instruction ?: "路线进行中")
                            append(" · ")
                            append(session.navigation.currentStep?.distanceMeters ?: 0)
                            append(" m")
                            if (session.isRecording) append(" · 轨迹记录中")
                        },
                    )
                }
                session.isRecording -> {
                    putExtra(TrackingForegroundService.EXTRA_TITLE, "轨迹记录中")
                    putExtra(
                        TrackingForegroundService.EXTRA_TEXT,
                        "%02d:%02d · %.2f km".format(
                            session.recording.durationSeconds / 60,
                            session.recording.durationSeconds % 60,
                            session.recording.distanceMeters / 1_000.0,
                        ),
                    )
                }
            }
        }
        ContextCompat.startForegroundService(getApplication(), intent)
    }

    private fun stopForegroundJourney() {
        getApplication<Application>().stopService(
            Intent(getApplication(), TrackingForegroundService::class.java),
        )
    }

    override fun onCleared() {
        locationProvider.destroy()
        database.close()
        super.onCleared()
    }

    private fun RecordingPhase.isActiveRecording() = this in setOf(RecordingPhase.Recording, RecordingPhase.Paused)

    private fun AppSessionState.isPassiveState() = this in setOf(
        AppSessionState.Idle,
        AppSessionState.Locating,
        AppSessionState.ViewingLocation,
        AppSessionState.SelectingDestination,
        AppSessionState.RoutePreview,
    )

    private fun AppSessionState.persistenceName(): String = when (this) {
        AppSessionState.Idle -> "Idle"
        AppSessionState.Locating -> "Locating"
        AppSessionState.ViewingLocation -> "ViewingLocation"
        AppSessionState.SelectingDestination -> "SelectingDestination"
        AppSessionState.RoutePreview -> "RoutePreview"
        AppSessionState.Navigating -> "Navigating"
        AppSessionState.Recording -> "Recording"
        AppSessionState.NavigatingAndRecording -> "NavigatingAndRecording"
        AppSessionState.RecordingPaused -> "RecordingPaused"
        AppSessionState.NavigationCompleted -> "NavigationCompleted"
        AppSessionState.TrackCompleted -> "TrackCompleted"
        AppSessionState.GPSUnavailable -> "GPSUnavailable"
        AppSessionState.OffRoute -> "OffRoute"
    }

    private companion object {
        const val MAP_FREE_EXPLORE_MILLIS = 3_000L
        const val MAP_RETURN_COUNTDOWN_STEP_MILLIS = 1_000L
        const val SESSION_PERSIST_INTERVAL_SECONDS = 5L
    }
}
