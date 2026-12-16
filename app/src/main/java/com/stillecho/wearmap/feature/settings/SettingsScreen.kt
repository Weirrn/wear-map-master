package com.stillecho.wearmap.feature.settings

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.SettingsState
import com.stillecho.wearmap.ui.components.PageHeading
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.ScaledListItem
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.theme.WearMapColors

private data class SettingItem(
    val title: String,
    val subtitle: String,
    val value: String,
    val onClick: () -> Unit,
)

@Composable
fun SettingsScreen(
    settings: SettingsState,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    onPreviewAod: () -> Unit,
    onCycleGps: () -> Unit,
) {
    val items = listOf(
        SettingItem("导航时自动记录", "开始导航时同步启动轨迹", onOff(settings.autoRecordDuringNavigation)) {
            onUpdate { it.copy(autoRecordDuringNavigation = !it.autoRecordDuringNavigation) }
        },
        SettingItem("到达后询问保存", "不自动丢弃或结束轨迹", onOff(settings.askToSaveOnArrival)) {
            onUpdate { it.copy(askToSaveOnArrival = !it.askToSaveOnArrival) }
        },
        SettingItem("语音提示", "逐向导航语音开关", onOff(settings.voicePromptEnabled)) {
            onUpdate { it.copy(voicePromptEnabled = !it.voicePromptEnabled) }
        },
        SettingItem("转弯震动", "提前与临近转弯震动", onOff(settings.turnHapticsEnabled)) {
            onUpdate { it.copy(turnHapticsEnabled = !it.turnHapticsEnabled) }
        },
        SettingItem("偏航震动", "偏离路线时长震动", onOff(settings.offRouteHapticsEnabled)) {
            onUpdate { it.copy(offRouteHapticsEnabled = !it.offRouteHapticsEnabled) }
        },
        SettingItem("地图自动恢复", "自由查看 5 秒后回到导航", onOff(settings.autoReturnMap)) {
            onUpdate { it.copy(autoReturnMap = !it.autoReturnMap) }
        },
        SettingItem("默认地图方向", "点击切换方向模式", settings.defaultMapOrientation.label()) {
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
        SettingItem("距离单位", "MVP 预留英制切换", if (settings.useMetricUnits) "公制" else "英制") {
            onUpdate { it.copy(useMetricUnits = !it.useMetricUnits) }
        },
        SettingItem("速度或配速", "记录页主数据显示方式", if (settings.showPaceInsteadOfSpeed) "配速" else "速度") {
            onUpdate { it.copy(showPaceInsteadOfSpeed = !it.showPaceInsteadOfSpeed) }
        },
        SettingItem("默认活动", "开始记录时的默认类型", settings.defaultActivityType.label) {
            onUpdate { it.copy(defaultActivityType = it.defaultActivityType.next()) }
        },
        SettingItem("AOD 显示", "导航和记录低功耗信息", onOff(settings.aodEnabled)) {
            onUpdate { it.copy(aodEnabled = !it.aodEnabled) }
        },
        SettingItem("预览 AOD", "查看当前任务的简化界面", "打开", onPreviewAod),
    )
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    RotaryScalingColumn(state = listState) {
        item { PageHeading("设置", "所有设置保存在 DataStore") }
        itemsIndexed(items) { index, item ->
            ScaledListItem(index + 1, listState) {
                WearCard(
                    title = item.title,
                    subtitle = item.subtitle,
                    symbol = "●",
                    accent = if (item.value == "关") WearMapColors.TextMuted else WearMapColors.Brand,
                    trailing = item.value,
                    onClick = item.onClick,
                )
            }
        }
    }
}

private fun onOff(value: Boolean) = if (value) "开" else "关"

private fun MapOrientation.label() = if (this == MapOrientation.HeadingUp) "行进朝上" else "正北朝上"

private fun ActivityType.next(): ActivityType {
    val values = ActivityType.entries
    return values[(ordinal + 1) % values.size]
}
