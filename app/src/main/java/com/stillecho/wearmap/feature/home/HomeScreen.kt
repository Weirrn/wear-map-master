package com.stillecho.wearmap.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.wear.compose.material3.Text
import androidx.wear.compose.foundation.LocalScreenIsActive
import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.ui.components.*
import com.stillecho.wearmap.ui.map.MapControls
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** 地图直接作为主页；悬浮控件参考实测地图页，功能菜单保留既有轨迹能力。 */
@Composable
fun HomeScreen(
    session: JourneySession,
    locationPermissionGranted: Boolean,
    onContinueNavigation: () -> Unit,
    onContinueRecording: () -> Unit,
    onOpenDestination: () -> Unit,
    onStartRecording: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onZoom: (Float) -> Unit,
    onReturnToUser: () -> Unit,
    onMenuCoveredMap: (Boolean) -> Unit = {},
    onClose: () -> Unit = {},
) {
    var menu by remember { mutableStateOf(false) }
    val menuScroll = rememberLazyListState()
    val latestMenuCovered by rememberUpdatedState(onMenuCoveredMap)
    SideEffect { latestMenuCovered(menu) }
    DisposableEffect(Unit) { onDispose { latestMenuCovered(false) } }
    val focus = remember { FocusRequester() }
    val screenActive = LocalScreenIsActive.current
    LaunchedEffect(screenActive) { if (!screenActive) menu = false }
    val rotary = rememberMapRotaryHandler(onZoom)
    LaunchedEffect(menu, screenActive) { if (!menu && screenActive) focus.requestFocus() }
    BackHandler(menu) { menu = false }
    Box(Modifier.fillMaxSize().onRotaryScrollEvent { if (!menu) rotary(it) else false }
        .focusRequester(focus).focusable()) {
        MapControls(onClose = onClose, handleBack = !menu) {
            HomeClock(screenActive, Modifier.align(Alignment.TopCenter))
            MapControl("搜索目的地", MapControlIcon.Search, Modifier.align(Alignment.CenterStart).padding(start = 8.dp), onOpenDestination)
            MapControl("回到当前位置", MapControlIcon.Locate, Modifier.align(Alignment.CenterEnd).padding(end = 8.dp)) {
                if (locationPermissionGranted) onReturnToUser() else onRequestLocationPermission()
            }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                .clip(RoundedCornerShape(24.dp)).background(Color(0xED182025)).clickable { menu = true }
                .padding(horizontal = 16.dp, vertical = 9.dp)) {
                Text(if (session.isNavigating) "继续导航" else if (session.isRecording) "正在记录" else "更多", color = Color(0xFFA3EFFF), fontSize = 12.sp)
            }
            if (!locationPermissionGranted) {
                Text("允许定位", color = Color(0xFFA3EFFF), fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 32.dp)
                        .clip(RoundedCornerShape(12.dp)).background(Color.Black).clickable(onClick = onRequestLocationPermission)
                        .padding(horizontal = 10.dp, vertical = 5.dp))
            } else if (!session.location.isFresh() &&
                (!com.stillecho.wearmap.BuildConfig.EMULATOR_UI_MODE || session.location.errorMessage != null)) {
                Text(session.location.errorMessage?.let { "$it · 点按重试" }
                    ?: if (session.location.hasFix) "定位已过期 · 等待更新" else "正在定位…",
                    color = Color(0xFFA3EFFF), fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 32.dp)
                        .clip(RoundedCornerShape(12.dp)).background(Color(0xDD000000))
                        .clickable(onClick = onReturnToUser).padding(horizontal = 9.dp, vertical = 5.dp))
            }
        }
        if (menu) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                RotaryScalingColumn(state = menuScroll, active = menu && screenActive, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 38.dp)) {
                    if (session.isNavigating) item(key = "navigation") { WearCard("继续导航", onClick = onContinueNavigation) }
                    item(key = "recording") { WearCard(if (session.isRecording) "继续记录" else "记录轨迹", onClick = { if (session.isRecording) onContinueRecording() else onStartRecording() }) }
                    item(key = "history") { WearCard("历史轨迹", onClick = onOpenHistory) }
                    item(key = "settings") { WearCard("设置", onClick = onOpenSettings) }
                    item(key = "back") { SecondaryPill("返回地图", { menu = false }) }
                }
            }
        }
    }
}

@Composable
private fun HomeClock(screenActive: Boolean, modifier: Modifier = Modifier) {
    val formatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var time by remember { mutableStateOf(LocalTime.now().format(formatter)) }
    LaunchedEffect(screenActive) {
        if (screenActive) {
            while (true) {
                time = LocalTime.now().format(formatter)
                delay(30_000)
            }
        }
    }
    Text(time, color = Color.White, fontSize = 12.sp,
        modifier = modifier.padding(top = 3.dp)
            .clip(RoundedCornerShape(20.dp)).background(Color(0xDD000000))
            .padding(horizontal = 9.dp, vertical = 2.dp))
}

enum class MapControlIcon { Search, Locate, Close }

/** 自绘矢量图标，避免字体符号在不同手表上产生尺寸和基线差异。 */
@Composable
fun MapControl(label: String, icon: MapControlIcon, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(40.dp).clip(CircleShape).background(Color(0xEC182025))
        .semantics { contentDescription = label }.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(24.dp)) {
            val color = if (icon == MapControlIcon.Close) Color.White else Color(0xFFA3C9FF)
            val stroke = 2.dp.toPx()
            when (icon) {
                MapControlIcon.Search -> {
                    drawCircle(color, size.width * .27f, Offset(size.width * .42f, size.height * .42f), style = Stroke(stroke))
                    drawLine(color, Offset(size.width * .62f, size.height * .62f), Offset(size.width * .86f, size.height * .86f), stroke)
                }
                MapControlIcon.Locate -> {
                    drawCircle(color, size.width * .32f, style = Stroke(stroke))
                    drawCircle(color, size.width * .12f)
                    drawLine(color, Offset(center.x, 0f), Offset(center.x, size.height * .17f), stroke)
                    drawLine(color, Offset(center.x, size.height * .83f), Offset(center.x, size.height), stroke)
                    drawLine(color, Offset(0f, center.y), Offset(size.width * .17f, center.y), stroke)
                    drawLine(color, Offset(size.width * .83f, center.y), Offset(size.width, center.y), stroke)
                }
                MapControlIcon.Close -> {
                    drawLine(color, Offset(size.width * .2f, size.height * .2f), Offset(size.width * .8f, size.height * .8f), stroke)
                    drawLine(color, Offset(size.width * .8f, size.height * .2f), Offset(size.width * .2f, size.height * .8f), stroke)
                }
            }
        }
    }
}
