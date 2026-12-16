package com.stillecho.wearmap.navigation

import android.annotation.SuppressLint
import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amap.api.navi.AMapNavi
import com.amap.api.navi.AMapNaviListener
import com.amap.api.navi.NaviSetting
import com.amap.api.navi.enums.NaviType
import com.amap.api.navi.model.AMapNaviLocation
import com.amap.api.navi.model.NaviInfo
import com.amap.api.navi.model.NaviLatLng
import com.stillecho.wearmap.BuildConfig
import com.stillecho.wearmap.privacy.PrivacyDecision
import com.stillecho.wearmap.privacy.PrivacyPreferences
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SdkState {
    Waiting,
    Initializing,
    InstanceCreated,
    Ready,
    Failed,
}

enum class RouteState {
    Waiting,
    Requesting,
    Success,
    Failure,
    NotReady,
}

enum class GpsState {
    Idle,
    PermissionRequired,
    Starting,
    FixAcquired,
    SignalWeak,
    Failed,
}

enum class LiveNavigationState {
    Idle,
    WaitingForGps,
    Planning,
    RouteReady,
    Starting,
    Running,
    Recalculating,
    Arrived,
    Stopped,
    Failed,
}

enum class TrackingState {
    Idle,
    Recording,
    Completed,
}

data class CompatibilityUiState(
    val privacyDecision: PrivacyDecision = PrivacyDecision.NotDecided,
    val apiKeyConfigured: Boolean = BuildConfig.EMULATOR_UI_MODE || BuildConfig.AMAP_API_KEY.isNotBlank(),
    val sdkState: SdkState = SdkState.Waiting,
    val routeState: RouteState = RouteState.Waiting,
    val destinationSelected: Boolean = false,
    val destinationLatitude: Double? = null,
    val destinationLongitude: Double? = null,
    val plannedDistanceMeters: Int? = null,
    val plannedTimeSeconds: Int? = null,
    val locationPermissionGranted: Boolean = false,
    val gpsState: GpsState = GpsState.Idle,
    val currentLatitude: Double? = null,
    val currentLongitude: Double? = null,
    val locationAccuracyMeters: Int? = null,
    val locationFixCount: Int = 0,
    val liveNavigationState: LiveNavigationState = LiveNavigationState.Idle,
    val remainingDistanceMeters: Int? = null,
    val remainingTimeSeconds: Int? = null,
    val nextRoadName: String? = null,
    val maneuverIconType: Int? = null,
    val yawRecalculationCount: Int = 0,
    val trackingState: TrackingState = TrackingState.Idle,
    val trackingElapsedSeconds: Int = 0,
    val trackingDistanceMeters: Int = 0,
    val trackingPointCount: Int = 0,
    val lastTrackElapsedSeconds: Int = 0,
    val lastTrackDistanceMeters: Int = 0,
    val errorSummary: String? = null,
)

class CompatibilityViewModel(application: Application) : AndroidViewModel(application) {
    private val privacyPreferences = PrivacyPreferences(application)
    private val _uiState = MutableStateFlow(
        CompatibilityUiState(
            privacyDecision = if (BuildConfig.EMULATOR_UI_MODE) {
                PrivacyDecision.Accepted
            } else {
                privacyPreferences.readDecision()
            },
            locationPermissionGranted = BuildConfig.EMULATOR_UI_MODE || hasLocationPermission(application),
        ),
    )
    val uiState: StateFlow<CompatibilityUiState> = _uiState.asStateFlow()

    private var aMapNavi: AMapNavi? = null
    private var listener: AMapNaviListener? = null
    private var sdkInitializationJob: Job? = null
    private var sdkInitializationWatchdogJob: Job? = null
    private var sdkInitializationRetryCount = 0
    private var mapVisible = false
    private var gpsEngineRunning = false
    private var selectedDestination: NaviLatLng? = null
    private var lastRealLocation: NaviLatLng? = null
    private var trackingLastLocation: NaviLatLng? = null
    private var trackingStartedAtElapsed = 0L
    private var trackingJob: Job? = null
    private var pendingSelectedRouteAfterFix = false
    private var autoNearbyRouteRequested = false
    private var pendingGpsNaviStart = false
    private var rawLocationFixCount = 0
    private var lastLocationTimestamp = Long.MIN_VALUE
    private var lastPublishedLocationElapsed = 0L
    private var lastPublishedNaviInfoElapsed = 0L

    init {
        if (_uiState.value.privacyDecision == PrivacyDecision.Accepted &&
            _uiState.value.locationPermissionGranted
        ) {
            initializeSdkAfterConsent()
        }
    }

    fun acceptPrivacy() {
        privacyPreferences.writeDecision(PrivacyDecision.Accepted)
        _uiState.update { it.copy(privacyDecision = PrivacyDecision.Accepted) }
        if (_uiState.value.locationPermissionGranted) initializeSdkAfterConsent()
    }

    fun declinePrivacy() {
        privacyPreferences.writeDecision(PrivacyDecision.Declined)
        _uiState.update { it.copy(privacyDecision = PrivacyDecision.Declined) }
    }

    fun reviewPrivacy() {
        privacyPreferences.writeDecision(PrivacyDecision.NotDecided)
        _uiState.update { it.copy(privacyDecision = PrivacyDecision.NotDecided) }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                locationPermissionGranted = granted,
                gpsState = if (granted) GpsState.Idle else GpsState.PermissionRequired,
                errorSummary = if (granted) null else "需要精确定位权限才能进行步行导航",
            )
        }
        if (granted && _uiState.value.privacyDecision == PrivacyDecision.Accepted) {
            initializeSdkAfterConsent()
        }
    }

    fun onMapVisibilityChanged(visible: Boolean) {
        mapVisible = visible
        if (BuildConfig.EMULATOR_UI_MODE) return
        if (visible && _uiState.value.sdkState == SdkState.Ready && refreshLocationPermission()) {
            seedLastKnownLocation()
            startGpsEngine()
        } else if (!visible) {
            stopGpsEngineIfIdle()
        }
    }

    fun startTracking() {
        if (_uiState.value.trackingState == TrackingState.Recording) return
        if (!refreshLocationPermission()) {
            _uiState.update {
                it.copy(gpsState = GpsState.PermissionRequired, errorSummary = "需要定位权限才能记录轨迹")
            }
            return
        }
        if (!BuildConfig.EMULATOR_UI_MODE && !ensureNaviReady()) return

        seedLastKnownLocation()
        trackingLastLocation = lastRealLocation
        trackingStartedAtElapsed = SystemClock.elapsedRealtime()
        trackingJob?.cancel()
        _uiState.update {
            it.copy(
                trackingState = TrackingState.Recording,
                trackingElapsedSeconds = 0,
                trackingDistanceMeters = 0,
                trackingPointCount = if (lastRealLocation == null) 0 else 1,
                errorSummary = null,
            )
        }
        trackingJob = viewModelScope.launch {
            while (_uiState.value.trackingState == TrackingState.Recording) {
                delay(1_000L)
                val elapsedSeconds = (
                    (SystemClock.elapsedRealtime() - trackingStartedAtElapsed) / 1_000L
                ).toInt()
                _uiState.update { it.copy(trackingElapsedSeconds = elapsedSeconds) }
            }
        }
        if (!BuildConfig.EMULATOR_UI_MODE) startGpsEngine()
    }

    fun stopTracking() {
        if (_uiState.value.trackingState != TrackingState.Recording) return
        trackingJob?.cancel()
        trackingJob = null
        trackingLastLocation = null
        _uiState.update {
            it.copy(
                trackingState = TrackingState.Completed,
                lastTrackElapsedSeconds = it.trackingElapsedSeconds,
                lastTrackDistanceMeters = it.trackingDistanceMeters,
                errorSummary = null,
            )
        }
        stopGpsEngineIfIdle()
    }

    fun retrySdkInitialization() {
        if (_uiState.value.privacyDecision == PrivacyDecision.Accepted &&
            _uiState.value.locationPermissionGranted
        ) {
            sdkInitializationWatchdogJob?.cancel()
            sdkInitializationJob?.cancel()
            sdkInitializationRetryCount = 0
            viewModelScope.launch(Dispatchers.IO) {
                releaseSdkInstance()
                _uiState.update { it.copy(sdkState = SdkState.Waiting, errorSummary = null) }
                initializeSdkAfterConsent()
            }
        }
    }

    fun selectDestination(latitude: Double, longitude: Double) {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return
        selectedDestination = NaviLatLng(latitude, longitude)
        pendingSelectedRouteAfterFix = false
        pendingGpsNaviStart = false
        _uiState.update {
            it.copy(
                destinationSelected = true,
                destinationLatitude = latitude,
                destinationLongitude = longitude,
                routeState = RouteState.Waiting,
                plannedDistanceMeters = null,
                plannedTimeSeconds = null,
                liveNavigationState = LiveNavigationState.Idle,
                remainingDistanceMeters = null,
                remainingTimeSeconds = null,
                nextRoadName = null,
                maneuverIconType = null,
                errorSummary = null,
            )
        }
    }

    fun clearDestination() {
        if (_uiState.value.liveNavigationState.isActiveNavigation()) return
        selectedDestination = null
        pendingSelectedRouteAfterFix = false
        pendingGpsNaviStart = false
        _uiState.update {
            it.copy(
                destinationSelected = false,
                destinationLatitude = null,
                destinationLongitude = null,
                routeState = RouteState.Waiting,
                plannedDistanceMeters = null,
                plannedTimeSeconds = null,
                liveNavigationState = LiveNavigationState.Idle,
                errorSummary = null,
            )
        }
    }

    fun planSelectedDestination() {
        val destination = selectedDestination
        if (destination == null) {
            _uiState.update { it.copy(errorSummary = "请先长按地图选择终点") }
            return
        }
        if (BuildConfig.EMULATOR_UI_MODE) {
            _uiState.update {
                it.copy(
                    routeState = RouteState.Success,
                    plannedDistanceMeters = 860,
                    plannedTimeSeconds = 720,
                    gpsState = GpsState.FixAcquired,
                    locationAccuracyMeters = 8,
                    liveNavigationState = LiveNavigationState.RouteReady,
                    errorSummary = null,
                )
            }
            return
        }
        if (!refreshLocationPermission()) {
            _uiState.update {
                it.copy(
                    gpsState = GpsState.PermissionRequired,
                    errorSummary = "请先允许精确定位权限",
                )
            }
            return
        }
        if (!ensureNaviReady()) return

        pendingGpsNaviStart = false
        autoNearbyRouteRequested = false
        seedLastKnownLocation()
        val current = lastRealLocation
        if (current != null) {
            requestSelectedWalkRoute(current, destination)
        } else {
            pendingSelectedRouteAfterFix = true
            _uiState.update {
                it.copy(
                    liveNavigationState = LiveNavigationState.WaitingForGps,
                    errorSummary = null,
                )
            }
            startGpsEngine()
        }
    }

    fun startSelectedNavigation() {
        if (_uiState.value.routeState != RouteState.Success) {
            _uiState.update { it.copy(errorSummary = "请先完成步行路线规划") }
            return
        }
        if (BuildConfig.EMULATOR_UI_MODE) {
            _uiState.update {
                it.copy(
                    liveNavigationState = LiveNavigationState.Running,
                    remainingDistanceMeters = it.plannedDistanceMeters ?: 860,
                    remainingTimeSeconds = it.plannedTimeSeconds ?: 720,
                    nextRoadName = "沿模拟路线前进",
                    errorSummary = null,
                )
            }
            return
        }
        startGpsNavigationInternal()
    }

    fun stopNavigation() {
        val navi = aMapNavi
        pendingSelectedRouteAfterFix = false
        autoNearbyRouteRequested = false
        pendingGpsNaviStart = false
        resetLocationSampling()
        runCatching { navi?.stopNavi() }
        _uiState.update {
            it.copy(
                gpsState = GpsState.Idle,
                routeState = RouteState.Waiting,
                plannedDistanceMeters = null,
                plannedTimeSeconds = null,
                liveNavigationState = LiveNavigationState.Stopped,
                remainingDistanceMeters = null,
                remainingTimeSeconds = null,
                nextRoadName = null,
                maneuverIconType = null,
                errorSummary = null,
            )
        }
        stopGpsEngineIfIdle()
        Log.i(TAG, "navigation stopped")
    }

    fun requestWalkRouteCompatibilityTest() {
        val navi = aMapNavi
        if (navi == null) {
            _uiState.update { it.copy(routeState = RouteState.NotReady) }
            return
        }
        pendingGpsNaviStart = false
        _uiState.update { it.copy(routeState = RouteState.Requesting, errorSummary = null) }
        try {
            val accepted = navi.calculateWalkRoute(
                NaviLatLng(39.993308, 116.473199),
                NaviLatLng(39.917834, 116.397036),
            )
            if (!accepted) {
                handleRouteFailure("calculateWalkRoute 返回 false")
            }
        } catch (throwable: Throwable) {
            markFailure("步行算路调用异常", throwable, routeFailure = true)
        }
    }

    /** 保留给兼容性复测：真实定位后自动生成约百米的附近测试终点并启动 GPS 导航。 */
    fun startRealNavigationTest() {
        if (!refreshLocationPermission()) {
            _uiState.update {
                it.copy(gpsState = GpsState.PermissionRequired, errorSummary = "请先允许精确定位权限")
            }
            return
        }
        if (!ensureNaviReady()) return
        autoNearbyRouteRequested = true
        pendingSelectedRouteAfterFix = false
        pendingGpsNaviStart = false
        lastRealLocation = null
        startGpsEngine()
    }

    fun stopRealNavigationTest() = stopNavigation()

    override fun onCleared() {
        sdkInitializationJob?.cancel()
        sdkInitializationJob = null
        sdkInitializationWatchdogJob?.cancel()
        sdkInitializationWatchdogJob = null
        trackingJob?.cancel()
        trackingJob = null
        val navi = aMapNavi
        val currentListener = listener
        pendingSelectedRouteAfterFix = false
        autoNearbyRouteRequested = false
        pendingGpsNaviStart = false
        runCatching { navi?.stopNavi() }
        runCatching { navi?.stopGPS() }
        gpsEngineRunning = false
        if (navi != null && currentListener != null) {
            runCatching { navi.removeAMapNaviListener(currentListener) }
        }
        if (!BuildConfig.EMULATOR_UI_MODE) {
            runCatching { AMapNavi.destroy() }
        }
        listener = null
        aMapNavi = null
        gpsEngineRunning = false
        super.onCleared()
    }

    private fun initializeSdkAfterConsent() {
        if (BuildConfig.EMULATOR_UI_MODE) {
            _uiState.update {
                it.copy(
                    apiKeyConfigured = true,
                    sdkState = SdkState.Ready,
                    errorSummary = null,
                )
            }
            return
        }
        if (BuildConfig.AMAP_API_KEY.isBlank()) return
        if (_uiState.value.privacyDecision != PrivacyDecision.Accepted ||
            !_uiState.value.locationPermissionGranted
        ) {
            return
        }
        if (aMapNavi != null || sdkInitializationJob?.isActive == true) return
        _uiState.update { it.copy(sdkState = SdkState.Initializing, errorSummary = null) }

        val context = getApplication<Application>().applicationContext
        sdkInitializationJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                NaviSetting.updatePrivacyShow(context, true, true)
                NaviSetting.updatePrivacyAgree(context, true)
                AMapNavi.setApiKey(context, BuildConfig.AMAP_API_KEY)

                val callbackListener = createListenerProxy()
                val navi = AMapNavi.getInstance(context)
                listener = callbackListener
                aMapNavi = navi
                _uiState.update { it.copy(sdkState = SdkState.InstanceCreated) }
                navi.addAMapNaviListener(callbackListener)
                startSdkInitializationWatchdog()
            } catch (throwable: Throwable) {
                markFailure("高德导航 SDK 初始化异常", throwable)
            } finally {
                sdkInitializationJob = null
            }
        }
    }

    private fun createListenerProxy(): AMapNaviListener {
        val classLoader = AMapNaviListener::class.java.classLoader
        return Proxy.newProxyInstance(
            classLoader,
            arrayOf(AMapNaviListener::class.java),
        ) { proxy, method, args ->
            if (listener !== proxy) {
                return@newProxyInstance defaultValue(method.returnType)
            }
            when (method.name) {
                "onInitNaviSuccess" -> {
                    Log.i(TAG, "onInitNaviSuccess")
                    sdkInitializationWatchdogJob?.cancel()
                    sdkInitializationRetryCount = 0
                    _uiState.update { it.copy(sdkState = SdkState.Ready, errorSummary = null) }
                    if (mapVisible || _uiState.value.trackingState == TrackingState.Recording) {
                        seedLastKnownLocation()
                        startGpsEngine()
                    }
                }

                "onInitNaviFailure" -> {
                    Log.w(TAG, "onInitNaviFailure")
                    sdkInitializationWatchdogJob?.cancel()
                    _uiState.update {
                        it.copy(sdkState = SdkState.Failed, errorSummary = "收到 onInitNaviFailure 回调")
                    }
                }

                "onLocationChange" -> {
                    val location = args?.getOrNull(0) as? AMapNaviLocation
                    if (location != null) handleLocationChange(location)
                }

                "onCalculateRouteSuccess" -> handleRouteSuccess()

                "onCalculateRouteFailure" -> {
                    Log.w(TAG, "onCalculateRouteFailure")
                    handleRouteFailure("步行路线规划失败")
                }

                "onStartNavi" -> {
                    Log.i(TAG, "onStartNavi")
                    _uiState.update {
                        it.copy(liveNavigationState = LiveNavigationState.Running, errorSummary = null)
                    }
                }

                "onNaviInfoUpdate" -> {
                    val info = args?.getOrNull(0) as? NaviInfo
                    if (info != null) handleNaviInfo(info)
                }

                "onReCalculateRouteForYaw" -> {
                    Log.i(TAG, "onReCalculateRouteForYaw")
                    _uiState.update {
                        it.copy(
                            liveNavigationState = LiveNavigationState.Recalculating,
                            yawRecalculationCount = it.yawRecalculationCount + 1,
                        )
                    }
                }

                "onArriveDestination" -> {
                    Log.i(TAG, "onArriveDestination")
                    handleArrival()
                }

                "onGpsSignalWeak" -> {
                    val weak = args?.getOrNull(0) as? Boolean ?: false
                    _uiState.update {
                        it.copy(gpsState = if (weak) GpsState.SignalWeak else GpsState.FixAcquired)
                    }
                }

                "onGpsOpenStatus" -> {
                    val enabled = args?.getOrNull(0) as? Boolean ?: true
                    if (!enabled) {
                        _uiState.update {
                            it.copy(gpsState = GpsState.Failed, errorSummary = "系统定位开关未开启")
                        }
                    }
                }
            }
            defaultValue(method.returnType)
        } as AMapNaviListener
    }

    private fun startGpsEngine() {
        if (gpsEngineRunning) return
        val navi = aMapNavi ?: return
        seedLastKnownLocation()
        resetLocationSampling()
        _uiState.update {
            it.copy(
                gpsState = if (lastRealLocation == null) GpsState.Starting else GpsState.FixAcquired,
                locationFixCount = 0,
                errorSummary = null,
            )
        }
        try {
            val started = navi.startGPS(REAL_GPS_INTERVAL_MS)
            Log.i(TAG, "startGPS accepted=$started")
            if (started) {
                gpsEngineRunning = true
            } else {
                stopEnginesAfterFailure()
                _uiState.update {
                    it.copy(
                        gpsState = GpsState.Failed,
                        liveNavigationState = LiveNavigationState.Failed,
                        errorSummary = "startGPS 返回 false",
                    )
                }
            }
        } catch (throwable: Throwable) {
            stopEnginesAfterFailure()
            markFailure("真实 GPS 启动异常", throwable, gpsFailure = true)
        }
    }

    private fun stopGpsEngineIfIdle() {
        val state = _uiState.value
        if (mapVisible ||
            state.trackingState == TrackingState.Recording ||
            state.liveNavigationState.isActiveNavigation() ||
            pendingSelectedRouteAfterFix ||
            pendingGpsNaviStart
        ) {
            return
        }
        if (gpsEngineRunning) {
            runCatching { aMapNavi?.stopGPS() }
            gpsEngineRunning = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun seedLastKnownLocation(): Boolean {
        val application = getApplication<Application>()
        if (!hasLocationPermission(application)) return false
        val locationManager = application.getSystemService(LocationManager::class.java) ?: return false
        val location = locationManager.getProviders(true)
            .mapNotNull { provider ->
                runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            }
            .filter { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
            .maxByOrNull(Location::getTime)
            ?: return false
        lastRealLocation = NaviLatLng(location.latitude, location.longitude)
        _uiState.update {
            it.copy(
                gpsState = GpsState.FixAcquired,
                currentLatitude = location.latitude,
                currentLongitude = location.longitude,
                locationAccuracyMeters = location.accuracy
                    .takeIf { accuracy -> accuracy.isFinite() && accuracy >= 0f }
                    ?.toInt(),
                errorSummary = null,
            )
        }
        return true
    }

    private fun startSdkInitializationWatchdog() {
        sdkInitializationWatchdogJob?.cancel()
        sdkInitializationWatchdogJob = viewModelScope.launch(Dispatchers.IO) {
            delay(SDK_INITIALIZATION_TIMEOUT_MS)
            if (_uiState.value.sdkState == SdkState.Ready ||
                _uiState.value.sdkState == SdkState.Failed
            ) {
                return@launch
            }
            if (sdkInitializationRetryCount >= SDK_INITIALIZATION_RETRY_LIMIT) {
                _uiState.update {
                    it.copy(
                        sdkState = SdkState.Failed,
                        errorSummary = "高德导航 SDK 初始化超时，请点击重试",
                    )
                }
                return@launch
            }
            sdkInitializationRetryCount++
            Log.w(TAG, "SDK initialization timed out, rebuilding instance")
            releaseSdkInstance()
            _uiState.update { it.copy(sdkState = SdkState.Waiting, errorSummary = null) }
            initializeSdkAfterConsent()
        }
    }

    private fun releaseSdkInstance() {
        val navi = aMapNavi
        val currentListener = listener
        listener = null
        aMapNavi = null
        gpsEngineRunning = false
        if (navi != null && currentListener != null) {
            runCatching { navi.removeAMapNaviListener(currentListener) }
        }
        runCatching { AMapNavi.destroy() }
    }

    private fun handleLocationChange(location: AMapNaviLocation) {
        val coord = location.coord ?: return
        if (coord.latitude !in -90.0..90.0 || coord.longitude !in -180.0..180.0) return

        val timestamp = location.time ?: 0L
        if (timestamp > 0L && timestamp == lastLocationTimestamp) return
        if (timestamp > 0L) lastLocationTimestamp = timestamp

        rawLocationFixCount += 1
        val currentLocation = NaviLatLng(coord.latitude, coord.longitude)
        lastRealLocation = currentLocation
        updateTrackingLocation(currentLocation)
        publishLocationState(location)

        val destination = selectedDestination
        if (pendingSelectedRouteAfterFix && destination != null) {
            pendingSelectedRouteAfterFix = false
            requestSelectedWalkRoute(lastRealLocation ?: return, destination)
        } else if (autoNearbyRouteRequested) {
            autoNearbyRouteRequested = false
            requestNearbyWalkRoute(lastRealLocation ?: return)
        }
    }

    private fun publishLocationState(location: AMapNaviLocation) {
        val now = SystemClock.elapsedRealtime()
        val shouldPublish = rawLocationFixCount == 1 ||
            now - lastPublishedLocationElapsed >= LOCATION_UI_INTERVAL_MS
        if (!shouldPublish) return

        lastPublishedLocationElapsed = now
        val accuracy = location.accuracy.takeIf { it.isFinite() && it >= 0f }?.toInt()
        val coord = location.coord ?: return
        _uiState.update {
            it.copy(
                gpsState = GpsState.FixAcquired,
                currentLatitude = coord.latitude,
                currentLongitude = coord.longitude,
                locationAccuracyMeters = accuracy,
                locationFixCount = rawLocationFixCount,
                errorSummary = null,
            )
        }
        if (rawLocationFixCount == 1 || rawLocationFixCount % LOCATION_LOG_SAMPLE_RATE == 0) {
            Log.i(TAG, "onLocationChange fix=$rawLocationFixCount accuracyMeters=${accuracy ?: -1}")
        }
    }

    private fun updateTrackingLocation(currentLocation: NaviLatLng) {
        if (_uiState.value.trackingState != TrackingState.Recording) return
        val previousLocation = trackingLastLocation
        trackingLastLocation = currentLocation
        if (previousLocation == null) {
            _uiState.update { it.copy(trackingPointCount = it.trackingPointCount + 1) }
            return
        }
        val distanceResult = FloatArray(1)
        Location.distanceBetween(
            previousLocation.latitude,
            previousLocation.longitude,
            currentLocation.latitude,
            currentLocation.longitude,
            distanceResult,
        )
        val segmentMeters = distanceResult[0]
        _uiState.update {
            it.copy(
                trackingDistanceMeters = if (segmentMeters.isFinite() && segmentMeters in 0f..200f) {
                    it.trackingDistanceMeters + segmentMeters.toInt()
                } else {
                    it.trackingDistanceMeters
                },
                trackingPointCount = it.trackingPointCount + 1,
            )
        }
    }

    private fun requestSelectedWalkRoute(
        start: NaviLatLng,
        end: NaviLatLng,
        autoStartNavigation: Boolean = false,
    ) {
        val navi = aMapNavi ?: return
        pendingGpsNaviStart = autoStartNavigation
        _uiState.update {
            it.copy(
                routeState = RouteState.Requesting,
                liveNavigationState = LiveNavigationState.Planning,
                plannedDistanceMeters = null,
                plannedTimeSeconds = null,
                errorSummary = null,
            )
        }
        try {
            val accepted = navi.calculateWalkRoute(
                NaviLatLng(start.latitude, start.longitude),
                NaviLatLng(end.latitude, end.longitude),
            )
            Log.i(TAG, "selected calculateWalkRoute accepted=$accepted")
            if (!accepted) {
                handleRouteFailure("步行路线请求未被 SDK 接受")
            }
        } catch (throwable: Throwable) {
            stopEnginesAfterFailure()
            markFailure("真实起终点步行算路异常", throwable, routeFailure = true)
        }
    }

    private fun requestNearbyWalkRoute(current: NaviLatLng) {
        val endLatitude = (current.latitude + TEST_DESTINATION_LATITUDE_OFFSET).coerceIn(-89.999, 89.999)
        requestSelectedWalkRoute(
            start = current,
            end = NaviLatLng(endLatitude, current.longitude),
            autoStartNavigation = true,
        )
    }

    private fun handleRouteSuccess() {
        Log.i(TAG, "onCalculateRouteSuccess")
        val path = aMapNavi?.naviPath
        val shouldAutoStart = pendingGpsNaviStart
        pendingGpsNaviStart = false
        _uiState.update {
            val nextState = when {
                shouldAutoStart -> LiveNavigationState.Starting
                it.liveNavigationState == LiveNavigationState.Planning -> LiveNavigationState.RouteReady
                it.liveNavigationState == LiveNavigationState.Recalculating -> LiveNavigationState.Running
                else -> it.liveNavigationState
            }
            it.copy(
                routeState = RouteState.Success,
                plannedDistanceMeters = path?.allLength,
                plannedTimeSeconds = path?.allTime,
                liveNavigationState = nextState,
                errorSummary = null,
            )
        }
        if (shouldAutoStart) startGpsNavigationInternal()
    }

    private fun startGpsNavigationInternal() {
        val navi = aMapNavi ?: return
        _uiState.update { it.copy(liveNavigationState = LiveNavigationState.Starting, errorSummary = null) }
        try {
            val started = navi.startNavi(NaviType.GPS)
            Log.i(TAG, "startNavi GPS accepted=$started")
            if (!started) {
                stopEnginesAfterFailure()
                _uiState.update {
                    it.copy(
                        gpsState = GpsState.Idle,
                        liveNavigationState = LiveNavigationState.Failed,
                        errorSummary = "startNavi(NaviType.GPS) 返回 false",
                    )
                }
            }
        } catch (throwable: Throwable) {
            stopEnginesAfterFailure()
            markFailure("正式 GPS 导航启动异常", throwable, navigationFailure = true)
        }
    }

    private fun handleNaviInfo(info: NaviInfo) {
        val now = SystemClock.elapsedRealtime()
        if (lastPublishedNaviInfoElapsed != 0L &&
            now - lastPublishedNaviInfoElapsed < NAVI_UI_INTERVAL_MS
        ) {
            return
        }
        lastPublishedNaviInfoElapsed = now
        _uiState.update {
            it.copy(
                remainingDistanceMeters = info.pathRetainDistance,
                remainingTimeSeconds = info.pathRetainTime,
                nextRoadName = info.nextRoadName?.takeIf(String::isNotBlank),
                maneuverIconType = info.iconType,
            )
        }
    }

    private fun ensureNaviReady(): Boolean {
        if (aMapNavi != null && _uiState.value.sdkState == SdkState.Ready) return true
        _uiState.update {
            it.copy(
                liveNavigationState = LiveNavigationState.Failed,
                errorSummary = if (it.sdkState == SdkState.Failed) {
                    "高德导航 SDK 初始化失败"
                } else {
                    "高德导航 SDK 正在初始化，请稍后重试"
                },
            )
        }
        return false
    }

    private fun handleRouteFailure(message: String) {
        stopEnginesAfterFailure()
        _uiState.update {
            it.copy(
                routeState = RouteState.Failure,
                gpsState = GpsState.Idle,
                liveNavigationState = LiveNavigationState.Failed,
                errorSummary = message,
            )
        }
    }

    private fun handleArrival() {
        pendingSelectedRouteAfterFix = false
        autoNearbyRouteRequested = false
        pendingGpsNaviStart = false
        resetLocationSampling()
        runCatching { aMapNavi?.stopNavi() }
        _uiState.update {
            it.copy(
                gpsState = GpsState.Idle,
                liveNavigationState = LiveNavigationState.Arrived,
                errorSummary = null,
            )
        }
        stopGpsEngineIfIdle()
    }

    private fun stopEnginesAfterFailure() {
        pendingSelectedRouteAfterFix = false
        autoNearbyRouteRequested = false
        pendingGpsNaviStart = false
        resetLocationSampling()
        runCatching { aMapNavi?.stopNavi() }
        _uiState.update { it.copy(gpsState = GpsState.Idle) }
        stopGpsEngineIfIdle()
    }

    private fun refreshLocationPermission(): Boolean {
        val granted = hasLocationPermission(getApplication())
        _uiState.update { it.copy(locationPermissionGranted = granted) }
        return granted
    }

    private fun resetLocationSampling() {
        rawLocationFixCount = 0
        lastLocationTimestamp = Long.MIN_VALUE
        lastPublishedLocationElapsed = 0L
        lastPublishedNaviInfoElapsed = 0L
    }

    private fun defaultValue(type: Class<*>): Any? = when (type) {
        java.lang.Boolean.TYPE -> false
        java.lang.Byte.TYPE -> 0.toByte()
        java.lang.Short.TYPE -> 0.toShort()
        java.lang.Integer.TYPE -> 0
        java.lang.Long.TYPE -> 0L
        java.lang.Float.TYPE -> 0f
        java.lang.Double.TYPE -> 0.0
        java.lang.Character.TYPE -> '\u0000'
        else -> null
    }

    private fun markFailure(
        prefix: String,
        throwable: Throwable,
        routeFailure: Boolean = false,
        gpsFailure: Boolean = false,
        navigationFailure: Boolean = false,
    ) {
        val type = throwable::class.java.simpleName.ifBlank { "Throwable" }
        val rawDetail = throwable.message?.take(160)
        val detail = if (BuildConfig.AMAP_API_KEY.isBlank()) {
            rawDetail
        } else {
            rawDetail?.replace(BuildConfig.AMAP_API_KEY, "***")
        }
        val summary = if (detail.isNullOrBlank()) "$prefix：$type" else "$prefix：$type - $detail"
        _uiState.update {
            it.copy(
                sdkState = if (routeFailure || gpsFailure || navigationFailure) it.sdkState else SdkState.Failed,
                routeState = if (routeFailure) RouteState.Failure else it.routeState,
                gpsState = if (gpsFailure) GpsState.Failed else it.gpsState,
                liveNavigationState = if (navigationFailure || routeFailure || gpsFailure) {
                    LiveNavigationState.Failed
                } else {
                    it.liveNavigationState
                },
                errorSummary = summary,
            )
        }
    }

    private fun hasLocationPermission(application: Application): Boolean =
        ContextCompat.checkSelfPermission(
            application,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    private fun LiveNavigationState.isActiveNavigation(): Boolean = when (this) {
        LiveNavigationState.WaitingForGps,
        LiveNavigationState.Planning,
        LiveNavigationState.Starting,
        LiveNavigationState.Running,
        LiveNavigationState.Recalculating,
        -> true
        else -> false
    }

    private companion object {
        const val TAG = "WearMapCompat"
        const val SDK_INITIALIZATION_TIMEOUT_MS = 12_000L
        const val SDK_INITIALIZATION_RETRY_LIMIT = 1
        const val REAL_GPS_INTERVAL_MS = 3_000L
        const val TEST_DESTINATION_LATITUDE_OFFSET = 0.001
        const val LOCATION_UI_INTERVAL_MS = 1_000L
        const val NAVI_UI_INTERVAL_MS = 1_000L
        const val LOCATION_LOG_SAMPLE_RATE = 30
    }
}
