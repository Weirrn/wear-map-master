package com.stillecho.wearmap.ui.map

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.theme.WearMapColors

val LocalMapControlsVisible = staticCompositionLocalOf { true }
val LocalMapInteraction = staticCompositionLocalOf<() -> Unit> { {} }
val LocalRevealMapControls = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun MapControls(
    onClose: () -> Unit,
    handleBack: Boolean = true,
    closeAtCenter: Boolean = false,
    closeIcon: WearIconType = WearIconType.Close,
    content: @Composable BoxScope.() -> Unit,
) {
    val screenActive = LocalScreenIsActive.current
    val controlsVisible = LocalMapControlsVisible.current && screenActive
    val revealControls = LocalRevealMapControls.current
    // 右滑返回与明确关闭按钮执行同一页面返回逻辑；不误结束导航或轨迹。
    BackHandler(enabled = handleBack && screenActive, onBack = onClose)

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(170)) + scaleIn(initialScale = 0.96f, animationSpec = tween(170)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.97f, animationSpec = tween(150)),
        ) {
            Box(Modifier.fillMaxSize()) {
                content()
                MapActionCircle(
                    icon = closeIcon,
                    tint = Color.White,
                    label = "关闭地图",
                    visualSize = if (closeAtCenter) 40.dp else 36.dp,
                    modifier = Modifier
                        .align(if (closeAtCenter) Alignment.CenterStart else Alignment.TopStart)
                        .padding(
                            start = if (closeAtCenter) 8.dp else 16.dp,
                            top = if (closeAtCenter) 0.dp else 44.dp,
                        ),
                    onClick = onClose,
                )
            }
        }

        // Never strand the user when controls auto-hide after dragging the map.
        AnimatedVisibility(
            visible = !controlsVisible && screenActive,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(120)),
        ) {
            Text(
                text = "轻点显控",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = revealControls)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

/** Unified frosted-glass circular map control button with crisp vector icon and subtle glass rim. */
@Composable
fun MapActionCircle(
    icon: WearIconType,
    tint: Color = WearMapColors.Brand,
    label: String,
    modifier: Modifier = Modifier,
    visualSize: androidx.compose.ui.unit.Dp = 40.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(visualSize)
            .clip(CircleShape)
            .background(WearMapColors.SurfaceGlass)
            .border(0.85.dp, WearMapColors.SurfaceBorder, CircleShape)
            .semantics { contentDescription = label }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        WearGlyph(icon = icon, tint = tint, size = (visualSize.value * 0.48f).dp)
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
        modifier
            .fillMaxHeight()
            .width(20.dp)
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
