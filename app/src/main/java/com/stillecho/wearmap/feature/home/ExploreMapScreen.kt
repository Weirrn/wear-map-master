package com.stillecho.wearmap.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.BuildConfig
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.feature.home.MapControl
import com.stillecho.wearmap.feature.home.MapControlIcon
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Minimal full-screen map companion to the Google Maps-style launch hub. */
@Composable
fun ExploreMapScreen(
    session: JourneySession,
    locationPermissionGranted: Boolean,
    onZoom: (Float) -> Unit,
    onReturnToUser: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val screenActive = LocalScreenIsActive.current
    val rotary = rememberMapRotaryHandler(onZoom)
    LaunchedEffect(screenActive) { if (screenActive) focus.requestFocus() }

    val formatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var time by remember { mutableStateOf(LocalTime.now().format(formatter)) }
    LaunchedEffect(screenActive) {
        while (screenActive) {
            time = LocalTime.now().format(formatter)
            delay(30_000)
        }
    }

    Box(
        Modifier.fillMaxSize()
            .onRotaryScrollEvent(rotary)
            .focusRequester(focus)
            .focusable(),
    ) {
        MapControls(onClose = onClose, closeAtCenter = true) {
            Text(
                time, color = Color.White, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 3.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xDD000000))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            )
            MapControl(
                "回到当前位置", MapControlIcon.Locate,
                Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
            ) {
                if (locationPermissionGranted) onReturnToUser() else onRequestLocationPermission()
            }
            if (!locationPermissionGranted || (!session.location.isFresh() &&
                (!BuildConfig.EMULATOR_UI_MODE || session.location.errorMessage != null))) {
                val status = if (!locationPermissionGranted) "允许定位"
                    else session.location.errorMessage?.let { "$it · 点按重试" }
                        ?: if (session.location.hasFix) "定位已过期" else "正在定位…"
                Text(
                    status, color = Color(0xFFA3EFFF), fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 32.dp)
                        .clip(RoundedCornerShape(12.dp)).background(Color(0xE6000000))
                        .clickable { if (locationPermissionGranted) onReturnToUser() else onRequestLocationPermission() }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
    }
}
