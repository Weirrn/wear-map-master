package com.stillecho.wearmap.feature.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.NavigationPhase
import com.stillecho.wearmap.ui.components.EdgeBackGesture
import com.stillecho.wearmap.ui.components.PageHeading
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.PulsingStatusDot
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.TurnArrow
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.WearToggleCard
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.formatDuration
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.MapActionCircle
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.ui.theme.TabularNumeralStyle
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.ui.theme.wearAuraBackground

@Composable
fun NavigationInstructionScreen(
    session: JourneySession,
    onOpenMap: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenRecordingSummary: () -> Unit,
) {
    val navigation = session.navigation
    val step = navigation.currentStep
    val paused = navigation.phase == NavigationPhase.Paused
    val rerouting = navigation.phase == NavigationPhase.Rerouting || navigation.isOffRoute
    val focusRequester = remember { FocusRequester() }
    var showTripSummary by remember { mutableStateOf(false) }
    val accent = when {
        rerouting -> WearMapColors.Danger
        paused -> WearMapColors.Paused
        else -> WearMapColors.Navigation
    }
    val progress = session.navigationProgress()
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        Modifier
            .fillMaxSize()
            .wearAuraBackground(accent = accent, intensity = 0.24f)
            .onRotaryScrollEvent { event ->
                val next = event.verticalScrollPixels > 0f
                if (showTripSummary != next) showTripSummary = next
                true
            }
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        // Subtle perimeter route progress arc hugging the round bezel.
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val inset = 3.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(
                color = accent.copy(alpha = 0.12f),
                startAngle = 145f,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = accent.copy(alpha = 0.85f),
                startAngle = 145f,
                sweepAngle = 250f * progress.coerceAtLeast(0.04f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }

        // Top ETA / live status line.
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (session.isRecording && !paused && !rerouting) {
                PulsingStatusDot(color = WearMapColors.Record, active = true, size = 6.dp)
                Spacer(Modifier.width(4.dp))
            }
            Text(
                when {
                    paused -> "Ⅱ  导航已暂停"
                    rerouting -> "正在重新规划路线"
                    else -> "预计 ${navigation.estimatedArrival} 到达"
                },
                color = if (paused || rerouting) accent else WearMapColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                style = TabularNumeralStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Center focal turn dial — tappable OR rotatable to flip between turn detail & trip totals.
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-10).dp)
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(20.dp))
                .clickable { showTripSummary = !showTripSummary }
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                TurnArrow(
                    maneuver = if (rerouting) Maneuver.OffRoute else step?.maneuver ?: Maneuver.Straight,
                    modifier = Modifier.size(36.dp),
                    color = accent,
                )
            }
            Text(
                when {
                    paused -> "已暂停"
                    rerouting -> "重新规划中"
                    step != null -> formatDistance(step.distanceMeters.toDouble())
                    else -> "等待定位"
                },
                color = if (rerouting) accent else Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                style = TabularNumeralStyle,
                textAlign = TextAlign.Center,
            )
            if (showTripSummary && !rerouting) {
                Text(
                    "剩余 ${formatDistance(navigation.remainingDistanceMeters.toDouble())} · 约 ${formatDuration(navigation.remainingSeconds.toLong())}",
                    color = WearMapColors.Brand,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TabularNumeralStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (session.isRecording) {
                    Text(
                        "轨迹 ${formatDistance(session.recording.distanceMeters)} · 点按查看详情",
                        color = WearMapColors.Record,
                        fontSize = 10.sp,
                        modifier = Modifier.clickable(onClick = onOpenRecordingSummary),
                    )
                }
            } else {
                Text(
                    when {
                        paused -> "点按「选项」继续导航"
                        rerouting -> navigation.rerouteMessage ?: "请留意当前位置"
                        else -> step?.roadName?.ifBlank { "继续前行" } ?: "等待下一步指令"
                    },
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    if (rerouting) "请留意周围道路" else step?.instruction ?: "等待路线更新",
                    color = WearMapColors.TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            // Discoverable 2-dot page indicator for tapping/rotating to trip summary.
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Box(
                    Modifier
                        .size(width = if (!showTripSummary) 10.dp else 4.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(if (!showTripSummary) accent else WearMapColors.TextMuted.copy(alpha = 0.5f)),
                )
                Box(
                    Modifier
                        .size(width = if (showTripSummary) 10.dp else 4.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(if (showTripSummary) accent else WearMapColors.TextMuted.copy(alpha = 0.5f)),
                )
            }
        }

        // Bottom twin action buttons cleanly inside the circular safe zone.
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.76f)
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            PrimaryPill("地图", onOpenMap, Modifier.weight(1f), icon = WearIconType.Map)
            SecondaryPill("选项", onOpenMore, Modifier.weight(1f), icon = WearIconType.More)
        }
    }
}

@Composable
fun NavigationMoreScreen(
    session: JourneySession,
    onTripData: () -> Unit,
    onRouteOverview: () -> Unit,
    onToggleVoice: () -> Unit,
    onToggleHaptics: () -> Unit,
    onPauseResume: () -> Unit,
    onAdvanceStep: () -> Unit,
    onSimulateOffRoute: () -> Unit,
    onEnd: () -> Unit,
) {
    val paused = session.navigation.phase == NavigationPhase.Paused
    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(if (paused) WearMapColors.Paused else WearMapColors.Navigation, 0.18f),
        state = rememberLazyListState(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 44.dp),
    ) {
        item(key = "title") { PageHeading("导航选项", if (paused) "已暂停 · 路线仍保留" else "导航进行中") }
        item(key = "pause-resume") {
            WearCard(
                title = if (paused) "继续导航" else "暂停导航",
                subtitle = if (paused) "恢复路线进度与提醒" else "暂时停止进度与提醒",
                icon = if (paused) WearIconType.Play else WearIconType.Pause,
                accent = if (paused) WearMapColors.Record else WearMapColors.Paused,
                onClick = onPauseResume,
            )
        }
        item(key = "overview") {
            WearCard(
                title = "路线总览",
                icon = WearIconType.Route,
                accent = WearMapColors.Brand,
                showChevron = true,
                onClick = onRouteOverview,
            )
        }
        item(key = "trip-data") {
            WearCard(
                title = "行程数据",
                icon = WearIconType.Stats,
                accent = WearMapColors.Navigation,
                showChevron = true,
                onClick = onTripData,
            )
        }
        item(key = "voice") {
            WearToggleCard(
                title = "语音提示",
                checked = session.navigation.voiceEnabled,
                icon = WearIconType.Volume,
                accent = WearMapColors.Brand,
                onToggle = onToggleVoice,
            )
        }
        item(key = "haptics") {
            WearToggleCard(
                title = "震动提示",
                checked = session.navigation.vibrationEnabled,
                icon = WearIconType.Vibrate,
                accent = WearMapColors.Brand,
                onToggle = onToggleHaptics,
            )
        }
        item(key = "end") {
            WearCard(
                title = "结束导航",
                subtitle = if (session.isRecording) "轨迹记录可单独保留" else "需二次确认",
                icon = WearIconType.Stop,
                accent = WearMapColors.Danger,
                danger = true,
                onClick = onEnd,
            )
        }
    }
}

@Composable
fun EndNavigationConfirmScreen(
    isRecording: Boolean,
    onBack: () -> Unit,
    onEndNavigationOnly: () -> Unit,
    onEndAndSave: () -> Unit,
) {
    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.Danger, 0.22f),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 26.dp, bottom = 46.dp),
    ) {
        item(key = "icon") {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(WearMapColors.Danger.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                WearGlyph(icon = WearIconType.Stop, tint = WearMapColors.Danger, size = 18.dp)
            }
        }
        item(key = "title") { PageHeading("结束本次导航？", if (isRecording) "当前轨迹仍在记录" else "导航将立即停止") }
        item(key = "back") { PrimaryPill("返回导航", onBack, Modifier.fillMaxWidth()) }
        item(key = "end-only") { SecondaryPill("仅结束导航", onEndNavigationOnly, Modifier.fillMaxWidth(), WearMapColors.Danger) }
        if (isRecording) {
            item(key = "end-save") { PrimaryPill("结束并保存轨迹", onEndAndSave, Modifier.fillMaxWidth(), danger = true) }
        }
    }
}

@Composable
fun NavigationMapScreen(
    session: JourneySession,
    onPan: () -> Unit,
    onZoom: (Float) -> Unit,
    onLocationTool: () -> Unit,
    onHideMap: () -> Unit,
    onOpenMore: () -> Unit,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val rotaryZoomHandler = rememberMapRotaryHandler(onZoom)
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val step = session.navigation.currentStep
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent(rotaryZoomHandler)
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        if (session.map.isRenderingEnabled) {
            SimulatedMap(
                routeVisible = true,
                trackVisible = session.isRecording,
                zoomLevel = session.map.zoomLevel,
                modifier = Modifier.fillMaxSize(),
                onPan = onPan,
                currentLocation = session.location.point,
                routePoints = session.navigation.route?.routePoints.orEmpty(),
                trackPoints = session.recording.trackPoints,
                markerPoints = session.recording.markerPoints,
                routeProgress = session.navigationProgress(),
                followUser = session.map.cameraMode == MapCameraState.FollowNavigation,
                bearingDegrees = session.location.bearingDegrees,
                headingUp = session.map.orientation == MapOrientation.HeadingUp,
                userAnchorYFraction = 0.62f,
            )
        } else {
            Box(Modifier.fillMaxSize().background(WearMapColors.Background))
        }
        if (step != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.78f)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.85.dp, WearMapColors.Navigation.copy(alpha = 0.40f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TurnArrow(step.maneuver, Modifier.size(28.dp), WearMapColors.Navigation)
                Spacer(Modifier.width(6.dp))
                Text(
                    "${formatDistance(step.distanceMeters.toDouble())} · ${step.roadName}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumeralStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Text(
            text = when (val camera = session.map.cameraMode) {
                MapCameraState.FreeExplore -> if (session.map.autoReturnEnabled) "自由查看 · 自动回到路线" else "自由查看"
                is MapCameraState.ReturningToNavigation -> "${camera.secondsRemaining} 秒后回到路线"
                MapCameraState.FollowNavigation -> "导航跟随 · ${session.map.orientation.label()}"
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(WearMapColors.SurfaceGlass)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            color = if (session.map.cameraMode == MapCameraState.FollowNavigation) WearMapColors.Brand else WearMapColors.Warning,
            fontSize = 9.5.sp,
        )

        MapActionCircle(
            icon = WearIconType.Locate,
            tint = WearMapColors.Navigation,
            label = "导航定位与方向",
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
            onClick = onLocationTool,
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.76f)
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            SecondaryPill("隐藏地图", onHideMap, Modifier.weight(1f), WearMapColors.Brand)
            SecondaryPill("更多", onOpenMore, Modifier.weight(1f))
        }
        EdgeBackGesture(onBack = onBack, modifier = Modifier.align(Alignment.CenterStart))
    }
}

@Composable
fun RouteOverviewMapScreen(
    session: JourneySession,
    onPan: () -> Unit,
    onZoom: (Float) -> Unit,
    onFitRoute: () -> Unit,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val rotaryZoomHandler = rememberMapRotaryHandler(onZoom)
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val route = session.navigation.route ?: return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent(rotaryZoomHandler)
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        if (session.map.isRenderingEnabled) {
            SimulatedMap(
                routeVisible = true,
                trackVisible = session.isRecording,
                zoomLevel = session.map.zoomLevel,
                modifier = Modifier.fillMaxSize(),
                onPan = onPan,
                currentLocation = session.location.point,
                routePoints = route.routePoints,
                trackPoints = session.recording.trackPoints,
                markerPoints = session.recording.markerPoints,
                routeProgress = session.navigationProgress(),
                fitPoints = route.routePoints,
                fitRequestId = session.map.cameraRequestId,
                followUser = false,
                bearingDegrees = session.location.bearingDegrees,
                headingUp = false,
            )
        }

        MapControls(onClose = onBack, closeAtCenter = true) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.72f)
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    route.destination.name,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "全程 ${formatDistance(route.distanceMeters.toDouble())} · 表冠缩放",
                    color = WearMapColors.Brand,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                )
            }

            MapActionCircle(
                icon = WearIconType.FitBounds,
                tint = Color.White,
                label = "适配全程",
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp),
                onClick = onFitRoute,
            )

            SecondaryPill(
                text = "返回",
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.56f)
                    .padding(bottom = 12.dp),
                accent = WearMapColors.Brand,
            )
        }
    }
}

private fun JourneySession.navigationProgress(): Float {
    val routeDistance = navigation.route?.distanceMeters?.takeIf { it > 0 } ?: return 0f
    return (1f - navigation.remainingDistanceMeters.toFloat() / routeDistance).coerceIn(0f, 1f)
}

@Composable
fun TripDataScreen(session: JourneySession) {
    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.Navigation, 0.18f),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 46.dp),
    ) {
        item(key = "heading") { PageHeading("行程数据", session.destination?.name) }
        item(key = "row-1") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                TripStatTile(
                    value = formatDistance(session.navigation.remainingDistanceMeters.toDouble()),
                    label = "剩余距离",
                    accent = WearMapColors.Navigation,
                    modifier = Modifier.weight(1f),
                )
                TripStatTile(
                    value = formatDuration(session.navigation.remainingSeconds.toLong()),
                    label = "剩余时间",
                    accent = WearMapColors.Brand,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item(key = "row-2") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                TripStatTile(
                    value = session.navigation.estimatedArrival,
                    label = "预计到达",
                    accent = Color.White,
                    modifier = Modifier.weight(1f),
                )
                TripStatTile(
                    value = "%.1f km/h".format(session.location.speedKmh),
                    label = "当前速度",
                    accent = WearMapColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (session.isRecording) {
            item(key = "rec") {
                WearCard(
                    title = "轨迹记录中",
                    subtitle = "${formatDuration(session.recording.durationSeconds)} · ${formatDistance(session.recording.distanceMeters)}",
                    icon = WearIconType.RecordDot,
                    accent = WearMapColors.Record,
                    onClick = {},
                )
            }
        }
    }
}

@Composable
private fun TripStatTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(WearMapColors.Surface)
            .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            style = TabularNumeralStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = WearMapColors.TextSecondary,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun ArrivalScreen(
    session: JourneySession,
    onFinish: () -> Unit,
    onContinueRecording: () -> Unit,
    onSaveTrack: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "arrival-pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "arrival-halo",
    )

    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.Record, 0.26f),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 46.dp),
    ) {
        item(key = "hero") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .scale(haloScale)
                            .clip(CircleShape)
                            .background(WearMapColors.Record.copy(alpha = 0.16f)),
                    )
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(WearMapColors.Record),
                        contentAlignment = Alignment.Center,
                    ) {
                        WearGlyph(icon = WearIconType.Check, tint = WearMapColors.OnRecord, size = 24.dp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                PageHeading("已到达目的地", session.destination?.name ?: "目的地")
                Text(
                    "本次导航约 ${formatDuration((session.navigation.route?.durationMinutes ?: 18) * 60L)}",
                    color = WearMapColors.Record,
                    fontSize = 10.5.sp,
                    style = TabularNumeralStyle,
                )
            }
        }
        if (session.isRecording) {
            item(key = "save") {
                PrimaryPill("保存并结束", onSaveTrack, Modifier.fillMaxWidth(), accent = WearMapColors.Record, onAccent = WearMapColors.OnRecord)
            }
            item(key = "cont") { SecondaryPill("继续记录", onContinueRecording, Modifier.fillMaxWidth()) }
        } else {
            item(key = "done") {
                PrimaryPill("完成", onFinish, Modifier.fillMaxWidth(), accent = WearMapColors.Record, onAccent = WearMapColors.OnRecord)
            }
            item(key = "home") { SecondaryPill("返回首页", onFinish, Modifier.fillMaxWidth()) }
        }
    }
}

private fun MapOrientation.label(): String = when (this) {
    MapOrientation.HeadingUp -> "行进方向朝上"
    MapOrientation.NorthUp -> "正北朝上"
}
