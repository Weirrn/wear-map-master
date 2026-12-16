package com.stillecho.wearmap.ui.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text

private val TrackingGreen = Color(0xFF1ED760)

@Composable
fun TrackingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF132019), Color(0xFF050606)),
                    radius = 360f,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "ACTIVITY",
                color = TrackingGreen,
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                maxLines = 1,
            )
            Text(
                text = "轨迹记录",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier
                    .width(132.dp)
                    .height(62.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xF20B0C0D))
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(TrackingGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "●",
                        color = Color.Black,
                        fontSize = 16.sp,
                    )
                }
                Column(modifier = Modifier.padding(start = 9.dp)) {
                    Text(
                        text = "00:00",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        text = "0 米 · 尚未开始",
                        color = Color(0xFFB7BAB8),
                        fontSize = 7.sp,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = "记录与历史功能正在接入",
                modifier = Modifier
                    .width(124.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFF242625))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                color = Color(0xFFD0D2D0),
                fontSize = 8.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "右滑返回地图",
                color = Color(0xFF7D817E),
                fontSize = 7.sp,
                maxLines = 1,
            )
        }
    }
}
