package com.stillecho.wearmap.feature.recording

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
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.ui.components.GpsBadge
import com.stillecho.wearmap.ui.components.PageHeading
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.ScaledListItem
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.formatDuration
import com.stillecho.wearmap.ui.components.formatPace
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.theme.WearMapColors

@Composable
fun ActivityTypeScreen(
    defaultActivity: ActivityType,
    onSelect: (ActivityType) -> Unit,
) {
    val activities = ActivityType.entries
    RotaryScalingColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 18.dp, end = 18.dp, top = 26.dp, bottom = 45.dp,
        ),
    ) {
        item(key = "heading") { PageHeading("开始记录", "选择活动类型") }
        itemsIndexed(activities, key = { _, activity -> activity.name }) { _, activity ->
            WearCard(
                title = activity.label,
                subtitle = activity.description(),
                symbol = activity.symbol(),
                accent = if (activity == defaultActivity) WearMapColors.Brand else Color.White,
                trailing = if (activity == defaultActivity) "默认" else "›",
                onClick = { onSelect(activity) },
            )
        }
    }
}

@Composable
fun RecordingDashboardScreen(
    session: JourneySession,
    showPaceInsteadOfSpeed: Boolean,
    onPauseResume: () -> Unit,
    onFinish: () -> Unit,
    onOpenMap: () -> Unit,
) {
    val recording = session.recording
    val paused = recording.phase == RecordingPhase.Paused
    val focusRequester = remember { FocusRequester() }
    var showMoreData by remember { mutableStateOf(false) }
    val rotaryPixels = remember { floatArrayOf(0f) }
    val screenActive = LocalScreenIsActive.current
    LaunchedEffect(screenActive) { if (screenActive) focusRequester.requestFocus() }
    BackHandler(showMoreData) { showMoreData = false }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WearMapColors.Background)
            .onRotaryScrollEvent { event ->
                rotaryPixels[0] += event.verticalScrollPixels
                if (kotlin.math.abs(rotaryPixels[0]) >= 48f) {
                    showMoreData = rotaryPixels[0] > 0f
                    rotaryPixels[0] = 0f
                }
                true
            }
            .focusRequester(focusRequester)
            .focusable()
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Row(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (paused) WearMapColors.Paused else WearMapColors.Brand),
            )
            Spacer(Modifier.size(5.dp))
            Text(
                if (paused) "已暂停" else "记录中 · ${recording.activityType.label}",
                color = if (paused) WearMapColors.Paused else WearMapColors.Brand,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        // State updates every second; avoid overlapping AnimatedContent layers on the small round display.
        Box(Modifier.align(Alignment.Center).offset(y = (-18).dp), contentAlignment = Alignment.Center) {
            if (showMoreData) {
                Box(Modifier.clickable { showMoreData = false }) {
                    RecordingMoreMetrics(session, showPaceInsteadOfSpeed)
                }
            } else {
                Column(
                    Modifier.fillMaxWidth(0.88f).clickable { showMoreData = true },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(formatDistance(recording.distanceMeters), color = Color.White,
                        fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("记录距离", color = WearMapColors.TextMuted, fontSize = 10.sp)
                    Text(formatDuration(recording.durationSeconds), color = WearMapColors.Brand,
                        fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(
                        when {
                            paused -> "已暂停 · 点按查看详情"
                            !session.location.isFresh() -> "等待定位 · 暂停累计距离"
                            showPaceInsteadOfSpeed -> formatPace(recording.currentSpeedKmh)
                            else -> "%.1f km/h".format(recording.currentSpeedKmh)
                        },
                        color = WearMapColors.TextSecondary, fontSize = 10.sp, textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }

        // Ending a recording opens the existing save/discard confirmation; never discards directly.
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.80f).padding(bottom = 29.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            SecondaryPill("地图", onOpenMap, Modifier.weight(1f), WearMapColors.Brand)
            PrimaryPill(if (paused) "继续" else "暂停", onPauseResume, Modifier.weight(1f))
            SecondaryPill("结束", onFinish, Modifier.weight(1f), WearMapColors.Danger)
        }
    }
}

@Composable
private fun RecordingMoreMetrics(
    session: JourneySession,
    showPaceInsteadOfSpeed: Boolean,
) {
    val recording = session.recording
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("更多数据", color = WearMapColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            RecordingMetric(
                if (showPaceInsteadOfSpeed) formatPace(recording.averageSpeedKmh) else "%.1f km/h".format(recording.averageSpeedKmh),
                if (showPaceInsteadOfSpeed) "平均配速" else "平均速度",
            )
            RecordingMetric("%.1f km/h".format(recording.maxSpeedKmh), "最高速度")
        }
        Spacer(Modifier.height(5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(17.dp)) {
            RecordingMetric("+%.0f m".format(recording.elevationGainMeters), "累计爬升")
            RecordingMetric(if (session.location.accuracyMeters.isFinite()) "±%.0f m".format(session.location.accuracyMeters) else "-- m", "GPS 精度")
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${recording.markerCount} 个标记 · 点按返回",
            color = WearMapColors.TextMuted,
            fontSize = 9.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecordingMetric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = WearMapColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = WearMapColors.TextMuted, fontSize = 9.sp)
    }
}

@Composable
fun TrackMapScreen(
    session: JourneySession,
    onPan: () -> Unit,
    onZoom: (Float) -> Unit,
    onLocationTool: () -> Unit,
    onAddMarker: () -> Unit,
    onPauseResume: () -> Unit,
    onHideMap: () -> Unit,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val rotaryZoomHandler = rememberMapRotaryHandler(onZoom)
    val screenActive = LocalScreenIsActive.current
    LaunchedEffect(screenActive) { if (screenActive) focusRequester.requestFocus() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent(rotaryZoomHandler)
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        if (session.map.isRenderingEnabled) {
            SimulatedMap(
                routeVisible = session.isNavigating,
                trackVisible = true,
                zoomLevel = session.map.zoomLevel,
                modifier = Modifier.fillMaxSize(),
                onPan = onPan,
                currentLocation = session.location.point,
                routePoints = session.navigation.route?.routePoints.orEmpty(),
                trackPoints = session.recording.trackPoints,
                markerPoints = session.recording.markerPoints,
                routeProgress = session.recordingMapRouteProgress(),
                followUser = session.map.cameraMode == MapCameraState.FollowNavigation,
                bearingDegrees = session.location.bearingDegrees,
                headingUp = session.map.orientation == com.stillecho.wearmap.domain.model.MapOrientation.HeadingUp,
                userAnchorYFraction = 0.58f,
            )
        } else {
            Box(Modifier.fillMaxSize().background(WearMapColors.Background))
        }
        com.stillecho.wearmap.ui.map.MapControls(onClose = onBack) {
            Column(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(0.70f).padding(top = 5.dp)
                    .clip(RoundedCornerShape(21.dp)).background(Color(0xEA13242B))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    if (session.recording.phase == RecordingPhase.Paused) "Ⅱ  记录已暂停" else "● 轨迹记录中",
                    color = if (session.recording.phase == RecordingPhase.Paused) WearMapColors.Paused else WearMapColors.Brand,
                    fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "${formatDistance(session.recording.distanceMeters)} · ${formatDuration(session.recording.durationSeconds)}",
                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }

            TrackMapTool(
                symbol = "+",
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp),
                onClick = onAddMarker,
            )
            TrackMapTool(
                symbol = if (session.map.cameraMode == MapCameraState.FollowNavigation) "↥" else "◎",
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
                onClick = onLocationTool,
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.58f)
                    .padding(bottom = 15.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                SecondaryPill("数据", onHideMap, Modifier.weight(1f), WearMapColors.Brand)
                PrimaryPill(
                    if (session.recording.phase == RecordingPhase.Paused) "继续" else "暂停",
                    onPauseResume,
                    Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TrackMapTool(
    symbol: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .semantics { contentDescription = if (symbol == "+") "添加轨迹标记" else "轨迹定位与方向" }
            .clip(CircleShape)
            .background(Color(0xE8111412))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SaveTrackScreen(
    session: JourneySession,
    onSave: () -> Unit,
    onContinue: () -> Unit,
    onDiscard: () -> Unit,
    isSaving: Boolean = false,
) {
    var confirmDiscard by remember { mutableStateOf(false) }
    BackHandler(enabled = isSaving || confirmDiscard) {
        if (!isSaving) confirmDiscard = false
    }
    RotaryScalingColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp, end = 20.dp, top = 25.dp, bottom = 45.dp,
        ),
        active = !isSaving,
    ) {
        item(key = "title") {
            PageHeading(
                if (confirmDiscard) "放弃这段轨迹？" else if (isSaving) "正在保存轨迹…" else "完成记录",
                if (confirmDiscard) "放弃后无法找回" else session.recording.activityType.label,
            )
        }
        item(key = "summary") {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(WearMapColors.Surface).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatDistance(session.recording.distanceMeters), color = Color.White,
                    fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${formatDuration(session.recording.durationSeconds)} · 平均 %.1f km/h".format(session.recording.averageSpeedKmh),
                    color = WearMapColors.TextSecondary, fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (!confirmDiscard) {
            item(key = "save") {
                PrimaryPill(if (isSaving) "正在保存…" else "保存并结束", onSave,
                    Modifier.fillMaxWidth(), enabled = !isSaving)
            }
            item(key = "continue") {
                SecondaryPill("继续记录", onContinue, Modifier.fillMaxWidth(),
                    WearMapColors.Brand, enabled = !isSaving)
            }
            item(key = "discard") {
                SecondaryPill("放弃轨迹", { confirmDiscard = true }, Modifier.fillMaxWidth(),
                    WearMapColors.Danger, enabled = !isSaving)
            }
        } else {
            item(key = "confirm") {
                PrimaryPill("确认放弃", onDiscard, Modifier.fillMaxWidth(), danger = true)
            }
            item(key = "cancel") {
                SecondaryPill("保留轨迹", { confirmDiscard = false }, Modifier.fillMaxWidth())
            }
        }
    }
}
@Composable
fun TrackCompleteScreen(
    session: JourneySession,
    onHome: () -> Unit,
    onDetails: () -> Unit,
) {
    RotaryScalingColumn {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("✓", color = WearMapColors.Brand, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                PageHeading("轨迹已保存", session.recording.activityType.label)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(WearMapColors.Surface).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatDistance(session.recording.distanceMeters), color = WearMapColors.Brand,
                    fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("${formatDuration(session.recording.durationSeconds)} · 平均 %.1f km/h".format(session.recording.averageSpeedKmh),
                    color = WearMapColors.TextSecondary, fontSize = 10.sp)
            }
        }
        item { PrimaryPill("查看轨迹详情", onDetails, Modifier.fillMaxWidth()) }
        item { SecondaryPill("返回首页", onHome, Modifier.fillMaxWidth()) }
    }
}

private fun ActivityType.symbol(): String = when (this) {
    ActivityType.Walking -> "步"
    ActivityType.Running -> "跑"
    ActivityType.Cycling -> "骑"
    ActivityType.Hiking -> "山"
    ActivityType.Other -> "●"
}

private fun ActivityType.description(): String = when (this) {
    ActivityType.Walking -> "日常散步"
    ActivityType.Running -> "配速与距离"
    ActivityType.Cycling -> "速度与里程"
    ActivityType.Hiking -> "海拔与爬升"
    ActivityType.Other -> "自由记录"
}

private fun JourneySession.recordingMapRouteProgress(): Float {
    val routeDistance = navigation.route?.distanceMeters?.takeIf { it > 0 } ?: return 0f
    return (1f - navigation.remainingDistanceMeters.toFloat() / routeDistance).coerceIn(0f, 1f)
}
