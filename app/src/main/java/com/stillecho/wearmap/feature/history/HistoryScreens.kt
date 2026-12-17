package com.stillecho.wearmap.feature.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.MapRenderState
import com.stillecho.wearmap.domain.model.TrackSummary
import com.stillecho.wearmap.feature.recording.accentColor
import com.stillecho.wearmap.feature.recording.wearIcon
import com.stillecho.wearmap.ui.components.PageHeading
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.formatDateTime
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.formatDuration
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.LocalJourneyMapHosted
import com.stillecho.wearmap.ui.map.MapActionCircle
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.ui.theme.TabularNumeralStyle
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.ui.theme.wearAuraBackground

@Composable
fun HistoryScreen(
    tracks: List<TrackSummary>,
    onSelect: (Long) -> Unit,
) {
    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.Brand, 0.18f),
        state = rememberLazyListState(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 46.dp),
    ) {
        item(key = "title") {
            PageHeading("历史轨迹", if (tracks.isEmpty()) "还没有足迹" else "共 ${tracks.size} 段记录")
        }
        if (tracks.isEmpty()) {
            item(key = "empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(WearMapColors.Brand.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        WearGlyph(icon = WearIconType.Route, tint = WearMapColors.Brand, size = 24.dp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "在首页选择「记录轨迹」\n走过的每段路都会留在这里",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = WearMapColors.TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        itemsIndexed(tracks, key = { _, item -> item.id }) { _, track ->
            WearCard(
                title = "${track.activityType.label} · ${formatDistance(track.distanceMeters)}",
                subtitle = "${formatDateTime(track.startedAt)} · ${formatDuration(track.durationSeconds)}",
                icon = track.activityType.wearIcon(),
                accent = track.activityType.accentColor(),
                showChevron = true,
                onClick = { onSelect(track.id) },
            )
        }
    }
}

@Composable
fun TrackDetailScreen(
    track: TrackSummary?,
    onDelete: (() -> Unit)? = null,
    onOpenMap: (() -> Unit)? = null,
) {
    if (track == null) {
        RotaryScalingColumn(modifier = Modifier.wearAuraBackground(WearMapColors.Brand, 0.15f)) {
            item { PageHeading("轨迹不存在", "该记录可能已被删除") }
        }
        return
    }
    var confirmDelete by remember(track.id) { mutableStateOf(false) }
    val accent = track.activityType.accentColor()
    BackHandler(enabled = confirmDelete) { confirmDelete = false }

    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(accent, 0.20f),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 46.dp),
    ) {
        item(key = "heading") { PageHeading(track.activityType.label, formatDateTime(track.startedAt)) }
        item(key = "main") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(WearMapColors.Surface)
                    .border(0.85.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    formatDistance(track.distanceMeters),
                    color = accent,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumeralStyle,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "总时长 ${formatDuration(track.durationSeconds)}",
                    color = WearMapColors.TextPrimary,
                    fontSize = 11.5.sp,
                    style = TabularNumeralStyle,
                )
            }
        }
        if (onOpenMap != null) {
            item(key = "map") {
                WearCard(
                    title = "查看轨迹地图",
                    subtitle = if (track.markerPoints.isNotEmpty()) "${track.markerPoints.size} 个标记 · 可缩放" else "回看完整路线",
                    icon = WearIconType.Map,
                    accent = WearMapColors.Brand,
                    showChevron = true,
                    onClick = onOpenMap,
                )
            }
        }
        item(key = "stats-1") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                TrackStatTile("%.1f km/h".format(track.averageSpeedKmh), "平均速度", Color.White, Modifier.weight(1f))
                TrackStatTile("%.1f km/h".format(track.maxSpeedKmh), "最高速度", WearMapColors.Brand, Modifier.weight(1f))
            }
        }
        item(key = "stats-2") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                TrackStatTile("+%.0f m".format(track.elevationGainMeters), "累计爬升", WearMapColors.Record, Modifier.weight(1f))
                TrackStatTile(
                    if (track.minAltitudeMeters.isFinite() && track.maxAltitudeMeters.isFinite())
                        "%.0f–%.0fm".format(track.minAltitudeMeters, track.maxAltitudeMeters)
                    else "--",
                    "海拔范围",
                    WearMapColors.TextPrimary,
                    Modifier.weight(1f),
                )
            }
        }
        if (onDelete != null) {
            if (confirmDelete) {
                item(key = "warning") { PageHeading("确认删除轨迹？", "删除后无法恢复") }
                item(key = "confirm") { PrimaryPill("确认删除", onDelete, Modifier.fillMaxWidth(), danger = true) }
                item(key = "cancel") { SecondaryPill("保留轨迹", { confirmDelete = false }, Modifier.fillMaxWidth()) }
            } else {
                item(key = "delete") {
                    WearCard(
                        title = "删除轨迹",
                        subtitle = "需要再次确认",
                        icon = WearIconType.Trash,
                        accent = WearMapColors.Danger,
                        danger = true,
                        onClick = { confirmDelete = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackStatTile(
    value: String,
    label: String,
    valueColor: Color,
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
            color = valueColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            style = TabularNumeralStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(label, color = WearMapColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
fun TrackHistoryMapScreen(
    track: TrackSummary?,
    mapState: MapRenderState,
    onPan: () -> Unit,
    onZoom: (Float) -> Unit,
    onFitTrack: () -> Unit,
    onBack: () -> Unit,
) {
    if (track == null) {
        RotaryScalingColumn { item { PageHeading("轨迹不存在", "该记录可能已被删除") } }
        return
    }
    val focusRequester = remember { FocusRequester() }
    val rotaryZoomHandler = rememberMapRotaryHandler(onZoom)
    val screenActive = LocalScreenIsActive.current
    LaunchedEffect(screenActive) { if (screenActive) focusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (LocalJourneyMapHosted.current) Color.Transparent else WearMapColors.Background)
            .onRotaryScrollEvent(rotaryZoomHandler)
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        if (mapState.isRenderingEnabled) {
            SimulatedMap(
                routeVisible = false,
                trackVisible = true,
                zoomLevel = mapState.zoomLevel,
                modifier = Modifier.fillMaxSize(),
                onPan = onPan,
                currentLocation = track.trackPoints.lastOrNull() ?: GeoPoint(Double.NaN, Double.NaN),
                trackPoints = track.trackPoints,
                fitPoints = track.trackPoints,
                fitRequestId = mapState.cameraRequestId,
                followUser = false,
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
                    "${track.activityType.label} · ${formatDistance(track.distanceMeters)}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumeralStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${formatDuration(track.durationSeconds)} · 表冠缩放",
                    color = WearMapColors.Brand,
                    fontSize = 9.5.sp,
                    style = TabularNumeralStyle,
                )
            }

            MapActionCircle(
                icon = WearIconType.FitBounds,
                tint = Color.White,
                label = "适配轨迹全程",
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp),
                onClick = onFitTrack,
            )
        }
    }
}
