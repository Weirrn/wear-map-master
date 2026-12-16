package com.stillecho.wearmap.feature.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.domain.model.NavigationPhase
import com.stillecho.wearmap.ui.components.GpsBadge
import com.stillecho.wearmap.ui.components.EdgeBackGesture
import com.stillecho.wearmap.ui.components.PageHeading
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.ScaledListItem
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.TurnArrow
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.formatDuration
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.feature.home.MapControl
import com.stillecho.wearmap.feature.home.MapControlIcon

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
    val accent = if (rerouting) WearMapColors.Danger else WearMapColors.Brand
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .onRotaryScrollEvent { event ->
                val next = event.verticalScrollPixels > 0f
                if (showTripSummary != next) showTripSummary = next
                true
            }
            .focusRequester(focusRequester).focusable()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            when {
                paused -> "Ⅱ  导航已暂停"
                rerouting -> "正在重新规划路线"
                session.isRecording -> "● 记录中  ·  预计 ${navigation.estimatedArrival} 到达"
                else -> "预计 ${navigation.estimatedArrival} 到达"
            },
            color = if (paused) WearMapColors.Warning else if (rerouting) accent else WearMapColors.TextSecondary,
            fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 1.dp),
        )

        Column(
            modifier = Modifier.align(Alignment.Center).offset(y = (-12).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(accent.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                TurnArrow(
                    if (rerouting) Maneuver.OffRoute else step?.maneuver ?: Maneuver.Straight,
                    Modifier.size(38.dp), accent,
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
                fontSize = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
            if (showTripSummary && !rerouting) {
                Text("剩余 ${formatDistance(navigation.remainingDistanceMeters.toDouble())}",
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("约 ${formatDuration(navigation.remainingSeconds.toLong())}",
                    color = WearMapColors.TextSecondary, fontSize = 10.sp)
            } else {
                Text(
                    when {
                        paused -> "点按菜单继续导航"
                        rerouting -> navigation.rerouteMessage ?: "请留意当前位置"
                        else -> step?.roadName?.ifBlank { "继续前行" } ?: "等待下一步指令"
                    },
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
                Text(
                    if (rerouting) "请留意周围道路" else step?.instruction ?: "等待路线更新",
                    color = WearMapColors.TextSecondary, fontSize = 9.sp,
                    maxLines = 2, lineHeight = 11.sp, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (session.isRecording) {
            Text(
                "● 轨迹 ${formatDistance(session.recording.distanceMeters)}",
                color = WearMapColors.Brand, fontSize = 9.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 47.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .clickable(onClick = onOpenRecordingSummary)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.94f).padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            PrimaryPill("地图", onOpenMap, Modifier.weight(1f))
            SecondaryPill("选项", onOpenMore, Modifier.weight(1f))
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
    val items = remember { listOf("暂停或继续", "路线总览", "行程数据", "语音提示", "震动提示", "结束导航") }
    RotaryScalingColumn(
        state = androidx.compose.foundation.lazy.rememberLazyListState(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 18.dp, end = 18.dp, top = 22.dp, bottom = 36.dp,
        ),
    ) {
        item(key = "title") { PageHeading("导航选项", if (paused) "已暂停 · 路线仍保留" else "导航仍在进行") }
        itemsIndexed(items, key = { _, label -> label }) { _, label ->
            // Avoid per-frame item scaling for highly interactive settings; callbacks stay stable.
            WearCard(
                title = when (label) {
                    "暂停或继续" -> if (paused) "继续导航" else "暂停导航"
                    else -> label
                },
                subtitle = when (label) {
                    "暂停或继续" -> if (paused) "恢复路线进度与提醒" else "暂时停止路线进度"
                    "语音提示" -> if (session.navigation.voiceEnabled) "已开启" else "已关闭"
                    "震动提示" -> if (session.navigation.vibrationEnabled) "已开启" else "已关闭"
                    "结束导航" -> if (session.isRecording) "轨迹记录可单独保留" else "需要二次确认"
                    else -> null
                },
                symbol = when (label) {
                    "暂停或继续" -> if (paused) "▶" else "Ⅱ"
                    "路线总览" -> "⌖"
                    "行程数据" -> "▦"
                    "语音提示" -> "♫"
                    "震动提示" -> "≈"
                    else -> "■"
                },
                accent = if (label == "结束导航") WearMapColors.Danger else WearMapColors.Brand,
                danger = label == "结束导航",
                onClick = when (label) {
                    "暂停或继续" -> onPauseResume
                    "路线总览" -> onRouteOverview
                    "行程数据" -> onTripData
                    "语音提示" -> onToggleVoice
                    "震动提示" -> onToggleHaptics
                    else -> onEnd
                },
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
    RotaryScalingColumn {
        item { PageHeading("结束本次导航？", if (isRecording) "当前轨迹仍在记录" else "导航将立即停止") }
        item { PrimaryPill("返回导航", onBack, Modifier.fillMaxWidth()) }
        item { SecondaryPill("仅结束导航", onEndNavigationOnly, Modifier.fillMaxWidth()) }
        if (isRecording) {
            item { PrimaryPill("结束并保存轨迹", onEndAndSave, Modifier.fillMaxWidth(), danger = true) }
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
                headingUp = session.map.orientation == com.stillecho.wearmap.domain.model.MapOrientation.HeadingUp,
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
                    .background(Color(0xEE111412))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TurnArrow(step.maneuver, Modifier.size(28.dp))
                Spacer(Modifier.size(5.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${formatDistance(step.distanceMeters.toDouble())} · ${step.roadName}",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Text(
            text = when (val camera = session.map.cameraMode) {
                MapCameraState.FreeExplore -> if (session.map.autoReturnEnabled) "自由查看 · 稍后自动回到路线" else "自由查看"
                is MapCameraState.ReturningToNavigation -> "${camera.secondsRemaining} 秒后回到路线"
                MapCameraState.FollowNavigation -> "导航跟随 · ${session.map.orientation.label()}"
            },
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
            color = if (session.map.cameraMode == MapCameraState.FollowNavigation) WearMapColors.Brand else WearMapColors.Warning,
            fontSize = 6.5.sp,
        )

        MapControl(
            label = "导航定位与方向",
            icon = MapControlIcon.Locate,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
            onClick = onLocationTool,
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.88f)
                .padding(bottom = 8.dp),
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

        com.stillecho.wearmap.ui.map.MapControls(onClose = onBack) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.76f)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xEE111412))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    route.destination.name,
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "全程 ${formatDistance(route.distanceMeters.toDouble())} · 表冠缩放",
                    color = WearMapColors.TextSecondary,
                    fontSize = 6.5.sp,
                    maxLines = 1,
                )
            }

            MapRoundTool(
                symbol = "□",
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 13.dp).offset(y = 8.dp),
                onClick = onFitRoute,
            )

            SecondaryPill(
                text = "返回",
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.68f)
                    .padding(bottom = 8.dp),
                accent = WearMapColors.Brand,
            )
        }
    }
}

@Composable
private fun MapRoundTool(
    symbol: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color(0xE8111412))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

private fun JourneySession.navigationProgress(): Float {
    val routeDistance = navigation.route?.distanceMeters?.takeIf { it > 0 } ?: return 0f
    return (1f - navigation.remainingDistanceMeters.toFloat() / routeDistance).coerceIn(0f, 1f)
}

@Composable
fun TripDataScreen(session: JourneySession) {
    RotaryScalingColumn {
        item { PageHeading("行程数据", session.destination?.name) }
        item { WearCard("剩余距离", formatDistance(session.navigation.remainingDistanceMeters.toDouble()), "↗", onClick = {}) }
        item { WearCard("剩余时间", formatDuration(session.navigation.remainingSeconds.toLong()), "◷", onClick = {}) }
        item { WearCard("预计到达", session.navigation.estimatedArrival, "◎", onClick = {}) }
        item { WearCard("当前速度", "%.1f km/h".format(session.location.speedKmh), "≈", onClick = {}) }
        if (session.isRecording) {
            item { WearCard("轨迹记录", "${formatDuration(session.recording.durationSeconds)} · ${formatDistance(session.recording.distanceMeters)}", "●", WearMapColors.Brand, onClick = {}) }
        }
    }
}

@Composable
fun ArrivalScreen(
    session: JourneySession,
    onFinish: () -> Unit,
    onContinueRecording: () -> Unit,
    onSaveTrack: () -> Unit,
) {
    RotaryScalingColumn {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TurnArrow(Maneuver.Arrive, Modifier.size(78.dp))
                PageHeading("已到达", session.destination?.name ?: "目的地")
                Text("本次导航用时 ${formatDuration((session.navigation.route?.durationMinutes ?: 18) * 60L)}", color = WearMapColors.TextSecondary, fontSize = 9.sp)
            }
        }
        if (session.isRecording) {
            item { PrimaryPill("保存并结束", onSaveTrack, Modifier.fillMaxWidth()) }
            item { SecondaryPill("继续记录", onContinueRecording, Modifier.fillMaxWidth()) }
        } else {
            item { PrimaryPill("完成", onFinish, Modifier.fillMaxWidth()) }
            item { SecondaryPill("返回首页", onFinish, Modifier.fillMaxWidth()) }
        }
    }
}

private fun com.stillecho.wearmap.domain.model.MapOrientation.label(): String = when (this) {
    com.stillecho.wearmap.domain.model.MapOrientation.HeadingUp -> "行进方向朝上"
    com.stillecho.wearmap.domain.model.MapOrientation.NorthUp -> "正北朝上"
}
