package com.stillecho.wearmap.ui.components

import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.navi.AMapNaviView
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun WearMapSurface(
    naviView: AMapNaviView?,
    modifier: Modifier = Modifier,
    onDestinationSelected: ((latitude: Double, longitude: Double) -> Unit)? = null,
    destinationSelected: Boolean = true,
    destinationLatitude: Double? = null,
    destinationLongitude: Double? = null,
    currentLatitude: Double? = null,
    currentLongitude: Double? = null,
    onVerticalSwipe: ((direction: Int) -> Unit)? = null,
    onMapViewAvailable: (AMapNaviView?) -> Unit = {},
) {
    var destinationMarker by remember { mutableStateOf<Marker?>(null) }
    var currentLocationMarker by remember { mutableStateOf<Marker?>(null) }
    var centeredOnCurrentLocation by remember(naviView) { mutableStateOf(false) }
    val currentDestinationCallback by rememberUpdatedState(onDestinationSelected)
    val currentViewCallback by rememberUpdatedState(onMapViewAvailable)
    val currentVerticalSwipeCallback by rememberUpdatedState(onVerticalSwipe)

    if (naviView == null) {
        LaunchedEffect(Unit) { currentViewCallback(null) }
        EmulatorMapSurface(
            destinationSelected = destinationSelected && onDestinationSelected != null,
            onDestinationSelected = currentDestinationCallback,
            modifier = modifier,
        )
        return
    }

    val map = naviView.map
    AndroidView(
        factory = { context ->
            currentViewCallback(naviView)
            (naviView.parent as? ViewGroup)?.removeView(naviView)
            FrameLayout(context).apply {
                addView(
                    naviView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
                if (onVerticalSwipe != null) {
                    val density = resources.displayMetrics.density
                    val edgeWidth = (28f * density).roundToInt()
                    val swipeThreshold = maxOf(
                        ViewConfiguration.get(context).scaledTouchSlop * 3f,
                        32f * density,
                    )
                    fun edgeSwipeView(): View = View(context).apply {
                        var downY = 0f
                        setOnTouchListener { view, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    view.parent?.requestDisallowInterceptTouchEvent(true)
                                    downY = event.y
                                }

                                MotionEvent.ACTION_UP -> {
                                    val verticalDistance = event.y - downY
                                    if (abs(verticalDistance) >= swipeThreshold) {
                                        currentVerticalSwipeCallback?.invoke(
                                            if (verticalDistance < 0f) 1 else -1,
                                        )
                                    } else {
                                        view.performClick()
                                    }
                                    view.parent?.requestDisallowInterceptTouchEvent(false)
                                }

                                MotionEvent.ACTION_CANCEL -> {
                                    view.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }
                            true
                        }
                    }
                    addView(
                        edgeSwipeView(),
                        FrameLayout.LayoutParams(
                            edgeWidth,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            Gravity.START,
                        ),
                    )
                    addView(
                        edgeSwipeView(),
                        FrameLayout.LayoutParams(
                            edgeWidth,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            Gravity.END,
                        ),
                    )
                }
            }
        },
        modifier = modifier,
    )

    LaunchedEffect(destinationSelected, destinationLatitude, destinationLongitude, map) {
        destinationMarker?.remove()
        destinationMarker = if (
            destinationSelected &&
            destinationLatitude != null && destinationLatitude in -90.0..90.0 &&
            destinationLongitude != null && destinationLongitude in -180.0..180.0
        ) {
            map?.addMarker(
                MarkerOptions()
                    .position(LatLng(destinationLatitude, destinationLongitude))
                    .title("终点"),
            )
        } else {
            null
        }
    }

    LaunchedEffect(currentLatitude, currentLongitude, map) {
        if (
            currentLatitude == null || currentLatitude !in -90.0..90.0 ||
            currentLongitude == null || currentLongitude !in -180.0..180.0
        ) {
            return@LaunchedEffect
        }
        val position = LatLng(currentLatitude, currentLongitude)
        val marker = currentLocationMarker
        if (marker == null) {
            currentLocationMarker = map?.addMarker(
                MarkerOptions()
                    .position(position)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
                    .title("当前位置"),
            )
        } else {
            marker.position = position
        }
        if (!centeredOnCurrentLocation) {
            map?.moveCamera(CameraUpdateFactory.newLatLngZoom(position, 17f))
            centeredOnCurrentLocation = true
        }
    }

    DisposableEffect(naviView) {
        map?.uiSettings?.setZoomControlsEnabled(false)
        map?.uiSettings?.setScrollGesturesEnabled(true)
        map?.uiSettings?.setZoomGesturesEnabled(true)
        val listener = AMap.OnMapLongClickListener { coordinate ->
            val callback = currentDestinationCallback ?: return@OnMapLongClickListener
            callback(coordinate.latitude, coordinate.longitude)
        }
        map?.setOnMapLongClickListener(listener)

        onDispose {
            map?.setOnMapLongClickListener(null)
            destinationMarker?.remove()
            destinationMarker = null
            currentLocationMarker?.remove()
            currentLocationMarker = null
            currentViewCallback(null)
        }
    }
}

@Composable
private fun EmulatorMapSurface(
    destinationSelected: Boolean,
    onDestinationSelected: ((latitude: Double, longitude: Double) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(Color(0xFF152019))
            .then(
                if (onDestinationSelected == null) {
                    Modifier
                } else {
                    Modifier.pointerInput(onDestinationSelected) {
                        detectTapGestures(
                            onLongPress = {
                                onDestinationSelected.invoke(39.9042, 116.4074)
                            },
                        )
                    }
                },
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val roadColor = Color(0xFF5D6C63)
            val roadEdge = Color(0xFF26352D)
            val roads = listOf(
                Offset(size.width * 0.05f, size.height * 0.72f) to Offset(size.width * 0.95f, size.height * 0.58f),
                Offset(size.width * 0.36f, size.height * 0.04f) to Offset(size.width * 0.42f, size.height * 0.96f),
                Offset(size.width * 0.04f, size.height * 0.30f) to Offset(size.width * 0.78f, size.height * 0.08f),
                Offset(size.width * 0.66f, size.height * 0.95f) to Offset(size.width * 0.93f, size.height * 0.18f),
            )
            roads.forEach { (start, end) ->
                drawLine(roadEdge, start, end, strokeWidth = 18f, cap = StrokeCap.Round)
                drawLine(roadColor, start, end, strokeWidth = 8f, cap = StrokeCap.Round)
            }
            if (destinationSelected) {
                val destination = Offset(size.width * 0.72f, size.height * 0.31f)
                drawLine(
                    color = Color(0xFF0A0C0B),
                    start = center,
                    end = destination,
                    strokeWidth = 11f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color(0xFF1ED760),
                    start = center,
                    end = destination,
                    strokeWidth = 6f,
                    cap = StrokeCap.Round,
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(0xFF0A0C0B)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1ED760)),
            )
        }

        if (destinationSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = 42.dp, y = (-36).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1ED760)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0C0B)),
                )
            }
        }
    }
}
