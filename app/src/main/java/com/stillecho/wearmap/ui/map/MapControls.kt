package com.stillecho.wearmap.ui.map

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.LocalScreenIsActive

val LocalMapControlsVisible = staticCompositionLocalOf { true }
val LocalMapInteraction = staticCompositionLocalOf<() -> Unit> { {} }
val LocalRevealMapControls = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun MapControls(
    onClose: () -> Unit,
    handleBack: Boolean = true,
    closeAtCenter: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val screenActive = LocalScreenIsActive.current
    // 右滑返回与明确关闭按钮执行同一页面返回逻辑；不误结束导航或轨迹。
    BackHandler(enabled = handleBack && screenActive, onBack = onClose)
    Box(Modifier.fillMaxSize()) {
        if (LocalMapControlsVisible.current && screenActive) {
            content()
            Box(
                Modifier.align(if (closeAtCenter) Alignment.CenterStart else Alignment.TopStart)
                    .padding(start = if (closeAtCenter) 8.dp else 16.dp, top = if (closeAtCenter) 0.dp else 46.dp)
                    .size(if (closeAtCenter) 40.dp else 32.dp).clip(CircleShape).background(Color(0xEC182025))
                    .semantics { contentDescription = "关闭地图" }.clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(16.dp)) {
                    val inset = size.width * 0.2f
                    drawLine(Color.White, Offset(inset, inset), Offset(size.width - inset, size.height - inset), 2.dp.toPx())
                    drawLine(Color.White, Offset(size.width - inset, inset), Offset(inset, size.height - inset), 2.dp.toPx())
                }
            }
        }
        // 地图手势交给高德 SDK；返回操作仅由显式 X 按钮触发，不覆盖地图左侧边缘。
    }
}

/** Keeps a narrow back target at the circular screen's left edge, without blocking central map pans. */
@Composable
fun EdgeSwipeBackArea(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!LocalScreenIsActive.current) return
    val latestBack = rememberUpdatedState(onBack)
    Box(
        modifier.fillMaxHeight().width(20.dp)
            .pointerInput(Unit) {
                var rightward = 0f
                detectHorizontalDragGestures(
                    onDragStart = { rightward = 0f },
                    onDragCancel = { rightward = 0f },
                    onDragEnd = {
                        if (rightward >= 52.dp.toPx()) latestBack.value()
                        rightward = 0f
                    },
                ) { change, dragAmount ->
                    rightward = (rightward + dragAmount).coerceAtLeast(0f)
                    change.consume()
                }
            },
    )
}
