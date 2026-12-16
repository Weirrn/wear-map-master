package com.stillecho.wearmap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.stillecho.wearmap.navigation.SdkState

@Composable
fun HomeScreen(
    sdkState: SdkState,
    onOpenMap: () -> Unit,
    onOpenNavigation: () -> Unit,
    onOpenTracking: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF242438), Color(0xFF090A0F)),
                    radius = 430f,
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "WearMap",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = "独立手表地图",
                color = Color(0xFFAAAABC),
                fontSize = 8.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(5.dp))
            HomeAction(
                symbol = "⌖",
                title = "地图",
                subtitle = "浏览与选择位置",
                accent = Color(0xFF63D7FF),
                onClick = onOpenMap,
            )
            Spacer(Modifier.height(3.dp))
            HomeAction(
                symbol = "➜",
                title = "步行导航",
                subtitle = "长按地图设置终点",
                accent = Color(0xFFB9A4FF),
                onClick = onOpenNavigation,
            )
            Spacer(Modifier.height(3.dp))
            HomeAction(
                symbol = "●",
                title = "轨迹",
                subtitle = "记录与历史回看",
                accent = Color(0xFF7BE3AD),
                onClick = onOpenTracking,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (sdkState == SdkState.Ready) "地图服务已就绪" else "地图服务初始化中",
                color = if (sdkState == SdkState.Ready) Color(0xFF7BE3AD) else Color(0xFFFFCA75),
                fontSize = 8.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HomeAction(
    symbol: String,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF252632).copy(alpha = 0.94f))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = symbol, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Column(
            modifier = Modifier.padding(start = 7.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(text = subtitle, color = Color(0xFFAAAABC), fontSize = 7.sp, maxLines = 1)
        }
    }
}
