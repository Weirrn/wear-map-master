package com.stillecho.wearmap.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.ui.components.PulsingStatusDot
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.WearSectionLabel
import com.stillecho.wearmap.ui.components.WearTopClock
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.ui.theme.wearAuraBackground

/** Aurora Compass launch hub: glanceable live status, clear hero actions, playful nearby shortcuts. */
@Composable
fun LaunchHomeScreen(
    isNavigating: Boolean,
    isRecording: Boolean,
    onOpenMap: () -> Unit,
    onSearch: () -> Unit,
    onCategory: (String) -> Unit,
    onContinueNavigation: () -> Unit,
    onContinueRecording: () -> Unit,
    onStartRecording: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
) {
    val listState = rememberLazyListState()
    val heroAccent = when {
        isNavigating -> WearMapColors.Navigation
        isRecording -> WearMapColors.Record
        else -> WearMapColors.Brand
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .wearAuraBackground(accent = heroAccent, intensity = 0.24f),
    ) {
        RotaryScalingColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 44.dp),
        ) {
            // Active sessions always surface at the very top for instant 1-tap return.
            if (isNavigating) {
                item(key = "live-nav") {
                    LiveSessionBanner(
                        title = "继续导航",
                        subtitle = "点按返回路线指引",
                        accent = WearMapColors.Navigation,
                        onClick = onContinueNavigation,
                    )
                }
            }
            if (isRecording) {
                item(key = "live-rec") {
                    LiveSessionBanner(
                        title = "继续记录",
                        subtitle = "轨迹记录进行中",
                        accent = WearMapColors.Record,
                        onClick = onContinueRecording,
                    )
                }
            }

            // Hero dual action: Map Explore (vibrant aurora pill) + Go/Search (frosted pill).
            item(key = "hero-actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1.22f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(27.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(WearMapColors.Brand, WearMapColors.BrandBright),
                                ),
                            )
                            .semantics { contentDescription = "打开地图" }
                            .clickable(onClick = onOpenMap)
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WearGlyph(icon = WearIconType.Map, tint = WearMapColors.OnBrand, size = 20.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "地图",
                            color = WearMapColors.OnBrand,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(27.dp))
                            .background(WearMapColors.SurfaceRaised)
                            .border(0.85.dp, WearMapColors.Brand.copy(alpha = 0.25f), RoundedCornerShape(27.dp))
                            .semantics { contentDescription = "搜索目的地" }
                            .clickable(onClick = onSearch)
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WearGlyph(icon = WearIconType.Search, tint = WearMapColors.Brand, size = 18.dp)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "去哪",
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }

            item(key = "nearby-title") {
                WearSectionLabel("附近探索")
            }
            item(key = "nearby-row-1") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    NearbyCategoryChip(
                        label = "餐厅",
                        icon = WearIconType.Food,
                        accent = WearMapColors.CategoryFood,
                        modifier = Modifier.weight(1f),
                        onClick = { onCategory("餐厅") },
                    )
                    NearbyCategoryChip(
                        label = "便利店",
                        icon = WearIconType.Shop,
                        accent = WearMapColors.CategoryShop,
                        modifier = Modifier.weight(1f),
                        onClick = { onCategory("便利店") },
                    )
                }
            }
            item(key = "nearby-row-2") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    NearbyCategoryChip(
                        label = "咖啡",
                        icon = WearIconType.Coffee,
                        accent = WearMapColors.CategoryCoffee,
                        modifier = Modifier.weight(1f),
                        onClick = { onCategory("咖啡") },
                    )
                    NearbyCategoryChip(
                        label = "地铁站",
                        icon = WearIconType.Subway,
                        accent = WearMapColors.CategorySubway,
                        modifier = Modifier.weight(1f),
                        onClick = { onCategory("地铁站") },
                    )
                }
            }

            item(key = "tools-title") {
                WearSectionLabel("轨迹与设置")
            }
            if (!isRecording) {
                item(key = "start-rec") {
                    WearCard(
                        title = "记录轨迹",
                        subtitle = "步行、跑步、骑行或徒步",
                        icon = WearIconType.RecordDot,
                        accent = WearMapColors.Record,
                        showChevron = true,
                        onClick = onStartRecording,
                    )
                }
            }
            item(key = "history") {
                WearCard(
                    title = "历史轨迹",
                    icon = WearIconType.History,
                    accent = WearMapColors.Brand,
                    showChevron = true,
                    onClick = onHistory,
                )
            }
            item(key = "settings") {
                WearCard(
                    title = "设置",
                    icon = WearIconType.Settings,
                    accent = WearMapColors.TextSecondary,
                    showChevron = true,
                    onClick = onSettings,
                )
            }
        }

        // Subtle top fade + pinned clock so scrolled content never collides with time.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(30.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent),
                    ),
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            WearTopClock(modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun LiveSessionBanner(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PulsingStatusDot(color = accent, active = true, size = 8.dp)
        Spacer(Modifier.width(8.dp))
        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                color = accent,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
        }
        WearGlyph(icon = WearIconType.ChevronRight, tint = accent, size = 15.dp)
    }
}

@Composable
private fun NearbyCategoryChip(
    label: String,
    icon: WearIconType,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(WearMapColors.Surface)
            .border(0.75.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(23.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            WearGlyph(icon = icon, tint = accent, size = 13.dp)
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
