package com.stillecho.wearmap.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.graphics.Rect
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.amap.api.maps.AMap
import com.amap.api.maps.AMapOptions
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.TextureMapView
import com.amap.api.maps.MapsInitializer
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.Polyline
import com.amap.api.maps.model.PolylineOptions
import com.stillecho.wearmap.BuildConfig
import com.stillecho.wearmap.domain.model.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Wear OS 圆屏专用高德地图承载层。
 *
 * 应用地图宿主持有唯一实例；覆盖页面和熄屏期间暂停渲染，宿主退出时销毁。
 * 路线和轨迹由应用自行绘制，镜头状态由独立控制器管理。
 */
@Composable
fun RealWearMap(
    routeVisible: Boolean,
    trackVisible: Boolean,
    zoomLevel: Float,
    currentLocation: GeoPoint,
    routePoints: List<GeoPoint>,
    trackPoints: List<GeoPoint>,
    markerPoints: List<GeoPoint>,
    routeProgress: Float,
    fitPoints: List<GeoPoint>,
    fitRequestId: Int,
    followUser: Boolean,
    bearingDegrees: Float,
    headingUp: Boolean,
    userAnchorYFraction: Float,
    modifier: Modifier = Modifier,
    onPan: () -> Unit,
    onCameraCenterChanged: ((GeoPoint) -> Unit)? = null,
    interactive: Boolean = true,
    renderingEnabled: Boolean = true,
    cameraRequestId: Int = 0,
    onCameraZoomChanged: (Float) -> Unit = {},
    renderSuppressed: Boolean = false,
    onTap: () -> Unit = {},
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnPan by rememberUpdatedState(onPan)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestCenterCallback by rememberUpdatedState(onCameraCenterChanged)
    val latestZoomCallback by rememberUpdatedState(onCameraZoomChanged)
    val latestInteractive by rememberUpdatedState(interactive)
    val mapViewHolder = remember { arrayOfNulls<TextureMapView>(1) }
    val mapResumed = remember { booleanArrayOf(false) }
    var aMap by remember { mutableStateOf<AMap?>(null) }
    val currentMarkerHolder = remember { arrayOfNulls<Marker>(1) }
    val routeOverlayHolders = remember { arrayOfNulls<Polyline>(3) }
    val appliedRoutePoints = remember { arrayOfNulls<List<LatLng>>(3) }
    val preparedRouteHolder = remember { arrayOfNulls<PreparedRoute<LatLng>>(1) }
    val trackOverlays = remember { mutableListOf<Polyline>() }
    val appliedTrackPoints = remember { mutableListOf<List<LatLng>>() }
    val preparedTrackHolder = remember { arrayOfNulls<PreparedTrack<LatLng>>(1) }
    val routeEndMarkerHolder = remember { arrayOfNulls<Marker>(1) }
    val trackStartMarkerHolder = remember { arrayOfNulls<Marker>(1) }
    val userMarkerOverlays = remember { mutableListOf<Marker>() }
    val appliedMarkerPoints = remember { mutableListOf<GeoPoint>() }
    val pointIcons = remember { mutableMapOf<Int, BitmapDescriptor>() }
    val lastAppliedZoom = remember { floatArrayOf(Float.NaN) }
    val lastInteractive = remember { arrayOfNulls<Boolean>(1) }

    fun pointIcon(color: Int): BitmapDescriptor = pointIcons.getOrPut(color) {
        BitmapDescriptorFactory.fromBitmap(createPointBitmap(color))
    }

    fun positionRoundScreenAttribution(view: TextureMapView) {
        if (view.width <= 0 || view.height <= 0) return
        // This bundled SDK ignores LOGO_POSITION_BOTTOM_CENTER and setLogoCenter().
        // Use documented positive left/bottom margins instead. The full provider logo remains
        // visible inside the round display rather than at the square TextureMapView corner.
        val settings = view.map.uiSettings
        settings.setLogoPosition(AMapOptions.LOGO_POSITION_BOTTOM_LEFT)
        settings.setLogoLeftMargin((view.width * 0.27f).toInt())
        settings.setLogoBottomMargin((view.height * 0.17f).toInt())
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            MapsInitializer.updatePrivacyShow(viewContext, true, true)
            MapsInitializer.updatePrivacyAgree(viewContext, true)
            MapsInitializer.setApiKey(BuildConfig.AMAP_API_KEY)

            val touchGesture = MapTouchGesture(ViewConfiguration.get(viewContext).scaledTouchSlop.toFloat())
            val tapDetector = GestureDetector(viewContext, object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(event: MotionEvent) = true

                override fun onSingleTapConfirmed(event: MotionEvent): Boolean {
                    if (latestInteractive) latestOnTap()
                    return true
                }

                override fun onDoubleTap(event: MotionEvent): Boolean {
                    if (latestInteractive) latestOnPan()
                    return true
                }
            })
            object : TextureMapView(viewContext) {
                override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                    if (latestInteractive) {
                        tapDetector.onTouchEvent(event)
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                map.stopAnimation()
                                touchGesture.start(event.x, event.y)
                            }
                            MotionEvent.ACTION_POINTER_DOWN -> if (touchGesture.multiTouch()) latestOnPan()
                            MotionEvent.ACTION_MOVE -> if (touchGesture.move(event.x, event.y)) latestOnPan()
                            MotionEvent.ACTION_UP,
                            MotionEvent.ACTION_CANCEL,
                            -> touchGesture.finish()
                        }
                    }
                    return super.dispatchTouchEvent(event)
                }
            }.apply {
                onCreate(Bundle())
                android.util.Log.d("WearMapRender", "创建地图宿主")
                mapViewHolder[0] = this
                setBackgroundColor(Color.BLACK)
                addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                    // 保留 Wear OS 左侧系统返回手势；地图不再独占整屏边缘。
                    view.systemGestureExclusionRects = emptyList()
                    mapViewHolder[0]?.let(::positionRoundScreenAttribution)
                }
                aMap = map.apply {
                    // Standard vector tiles read more cleanly on a round watch than the forced night palette.
                    // Keep the same TextureMapView/SDK instance; don't reload tiles on every screen change.
                    mapType = AMap.MAP_TYPE_NORMAL
                    uiSettings.setZoomControlsEnabled(false)
                    uiSettings.setScaleControlsEnabled(false)
                    uiSettings.setCompassEnabled(false)
                    uiSettings.setMyLocationButtonEnabled(false)
                    // AMap attribution is mandatory. Place the complete logo in the center
                    // of the round screen's bottom safe area rather than clipping it on the left.
                    uiSettings.setLogoPosition(AMapOptions.LOGO_POSITION_BOTTOM_LEFT)
                    uiSettings.setScrollGesturesEnabled(interactive)
                    uiSettings.setZoomGesturesEnabled(interactive)
                    uiSettings.setRotateGesturesEnabled(false)
                    uiSettings.setTiltGesturesEnabled(false)
                    // SDK 异步加载完成后再次应用，避免默认控件覆盖圆屏操作区域。
                    setOnMapLoadedListener {
                        uiSettings.setZoomControlsEnabled(false)
                        uiSettings.setScaleControlsEnabled(false)
                        uiSettings.setCompassEnabled(false)
                        uiSettings.setMyLocationButtonEnabled(false)
                        mapViewHolder[0]?.let(::positionRoundScreenAttribution)
                    }
                    setOnCameraChangeListener(
                        object : AMap.OnCameraChangeListener {
                            override fun onCameraChange(position: CameraPosition) = Unit

                            override fun onCameraChangeFinish(position: CameraPosition) {
                                lastAppliedZoom[0] = position.zoom
                                latestZoomCallback(position.zoom)
                                val target = position.target ?: return
                                latestCenterCallback?.invoke(
                                    GeoPoint(target.latitude, target.longitude),
                                )
                            }
                        },
                    )
                }
            }
        },
        update = { view ->
            // MapView 一直 VISIBLE 并由前景不透明页面遮盖；不要来回销毁 Texture 表面。
            // 定位与倒计时会更新页面，但手势设置只在交互状态切换时提交给 SDK。
            if (lastInteractive[0] != interactive) {
                view.systemGestureExclusionRects = emptyList()
                view.isEnabled = interactive
                view.isClickable = interactive
                view.isFocusable = interactive
                view.descendantFocusability = if (interactive) {
                    ViewGroup.FOCUS_AFTER_DESCENDANTS
                } else {
                    ViewGroup.FOCUS_BLOCK_DESCENDANTS
                }
                view.map.uiSettings.setScrollGesturesEnabled(interactive)
                view.map.uiSettings.setZoomGesturesEnabled(interactive)
                view.map.uiSettings.setZoomControlsEnabled(false)
                lastInteractive[0] = interactive
            }
        },
    )

    DisposableEffect(aMap, lifecycleOwner, renderingEnabled) {
        fun syncLifecycle() {
            val view = mapViewHolder[0] ?: return
            val resumed = renderingEnabled && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (resumed != mapResumed[0]) {
                if (resumed) view.onResume() else {
                    aMap?.stopAnimation()
                    view.onPause()
                }
                mapResumed[0] = resumed
            }
        }
        val observer = LifecycleEventObserver { _, _ -> syncLifecycle() }
        lifecycleOwner.lifecycle.addObserver(observer)
        syncLifecycle()
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 不再通过 setDisableRender 冻结地图：高德 TextureMapView 重新启用后可能只显示部分缓存瓦片。
    // 非地图页面由不透明 Compose 页面遮盖，将地图降到低帧率；地图恢复时保持同一 GL 表面和缓存。
    // 息屏/后台的生命周期暂停仍会停止 GPU 渲染。
    LaunchedEffect(aMap, renderSuppressed) {
        val map = aMap ?: return@LaunchedEffect
        if (renderSuppressed) map.stopAnimation()
        // 非地图页降低 GL 背景负荷；地图交互提高目标帧率（实际帧率以真机 GPU 为准）。
        map.setRenderFps(if (renderSuppressed) 3 else 45)
    }

    LaunchedEffect(aMap, routeVisible, routePoints, routeProgress) {
        val map = aMap ?: return@LaunchedEffect
        if (!routeVisible || routePoints.size < 2) {
            routeOverlayHolders.forEach { it?.remove() }
            routeOverlayHolders.fill(null)
            appliedRoutePoints.fill(null)
            routeEndMarkerHolder[0]?.remove()
            routeEndMarkerHolder[0] = null
            return@LaunchedEffect
        }

        val previous = preparedRouteHolder[0]
        val (prepared, segments) = withContext(Dispatchers.Default) {
            val route = prepareRoute(routePoints, previous, GeoPoint::toLatLng)
            route to splitRoute(route, routeProgress, GeoPoint::toLatLng)
        }
        preparedRouteHolder[0] = prepared
        val points = prepared.positions
        updatePolyline(
            map = map,
            holder = routeOverlayHolders,
            appliedPoints = appliedRoutePoints,
            index = 0,
            points = points,
            color = Color.argb(250, 255, 255, 255),
            width = 18f,
            zIndex = 8f,
        )
        val endMarker = routeEndMarkerHolder[0]
        if (endMarker == null) {
            routeEndMarkerHolder[0] = map.addMarker(
                MarkerOptions()
                    .position(points.last())
                    .anchor(0.5f, 0.5f)
                    .zIndex(13f)
                    .icon(pointIcon(Color.rgb(37, 136, 255))),
            )
        } else if (endMarker.position != points.last()) {
            endMarker.position = points.last()
        }
        updatePolyline(
            map = map,
            holder = routeOverlayHolders,
            appliedPoints = appliedRoutePoints,
            index = 1,
            points = segments.completed,
            color = Color.rgb(130, 163, 189),
            width = 10f,
            zIndex = 9f,
        )
        updatePolyline(
            map = map,
            holder = routeOverlayHolders,
            appliedPoints = appliedRoutePoints,
            index = 2,
            points = segments.remaining,
            color = Color.rgb(27, 111, 227),
            width = 10f,
            zIndex = 10f,
        )
    }

    LaunchedEffect(aMap, trackVisible, trackPoints) {
        val map = aMap ?: return@LaunchedEffect
        if (!trackVisible) {
            trackOverlays.forEach { it.remove() }
            trackOverlays.clear()
            appliedTrackPoints.clear()
            trackStartMarkerHolder[0]?.remove()
            trackStartMarkerHolder[0] = null
            return@LaunchedEffect
        }
        val previous = preparedTrackHolder[0]
        val (prepared, drawable) = withContext(Dispatchers.Default) {
            val track = prepareTrack(trackPoints, previous, GeoPoint::toLatLng)
            track to track.segments.filter { it.size >= 2 }
        }
        preparedTrackHolder[0] = prepared
        while (trackOverlays.size > drawable.size) {
            trackOverlays.removeAt(trackOverlays.lastIndex).remove()
            appliedTrackPoints.removeAt(appliedTrackPoints.lastIndex)
        }
        drawable.forEachIndexed { index, positions ->
            if (index < trackOverlays.size) {
                if (appliedTrackPoints[index] !== positions) {
                    trackOverlays[index].points = positions
                    appliedTrackPoints[index] = positions
                }
            } else {
                trackOverlays += map.addPolyline(PolylineOptions().addAll(positions)
                    .color(Color.rgb(163, 239, 255)).width(8f).zIndex(11f))
                appliedTrackPoints += positions
            }
        }
        val start = prepared.segments.firstOrNull()?.firstOrNull()
        val startMarker = trackStartMarkerHolder[0]
        if (start == null) {
            startMarker?.remove()
            trackStartMarkerHolder[0] = null
        } else if (startMarker == null) {
            trackStartMarkerHolder[0] = map.addMarker(MarkerOptions().position(start).anchor(0.5f, 0.5f)
                .icon(pointIcon(Color.WHITE)))
        } else if (startMarker.position != start) {
            startMarker.position = start
        }
    }
    LaunchedEffect(aMap, markerPoints) {
        val map = aMap ?: return@LaunchedEffect
        while (userMarkerOverlays.size > markerPoints.size) {
            userMarkerOverlays.removeAt(userMarkerOverlays.lastIndex).remove()
            appliedMarkerPoints.removeAt(appliedMarkerPoints.lastIndex)
        }
        markerPoints.forEachIndexed { index, point ->
            if (index < userMarkerOverlays.size) {
                if (appliedMarkerPoints[index] != point) {
                    userMarkerOverlays[index].position = point.toLatLng()
                    appliedMarkerPoints[index] = point
                }
            } else {
                userMarkerOverlays += map.addMarker(
                MarkerOptions()
                    .position(point.toLatLng())
                    .anchor(0.5f, 0.5f)
                    .zIndex(14f)
                    .icon(pointIcon(Color.rgb(255, 176, 32))),
                )
                appliedMarkerPoints += point
            }
        }
    }

    LaunchedEffect(aMap, currentLocation, bearingDegrees, headingUp) {
        val map = aMap ?: return@LaunchedEffect
        if (!currentLocation.latitude.isFinite() || !currentLocation.longitude.isFinite()) return@LaunchedEffect
        val position = currentLocation.toLatLng()
        val marker = currentMarkerHolder[0]
        if (marker == null) {
            currentMarkerHolder[0] = map.addMarker(
                MarkerOptions()
                    .position(position)
                    .anchor(0.5f, 0.5f)
                    .setFlat(true)
                    .zIndex(20f)
                    .icon(BitmapDescriptorFactory.fromBitmap(createLocationBitmap())),
            )
        } else {
            marker.position = position
        }
        currentMarkerHolder[0]?.rotateAngle = if (headingUp) 0f else (360f - bearingDegrees) % 360f
    }

    LaunchedEffect(aMap, zoomLevel) {
        val map = aMap ?: return@LaunchedEffect
        val targetZoom = zoomLevel.coerceIn(3f, 20f)
        val previousZoom = lastAppliedZoom[0]
        lastAppliedZoom[0] = targetZoom
        if (previousZoom.isNaN() && fitPoints.isNotEmpty()) return@LaunchedEffect
        if (previousZoom.isNaN() || previousZoom != targetZoom) {
            map.animateCamera(CameraUpdateFactory.zoomTo(targetZoom), 140, null)
        }
    }

    LaunchedEffect(aMap, fitPoints, fitRequestId) {
        val map = aMap ?: return@LaunchedEffect
        if (fitPoints.isEmpty()) return@LaunchedEffect
        mapViewHolder[0]?.doOnLayout { view ->
            val points = fitPoints.filter { it.latitude.isFinite() && it.longitude.isFinite() }.distinctBy { it.latitude to it.longitude }
            if (points.isEmpty()) return@doOnLayout
            if (points.size == 1) {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(points.first().toLatLng(), zoomLevel), 260, null)
            } else {
                val bounds = LatLngBounds.Builder().apply {
                    points.forEach { include(it.toLatLng()) }
                }.build()
                val padding = (view.resources.displayMetrics.density * 42f).toInt()
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding), 300, null)
            }
        }
    }

    LaunchedEffect(aMap, currentLocation, followUser, bearingDegrees, headingUp, userAnchorYFraction, cameraRequestId, renderingEnabled) {
        val map = aMap ?: return@LaunchedEffect
        if (!renderingEnabled || !followUser || !currentLocation.latitude.isFinite() || !currentLocation.longitude.isFinite()) {
            map.stopAnimation()
            return@LaunchedEffect
        }
        mapViewHolder[0]?.doOnLayout { view ->
            map.setPointToCenter(
                view.width / 2,
                (view.height * userAnchorYFraction.coerceIn(0.42f, 0.68f)).toInt(),
            )
            val currentZoom = map.cameraPosition?.zoom?.coerceIn(3f, 20f) ?: zoomLevel
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(currentLocation.toLatLng())
                        .zoom(currentZoom)
                        .bearing(if (headingUp) bearingDegrees else 0f)
                        .tilt(0f)
                        .build(),
                ),
                180,
                null,
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            aMap?.setOnMapLoadedListener(null)
            aMap?.setOnMapTouchListener(null)
            aMap?.setOnCameraChangeListener(null)
            routeOverlayHolders.forEach { it?.remove() }
            trackOverlays.forEach { it.remove() }
            currentMarkerHolder[0]?.remove()
            routeEndMarkerHolder[0]?.remove()
            trackStartMarkerHolder[0]?.remove()
            userMarkerOverlays.forEach(Marker::remove)
            if (mapResumed[0]) mapViewHolder[0]?.onPause()
            mapViewHolder[0]?.onDestroy()
            mapResumed[0] = false
            pointIcons.clear()
            android.util.Log.d("WearMapRender", "销毁地图宿主")
            mapViewHolder[0] = null
        }
    }
}

fun isRealMapConfigured(): Boolean = !BuildConfig.EMULATOR_UI_MODE && BuildConfig.AMAP_API_KEY.isNotBlank()

private fun GeoPoint.toLatLng(): LatLng = LatLng(latitude, longitude)

private fun createLocationBitmap(): Bitmap {
    val size = 48
    return createBitmap(size, size).also { bitmap ->
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val direction = Path().apply {
            moveTo(size / 2f, 1f)
            lineTo(size * 0.66f, size * 0.34f)
            lineTo(size * 0.34f, size * 0.34f)
            close()
        }
        paint.color = Color.WHITE
        canvas.drawPath(direction, paint)
        paint.color = Color.argb(85, 40, 139, 244)
        canvas.drawCircle(size / 2f, size * 0.58f, 19f, paint)
        paint.color = Color.rgb(37, 136, 255)
        canvas.drawCircle(size / 2f, size * 0.58f, 12f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(size / 2f, size * 0.58f, 6f, paint)
    }
}

private fun createPointBitmap(color: Int): Bitmap {
    val size = 26
    return createBitmap(size, size).also { bitmap ->
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.argb(190, 0, 0, 0)
        canvas.drawCircle(size / 2f, size / 2f, 12f, paint)
        paint.color = color
        canvas.drawCircle(size / 2f, size / 2f, 8f, paint)
        paint.color = Color.BLACK
        canvas.drawCircle(size / 2f, size / 2f, 3f, paint)
    }
}

private fun updatePolyline(
    map: AMap,
    holder: Array<Polyline?>,
    appliedPoints: Array<List<LatLng>?>,
    index: Int,
    points: List<LatLng>,
    color: Int,
    width: Float,
    zIndex: Float,
) {
    if (points.size < 2) {
        holder[index]?.remove()
        holder[index] = null
        appliedPoints[index] = null
        return
    }
    val existing = holder[index]
    if (existing == null) {
        holder[index] = map.addPolyline(
            PolylineOptions()
                .addAll(points)
                .color(color)
                .width(width)
                .zIndex(zIndex),
        )
    } else if (appliedPoints[index] !== points) {
        existing.points = points
    }
    appliedPoints[index] = points
}
