package com.stillecho.wearmap.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.WearTopClock
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.MapActionCircle
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.ui.theme.wearAuraBackground

/** Map-first home companion with frosted controls and crisp vector menu overlay. */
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

    Box(
        Modifier
            .fillMaxSize()
            .onRotaryScrollEvent { if (!menu) rotary(it) else false }
            .focusRequester(focus)
            .focusable(),
    ) {
        MapControls(onClose = onClose, handleBack = !menu) {
            WearTopClock(
                withPillBackdrop = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp),
            )
            MapControl(
                "搜索目的地",
                MapControlIcon.Search,
                Modifier.align(Alignment.CenterStart).padding(start = 8.dp),
                onOpenDestination,
            )
            MapControl(
                "回到当前位置",
                MapControlIcon.Locate,
                Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
            ) {
                if (locationPermissionGranted) onReturnToUser() else onRequestLocationPermission()
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.75.dp, WearMapColors.Brand.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                    .clickable { menu = true }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
                Text(
                    if (session.isNavigating) "继续导航" else if (session.isRecording) "正在记录" else "更多",
                    color = WearMapColors.Brand,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (!locationPermissionGranted) {
                Text(
                    "允许定位",
                    color = WearMapColors.Warning,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 34.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(WearMapColors.SurfaceGlass)
                        .border(0.75.dp, WearMapColors.Warning.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onRequestLocationPermission)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            } else if (!session.location.isFresh() &&
                (!com.stillecho.wearmap.BuildConfig.EMULATOR_UI_MODE || session.location.errorMessage != null)) {
                Text(
                    session.location.errorMessage?.let { "$it · 点按重试" }
                        ?: if (session.location.hasFix) "定位已过期 · 等待更新" else "正在定位…",
                    color = WearMapColors.Brand,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 34.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(WearMapColors.SurfaceGlass)
                        .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onReturnToUser)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        if (menu) {
            Box(Modifier.fillMaxSize().wearAuraBackground(WearMapColors.Brand, 0.20f)) {
                RotaryScalingColumn(
                    state = menuScroll,
                    active = menu && screenActive,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 42.dp),
                ) {
                    if (session.isNavigating) {
                        item(key = "navigation") {
                            WearCard("继续导航", icon = WearIconType.Compass, accent = WearMapColors.Navigation, showChevron = true, onClick = onContinueNavigation)
                        }
                    }
                    item(key = "recording") {
                        WearCard(
                            title = if (session.isRecording) "继续记录" else "记录轨迹",
                            icon = WearIconType.RecordDot,
                            accent = WearMapColors.Record,
                            showChevron = true,
                            onClick = { if (session.isRecording) onContinueRecording() else onStartRecording() },
                        )
                    }
                    item(key = "history") {
                        WearCard("历史轨迹", icon = WearIconType.History, accent = WearMapColors.Brand, showChevron = true, onClick = onOpenHistory)
                    }
                    item(key = "settings") {
                        WearCard("设置", icon = WearIconType.Settings, accent = WearMapColors.TextSecondary, showChevron = true, onClick = onOpenSettings)
                    }
                    item(key = "back") { SecondaryPill("返回地图", { menu = false }) }
                }
            }
        }
    }
}

enum class MapControlIcon { Search, Locate, Close }

/** Unified frosted circular map control backed by crisp vector WearGlyph. */
@Composable
fun MapControl(label: String, icon: MapControlIcon, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val glyph = when (icon) {
        MapControlIcon.Search -> WearIconType.Search
        MapControlIcon.Locate -> WearIconType.Locate
        MapControlIcon.Close -> WearIconType.Close
    }
    val tint = if (icon == MapControlIcon.Close) Color.White else WearMapColors.Brand
    MapActionCircle(
        icon = glyph,
        tint = tint,
        label = label,
        modifier = modifier,
        onClick = onClick,
    )
}
