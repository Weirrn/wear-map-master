package com.stillecho.wearmap.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.BuildConfig
import androidx.compose.ui.graphics.Color
import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.ui.components.RealWearMap
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.isRealMapConfigured

/** 页面只绘制控件，地图固定在导航图之外，避免切换页面时重新加载。 */
val LocalJourneyMapHosted = staticCompositionLocalOf { false }
val LocalMapPickerCenter = staticCompositionLocalOf { GeoPoint(Double.NaN, Double.NaN) }

enum class MapScene { Home, Location, PickDestination, Preview, Overview, Navigation, Recording, TrackHistory }

@Composable
fun JourneyMapHost(
    session: JourneySession,
    scene: MapScene?,
    renderingEnabled: Boolean,
    onPan: () -> Unit,
    onZoomChanged: (Float) -> Unit,
    onCenterChanged: (GeoPoint) -> Unit,
    renderSuppressed: Boolean = false,
    historyTrack: TrackSummary? = null,
    onTap: () -> Unit = {},
) {
    var retainedScene by remember { mutableStateOf(MapScene.Home) }
    SideEffect { if (scene != null) retainedScene = scene }
    val activeScene = scene ?: retainedScene
    val routeVisible = activeScene in setOf(MapScene.Preview, MapScene.Overview, MapScene.Navigation)
    val history = activeScene == MapScene.TrackHistory
    val overview = activeScene in setOf(MapScene.Preview, MapScene.Overview, MapScene.TrackHistory)
    val route = session.navigation.route?.routePoints.orEmpty()
    val trackPoints = if (history) historyTrack?.trackPoints.orEmpty() else session.recording.trackPoints
    val trackVisible = history || (session.isRecording && activeScene in setOf(MapScene.Home, MapScene.Recording, MapScene.Navigation))
    val fitPoints = if (history) trackPoints else if (overview) route else emptyList()
    val follow = !overview && session.map.cameraMode == MapCameraState.FollowNavigation
    val headingUp = activeScene == MapScene.Navigation && session.map.orientation == MapOrientation.HeadingUp
    val progress = session.navigation.route?.let {
        (1f - session.navigation.remainingDistanceMeters.toFloat() / it.distanceMeters.coerceAtLeast(1)).coerceIn(0f, 1f)
    } ?: 0f
    // TextureMapView 保持在可见 View 树中，避免 INVISIBLE 销毁 Texture 表面造成重开地图慢。
    // 非地图页面由前景导航容器的不透明背景遮挡，底层按需停止绘制。
    val modifier = Modifier.fillMaxSize()
    if (isRealMapConfigured()) {
        RealWearMap(
            routeVisible = routeVisible || (activeScene == MapScene.Recording && session.isNavigating),
            trackVisible = trackVisible,
            zoomLevel = session.map.zoomLevel, currentLocation = if (history)
                trackPoints.lastOrNull { it.latitude.isFinite() && it.longitude.isFinite() } ?: GeoPoint(Double.NaN, Double.NaN)
                else session.location.point,
            routePoints = route, trackPoints = trackPoints,
            markerPoints = if (history) historyTrack?.markerPoints.orEmpty() else if (trackVisible) session.recording.markerPoints else emptyList(), routeProgress = progress,
            fitPoints = fitPoints, fitRequestId = session.map.cameraRequestId,
            followUser = follow, bearingDegrees = session.location.bearingDegrees,
            headingUp = headingUp, userAnchorYFraction = if (activeScene == MapScene.Navigation) 0.62f else 0.5f,
            modifier = modifier,
            onPan = onPan, onCameraCenterChanged = onCenterChanged,
            onCameraZoomChanged = onZoomChanged, cameraRequestId = session.map.cameraRequestId,
            // 仅后台或 AOD 暂停 MapView；普通页面切换用 setDisableRender 而非 onPause/onResume。
            renderingEnabled = renderingEnabled,
            renderSuppressed = renderSuppressed,
            onTap = onTap,
            interactive = scene != null && renderingEnabled && !renderSuppressed,
        )
    } else {
        Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            Text(if (BuildConfig.EMULATOR_UI_MODE) "模拟器界面验证\n高德地图需真机\n缩放 %.1f".format(java.util.Locale.ROOT, session.map.zoomLevel) else "地图服务未配置",
                modifier = Modifier.fillMaxWidth(0.48f), color = Color(0xFFB8C4C8), fontSize = 10.sp, textAlign = TextAlign.Center)
        }
    }
}
