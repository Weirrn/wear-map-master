package com.stillecho.wearmap.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.input.rotary.RotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.GpsState
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.ui.theme.WearMapColors
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun RoundScreen(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WearMapColors.Background)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * 将表冠的高频像素事件合并成较少的地图缩放步进，减少 StateFlow 与地图相机更新压力。
 */
@Composable
fun rememberMapRotaryHandler(
    onZoom: (Float) -> Unit,
): (RotaryScrollEvent) -> Boolean {
    val latestOnZoom = rememberUpdatedState(onZoom)
    val latestInteraction = rememberUpdatedState(com.stillecho.wearmap.ui.map.LocalMapInteraction.current)
    val accumulatedPixels = remember { floatArrayOf(0f) }
    return remember {
        { event ->
            if (event.verticalScrollPixels != 0f) latestInteraction.value()
            accumulatedPixels[0] -= event.verticalScrollPixels
            val steps = (accumulatedPixels[0] / MAP_ROTARY_PIXELS_PER_STEP).toInt()
            if (steps != 0) {
                latestOnZoom.value(steps * MAP_ROTARY_ZOOM_STEP)
                accumulatedPixels[0] -= steps * MAP_ROTARY_PIXELS_PER_STEP
            }
            true
        }
    }
}

@Composable
fun RotaryScalingColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(top = 62.dp, bottom = 74.dp),
    active: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val screenActive = androidx.wear.compose.foundation.LocalScreenIsActive.current
    LaunchedEffect(screenActive, active) { if (screenActive && active) focusRequester.requestFocus() }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .onRotaryScrollEvent { event ->
                if (!active) return@onRotaryScrollEvent false
                // 高速表冠事件不再每个产生一个协程，在同一帧同步更新列表位置。
                state.dispatchRawDelta(event.verticalScrollPixels)
                true
            }
            .focusRequester(focusRequester)
            .focusable(enabled = active),
        userScrollEnabled = active,
        state = state,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
fun ScaledListItem(
    index: Int,
    state: LazyListState,
    content: @Composable () -> Unit,
) {
    val scale by remember(state, index) {
        derivedStateOf {
            val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                ?: return@derivedStateOf 0.88f
            val viewportCenter = (state.layoutInfo.viewportStartOffset + state.layoutInfo.viewportEndOffset) / 2f
            val itemCenter = info.offset + info.size / 2f
            val distance = abs(viewportCenter - itemCenter)
            (1f - (distance / 420f).coerceIn(0f, 0.13f))
        }
    }
    Box(modifier = Modifier.scale(scale)) { content() }
}

@Composable
fun WearCard(
    title: String,
    subtitle: String? = null,
    symbol: String? = null,
    accent: Color = WearMapColors.Brand,
    danger: Boolean = false,
    onClick: () -> Unit,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (subtitle == null) 48.dp else 58.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(if (danger) WearMapColors.Danger.copy(alpha = 0.16f) else WearMapColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (symbol != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(symbol, color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.size(9.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (danger) WearMapColors.Danger else WearMapColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = WearMapColors.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Text(trailing, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun PrimaryPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (!enabled) WearMapColors.SurfaceRaised else if (danger) WearMapColors.Danger else WearMapColors.Brand)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (!enabled) WearMapColors.TextMuted else if (danger) Color.White else Color.Black,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SecondaryPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = WearMapColors.TextPrimary,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(WearMapColors.SurfaceRaised)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun PageHeading(
    title: String,
    subtitle: String? = null,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = title,
            color = WearMapColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = WearMapColors.TextSecondary,
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun GpsBadge(state: GpsState, accuracyMeters: Float) {
    val color = gpsColor(state)
    val label = when (state) {
        GpsState.Searching -> "GPS 搜索中"
        GpsState.Good -> "GPS 良好"
        GpsState.Moderate -> "GPS 一般"
        GpsState.Weak -> "GPS 较弱"
        GpsState.Lost -> "GPS 丢失"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.size(5.dp))
        Text(if (accuracyMeters.isFinite()) "$label · ±${accuracyMeters.roundToInt()} m" else label, color = color, fontSize = 8.sp)
    }
}

@Composable
fun TurnArrow(
    maneuver: Maneuver,
    modifier: Modifier = Modifier,
    color: Color = WearMapColors.Brand,
) {
    Canvas(modifier = modifier.size(72.dp)) {
        val stroke = size.minDimension * 0.12f
        when (maneuver) {
            Maneuver.Straight -> {
                drawLine(color, Offset(center.x, size.height * 0.78f), Offset(center.x, size.height * 0.18f), stroke, StrokeCap.Round)
                drawLine(color, Offset(center.x, size.height * 0.18f), Offset(size.width * 0.34f, size.height * 0.36f), stroke, StrokeCap.Round)
                drawLine(color, Offset(center.x, size.height * 0.18f), Offset(size.width * 0.66f, size.height * 0.36f), stroke, StrokeCap.Round)
            }
            Maneuver.TurnRight -> {
                val path = Path().apply {
                    moveTo(size.width * 0.32f, size.height * 0.78f)
                    lineTo(size.width * 0.32f, size.height * 0.42f)
                    quadraticTo(size.width * 0.32f, size.height * 0.24f, size.width * 0.55f, size.height * 0.24f)
                    lineTo(size.width * 0.78f, size.height * 0.24f)
                }
                drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
                drawLine(color, Offset(size.width * 0.78f, size.height * 0.24f), Offset(size.width * 0.62f, size.height * 0.10f), stroke, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.78f, size.height * 0.24f), Offset(size.width * 0.62f, size.height * 0.39f), stroke, StrokeCap.Round)
            }
            Maneuver.TurnLeft -> {
                val path = Path().apply {
                    moveTo(size.width * 0.68f, size.height * 0.78f)
                    lineTo(size.width * 0.68f, size.height * 0.42f)
                    quadraticTo(size.width * 0.68f, size.height * 0.24f, size.width * 0.45f, size.height * 0.24f)
                    lineTo(size.width * 0.22f, size.height * 0.24f)
                }
                drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
                drawLine(color, Offset(size.width * 0.22f, size.height * 0.24f), Offset(size.width * 0.38f, size.height * 0.10f), stroke, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.22f, size.height * 0.24f), Offset(size.width * 0.38f, size.height * 0.39f), stroke, StrokeCap.Round)
            }
            Maneuver.Arrive -> {
                drawCircle(color, radius = size.minDimension * 0.24f)
                drawCircle(Color.Black, radius = size.minDimension * 0.10f)
            }
            Maneuver.OffRoute -> {
                drawLine(color, Offset(size.width * 0.25f, size.height * 0.25f), Offset(size.width * 0.75f, size.height * 0.75f), stroke, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.75f, size.height * 0.25f), Offset(size.width * 0.25f, size.height * 0.75f), stroke, StrokeCap.Round)
            }
        }
    }
}

@Composable
fun SimulatedMap(
    routeVisible: Boolean,
    trackVisible: Boolean,
    zoomLevel: Float,
    modifier: Modifier = Modifier,
    onPan: () -> Unit,
    interactive: Boolean = true,
    currentLocation: GeoPoint = GeoPoint(Double.NaN, Double.NaN),
    routePoints: List<GeoPoint> = emptyList(),
    trackPoints: List<GeoPoint> = emptyList(),
    markerPoints: List<GeoPoint> = emptyList(),
    routeProgress: Float = 0f,
    fitPoints: List<GeoPoint> = emptyList(),
    fitRequestId: Int = 0,
    followUser: Boolean = true,
    bearingDegrees: Float = 0f,
    headingUp: Boolean = true,
    userAnchorYFraction: Float = 0.5f,
    onCameraCenterChanged: ((GeoPoint) -> Unit)? = null,
) {
    if (com.stillecho.wearmap.ui.map.LocalJourneyMapHosted.current) return
    if (!LocalInspectionMode.current && (!isRealMapConfigured() ||
            (!currentLocation.latitude.isFinite() && fitPoints.none { it.latitude.isFinite() }))) {
        Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            Text(if (isRealMapConfigured()) "等待真实定位\n请开启定位并移至信号良好处" else "地图服务未配置",
                color = WearMapColors.TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
        return
    }
    if (!LocalInspectionMode.current && isRealMapConfigured()) {
        RealWearMap(
            routeVisible = routeVisible,
            trackVisible = trackVisible,
            zoomLevel = zoomLevel,
            currentLocation = currentLocation,
            routePoints = routePoints,
            trackPoints = trackPoints,
            markerPoints = markerPoints,
            routeProgress = routeProgress,
            fitPoints = fitPoints,
            fitRequestId = fitRequestId,
            followUser = followUser,
            bearingDegrees = bearingDegrees,
            headingUp = headingUp,
            userAnchorYFraction = userAnchorYFraction,
            modifier = modifier,
            onPan = onPan,
            onCameraCenterChanged = onCameraCenterChanged,
            interactive = interactive,
        )
        return
    }

    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val panOffsetHolder = remember { arrayOf(Offset.Zero) }
    val latestFallbackOnPan = rememberUpdatedState(onPan)
    val latestFallbackCenterCallback = rememberUpdatedState(onCameraCenterChanged)
    val latestFallbackLocation = rememberUpdatedState(currentLocation)
    LaunchedEffect(followUser, fitRequestId) {
        if (followUser || fitPoints.isNotEmpty()) {
            panOffset = Offset.Zero
            panOffsetHolder[0] = Offset.Zero
        }
    }

    Box(
        modifier = modifier
            .background(Color(0xFF090B0A))
            .then(
                if (interactive) {
                    Modifier.pointerInput(zoomLevel) {
                        detectDragGestures(
                            onDragStart = { latestFallbackOnPan.value() },
                            onDragEnd = {
                                val zoomScale = 2.0.pow((zoomLevel - 16f).toDouble())
                                val offset = panOffsetHolder[0]
                                val location = latestFallbackLocation.value
                                latestFallbackCenterCallback.value?.invoke(
                                    GeoPoint(
                                        latitude = location.latitude + (-offset.y * 0.00001 / zoomScale),
                                        longitude = location.longitude + (-offset.x * 0.00001 / zoomScale),
                                        altitudeMeters = location.altitudeMeters,
                                    ),
                                )
                            },
                        ) { change, dragAmount ->
                            val updated = panOffsetHolder[0] + dragAmount
                            panOffsetHolder[0] = updated
                            panOffset = updated
                            change.consume()
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        val simulatedScale = 0.9f + ((zoomLevel - 12f) / 8f).coerceIn(0f, 1f) * 0.28f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = panOffset.x
                    translationY = panOffset.y
                    scaleX = simulatedScale
                    scaleY = simulatedScale
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val zoom = ((zoomLevel - 12f) / 8f).coerceIn(0f, 1f)
                val roadWidth = 5f + zoom * 4f
                val roads = listOf(
                    Offset(size.width * 0.02f, size.height * 0.66f) to Offset(size.width * 0.98f, size.height * 0.52f),
                    Offset(size.width * 0.29f, size.height * 0.02f) to Offset(size.width * 0.43f, size.height * 0.98f),
                    Offset(size.width * 0.02f, size.height * 0.31f) to Offset(size.width * 0.82f, size.height * 0.08f),
                    Offset(size.width * 0.70f, size.height * 0.96f) to Offset(size.width * 0.94f, size.height * 0.14f),
                )
                roads.forEach { (start, end) ->
                    drawLine(WearMapColors.RoadEdge, start, end, roadWidth + 8f, StrokeCap.Round)
                    drawLine(WearMapColors.Road, start, end, roadWidth, StrokeCap.Round)
                }
                if (routeVisible) {
                    val route = Path().apply {
                        moveTo(size.width * 0.28f, size.height * 0.79f)
                        cubicTo(size.width * 0.37f, size.height * 0.62f, size.width * 0.39f, size.height * 0.47f, size.width * 0.55f, size.height * 0.43f)
                        cubicTo(size.width * 0.68f, size.height * 0.40f, size.width * 0.66f, size.height * 0.23f, size.width * 0.78f, size.height * 0.18f)
                    }
                    drawPath(route, Color.Black, style = Stroke(13f, cap = StrokeCap.Round))
                    drawPath(route, WearMapColors.Brand, style = Stroke(7f, cap = StrokeCap.Round))
                }
                if (trackVisible) {
                    val track = Path().apply {
                        moveTo(size.width * 0.24f, size.height * 0.75f)
                        cubicTo(size.width * 0.32f, size.height * 0.63f, size.width * 0.41f, size.height * 0.60f, size.width * 0.49f, size.height * 0.50f)
                        cubicTo(size.width * 0.55f, size.height * 0.42f, size.width * 0.61f, size.height * 0.36f, size.width * 0.67f, size.height * 0.27f)
                    }
                    drawPath(track, WearMapColors.BrandDim, style = Stroke(6f, cap = StrokeCap.Round))
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = ((userAnchorYFraction - 0.5f) * 180f).dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(WearMapColors.Brand),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(Color.White))
            }
        }
    }
}

@Composable
fun EdgeBackGesture(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dragDistance = remember { floatArrayOf(0f) }
    var returnArmed by remember { mutableStateOf(false) }

    fun requestBack() {
        if (returnArmed) {
            returnArmed = false
            onBack()
        } else {
            returnArmed = true
        }
    }

    BackHandler(onBack = ::requestBack)

    LaunchedEffect(returnArmed) {
        if (!returnArmed) return@LaunchedEffect
        delay(2_200)
        returnArmed = false
    }

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(28.dp)
                .pointerInput(onBack, returnArmed) {
                    val triggerDistance = 42.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragStart = { dragDistance[0] = 0f },
                        onDragCancel = { dragDistance[0] = 0f },
                        onDragEnd = {
                            if (dragDistance[0] >= triggerDistance) {
                                requestBack()
                            }
                            dragDistance[0] = 0f
                        },
                    ) { change, amount ->
                        if (amount > 0f) dragDistance[0] += amount
                        change.consume()
                    }
                },
        )

        AnimatedVisibility(
            visible = returnArmed,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(110)),
            exit = fadeOut(tween(120)),
        ) {
            Text(
                text = "再次右滑返回",
                modifier = Modifier
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xED111412))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                color = Color.White,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

fun formatDistance(meters: Double): String =
    if (meters >= 1_000) String.format(Locale.US, "%.2f km", meters / 1_000.0) else "${meters.roundToInt()} m"

fun formatDuration(seconds: Long): String {
    val hours = seconds / 3_600
    val minutes = (seconds % 3_600) / 60
    val remainingSeconds = seconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, remainingSeconds)
    } else {
        "%02d:%02d".format(minutes, remainingSeconds)
    }
}

fun formatPace(speedKmh: Double): String {
    if (speedKmh <= 0.0) return "--:-- /km"
    val totalSeconds = (3_600.0 / speedKmh).roundToInt()
    return "%d:%02d /km".format(Locale.US, totalSeconds / 60, totalSeconds % 60)
}

fun formatDateTime(dateTime: LocalDateTime): String = dateTime.format(DateTimeFormatter.ofPattern("MM月dd日 HH:mm"))

fun gpsColor(state: GpsState): Color = when (state) {
    GpsState.Good -> WearMapColors.Brand
    GpsState.Moderate -> WearMapColors.TextSecondary
    GpsState.Weak, GpsState.Searching -> WearMapColors.Warning
    GpsState.Lost -> WearMapColors.Danger
}

private const val MAP_ROTARY_PIXELS_PER_STEP = 18f
private const val MAP_ROTARY_ZOOM_STEP = 0.35f
