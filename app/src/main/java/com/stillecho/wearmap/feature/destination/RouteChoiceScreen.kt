package com.stillecho.wearmap.feature.destination

import androidx.activity.compose.BackHandler
import androidx.wear.compose.foundation.LocalScreenIsActive

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.domain.model.RouteMode
import com.stillecho.wearmap.domain.model.RoutePlan
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.theme.WearMapColors

/**
 * Round watch route mode selector. One query per mode, alternatives from real AMap data.
 * Changing mode never starts navigation, and error states remain actionable.
 */
@Composable
fun RouteChoiceScreen(
    destination: Destination?,
    selectedMode: RouteMode,
    options: List<RoutePlan>,
    loading: Boolean,
    error: String?,
    onMode: (RouteMode) -> Unit,
    onChoose: (Int) -> Unit,
    onBack: () -> Unit,
) {
    // System back and on-screen back both clean pending route requests and previews.
    BackHandler(enabled = LocalScreenIsActive.current, onBack = onBack)
    val scrollState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(selectedMode) { scrollState.scrollToItem(0) }
    RotaryScalingColumn(
        state = scrollState,
        contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = 24.dp, bottom = 55.dp),
    ) {
        // Round displays need the first itinerary card above the fold, even for long POI names.
        item(key = "destination") {
            Text("前往 · ${destination?.name ?: "选择目的地"}",
                modifier = Modifier.fillMaxWidth(0.80f),
                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
        item(key = "modes") {
            Row(
                Modifier.fillMaxWidth().height(46.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                RouteMode.entries.forEach { mode ->
                    val active = selectedMode == mode
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp))
                            .background(if (active) WearMapColors.Brand else WearMapColors.SurfaceRaised)
                            .clickable { if (!active) onMode(mode) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(mode.symbol, color = if (active) Color.Black else WearMapColors.Brand,
                            fontSize = 15.sp, lineHeight = 18.sp)
                        Text(mode.label, color = if (active) Color.Black else Color.White,
                            fontSize = 10.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
        // Success needs no separate status row: on a 192dp round display it pushes
        // the first usable route card into the clipped bottom edge.
        if (loading || error != null || options.isEmpty()) {
            item(key = "status") {
                Text(
                    when {
                        loading -> "正在查询${selectedMode.label}方案…"
                        error != null -> "当前方式暂不可用"
                        else -> "暂无可选方案"
                    },
                    color = if (error != null) WearMapColors.Warning else WearMapColors.Brand,
                    fontSize = 11.sp, textAlign = TextAlign.Center,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(0.90f),
                )
            }
        }
        if (loading) item(key = "loading") {
            Text("查询中，可切换交通方式", color = WearMapColors.TextSecondary,
                fontSize = 11.sp, textAlign = TextAlign.Center)
        }
        if (error != null) {
            item(key = "error") {
                Text(error, color = WearMapColors.TextSecondary, fontSize = 11.sp,
                    lineHeight = 15.sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(0.90f), textAlign = TextAlign.Center)
            }
            item(key = "retry") { SecondaryPill("重新查询", { onMode(selectedMode) }, Modifier.fillMaxWidth(0.84f)) }
        }
        itemsIndexed(options, key = { index, route -> "${route.mode}-${index}-${route.durationSeconds}" }) { index, route ->
            Column(
                Modifier.fillMaxWidth(0.88f).clip(RoundedCornerShape(20.dp))
                    .background(WearMapColors.SurfaceRaised)
                    .clickable { onChoose(index) }
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${route.durationMinutes} 分钟", color = Color.White,
                        fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    Text("›", color = WearMapColors.Brand, fontSize = 19.sp)
                }
                Text(
                    if (route.mode == RouteMode.Transit) route.summary
                    else if (options.size == 1) "${formatDistance(route.distanceMeters.toDouble())} · 点按查看路线"
                    else "方案 ${index + 1} · ${formatDistance(route.distanceMeters.toDouble())}",
                    color = WearMapColors.Brand, fontSize = 11.sp, maxLines = 2,
                    lineHeight = 14.sp, overflow = TextOverflow.Ellipsis,
                )
                if (route.mode == RouteMode.Transit) {
                    Text(
                        buildString {
                            route.transfers?.let { append("${it} 次换乘") }
                            route.walkingMeters?.let {
                                if (isNotEmpty()) append(" · ")
                                append("步行 ").append(formatDistance(it.toDouble()))
                            }
                            route.fareYuan?.let { append(" · ¥").append("%.1f".format(it)) }
                        }.ifBlank { "查看公交换乘详情" },
                        color = WearMapColors.TextSecondary, fontSize = 10.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        item(key = "back") {
            SecondaryPill("返回搜索", onBack, Modifier.fillMaxWidth(0.84f))
        }
    }
}

/** Public transit is a station-by-station itinerary, not fake live bus navigation. */
@Composable
fun TransitItineraryScreen(
    route: RoutePlan?,
    onViewMap: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(enabled = LocalScreenIsActive.current, onBack = onBack)
    if (route == null || route.mode != RouteMode.Transit) return
    RotaryScalingColumn(
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 54.dp),
    ) {
        item(key = "header") {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("公交换乘", color = WearMapColors.Brand, fontSize = 12.sp)
                Text("${route.durationMinutes} 分钟 · ${route.summary}",
                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(0.84f),
                    maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text("高德规划 · 非实时到站信息", color = WearMapColors.TextSecondary, fontSize = 10.sp)
            }
        }
        item(key = "overview") {
            PrimaryPill("查看路线地图", onViewMap, Modifier.fillMaxWidth(0.90f))
        }
        itemsIndexed(route.steps.filter { it.maneuver != com.stillecho.wearmap.domain.model.Maneuver.Arrive },
            key = { _, step -> step.id }) { index, step ->
            Column(
                Modifier.fillMaxWidth(0.91f).clip(RoundedCornerShape(20.dp))
                    .background(WearMapColors.SurfaceRaised)
                    .padding(horizontal = 11.dp, vertical = 9.dp),
            ) {
                Text("${index + 1} · ${step.roadName.ifBlank { "步行" }}",
                    color = WearMapColors.Brand, fontSize = 11.sp, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text(step.instruction, color = Color.White, fontSize = 12.sp,
                    maxLines = 4, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
            }
        }
        item(key = "back") { SecondaryPill("返回方案", onBack, Modifier.fillMaxWidth(0.82f)) }
    }
}
