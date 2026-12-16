package com.stillecho.wearmap.feature.destination

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.theme.WearMapColors

/** Google Maps-style destination details. Only real AMap data, no fabricated ETA or modes. */
@Composable
fun PlaceDetailScreen(
    place: Destination?,
    loading: Boolean,
    planning: Boolean,
    onPlan: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (loading || planning) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(24.dp),
            ) {
                Text(if (planning) "正在查询出行方案…" else "正在加载地点…",
                    color = WearMapColors.Brand, fontSize = 14.sp, textAlign = TextAlign.Center)
                Text("请稍候", color = WearMapColors.TextSecondary, fontSize = 11.sp)
            }
        } else {
            RotaryScalingColumn(
                contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = 26.dp, bottom = 51.dp),
            ) {
                item(key = "type") {
                    Text("地点详情", color = WearMapColors.TextSecondary, fontSize = 11.sp)
                }
                item(key = "name") {
                    Text(place?.name ?: "地点暂不可用", modifier = Modifier.fillMaxWidth(0.84f), color = Color.White,
                        fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center, maxLines = 3,
                        overflow = TextOverflow.Ellipsis)
                }
                if (place != null) {
                    item(key = "address") {
                        Text(place.address.ifBlank { "地址信息暂不可用" },
                            modifier = Modifier.fillMaxWidth(0.85f), maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            color = WearMapColors.TextSecondary, fontSize = 12.sp,
                            lineHeight = 16.sp, textAlign = TextAlign.Center)
                    }
                    item(key = "action") {
                        PrimaryPill("选择出行方式", onPlan, Modifier.fillMaxWidth(0.90f))
                    }
                    item(key = "hint") {
                        Text("步行 · 骑行 · 公交地铁", modifier = Modifier.fillMaxWidth(0.80f),
                            color = WearMapColors.TextMuted, fontSize = 10.sp,
                            textAlign = TextAlign.Center)
                    }
                }
                item(key = "back") {
                    SecondaryPill("返回搜索", onBack, Modifier.fillMaxWidth(0.84f))
                }
            }
        }
    }
}
