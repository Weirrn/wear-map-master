package com.stillecho.wearmap.feature.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.SettingsState
import com.stillecho.wearmap.feature.recording.accentColor
import com.stillecho.wearmap.feature.recording.wearIcon
import com.stillecho.wearmap.ui.components.PageHeading
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.WearSectionLabel
import com.stillecho.wearmap.ui.components.WearToggleCard
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.ui.theme.wearAuraBackground

@Composable
fun SettingsScreen(
    settings: SettingsState,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    onPreviewAod: () -> Unit,
    onCycleGps: () -> Unit,
) {
    val listState = rememberLazyListState()
    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.Brand, 0.16f),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 48.dp),
    ) {
        item(key = "heading") { PageHeading("设置", "自定义你的手表地图") }

        item(key = "sec-nav") { WearSectionLabel("导航与提醒") }
        item(key = "voice") {
            WearToggleCard(
                title = "语音提示",
                subtitle = "逐向导航播报",
                checked = settings.voicePromptEnabled,
                icon = WearIconType.Volume,
                accent = WearMapColors.Navigation,
                onToggle = { onUpdate { it.copy(voicePromptEnabled = !it.voicePromptEnabled) } },
            )
        }
        item(key = "turn-haptics") {
            WearToggleCard(
                title = "转弯震动",
                subtitle = "临近路口震动提醒",
                checked = settings.turnHapticsEnabled,
                icon = WearIconType.Vibrate,
                accent = WearMapColors.Navigation,
                onToggle = { onUpdate { it.copy(turnHapticsEnabled = !it.turnHapticsEnabled) } },
            )
        }
        item(key = "offroute-haptics") {
            WearToggleCard(
                title = "偏航震动",
                subtitle = "偏离路线时提醒",
                checked = settings.offRouteHapticsEnabled,
                icon = WearIconType.Vibrate,
                accent = WearMapColors.Warning,
                onToggle = { onUpdate { it.copy(offRouteHapticsEnabled = !it.offRouteHapticsEnabled) } },
            )
        }

        item(key = "sec-map") { WearSectionLabel("地图与显示") }
        item(key = "orientation") {
            WearCard(
                title = "默认地图朝向",
                subtitle = "点按切换视角",
                icon = WearIconType.Compass,
                accent = WearMapColors.Brand,
                trailing = settings.defaultMapOrientation.label(),
                onClick = {
                    onUpdate {
                        it.copy(
                            defaultMapOrientation = if (it.defaultMapOrientation == MapOrientation.HeadingUp) {
                                MapOrientation.NorthUp
                            } else {
                                MapOrientation.HeadingUp
                            },
                        )
                    }
                },
            )
        }
        item(key = "auto-return") {
            WearToggleCard(
                title = "地图自动回位",
                subtitle = "自由查看后回到导航",
                checked = settings.autoReturnMap,
                icon = WearIconType.Locate,
                accent = WearMapColors.Brand,
                onToggle = { onUpdate { it.copy(autoReturnMap = !it.autoReturnMap) } },
            )
        }
        item(key = "aod") {
            WearToggleCard(
                title = "息屏简显 (AOD)",
                subtitle = "低功耗显示关键指引",
                checked = settings.aodEnabled,
                icon = WearIconType.Aod,
                accent = WearMapColors.Brand,
                onToggle = { onUpdate { it.copy(aodEnabled = !it.aodEnabled) } },
            )
        }

        item(key = "sec-rec") { WearSectionLabel("运动与偏好") }
        item(key = "auto-rec") {
            WearToggleCard(
                title = "导航自动记录",
                subtitle = "开始导航时同步记录",
                checked = settings.autoRecordDuringNavigation,
                icon = WearIconType.RecordDot,
                accent = WearMapColors.Record,
                onToggle = { onUpdate { it.copy(autoRecordDuringNavigation = !it.autoRecordDuringNavigation) } },
            )
        }
        item(key = "ask-save") {
            WearToggleCard(
                title = "到达后询问保存",
                subtitle = "不自动丢弃轨迹",
                checked = settings.askToSaveOnArrival,
                icon = WearIconType.Check,
                accent = WearMapColors.Record,
                onToggle = { onUpdate { it.copy(askToSaveOnArrival = !it.askToSaveOnArrival) } },
            )
        }
        item(key = "default-activity") {
            WearCard(
                title = "默认运动类型",
                subtitle = "点按切换",
                icon = settings.defaultActivityType.wearIcon(),
                accent = settings.defaultActivityType.accentColor(),
                trailing = settings.defaultActivityType.label,
                onClick = { onUpdate { it.copy(defaultActivityType = it.defaultActivityType.next()) } },
            )
        }
        item(key = "pace-speed") {
            WearCard(
                title = "速度显示方式",
                subtitle = "记录页主指标",
                icon = WearIconType.Stats,
                accent = WearMapColors.Record,
                trailing = if (settings.showPaceInsteadOfSpeed) "配速" else "速度",
                onClick = { onUpdate { it.copy(showPaceInsteadOfSpeed = !it.showPaceInsteadOfSpeed) } },
            )
        }
        item(key = "units") {
            WearCard(
                title = "距离单位",
                subtitle = "公制或英制",
                icon = WearIconType.Route,
                accent = WearMapColors.Brand,
                trailing = if (settings.useMetricUnits) "公制" else "英制",
                onClick = { onUpdate { it.copy(useMetricUnits = !it.useMetricUnits) } },
            )
        }
        item(key = "preview-aod") {
            WearCard(
                title = "预览息屏样式",
                subtitle = "查看低功耗界面效果",
                icon = WearIconType.Aod,
                accent = WearMapColors.TextSecondary,
                showChevron = true,
                onClick = onPreviewAod,
            )
        }
    }
}

private fun MapOrientation.label() = if (this == MapOrientation.HeadingUp) "行进朝上" else "正北朝上"

private fun ActivityType.next(): ActivityType {
    val values = ActivityType.entries
    return values[(ordinal + 1) % values.size]
}
