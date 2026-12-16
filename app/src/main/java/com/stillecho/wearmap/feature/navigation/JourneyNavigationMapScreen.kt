package com.stillecho.wearmap.feature.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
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
import androidx.wear.compose.material3.Text
import androidx.wear.compose.foundation.LocalScreenIsActive
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.NavigationPhase
import com.stillecho.wearmap.feature.home.MapControl
import com.stillecho.wearmap.feature.home.MapControlIcon
import com.stillecho.wearmap.ui.components.TurnArrow
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.ui.theme.WearMapColors

/** Shared AMap navigation map: real route/ETA, concise glanceable controls, no separate map engine. */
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
    LaunchedEffect(screenActive) { if (screenActive) focus.requestFocus() }

    Box(Modifier.fillMaxSize().onRotaryScrollEvent(rotary).focusRequester(focus).focusable()) {
        // Center-left X is distinct from the left-edge drag; closing this page never ends navigation.
        MapControls(onClose = onClose, closeAtCenter = true) {
            Text(
                when {
                    paused -> "Ⅱ  导航已暂停"
                    rerouting -> "正在重新规划"
                    else -> "${remaining} · ${navigation.estimatedArrival} 到达"
                },
                color = if (rerouting) WearMapColors.Danger else WearMapColors.Brand,
                fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 7.dp).fillMaxWidth(0.68f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xE7111C22))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
            )

            MapControl("导航定位与方向", MapControlIcon.Locate,
                Modifier.align(Alignment.CenterEnd).padding(end = 8.dp), onLocate)

            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 9.dp).fillMaxWidth(0.74f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xEE15232B))
                    .clickable(onClick = onMore)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (step != null) {
                        TurnArrow(step.maneuver, Modifier.size(30.dp), WearMapColors.Brand)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                paused -> "已暂停"
                                rerouting -> "重新规划路线…"
                                step != null -> "${formatDistance(step.distanceMeters.toDouble())} · ${step.roadName}"
                                else -> "等待转向提示"
                            },
                            color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (session.location.isFresh()) step?.instruction ?: "等待路线更新" else "正在等待定位更新",
                            color = WearMapColors.TextSecondary, fontSize = 9.sp,
                            maxLines = 2, lineHeight = 11.sp, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    if (session.map.cameraMode == MapCameraState.FollowNavigation) "导航选项  ·  点按"
                    else "自由查看  ·  点按打开选项",
                    color = WearMapColors.Brand, fontSize = 9.sp,
                )
            }
        }
    }
}
