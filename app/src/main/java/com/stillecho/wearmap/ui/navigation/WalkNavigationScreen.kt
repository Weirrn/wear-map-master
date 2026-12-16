package com.stillecho.wearmap.ui.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.navi.AMapNaviView
import com.stillecho.wearmap.navigation.CompatibilityUiState
import com.stillecho.wearmap.navigation.GpsState
import com.stillecho.wearmap.navigation.LiveNavigationState
import com.stillecho.wearmap.navigation.RouteState
import com.stillecho.wearmap.navigation.SdkState
import com.stillecho.wearmap.navigation.TrackingState
import com.stillecho.wearmap.ui.components.WearMapSurface
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

private val AccentGreen = Color(0xFF1ED760)
private val PageBlack = Color(0xFF050606)
private val CardBlack = Color(0xF20B0C0D)
private val MutedText = Color(0xFFB7BAB8)
private const val HorizontalPageCount = 2
private const val VerticalFunctionCount = 3

@Composable
fun WalkNavigationScreen(
    state: CompatibilityUiState,
    naviView: AMapNaviView?,
    onDestinationSelected: ((Double, Double) -> Unit)?,
    onPlanRoute: () -> Unit,
    onStartNavigation: () -> Unit,
    onStopNavigation: () -> Unit,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
    onMapVisibilityChanged: (Boolean) -> Unit,
) {
    var mapView by remember { mutableStateOf<AMapNaviView?>(null) }
    val currentState by rememberUpdatedState(state)
    val activeNavigation = state.liveNavigationState.isActive()
    val verticalPagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { VerticalFunctionCount },
    )
    val navigationPagerState = rememberPagerState(pageCount = { HorizontalPageCount })
    val trackingPagerState = rememberPagerState(pageCount = { HorizontalPageCount })
    val gestureScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val currentFunctionPage = verticalPagerState.currentPage
    val mapVisible = currentFunctionPage == 0
    val nativeMapVisible = mapVisible && naviView != null
    val switchFunctionPage: (Int) -> Unit = { direction ->
        val currentPage = verticalPagerState.settledPage
        val targetPage = (currentPage + direction).coerceIn(0, VerticalFunctionCount - 1)
        if (targetPage != currentPage) {
            gestureScope.launch {
                verticalPagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = tween(
                        durationMillis = 320,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(mapView, state.routeState, state.liveNavigationState) {
        if (state.routeState == RouteState.Success &&
            state.liveNavigationState == LiveNavigationState.RouteReady
        ) {
            mapView?.displayOverview()
        }
    }

    LaunchedEffect(mapVisible) {
        onMapVisibilityChanged(mapVisible)
    }

    DisposableEffect(Unit) {
        onDispose {
            onMapVisibilityChanged(false)
            if (currentState.gpsState != GpsState.Idle || currentState.liveNavigationState.isActive()) {
                onStopNavigation()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBlack)
            .focusRequester(focusRequester)
            .onRotaryScrollEvent { event ->
                val map = naviView?.map ?: mapView?.map
                val zoomDelta = (-event.verticalScrollPixels / 96f).coerceIn(-0.6f, 0.6f)
                if (map != null && abs(zoomDelta) >= 0.05f) {
                    map.moveCamera(CameraUpdateFactory.zoomBy(zoomDelta))
                }
                true
            }
            .focusable(),
    ) {
        VerticalPager(
            state = verticalPagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = false,
        ) { page ->
            when (page) {
                0 -> MapFunctionPage(
                    state = state,
                    naviView = naviView,
                    onMapViewAvailable = { mapView = it },
                    onDestinationSelected = if (activeNavigation) null else onDestinationSelected,
                    onVerticalSwipe = switchFunctionPage,
                )
                1 -> NavigationFunctionPage(
                    state = state,
                    pagerState = navigationPagerState,
                    onPlanRoute = onPlanRoute,
                    onStartNavigation = onStartNavigation,
                    onStopNavigation = onStopNavigation,
                )
                else -> TrackingFunctionPage(
                    state = state,
                    pagerState = trackingPagerState,
                    onStartTracking = onStartTracking,
                    onStopTracking = onStopTracking,
                )
            }
        }

        VerticalPageIndicator(
            currentPage = currentFunctionPage,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 5.dp),
        )
        if (!nativeMapVisible) {
            EdgeSwipeZone(
                onSwipe = switchFunctionPage,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            EdgeSwipeZone(
                onSwipe = switchFunctionPage,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun MapFunctionPage(
    state: CompatibilityUiState,
    naviView: AMapNaviView?,
    onMapViewAvailable: (AMapNaviView?) -> Unit,
    onDestinationSelected: ((Double, Double) -> Unit)?,
    onVerticalSwipe: (Int) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        WearMapSurface(
            naviView = naviView,
            onMapViewAvailable = onMapViewAvailable,
            onDestinationSelected = onDestinationSelected,
            destinationSelected = state.destinationSelected,
            destinationLatitude = state.destinationLatitude,
            destinationLongitude = state.destinationLongitude,
            currentLatitude = state.currentLatitude,
            currentLongitude = state.currentLongitude,
            onVerticalSwipe = onVerticalSwipe,
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            text = mapPrompt(state),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CardBlack)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            color = Color.White,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NavigationFunctionPage(
    state: CompatibilityUiState,
    pagerState: PagerState,
    onPlanRoute: () -> Unit,
    onStartNavigation: () -> Unit,
    onStopNavigation: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            if (page == 0) {
                NavigationActionPage(
                    state = state,
                    onPlanRoute = onPlanRoute,
                    onStartNavigation = onStartNavigation,
                    onStopNavigation = onStopNavigation,
                )
            } else {
                NavigationInformationPage(state = state)
            }
        }
        HorizontalPageIndicator(
            currentPage = pagerState.currentPage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 7.dp),
        )
    }
}

@Composable
private fun NavigationActionPage(
    state: CompatibilityUiState,
    onPlanRoute: () -> Unit,
    onStartNavigation: () -> Unit,
    onStopNavigation: () -> Unit,
) {
    val action = primaryAction(state, onPlanRoute, onStartNavigation, onStopNavigation)
    FunctionBackground {
        FunctionIcon(
            symbol = navigationSymbol(state),
            active = state.liveNavigationState.isGuiding(),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = navigationHeadline(state),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = navigationSupportingText(state),
            color = MutedText,
            fontSize = 8.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        ActionPill(action = action)
    }
}

@Composable
private fun NavigationInformationPage(
    state: CompatibilityUiState,
) {
    FunctionBackground {
        Text(
            text = "路线信息",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Spacer(Modifier.height(8.dp))
        if (state.destinationSelected) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MetricCard(
                    value = formatDistance(state.displayDistance()),
                    label = "距离",
                )
                MetricCard(
                    value = formatMinutes(state.displayTime()),
                    label = "预计",
                )
            }
            Spacer(Modifier.height(6.dp))
            InformationPill(
                title = state.nextRoadName ?: "步行路线",
                supporting = navigationSupportingText(state),
            )
        } else {
            InformationPill(
                title = "暂无路线",
                supporting = "上下滑到地图页长按选择终点",
            )
        }
    }
}

@Composable
private fun TrackingFunctionPage(
    state: CompatibilityUiState,
    pagerState: PagerState,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            if (page == 0) {
                TrackingCurrentPage(
                    state = state,
                    onStartTracking = onStartTracking,
                    onStopTracking = onStopTracking,
                )
            } else {
                TrackingHistoryPage(state = state)
            }
        }
        HorizontalPageIndicator(
            currentPage = pagerState.currentPage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 7.dp),
        )
    }
}

@Composable
private fun TrackingCurrentPage(
    state: CompatibilityUiState,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
) {
    val recording = state.trackingState == TrackingState.Recording
    FunctionBackground {
        FunctionIcon(symbol = "●", active = recording)
        Spacer(Modifier.height(5.dp))
        Text(
            text = formatTrackingTime(state.trackingElapsedSeconds),
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(
            text = formatDistance(state.trackingDistanceMeters),
            color = MutedText,
            fontSize = 9.sp,
            maxLines = 1,
        )
        Spacer(Modifier.height(8.dp))
        ActionPill(
            action = PrimaryAction(
                label = if (recording) "停止记录" else "开始记录",
                enabled = state.locationPermissionGranted && state.sdkState == SdkState.Ready,
                onClick = if (recording) onStopTracking else onStartTracking,
            ),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = if (recording) "已记录 ${state.trackingPointCount} 个定位点" else "开始后持续记录步行轨迹",
            color = MutedText,
            fontSize = 8.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun TrackingHistoryPage(state: CompatibilityUiState) {
    FunctionBackground {
        FunctionIcon(symbol = "≡", active = false)
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (state.lastTrackElapsedSeconds > 0) "最近一次轨迹" else "暂无历史轨迹",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Spacer(Modifier.height(5.dp))
        InformationPill(
            title = if (state.lastTrackElapsedSeconds > 0) {
                formatDistance(state.lastTrackDistanceMeters)
            } else {
                "历史记录"
            },
            supporting = if (state.lastTrackElapsedSeconds > 0) {
                "用时 ${formatTrackingTime(state.lastTrackElapsedSeconds)}"
            } else {
                "完成首次记录后在这里查看"
            },
        )
    }
}

@Composable
private fun EdgeSwipeZone(
    onSwipe: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(28.dp)
            .pointerInput(onSwipe) {
                val threshold = 32.dp.toPx()
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                    },
                    onDragEnd = {
                        if (abs(totalDrag) >= threshold) {
                            onSwipe(if (totalDrag < 0f) 1 else -1)
                        }
                        totalDrag = 0f
                    },
                    onDragCancel = { totalDrag = 0f },
                )
            },
    )
}

@Composable
private fun FunctionBackground(content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF142019), PageBlack),
                    radius = 360f,
                ),
            )
            .padding(horizontal = 30.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

@Composable
private fun FunctionIcon(
    symbol: String,
    active: Boolean = true,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (active) AccentGreen else Color(0xFF242625)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            color = if (active) Color.Black else AccentGreen,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ActionPill(action: PrimaryAction) {
    Box(
        modifier = Modifier
            .width(124.dp)
            .height(34.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (action.enabled) AccentGreen else Color(0xFF242625))
            .clickable(enabled = action.enabled, onClick = action.onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = action.label,
            color = if (action.enabled) Color.Black else Color(0xFFD0D2D0),
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InformationPill(
    title: String,
    supporting: String,
) {
    Column(
        modifier = Modifier
            .width(128.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(CardBlack)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = supporting,
            color = MutedText,
            fontSize = 7.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MetricCard(
    value: String,
    label: String,
) {
    Column(
        modifier = Modifier
            .width(58.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardBlack),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = value,
            color = AccentGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(
            text = label,
            color = MutedText,
            fontSize = 7.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun VerticalPageIndicator(
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        repeat(VerticalFunctionCount) { index ->
            Box(
                modifier = Modifier
                    .size(if (index == currentPage) 4.dp else 3.dp)
                    .clip(CircleShape)
                    .background(if (index == currentPage) AccentGreen else Color(0xFF616461)),
            )
        }
    }
}

@Composable
private fun HorizontalPageIndicator(
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(HorizontalPageCount) { index ->
            Box(
                modifier = Modifier
                    .size(if (index == currentPage) 4.dp else 3.dp)
                    .clip(CircleShape)
                    .background(if (index == currentPage) Color.White else Color(0xFF616461)),
            )
        }
    }
}

private data class PrimaryAction(
    val label: String,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

private fun primaryAction(
    state: CompatibilityUiState,
    onPlanRoute: () -> Unit,
    onStartNavigation: () -> Unit,
    onStopNavigation: () -> Unit,
): PrimaryAction = when {
    state.liveNavigationState.isGuiding() -> PrimaryAction("结束导航", true, onStopNavigation)
    !state.destinationSelected -> PrimaryAction("先在地图选择终点", false, {})
    state.liveNavigationState == LiveNavigationState.RouteReady -> {
        PrimaryAction("开始步行导航", true, onStartNavigation)
    }
    state.liveNavigationState.isPreparing() -> PrimaryAction("正在准备路线", false, {})
    else -> PrimaryAction(
        if (state.routeState == RouteState.Failure) "重新规划" else "规划步行路线",
        true,
        onPlanRoute,
    )
}

private fun mapPrompt(state: CompatibilityUiState): String = when {
    state.sdkState != SdkState.Ready -> "地图准备中"
    state.currentLatitude == null || state.currentLongitude == null -> "正在定位当前位置"
    state.liveNavigationState.isGuiding() -> {
        state.nextRoadName ?: "导航进行中"
    }
    state.liveNavigationState == LiveNavigationState.RouteReady -> "路线已准备好"
    state.destinationSelected -> "终点已选 · 边缘上滑规划"
    else -> "长按地图选择终点"
}

private fun navigationSymbol(state: CompatibilityUiState): String = when (state.liveNavigationState) {
    LiveNavigationState.Running, LiveNavigationState.Recalculating -> "➜"
    LiveNavigationState.RouteReady, LiveNavigationState.Arrived -> "✓"
    else -> "⌖"
}

private fun navigationHeadline(state: CompatibilityUiState): String = when (state.liveNavigationState) {
    LiveNavigationState.WaitingForGps -> "正在定位"
    LiveNavigationState.Planning -> "正在规划路线"
    LiveNavigationState.RouteReady -> "路线已准备好"
    LiveNavigationState.Starting -> "正在启动导航"
    LiveNavigationState.Running -> state.nextRoadName ?: "沿路线前进"
    LiveNavigationState.Recalculating -> "正在重新规划"
    LiveNavigationState.Arrived -> "已到达目的地"
    LiveNavigationState.Failed -> "导航暂不可用"
    LiveNavigationState.Stopped -> if (state.destinationSelected) "终点已保留" else "步行导航"
    LiveNavigationState.Idle -> if (state.destinationSelected) "终点已选择" else "步行导航"
}

private fun navigationSupportingText(state: CompatibilityUiState): String = when {
    !state.errorSummary.isNullOrBlank() -> state.errorSummary
    state.liveNavigationState.isGuiding() -> {
        "剩余 ${formatDistance(state.displayDistance())} · ${formatMinutes(state.displayTime())}"
    }
    state.liveNavigationState == LiveNavigationState.RouteReady -> {
        "${formatDistance(state.displayDistance())} · ${formatMinutes(state.displayTime())}"
    }
    state.destinationSelected -> "点击下方按钮规划路线"
    else -> "上下滑到地图页长按选择终点"
}

private fun CompatibilityUiState.displayDistance(): Int =
    remainingDistanceMeters ?: plannedDistanceMeters ?: 0

private fun CompatibilityUiState.displayTime(): Int =
    remainingTimeSeconds ?: plannedTimeSeconds ?: 0

private fun formatDistance(meters: Int): String =
    if (meters >= 1_000) {
        String.format(Locale.getDefault(), "%.1f公里", meters / 1_000f)
    } else {
        "${meters}米"
    }

private fun formatMinutes(seconds: Int): String =
    if (seconds <= 0) "--" else "${(seconds.coerceAtLeast(60) + 59) / 60}分钟"

private fun formatTrackingTime(seconds: Int): String =
    String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60)

private fun LiveNavigationState.isPreparing(): Boolean = when (this) {
    LiveNavigationState.WaitingForGps,
    LiveNavigationState.Planning,
    LiveNavigationState.Starting,
    -> true
    else -> false
}

private fun LiveNavigationState.isGuiding(): Boolean = when (this) {
    LiveNavigationState.Running,
    LiveNavigationState.Recalculating,
    -> true
    else -> false
}

private fun LiveNavigationState.isActive(): Boolean = isPreparing() || isGuiding()
