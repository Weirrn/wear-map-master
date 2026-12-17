package com.stillecho.wearmap.feature.destination

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.domain.model.RouteMode
import com.stillecho.wearmap.domain.model.RoutePlan
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.PulsingStatusDot
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.theme.TabularNumeralStyle
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.ui.theme.wearAuraBackground

/** Round watch route mode selector with crisp transport icons and clear itinerary cards. */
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
    BackHandler(enabled = LocalScreenIsActive.current, onBack = onBack)
    val scrollState = rememberLazyListState()
    LaunchedEffect(selectedMode) { scrollState.scrollToItem(0) }

    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.Navigation, 0.18f),
        state = scrollState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 50.dp),
    ) {
        item(key = "destination") {
            Text(
                text = "前往 · ${destination?.name ?: "选择目的地"}",
                modifier = Modifier.fillMaxWidth(0.84f),
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        item(key = "modes") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(WearMapColors.Surface)
                    .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(24.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                RouteMode.entries.forEach { mode ->
                    val active = selectedMode == mode
                    val bg by animateColorAsState(
                        targetValue = if (active) WearMapColors.Brand else Color.Transparent,
                        animationSpec = tween(180),
                        label = "mode-bg",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (active) WearMapColors.OnBrand else WearMapColors.TextSecondary,
                        animationSpec = tween(180),
                        label = "mode-fg",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(21.dp))
                            .background(bg)
                            .clickable { if (!active) onMode(mode) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        WearGlyph(icon = mode.toWearIcon(), tint = fg, size = 15.dp)
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = if (mode == RouteMode.Transit) "公交" else mode.label,
                            color = fg,
                            fontSize = 10.sp,
                            maxLines = 1,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
        if (loading || error != null || options.isEmpty()) {
            item(key = "status") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    if (loading) {
                        PulsingStatusDot(color = WearMapColors.Brand, active = true, size = 6.dp)
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        when {
                            loading -> "正在查询${selectedMode.label}方案…"
                            error != null -> "当前方式暂不可用"
                            else -> "暂无可选方案"
                        },
                        color = if (error != null) WearMapColors.Warning else WearMapColors.Brand,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (loading) {
            item(key = "loading") {
                Text(
                    "可随时切换上方出行方式",
                    color = WearMapColors.TextSecondary,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (error != null) {
            item(key = "error") {
                Text(
                    error,
                    color = WearMapColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(0.90f),
                    textAlign = TextAlign.Center,
                )
            }
            item(key = "retry") {
                SecondaryPill("重新查询", { onMode(selectedMode) }, Modifier.fillMaxWidth(0.84f), WearMapColors.Brand)
            }
        }
        itemsIndexed(options, key = { index, route -> "${route.mode}-${index}-${route.durationSeconds}" }) { index, route ->
            val isRecommended = index == 0
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(WearMapColors.Surface)
                    .border(
                        width = if (isRecommended) 1.dp else 0.75.dp,
                        color = if (isRecommended) WearMapColors.Brand.copy(alpha = 0.42f) else WearMapColors.SurfaceBorder,
                        shape = RoundedCornerShape(22.dp),
                    )
                    .clickable { onChoose(index) }
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${route.durationMinutes} 分钟",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumeralStyle,
                    )
                    if (isRecommended && options.size > 1) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "推荐",
                            color = WearMapColors.OnBrand,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WearMapColors.Brand)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    WearGlyph(icon = WearIconType.ChevronRight, tint = WearMapColors.Brand, size = 15.dp)
                }
                Text(
                    if (route.mode == RouteMode.Transit) route.summary
                    else if (options.size == 1) "${formatDistance(route.distanceMeters.toDouble())} · 点按预览路线"
                    else "方案 ${index + 1} · ${formatDistance(route.distanceMeters.toDouble())}",
                    color = WearMapColors.Brand,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    lineHeight = 14.5.sp,
                    overflow = TextOverflow.Ellipsis,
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
                        color = WearMapColors.TextSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        item(key = "back") {
            SecondaryPill("返回搜索", onBack, Modifier.fillMaxWidth(0.84f))
        }
    }
}

private fun RouteMode.toWearIcon(): WearIconType = when (this) {
    RouteMode.Walking -> WearIconType.Walk
    RouteMode.Cycling -> WearIconType.Bike
    RouteMode.Transit -> WearIconType.Transit
}

/** Public transit station-by-station itinerary with crisp numbered step badges. */
@Composable
fun TransitItineraryScreen(
    route: RoutePlan?,
    onViewMap: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(enabled = LocalScreenIsActive.current, onBack = onBack)
    if (route == null || route.mode != RouteMode.Transit) return
    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.CategorySubway, 0.16f),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 52.dp),
    ) {
        item(key = "header") {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("公交换乘", color = WearMapColors.CategorySubway, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    "${route.durationMinutes} 分钟 · ${route.summary}",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(0.88f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text("高德规划 · 换乘参考", color = WearMapColors.TextSecondary, fontSize = 10.sp)
            }
        }
        item(key = "overview") {
            PrimaryPill("查看路线地图", onViewMap, Modifier.fillMaxWidth(0.90f), icon = WearIconType.Map)
        }
        itemsIndexed(
            route.steps.filter { it.maneuver != Maneuver.Arrive },
            key = { _, step -> step.id },
        ) { index, step ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(WearMapColors.Surface)
                    .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(WearMapColors.Brand.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${index + 1}",
                        color = WearMapColors.Brand,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumeralStyle,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        step.roadName.ifBlank { "步行路段" },
                        color = WearMapColors.Brand,
                        fontSize = 11.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        step.instruction,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
        item(key = "back") { SecondaryPill("返回方案", onBack, Modifier.fillMaxWidth(0.82f)) }
    }
}
