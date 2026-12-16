package com.stillecho.wearmap.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.MapRenderState
import com.stillecho.wearmap.domain.model.TrackSummary
import com.stillecho.wearmap.ui.components.PageHeading
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.ScaledListItem
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.formatDateTime
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.formatDuration
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.theme.WearMapColors

@Composable
fun HistoryScreen(
    tracks: List<TrackSummary>,
    onSelect: (Long) -> Unit,
) {
    // Stable row keys and no per-frame scale transforms: long history lists remain responsive.
    RotaryScalingColumn(
        state = androidx.compose.foundation.lazy.rememberLazyListState(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 19.dp, end = 19.dp, top = 23.dp, bottom = 42.dp,
        ),
    ) {
        item(key = "title") {
            PageHeading("历史轨迹", if (tracks.isEmpty()) "暂无已保存轨迹" else "${tracks.size} 条本地记录")
        }
        if (tracks.isEmpty()) {
            item(key = "empty") {
                Text("在主页选择「记录轨迹」\n完成后就会出现在这里",
                    fontSize = 12.sp, lineHeight = 17.sp,
                    color = WearMapColors.TextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        itemsIndexed(tracks, key = { _, item -> item.id }) { _, track ->
            WearCard(
                title = track.activityType.label,
                subtitle = "${formatDateTime(track.startedAt)}\n${formatDistance(track.distanceMeters)} · ${formatDuration(track.durationSeconds)}",
                symbol = "◌", accent = WearMapColors.Brand,
                onClick = { onSelect(track.id) },
                trailing = "›",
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
        RotaryScalingColumn { item { PageHeading("轨迹不存在", "该记录可能已被删除") } }
        return
    }
    var confirmDelete by remember(track.id) { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = confirmDelete) { confirmDelete = false }
    RotaryScalingColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 19.dp, end = 19.dp, top = 24.dp, bottom = 40.dp,
        ),
    ) {
        item(key = "heading") { PageHeading(track.activityType.label, formatDateTime(track.startedAt)) }
        item(key = "main") {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp))
                    .background(WearMapColors.Surface)
                    .padding(horizontal = 10.dp, vertical = 11.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(formatDistance(track.distanceMeters), color = WearMapColors.Brand,
                    fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("总时长 ${formatDuration(track.durationSeconds)}", color = WearMapColors.TextPrimary,
                    fontSize = 11.sp)
            }
        }
        if (onOpenMap != null) {
            item(key = "map") {
                WearCard("查看轨迹地图", "${track.markerPoints.size} 个标记 · 可缩放", "⌖", onClick = onOpenMap, trailing = "›")
            }
        }
        item(key = "speed") { TrackInfoRow("平均速度", "%.1f km/h".format(track.averageSpeedKmh)) }
        item(key = "maximum") { TrackInfoRow("最高速度", "%.1f km/h".format(track.maxSpeedKmh)) }
        item(key = "height") {
            TrackInfoRow("海拔范围",
                if (track.minAltitudeMeters.isFinite() && track.maxAltitudeMeters.isFinite())
                    "%.0f–%.0f m".format(track.minAltitudeMeters, track.maxAltitudeMeters)
                else "暂无海拔数据")
        }
        item(key = "gain") { TrackInfoRow("累计爬升", "+%.0f m".format(track.elevationGainMeters)) }
        if (onDelete != null) {
            if (confirmDelete) {
                item(key = "warning") { PageHeading("确认删除轨迹？", "删除后无法恢复") }
                item(key = "confirm") { PrimaryPill("确认删除", onDelete, Modifier.fillMaxWidth(), danger = true) }
                item(key = "cancel") { SecondaryPill("保留轨迹", { confirmDelete = false }, Modifier.fillMaxWidth()) }
            } else {
                item(key = "delete") {
                    WearCard("删除轨迹", "需要再次确认", "■", WearMapColors.Danger,
                        danger = true, onClick = { confirmDelete = true })
                }
            }
        }
    }
}

/** Read-only summary rows are not fake buttons. */
@Composable
private fun TrackInfoRow(label: String, value: String) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp))
            .background(WearMapColors.Surface).padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
    ) {
        Text(label, color = WearMapColors.TextSecondary, fontSize = 11.sp)
        Text(value, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            .background(if (com.stillecho.wearmap.ui.map.LocalJourneyMapHosted.current) Color.Transparent else WearMapColors.Background)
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

        com.stillecho.wearmap.ui.map.MapControls(onClose = onBack) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.70f)
                    .padding(top = 5.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xEE111412))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "${track.activityType.label} · ${formatDistance(track.distanceMeters)}",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${formatDuration(track.durationSeconds)} · 表冠缩放",
                    color = WearMapColors.TextSecondary,
                    fontSize = 9.sp,
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 13.dp)
                    .offset(y = 8.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xE8111412))
                    .clickable(onClick = onFitTrack),
                contentAlignment = Alignment.Center,
            ) {
                Text("□", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            // X in MapControls returns to details; leave the lower half unobstructed for the saved track.
        }
    }
}
