package com.stillecho.wearmap.feature.aod

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.ui.components.RoundScreen
import com.stillecho.wearmap.ui.components.TurnArrow
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.formatDuration
import com.stillecho.wearmap.ui.theme.TabularNumeralStyle
import com.stillecho.wearmap.ui.theme.WearMapColors

/** Ultra-clean OLED-safe ambient screen with tabular numerals and high contrast. */
@Composable
fun JourneyAodScreen(session: JourneySession) {
    RoundScreen {
        if (session.isNavigating) {
            val step = session.navigation.currentStep
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TurnArrow(
                    maneuver = step?.maneuver ?: Maneuver.Straight,
                    modifier = Modifier.size(54.dp),
                    color = Color.White,
                )
                Text(
                    text = formatDistance((step?.distanceMeters ?: 0).toDouble()),
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumeralStyle,
                )
                Text(
                    text = step?.roadName?.ifBlank { "沿路线前行" } ?: "导航中",
                    color = WearMapColors.TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (session.isRecording) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "● 记录中",
                        color = WearMapColors.TextMuted,
                        fontSize = 10.sp,
                    )
                }
            }
        } else if (session.isRecording) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (session.recording.phase == RecordingPhase.Paused) "已暂停" else "● 记录中",
                    color = WearMapColors.TextMuted,
                    fontSize = 11.sp,
                )
                Text(
                    text = formatDuration(session.recording.durationSeconds),
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    style = TabularNumeralStyle,
                )
                Text(
                    text = formatDistance(session.recording.distanceMeters),
                    color = WearMapColors.TextSecondary,
                    fontSize = 17.sp,
                    style = TabularNumeralStyle,
                )
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WearGlyph(icon = WearIconType.Aod, tint = WearMapColors.TextMuted, size = 28.dp)
                Spacer(Modifier.height(8.dp))
                Text("暂无进行中任务", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "开始导航或记录后\n息屏将显示低功耗指引",
                    color = WearMapColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
