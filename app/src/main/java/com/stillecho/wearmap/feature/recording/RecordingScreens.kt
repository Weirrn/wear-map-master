package com.stillecho.wearmap.feature.recording

import androidx.activity.compose.BackHandler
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
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.ui.components.PageHeading
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.PulsingStatusDot
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.formatDuration
import com.stillecho.wearmap.ui.components.formatPace
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.MapActionCircle
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.ui.theme.TabularNumeralStyle
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.ui.theme.wearAuraBackground

@Composable
fun ActivityTypeScreen(
    defaultActivity: ActivityType,
    onSelect: (ActivityType) -> Unit,
) {
    val activities = ActivityType.entries
    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.Record, 0.20f),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 46.dp),
    ) {
        item(key = "heading") { PageHeading("开始记录", "选择你的运动方式") }
        itemsIndexed(activities, key = { _, activity -> activity.name }) { _, activity ->
            WearCard(
                title = activity.label,
                subtitle = activity.description(),
                icon = activity.wearIcon(),
                accent = activity.accentColor(),
                trailing = if (activity == defaultActivity) "默认" else null,
                showChevron = activity != defaultActivity,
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

    val statusColor = if (paused) WearMapColors.Paused else WearMapColors.Record
    val ringAlpha = if (!paused) {
        val transition = rememberInfiniteTransition(label = "rec-ring")
        val a by transition.animateFloat(
            initialValue = 0.28f,
            targetValue = 0.72f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ring-alpha",
        )
        a
    } else {
        0.55f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .wearAuraBackground(accent = statusColor, intensity = 0.22f)
            .onRotaryScrollEvent { event ->
                rotaryPixels[0] += event.verticalScrollPixels
                if (kotlin.math.abs(rotaryPixels[0]) >= 48f) {
                    showMoreData = rotaryPixels[0] > 0f
                    rotaryPixels[0] = 0f
                }
                true
            }
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        // Signature watch-face perimeter breathing ring.
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val inset = 3.dp.toPx()
            drawArc(
                color = statusColor.copy(alpha = ringAlpha),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }

        // Top live status pill.
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(statusColor.copy(alpha = 0.14f))
                .border(0.75.dp, statusColor.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
                .padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulsingStatusDot(color = statusColor, active = !paused, size = 6.dp)
            Spacer(Modifier.width(4.dp))
            Text(
                if (paused) "已暂停" else "记录中 · ${recording.activityType.label}",
                color = statusColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        // Center watch-face metrics (tappable or rotatable for secondary telemetry).
        Box(
            Modifier
                .align(Alignment.Center)
                .offset(y = (-12).dp),
            contentAlignment = Alignment.Center,
        ) {
            if (showMoreData) {
                Box(Modifier.clickable { showMoreData = false }) {
                    RecordingMoreMetrics(session, showPaceInsteadOfSpeed, statusColor)
                }
            } else {
                Column(
                    Modifier
                        .fillMaxWidth(0.84f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showMoreData = true }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = formatDistance(recording.distanceMeters),
                        color = Color.White,
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumeralStyle,
                        maxLines = 1,
                    )
                    Text(
                        text = formatDuration(recording.durationSeconds),
                        color = statusColor,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TabularNumeralStyle,
                        maxLines = 1,
                    )
                    Text(
                        text = when {
                            paused -> "点按查看统计"
                            !session.location.isFresh() -> "等待定位中…"
                            showPaceInsteadOfSpeed -> formatPace(recording.currentSpeedKmh)
                            else -> "%.1f km/h".format(recording.currentSpeedKmh)
                        },
                        color = WearMapColors.TextSecondary,
                        fontSize = 10.5.sp,
                        style = TabularNumeralStyle,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    // Subtle 2-dot page indicator.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Box(Modifier.size(width = 10.dp, height = 3.5.dp).clip(CircleShape).background(statusColor))
                        Box(Modifier.size(width = 4.dp, height = 3.5.dp).clip(CircleShape).background(WearMapColors.TextMuted.copy(alpha = 0.5f)))
                    }
                }
            }
        }

        // Bottom balanced 3-control dock cleanly inside the circular bezel.
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.78f)
                .padding(bottom = 26.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SecondaryPill(
                text = "地图",
                onClick = onOpenMap,
                modifier = Modifier.weight(0.92f).height(40.dp),
                accent = WearMapColors.Brand,
            )
            PrimaryPill(
                text = if (paused) "继续" else "暂停",
                onClick = onPauseResume,
                modifier = Modifier.weight(1.16f).height(42.dp),
                accent = if (paused) WearMapColors.Record else WearMapColors.Paused,
                onAccent = Color.Black,
            )
            SecondaryPill(
                text = "结束",
                onClick = onFinish,
                modifier = Modifier.weight(0.92f).height(40.dp),
                accent = WearMapColors.Danger,
            )
        }
    }
}

@Composable
private fun RecordingMoreMetrics(
    session: JourneySession,
    showPaceInsteadOfSpeed: Boolean,
    accent: Color,
) {
    val recording = session.recording
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RecordingMetric(
                if (showPaceInsteadOfSpeed) formatPace(recording.averageSpeedKmh) else "%.1f km/h".format(recording.averageSpeedKmh),
                if (showPaceInsteadOfSpeed) "平均配速" else "平均速度",
                accent,
            )
            RecordingMetric("%.1f km/h".format(recording.maxSpeedKmh), "最高速度", Color.White)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RecordingMetric("+%.0f m".format(recording.elevationGainMeters), "累计爬升", WearMapColors.Brand)
            RecordingMetric(
                if (session.location.accuracyMeters.isFinite()) "±%.0f m".format(session.location.accuracyMeters) else "-- m",
                "GPS 精度",
                WearMapColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(width = 4.dp, height = 3.5.dp).clip(CircleShape).background(WearMapColors.TextMuted.copy(alpha = 0.5f)))
            Box(Modifier.size(width = 10.dp, height = 3.5.dp).clip(CircleShape).background(accent))
        }
    }
}

@Composable
private fun RecordingMetric(value: String, label: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            color = valueColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            style = TabularNumeralStyle,
            maxLines = 1,
        )
        Text(label, color = WearMapColors.TextMuted, fontSize = 9.5.sp)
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
    val paused = session.recording.phase == RecordingPhase.Paused
    val statusColor = if (paused) WearMapColors.Paused else WearMapColors.Record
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
                headingUp = session.map.orientation == MapOrientation.HeadingUp,
                userAnchorYFraction = 0.58f,
            )
        } else {
            Box(Modifier.fillMaxSize().background(WearMapColors.Background))
        }
        MapControls(onClose = onBack) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.70f)
                    .padding(top = 5.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.85.dp, statusColor.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PulsingStatusDot(color = statusColor, active = !paused, size = 5.dp)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (paused) "已暂停" else "轨迹记录中",
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    "${formatDistance(session.recording.distanceMeters)} · ${formatDuration(session.recording.durationSeconds)}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TabularNumeralStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            MapActionCircle(
                icon = WearIconType.Plus,
                tint = WearMapColors.Record,
                label = "添加轨迹标记",
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp),
                onClick = onAddMarker,
            )
            MapActionCircle(
                icon = if (session.map.cameraMode == MapCameraState.FollowNavigation) WearIconType.Compass else WearIconType.Locate,
                tint = WearMapColors.Brand,
                label = "轨迹定位与方向",
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp),
                onClick = onLocationTool,
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.62f)
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                SecondaryPill("数据", onHideMap, Modifier.weight(1f).height(40.dp), WearMapColors.Brand)
                PrimaryPill(
                    text = if (paused) "继续" else "暂停",
                    onClick = onPauseResume,
                    modifier = Modifier.weight(1f).height(40.dp),
                    accent = if (paused) WearMapColors.Record else WearMapColors.Paused,
                    onAccent = Color.Black,
                )
            }
        }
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
        modifier = Modifier.wearAuraBackground(if (confirmDiscard) WearMapColors.Danger else WearMapColors.Record, 0.20f),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 46.dp),
        active = !isSaving,
    ) {
        item(key = "title") {
            PageHeading(
                if (confirmDiscard) "放弃这段轨迹？" else if (isSaving) "正在保存轨迹…" else "完成记录",
                if (confirmDiscard) "放弃后无法找回" else session.recording.activityType.label,
            )
        }
        item(key = "summary") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(WearMapColors.Surface)
                    .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    formatDistance(session.recording.distanceMeters),
                    color = WearMapColors.Record,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumeralStyle,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${formatDuration(session.recording.durationSeconds)} · 平均 %.1f km/h".format(session.recording.averageSpeedKmh),
                    color = WearMapColors.TextSecondary,
                    fontSize = 10.5.sp,
                    style = TabularNumeralStyle,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (!confirmDiscard) {
            item(key = "save") {
                PrimaryPill(
                    text = if (isSaving) "正在保存…" else "保存并结束",
                    onClick = onSave,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSaving,
                    accent = WearMapColors.Record,
                    onAccent = WearMapColors.OnRecord,
                    icon = WearIconType.Check,
                )
            }
            item(key = "continue") {
                SecondaryPill(
                    text = "继续记录",
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                    accent = WearMapColors.Brand,
                    enabled = !isSaving,
                )
            }
            item(key = "discard") {
                SecondaryPill(
                    text = "放弃轨迹",
                    onClick = { confirmDiscard = true },
                    modifier = Modifier.fillMaxWidth(),
                    accent = WearMapColors.Danger,
                    enabled = !isSaving,
                )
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
    val pulseTransition = rememberInfiniteTransition(label = "complete-pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "complete-halo",
    )

    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.Record, 0.26f),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 46.dp),
    ) {
        item(key = "hero") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(50.dp)
                            .scale(haloScale)
                            .clip(CircleShape)
                            .background(WearMapColors.Record.copy(alpha = 0.18f)),
                    )
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(WearMapColors.Record),
                        contentAlignment = Alignment.Center,
                    ) {
                        WearGlyph(icon = WearIconType.Check, tint = WearMapColors.OnRecord, size = 22.dp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                PageHeading("轨迹已保存", session.recording.activityType.label)
            }
        }
        item(key = "summary") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(WearMapColors.Surface)
                    .border(0.75.dp, WearMapColors.Record.copy(alpha = 0.30f), RoundedCornerShape(22.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    formatDistance(session.recording.distanceMeters),
                    color = WearMapColors.Record,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumeralStyle,
                )
                Text(
                    "${formatDuration(session.recording.durationSeconds)} · 平均 %.1f km/h".format(session.recording.averageSpeedKmh),
                    color = WearMapColors.TextSecondary,
                    fontSize = 10.5.sp,
                    style = TabularNumeralStyle,
                )
            }
        }
        item(key = "details") {
            PrimaryPill("查看轨迹详情", onDetails, Modifier.fillMaxWidth(), accent = WearMapColors.Record, onAccent = WearMapColors.OnRecord)
        }
        item(key = "home") { SecondaryPill("返回首页", onHome, Modifier.fillMaxWidth()) }
    }
}

internal fun ActivityType.wearIcon(): WearIconType = when (this) {
    ActivityType.Walking -> WearIconType.Walk
    ActivityType.Running -> WearIconType.Run
    ActivityType.Cycling -> WearIconType.Bike
    ActivityType.Hiking -> WearIconType.Hike
    ActivityType.Other -> WearIconType.Sparkle
}

internal fun ActivityType.accentColor(): Color = when (this) {
    ActivityType.Walking -> WearMapColors.Record
    ActivityType.Running -> WearMapColors.CategoryFood
    ActivityType.Cycling -> WearMapColors.Navigation
    ActivityType.Hiking -> WearMapColors.Warning
    ActivityType.Other -> WearMapColors.Brand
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
