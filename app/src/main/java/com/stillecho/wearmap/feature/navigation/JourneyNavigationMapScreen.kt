package com.stillecho.wearmap.feature.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.NavigationPhase
import com.stillecho.wearmap.ui.components.PulsingStatusDot
import com.stillecho.wearmap.ui.components.TurnArrow
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.MapActionCircle
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.ui.theme.TabularNumeralStyle
import com.stillecho.wearmap.ui.theme.WearMapColors

/**
 * Glanceable AMap navigation map:
 * - TOP hero pill puts Turn Arrow + Next Distance + Road Name at instant wrist-raise focus.
 * - BOTTOM compact pill displays ETA and opens navigation options.
 * - LEFT button uses a clear turn-list icon (switching to instruction view without ending navigation).
 */
@Composable
fun JourneyNavigationMapScreen(
    session: JourneySession,
    onZoom: (Float) -> Unit,
    onLocate: () -> Unit,
    onClose: () -> Unit,
    onMore: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val screenActive = LocalScreenIsActive.current
    val rotary = rememberMapRotaryHandler(onZoom)
    val navigation = session.navigation
    val paused = navigation.phase == NavigationPhase.Paused
    val rerouting = navigation.phase == NavigationPhase.Rerouting || navigation.isOffRoute
    val minutes = ((navigation.remainingSeconds.toLong() + 59L) / 60L).coerceAtLeast(0L)
    val remaining = if (minutes >= 60) "${minutes / 60}时${minutes % 60}分" else "${minutes}分钟"
    val step = navigation.currentStep
    val accent = when {
        rerouting -> WearMapColors.Danger
        paused -> WearMapColors.Paused
        else -> WearMapColors.Navigation
    }
    LaunchedEffect(screenActive) { if (screenActive) focus.requestFocus() }

    Box(
        Modifier
            .fillMaxSize()
            .onRotaryScrollEvent(rotary)
            .focusRequester(focus)
            .focusable(),
    ) {
        MapControls(
            onClose = onClose,
            closeAtCenter = true,
            closeIcon = WearIconType.ListView,
        ) {
            // TOP HERO: High-contrast turn-by-turn guidance pill for 1-second glanceability.
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .fillMaxWidth(0.76f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(1.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (paused) {
                        WearGlyph(icon = WearIconType.Pause, tint = accent, size = 16.dp)
                    } else {
                        TurnArrow(
                            maneuver = if (rerouting) Maneuver.OffRoute else step?.maneuver ?: Maneuver.Straight,
                            modifier = Modifier.size(24.dp),
                            color = accent,
                        )
                    }
                }
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = when {
                            paused -> "Ⅱ  导航已暂停"
                            rerouting -> "正在重新规划"
                            step != null -> "${formatDistance(step.distanceMeters.toDouble())} · ${step.roadName}"
                            else -> "沿路线前行"
                        },
                        color = if (rerouting || paused) accent else Color.White,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumeralStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            paused -> "已暂停"
                            rerouting -> "重新规划路线…"
                            !session.location.isFresh() -> "等待定位更新"
                            else -> step?.instruction ?: "等待路线更新"
                        },
                        color = WearMapColors.TextSecondary,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // RIGHT: Camera follow / compass re-center button.
            val following = session.map.cameraMode == MapCameraState.FollowNavigation
            MapActionCircle(
                icon = if (following) WearIconType.Compass else WearIconType.Locate,
                tint = if (following) WearMapColors.Navigation else WearMapColors.Warning,
                label = "导航定位与方向",
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp),
                onClick = onLocate,
            )

            // BOTTOM: Compact ETA + Navigation Options pill.
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .fillMaxWidth(0.70f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.85.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(22.dp))
                    .clickable(onClick = onMore)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (session.isRecording) {
                    PulsingStatusDot(color = WearMapColors.Record, active = true, size = 6.dp)
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = if (following) "$remaining · ${navigation.estimatedArrival}"
                    else "自由查看 · $remaining",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TabularNumeralStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(WearMapColors.Brand.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    WearGlyph(icon = WearIconType.More, tint = WearMapColors.Brand, size = 13.dp)
                }
            }
        }
    }
}
