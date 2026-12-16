package com.stillecho.wearmap.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.theme.WearMapColors
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.wear.compose.foundation.LocalScreenIsActive

/** Phase 1: Google Maps-inspired launch hub. No MapView overlay or fake place results. */
@Composable
fun LaunchHomeScreen(
    isNavigating: Boolean,
    isRecording: Boolean,
    onOpenMap: () -> Unit,
    onSearch: () -> Unit,
    onCategory: (String) -> Unit,
    onContinueNavigation: () -> Unit,
    onContinueRecording: () -> Unit,
    onStartRecording: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
) {
    val active = LocalScreenIsActive.current
    val clock = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var now by remember { mutableStateOf(LocalTime.now().format(clock)) }
    LaunchedEffect(active) {
        while (active) {
            now = LocalTime.now().format(clock)
            delay(30_000)
        }
    }
    val listState = rememberLazyListState()
    RotaryScalingColumn(
        modifier = Modifier.background(Color.Black),
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 35.dp),
    ) {
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(now, fontSize = 14.sp, color = Color.White)
            }
        }
        // 主操作与次操作并排：地图用更大的品牌色面，搜索用低对比深色面。
        item {
            Row(
                Modifier.fillMaxWidth().height(66.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.weight(1f).height(60.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(WearMapColors.Brand)
                        .semantics { contentDescription = "打开地图" }
                        .clickable(onClick = onOpenMap),
                    contentAlignment = Alignment.Center,
                ) {
                    MapLaunchGlyph()
                }
                Box(
                    Modifier.size(56.dp).clip(CircleShape)
                        .background(Color(0xFF263E43))
                        .semantics { contentDescription = "搜索目的地" }
                        .clickable(onClick = onSearch),
                    contentAlignment = Alignment.Center,
                ) {
                    MapSearchGlyph()
                }
            }
        }
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("附近探索", color = Color(0xFFADCDD0), fontSize = 12.sp)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("餐厅", "便利店").forEach { category ->
                    Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp))
                        .background(Color(0xFF2A3B40)).clickable { onCategory(category) },
                        contentAlignment = Alignment.Center) {
                        Text(category, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("咖啡", "地铁站").forEach { category ->
                    Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp))
                        .background(Color(0xFF2A3B40)).clickable { onCategory(category) },
                        contentAlignment = Alignment.Center) {
                        Text(category, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
        if (isNavigating) item { WearCard("继续导航", onClick = onContinueNavigation) }
        if (isRecording) item { WearCard("继续记录", onClick = onContinueRecording) }
        else item { WearCard("记录轨迹", onClick = onStartRecording) }
        item { WearCard("历史轨迹", onClick = onHistory) }
        item { WearCard("设置", onClick = onSettings) }
    }
}

@Composable
private fun MapLaunchGlyph() {
    androidx.compose.foundation.Canvas(Modifier.size(33.dp)) {
        val color = Color(0xFF103940)
        val stroke = 2.2.dp.toPx()
        val w = size.width
        val h = size.height
        val points = listOf(
            androidx.compose.ui.geometry.Offset(.06f*w, .22f*h),
            androidx.compose.ui.geometry.Offset(.34f*w, .10f*h),
            androidx.compose.ui.geometry.Offset(.65f*w, .22f*h),
            androidx.compose.ui.geometry.Offset(.94f*w, .10f*h),
            androidx.compose.ui.geometry.Offset(.94f*w, .78f*h),
            androidx.compose.ui.geometry.Offset(.65f*w, .91f*h),
            androidx.compose.ui.geometry.Offset(.34f*w, .79f*h),
            androidx.compose.ui.geometry.Offset(.06f*w, .91f*h),
        )
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(points[0].x,points[0].y)
            points.drop(1).forEach { lineTo(it.x,it.y) }
            close()
        }
        drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        drawLine(color, points[1], points[6], stroke)
        drawLine(color, points[2], points[5], stroke)
    }
}

@Composable
private fun MapSearchGlyph() {
    androidx.compose.foundation.Canvas(Modifier.size(27.dp)) {
        val color = Color(0xFFC8ECF0)
        val stroke = 2.7.dp.toPx()
        drawCircle(color, radius = size.minDimension * .29f,
            center = androidx.compose.ui.geometry.Offset(size.width*.43f,size.height*.43f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        drawLine(color,
            androidx.compose.ui.geometry.Offset(size.width*.65f,size.height*.65f),
            androidx.compose.ui.geometry.Offset(size.width*.9f,size.height*.9f),stroke)
    }
}
