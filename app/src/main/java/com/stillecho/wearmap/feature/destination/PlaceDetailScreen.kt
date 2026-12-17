package com.stillecho.wearmap.feature.destination

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.PulsingStatusDot
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.ui.theme.wearAuraBackground

/** Clean destination details with glowing pin header and clear planning CTA. */
@Composable
fun PlaceDetailScreen(
    place: Destination?,
    loading: Boolean,
    planning: Boolean,
    onPlan: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Box(
        Modifier
            .fillMaxSize()
            .wearAuraBackground(WearMapColors.Navigation, 0.20f),
        contentAlignment = Alignment.Center,
    ) {
        if (loading || planning) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(24.dp),
            ) {
                PulsingStatusDot(color = WearMapColors.Brand, active = true, size = 10.dp)
                Text(
                    if (planning) "正在查询出行方案…" else "正在加载地点…",
                    color = WearMapColors.Brand,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Text("请稍候", color = WearMapColors.TextSecondary, fontSize = 11.sp)
            }
        } else {
            RotaryScalingColumn(
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 50.dp),
            ) {
                item(key = "badge") {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(WearMapColors.Navigation.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        WearGlyph(icon = WearIconType.Pin, tint = WearMapColors.Navigation, size = 20.dp)
                    }
                }
                item(key = "name") {
                    Text(
                        place?.name ?: "地点暂不可用",
                        modifier = Modifier.fillMaxWidth(0.88f),
                        color = Color.White,
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (place != null) {
                    item(key = "address") {
                        Text(
                            place.address.ifBlank { "地址信息暂不可用" },
                            modifier = Modifier.fillMaxWidth(0.86f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            color = WearMapColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                    item(key = "action") {
                        PrimaryPill("选择出行方式", onPlan, Modifier.fillMaxWidth(0.92f), icon = WearIconType.Route)
                    }
                    item(key = "hint") {
                        Text(
                            "支持步行 · 骑行 · 公交地铁",
                            modifier = Modifier.fillMaxWidth(0.84f),
                            color = WearMapColors.TextMuted,
                            fontSize = 10.5.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                item(key = "back") {
                    SecondaryPill("返回搜索", onBack, Modifier.fillMaxWidth(0.84f))
                }
            }
        }
    }
}
