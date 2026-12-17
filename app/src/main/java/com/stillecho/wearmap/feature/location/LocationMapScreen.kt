package com.stillecho.wearmap.feature.location

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.unit.dp
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.ui.components.GpsBadge
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.ui.theme.WearMapColors

@Composable
fun LocationMapScreen(
    session: JourneySession,
    onPan: () -> Unit,
    onZoom: (Float) -> Unit,
    onReturnToUser: () -> Unit,
    onCycleGps: () -> Unit,
    onBack: () -> Unit,
) {
    val requester = remember { FocusRequester() }
    val rotaryZoomHandler = rememberMapRotaryHandler(onZoom)
    LaunchedEffect(Unit) { requester.requestFocus() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent(rotaryZoomHandler)
            .focusRequester(requester)
            .focusable(),
    ) {
        if (session.map.isRenderingEnabled) {
            SimulatedMap(
                routeVisible = false,
                trackVisible = false,
                zoomLevel = session.map.zoomLevel,
                modifier = Modifier.fillMaxSize(),
                onPan = onPan,
                currentLocation = session.location.point,
                followUser = session.map.cameraMode == MapCameraState.FollowNavigation,
                bearingDegrees = session.location.bearingDegrees,
                headingUp = session.map.orientation == MapOrientation.HeadingUp,
            )
        }
        MapControls(onClose = onBack, closeAtCenter = true) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .clickable(onClick = onCycleGps),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GpsBadge(session.location.gpsState, session.location.accuracyMeters)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SecondaryPill(
                    text = "回到当前位置",
                    onClick = onReturnToUser,
                    accent = WearMapColors.Brand,
                    icon = WearIconType.Locate,
                )
            }
        }
    }
}
