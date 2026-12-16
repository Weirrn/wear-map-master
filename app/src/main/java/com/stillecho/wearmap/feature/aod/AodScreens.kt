package com.stillecho.wearmap.feature.aod

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.ui.components.RoundScreen
import com.stillecho.wearmap.ui.components.TurnArrow
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.formatDuration
import com.stillecho.wearmap.ui.theme.WearMapColors

@Composable
fun JourneyAodScreen(session: JourneySession) {
    RoundScreen {
        if (session.isNavigating) {
            val step = session.navigation.currentStep
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TurnArrow(step?.maneuver ?: com.stillecho.wearmap.domain.model.Maneuver.Straight, Modifier.size(56.dp), Color.White)
                Text(formatDistance((step?.distanceMeters ?: 0).toDouble()), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(step?.roadName ?: "导航中", color = WearMapColors.TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1)
                if (session.isRecording) {
                    Spacer(Modifier.size(5.dp))
                    Text("● 记录中", color = WearMapColors.BrandDim, fontSize = 8.sp)
                }
            }
        } else if (session.isRecording) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (session.recording.phase == RecordingPhase.Paused) "记录已暂停" else "● 记录中",
                    color = WearMapColors.BrandDim,
                    fontSize = 10.sp,
                )
                Spacer(Modifier.size(8.dp))
                Text(formatDuration(session.recording.durationSeconds), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(formatDistance(session.recording.distanceMeters), color = WearMapColors.TextSecondary, fontSize = 16.sp)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("暂无活动", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.size(6.dp))
                Text(
                    "开始导航或记录后显示低功耗信息",
                    color = WearMapColors.TextSecondary,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
