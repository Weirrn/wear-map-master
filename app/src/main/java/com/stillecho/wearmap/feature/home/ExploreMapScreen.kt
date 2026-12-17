package com.stillecho.wearmap.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.BuildConfig
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.ui.components.PulsingStatusDot
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.WearTopClock
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.MapActionCircle
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.ui.theme.WearMapColors

/** Clean full-screen map companion with frosted clock, breathing GPS pill, and tactile locate button. */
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

    Box(
        Modifier
            .fillMaxSize()
            .onRotaryScrollEvent(rotary)
            .focusRequester(focus)
            .focusable(),
    ) {
        MapControls(onClose = onClose, closeAtCenter = true) {
            WearTopClock(
                withPillBackdrop = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 5.dp),
            )

            MapActionCircle(
                icon = WearIconType.Locate,
                tint = WearMapColors.Brand,
                label = "回到当前位置",
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp),
                onClick = {
                    if (locationPermissionGranted) onReturnToUser() else onRequestLocationPermission()
                },
            )

            if (!locationPermissionGranted || (!session.location.isFresh() &&
                    (!BuildConfig.EMULATOR_UI_MODE || session.location.errorMessage != null))) {
                val isError = session.location.errorMessage != null || !locationPermissionGranted
                val status = if (!locationPermissionGranted) "允许定位"
                else session.location.errorMessage?.let { "$it · 点按重试" }
                    ?: if (session.location.hasFix) "定位已过期" else "正在定位…"
                val dotColor = if (isError) WearMapColors.Warning else WearMapColors.Brand

                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 34.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(WearMapColors.SurfaceGlass)
                        .border(0.75.dp, dotColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .clickable {
                            if (locationPermissionGranted) onReturnToUser() else onRequestLocationPermission()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PulsingStatusDot(color = dotColor, active = !isError, size = 6.dp)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = status,
                        color = dotColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
