package com.stillecho.wearmap.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.RotaryScrollEvent
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.LocalScreenIsActive
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.GpsState
import com.stillecho.wearmap.domain.model.Maneuver
import com.stillecho.wearmap.ui.theme.TabularNumeralStyle
import com.stillecho.wearmap.ui.theme.WearMapColors
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun RoundScreen(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WearMapColors.Background)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Crisp top clock pill with tabular numerals, matching Wear OS round watch rhythm. */
@Composable
fun WearTopClock(
    modifier: Modifier = Modifier,
    withPillBackdrop: Boolean = false,
) {
    val active = LocalScreenIsActive.current
    val formatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var time by remember { mutableStateOf(LocalTime.now().format(formatter)) }
    LaunchedEffect(active) {
        while (active) {
            time = LocalTime.now().format(formatter)
            delay(15_000)
        }
    }
    Text(
        text = time,
        color = Color.White.copy(alpha = 0.94f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        style = TabularNumeralStyle,
        modifier = modifier
            .then(
                if (withPillBackdrop) {
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(WearMapColors.SurfaceGlass)
                        .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                } else {
                    Modifier
                },
            ),
    )
}

/** Gentle breathing status dot for live navigation, recording, or GPS lock states. */
@Composable
fun PulsingStatusDot(
    color: Color,
    active: Boolean = true,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    val scale = if (active) {
        val transition = rememberInfiniteTransition(label = "pulse-dot")
        val animated by transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse-scale",
        )
        animated
    } else {
        1f
    }
    Box(modifier = modifier.size(size * 1.7f), contentAlignment = Alignment.Center) {
        if (active) {
            Box(
                Modifier
                    .size(size)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.28f)),
            )
        }
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(color),
        )
    }
}

/**
 * 将表冠的高频像素事件合并成较少的地图缩放步进，减少 StateFlow 与地图相机更新压力。
 */
@Composable
fun rememberMapRotaryHandler(
    onZoom: (Float) -> Unit,
): (RotaryScrollEvent) -> Boolean {
    val latestOnZoom = rememberUpdatedState(onZoom)
    val latestInteraction = rememberUpdatedState(com.stillecho.wearmap.ui.map.LocalMapInteraction.current)
    val accumulatedPixels = remember { floatArrayOf(0f) }
    return remember {
        { event ->
            if (event.verticalScrollPixels != 0f) latestInteraction.value()
            accumulatedPixels[0] -= event.verticalScrollPixels
            val steps = (accumulatedPixels[0] / MAP_ROTARY_PIXELS_PER_STEP).toInt()
            if (steps != 0) {
                latestOnZoom.value(steps * MAP_ROTARY_ZOOM_STEP)
                accumulatedPixels[0] -= steps * MAP_ROTARY_PIXELS_PER_STEP
            }
            true
        }
    }
}

@Composable
fun RotaryScalingColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 30.dp, bottom = 54.dp),
    active: Boolean = true,
    showScrollIndicator: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val screenActive = LocalScreenIsActive.current
    LaunchedEffect(screenActive, active) { if (screenActive && active) focusRequester.requestFocus() }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { event ->
                    if (!active) return@onRotaryScrollEvent false
                    state.dispatchRawDelta(event.verticalScrollPixels)
                    true
                }
                .focusRequester(focusRequester)
                .focusable(enabled = active),
            userScrollEnabled = active,
            state = state,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
        if (showScrollIndicator) {
            CurvedScrollIndicator(
                state = state,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Elegant Wear OS right-edge curved scrollbar that softly appears during scroll. */
@Composable
private fun CurvedScrollIndicator(
    state: LazyListState,
    modifier: Modifier = Modifier,
) {
    val canScroll by remember(state) {
        derivedStateOf { state.canScrollForward || state.canScrollBackward }
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(state.isScrollInProgress, canScroll) {
        if (!canScroll) {
            visible = false
        } else if (state.isScrollInProgress) {
            visible = true
        } else {
            delay(1_100)
            visible = false
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0.18f,
        animationSpec = tween(260),
        label = "scroll-indicator-alpha",
    )
    if (!canScroll) return

    val progress by remember(state) {
        derivedStateOf {
            val layout = state.layoutInfo
            val total = layout.totalItemsCount.coerceAtLeast(1)
            val visibleCount = layout.visibleItemsInfo.size.coerceAtLeast(1)
            val maxIndex = (total - visibleCount).coerceAtLeast(1)
            (state.firstVisibleItemIndex.toFloat() / maxIndex.toFloat()).coerceIn(0f, 1f)
        }
    }
    val thumbFraction by remember(state) {
        derivedStateOf {
            val layout = state.layoutInfo
            val total = layout.totalItemsCount.coerceAtLeast(1)
            val visibleCount = layout.visibleItemsInfo.size.coerceAtLeast(1)
            (visibleCount.toFloat() / total.toFloat()).coerceIn(0.22f, 0.72f)
        }
    }

    Canvas(modifier = modifier) {
        val strokeWidth = 3.dp.toPx()
        val inset = 4.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)
        val trackStart = -26f
        val trackSweep = 52f
        drawArc(
            color = Color.White.copy(alpha = 0.14f * alpha),
            startAngle = trackStart,
            sweepAngle = trackSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
        val thumbSweep = trackSweep * thumbFraction
        val thumbStart = trackStart + (trackSweep - thumbSweep) * progress
        drawArc(
            color = WearMapColors.Brand.copy(alpha = 0.85f * alpha),
            startAngle = thumbStart,
            sweepAngle = thumbSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun ScaledListItem(
    index: Int,
    state: LazyListState,
    content: @Composable () -> Unit,
) {
    val scale by remember(state, index) {
        derivedStateOf {
            val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                ?: return@derivedStateOf 0.90f
            val viewportCenter = (state.layoutInfo.viewportStartOffset + state.layoutInfo.viewportEndOffset) / 2f
            val itemCenter = info.offset + info.size / 2f
            val distance = abs(viewportCenter - itemCenter)
            (1f - (distance / 480f).coerceIn(0f, 0.10f))
        }
    }
    Box(modifier = Modifier.scale(scale)) { content() }
}

@Composable
fun WearSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = WearMapColors.TextSecondary.copy(alpha = 0.88f),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
        textAlign = TextAlign.Center,
        modifier = modifier.padding(top = 4.dp, bottom = 1.dp),
    )
}

@Composable
fun WearCard(
    title: String,
    subtitle: String? = null,
    symbol: String? = null,
    accent: Color = WearMapColors.Brand,
    danger: Boolean = false,
    onClick: () -> Unit,
    trailing: String? = null,
    icon: WearIconType? = null,
    showChevron: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (danger) WearMapColors.DangerSurface else WearMapColors.Surface
    val borderColor = if (danger) WearMapColors.Danger.copy(alpha = 0.28f) else WearMapColors.SurfaceBorder
    val effectiveAccent = if (danger) WearMapColors.Danger else accent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (subtitle == null) 48.dp else 56.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(bgColor)
            .border(0.75.dp, borderColor, RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null || symbol != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(effectiveAccent.copy(alpha = 0.17f)),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    WearGlyph(icon = icon, tint = effectiveAccent, size = 17.dp)
                } else if (symbol != null) {
                    Text(symbol, color = effectiveAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.size(9.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (danger) WearMapColors.Danger else WearMapColors.TextPrimary,
                fontSize = 13.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    color = WearMapColors.TextSecondary,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null && trailing != "›") {
            Spacer(Modifier.width(6.dp))
            Text(
                text = trailing,
                color = effectiveAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        } else if (showChevron || trailing == "›") {
            Spacer(Modifier.width(4.dp))
            WearGlyph(
                icon = WearIconType.ChevronRight,
                tint = WearMapColors.TextMuted,
                size = 14.dp,
            )
        }
    }
}

/** Tactile Wear OS switch card with smooth spring toggle thumb. */
@Composable
fun WearToggleCard(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    icon: WearIconType? = null,
    accent: Color = WearMapColors.Brand,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) accent else WearMapColors.SurfaceRaised,
        animationSpec = tween(200),
        label = "toggle-track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 14.dp else 2.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "toggle-thumb",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) WearMapColors.OnBrand else WearMapColors.TextSecondary,
        animationSpec = tween(200),
        label = "toggle-thumb-color",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (subtitle == null) 48.dp else 56.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(WearMapColors.Surface)
            .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(26.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background((if (checked) accent else WearMapColors.TextMuted).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                WearGlyph(
                    icon = icon,
                    tint = if (checked) accent else WearMapColors.TextMuted,
                    size = 16.dp,
                )
            }
            Spacer(Modifier.width(9.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = WearMapColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    color = WearMapColors.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(trackColor),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(thumbColor),
            )
        }
    }
}

@Composable
fun PrimaryPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    enabled: Boolean = true,
    accent: Color = WearMapColors.Brand,
    onAccent: Color = WearMapColors.OnBrand,
    icon: WearIconType? = null,
) {
    val bgBrush = when {
        !enabled -> Brush.horizontalGradient(listOf(WearMapColors.SurfaceRaised, WearMapColors.SurfaceRaised))
        danger -> Brush.horizontalGradient(listOf(WearMapColors.Danger, Color(0xFFFF3D52)))
        else -> Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.86f)))
    }
    val fgColor = when {
        !enabled -> WearMapColors.TextMuted
        danger -> Color.White
        else -> onAccent
    }
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(bgBrush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            WearGlyph(icon = icon, tint = fgColor, size = 15.dp)
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            color = fgColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SecondaryPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = WearMapColors.TextPrimary,
    enabled: Boolean = true,
    icon: WearIconType? = null,
) {
    val tint = if (enabled) accent else WearMapColors.TextMuted
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(WearMapColors.SurfaceRaised)
            .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(22.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            WearGlyph(icon = icon, tint = tint, size = 14.dp)
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            color = tint,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PageHeading(
    title: String,
    subtitle: String? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(bottom = 2.dp),
    ) {
        Text(
            text = title,
            color = WearMapColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = WearMapColors.TextSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GpsBadge(state: GpsState, accuracyMeters: Float) {
    val color = gpsColor(state)
    val label = when (state) {
        GpsState.Searching -> "GPS 搜索中"
        GpsState.Good -> "GPS 良好"
        GpsState.Moderate -> "GPS 一般"
        GpsState.Weak -> "GPS 较弱"
        GpsState.Lost -> "GPS 丢失"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.15f))
            .border(0.75.dp, color.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PulsingStatusDot(color = color, active = state == GpsState.Searching || state == GpsState.Good, size = 6.dp)
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (accuracyMeters.isFinite()) "$label · ±${accuracyMeters.roundToInt()} m" else label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            style = TabularNumeralStyle,
        )
    }
}

@Composable
fun TurnArrow(
    maneuver: Maneuver,
    modifier: Modifier = Modifier,
    color: Color = WearMapColors.Brand,
) {
    Canvas(modifier = modifier.size(72.dp)) {
        val strokeWidth = size.minDimension * 0.13f
        val stroke = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (maneuver) {
            Maneuver.Straight -> {
                drawLine(color, Offset(center.x, size.height * 0.80f), Offset(center.x, size.height * 0.18f), strokeWidth, StrokeCap.Round)
                drawLine(color, Offset(center.x, size.height * 0.18f), Offset(size.width * 0.32f, size.height * 0.38f), strokeWidth, StrokeCap.Round)
                drawLine(color, Offset(center.x, size.height * 0.18f), Offset(size.width * 0.68f, size.height * 0.38f), strokeWidth, StrokeCap.Round)
            }
            Maneuver.TurnRight -> {
                val path = Path().apply {
                    moveTo(size.width * 0.30f, size.height * 0.80f)
                    lineTo(size.width * 0.30f, size.height * 0.44f)
                    quadraticTo(size.width * 0.30f, size.height * 0.24f, size.width * 0.54f, size.height * 0.24f)
                    lineTo(size.width * 0.78f, size.height * 0.24f)
                }
                drawPath(path, color, style = stroke)
                drawLine(color, Offset(size.width * 0.78f, size.height * 0.24f), Offset(size.width * 0.60f, size.height * 0.10f), strokeWidth, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.78f, size.height * 0.24f), Offset(size.width * 0.60f, size.height * 0.39f), strokeWidth, StrokeCap.Round)
            }
            Maneuver.TurnLeft -> {
                val path = Path().apply {
                    moveTo(size.width * 0.70f, size.height * 0.80f)
                    lineTo(size.width * 0.70f, size.height * 0.44f)
                    quadraticTo(size.width * 0.70f, size.height * 0.24f, size.width * 0.46f, size.height * 0.24f)
                    lineTo(size.width * 0.22f, size.height * 0.24f)
                }
                drawPath(path, color, style = stroke)
                drawLine(color, Offset(size.width * 0.22f, size.height * 0.24f), Offset(size.width * 0.40f, size.height * 0.10f), strokeWidth, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.22f, size.height * 0.24f), Offset(size.width * 0.40f, size.height * 0.39f), strokeWidth, StrokeCap.Round)
            }
            Maneuver.Arrive -> {
                drawCircle(color.copy(alpha = 0.22f), radius = size.minDimension * 0.40f)
                drawCircle(color, radius = size.minDimension * 0.26f)
                drawCircle(Color.Black, radius = size.minDimension * 0.10f)
            }
            Maneuver.OffRoute -> {
                val path = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.76f)
                    lineTo(size.width * 0.28f, size.height * 0.38f)
                    cubicTo(size.width * 0.28f, size.height * 0.16f, size.width * 0.72f, size.height * 0.16f, size.width * 0.72f, size.height * 0.38f)
                    lineTo(size.width * 0.72f, size.height * 0.70f)
                }
                drawPath(path, color, style = stroke)
                drawLine(color, Offset(size.width * 0.72f, size.height * 0.72f), Offset(size.width * 0.56f, size.height * 0.56f), strokeWidth, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.72f, size.height * 0.72f), Offset(size.width * 0.86f, size.height * 0.56f), strokeWidth, StrokeCap.Round)
            }
        }
    }
}

@Composable
fun SimulatedMap(
    routeVisible: Boolean,
    trackVisible: Boolean,
    zoomLevel: Float,
    modifier: Modifier = Modifier,
    onPan: () -> Unit,
    interactive: Boolean = true,
    currentLocation: GeoPoint = GeoPoint(Double.NaN, Double.NaN),
    routePoints: List<GeoPoint> = emptyList(),
    trackPoints: List<GeoPoint> = emptyList(),
    markerPoints: List<GeoPoint> = emptyList(),
    routeProgress: Float = 0f,
    fitPoints: List<GeoPoint> = emptyList(),
    fitRequestId: Int = 0,
    followUser: Boolean = true,
    bearingDegrees: Float = 0f,
    headingUp: Boolean = true,
    userAnchorYFraction: Float = 0.5f,
    onCameraCenterChanged: ((GeoPoint) -> Unit)? = null,
) {
    if (com.stillecho.wearmap.ui.map.LocalJourneyMapHosted.current) return
    if (!LocalInspectionMode.current && (!isRealMapConfigured() ||
            (!currentLocation.latitude.isFinite() && fitPoints.none { it.latitude.isFinite() }))) {
        Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            Text(
                if (isRealMapConfigured()) "等待真实定位\n请开启定位并移至信号良好处" else "地图服务未配置",
                color = WearMapColors.TextSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    if (!LocalInspectionMode.current && isRealMapConfigured()) {
        RealWearMap(
            routeVisible = routeVisible,
            trackVisible = trackVisible,
            zoomLevel = zoomLevel,
            currentLocation = currentLocation,
            routePoints = routePoints,
            trackPoints = trackPoints,
            markerPoints = markerPoints,
            routeProgress = routeProgress,
            fitPoints = fitPoints,
            fitRequestId = fitRequestId,
            followUser = followUser,
            bearingDegrees = bearingDegrees,
            headingUp = headingUp,
            userAnchorYFraction = userAnchorYFraction,
            modifier = modifier,
            onPan = onPan,
            onCameraCenterChanged = onCameraCenterChanged,
            interactive = interactive,
        )
        return
    }

    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val panOffsetHolder = remember { arrayOf(Offset.Zero) }
    val latestFallbackOnPan = rememberUpdatedState(onPan)
    val latestFallbackCenterCallback = rememberUpdatedState(onCameraCenterChanged)
    val latestFallbackLocation = rememberUpdatedState(currentLocation)
    LaunchedEffect(followUser, fitRequestId) {
        if (followUser || fitPoints.isNotEmpty()) {
            panOffset = Offset.Zero
            panOffsetHolder[0] = Offset.Zero
        }
    }

    Box(
        modifier = modifier
            .background(Color(0xFF0A0F12))
            .then(
                if (interactive) {
                    Modifier.pointerInput(zoomLevel) {
                        detectDragGestures(
                            onDragStart = { latestFallbackOnPan.value() },
                            onDragEnd = {
                                val zoomScale = 2.0.pow((zoomLevel - 16f).toDouble())
                                val offset = panOffsetHolder[0]
                                val location = latestFallbackLocation.value
                                latestFallbackCenterCallback.value?.invoke(
                                    GeoPoint(
                                        latitude = location.latitude + (-offset.y * 0.00001 / zoomScale),
                                        longitude = location.longitude + (-offset.x * 0.00001 / zoomScale),
                                        altitudeMeters = location.altitudeMeters,
                                    ),
                                )
                            },
                        ) { change, dragAmount ->
                            val updated = panOffsetHolder[0] + dragAmount
                            panOffsetHolder[0] = updated
                            panOffset = updated
                            change.consume()
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        val simulatedScale = 0.9f + ((zoomLevel - 12f) / 8f).coerceIn(0f, 1f) * 0.28f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = panOffset.x
                    translationY = panOffset.y
                    scaleX = simulatedScale
                    scaleY = simulatedScale
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val zoom = ((zoomLevel - 12f) / 8f).coerceIn(0f, 1f)
                val roadWidth = 5f + zoom * 4f
                val roads = listOf(
                    Offset(size.width * 0.02f, size.height * 0.66f) to Offset(size.width * 0.98f, size.height * 0.52f),
                    Offset(size.width * 0.29f, size.height * 0.02f) to Offset(size.width * 0.43f, size.height * 0.98f),
                    Offset(size.width * 0.02f, size.height * 0.31f) to Offset(size.width * 0.82f, size.height * 0.08f),
                    Offset(size.width * 0.70f, size.height * 0.96f) to Offset(size.width * 0.94f, size.height * 0.14f),
                )
                roads.forEach { (start, end) ->
                    drawLine(WearMapColors.RoadEdge, start, end, roadWidth + 8f, StrokeCap.Round)
                    drawLine(WearMapColors.Road, start, end, roadWidth, StrokeCap.Round)
                }
                if (routeVisible) {
                    val route = Path().apply {
                        moveTo(size.width * 0.28f, size.height * 0.79f)
                        cubicTo(size.width * 0.37f, size.height * 0.62f, size.width * 0.39f, size.height * 0.47f, size.width * 0.55f, size.height * 0.43f)
                        cubicTo(size.width * 0.68f, size.height * 0.40f, size.width * 0.66f, size.height * 0.23f, size.width * 0.78f, size.height * 0.18f)
                    }
                    drawPath(route, Color.Black, style = Stroke(13f, cap = StrokeCap.Round))
                    drawPath(route, WearMapColors.Navigation, style = Stroke(7f, cap = StrokeCap.Round))
                }
                if (trackVisible) {
                    val track = Path().apply {
                        moveTo(size.width * 0.24f, size.height * 0.75f)
                        cubicTo(size.width * 0.32f, size.height * 0.63f, size.width * 0.41f, size.height * 0.60f, size.width * 0.49f, size.height * 0.50f)
                        cubicTo(size.width * 0.55f, size.height * 0.42f, size.width * 0.61f, size.height * 0.36f, size.width * 0.67f, size.height * 0.27f)
                    }
                    drawPath(track, WearMapColors.Record, style = Stroke(6f, cap = StrokeCap.Round))
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = ((userAnchorYFraction - 0.5f) * 180f).dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(WearMapColors.Brand.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(WearMapColors.Brand),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
                }
            }
        }
    }
}

@Composable
fun EdgeBackGesture(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dragDistance = remember { floatArrayOf(0f) }
    var returnArmed by remember { mutableStateOf(false) }

    fun requestBack() {
        if (returnArmed) {
            returnArmed = false
            onBack()
        } else {
            returnArmed = true
        }
    }

    BackHandler(onBack = ::requestBack)

    LaunchedEffect(returnArmed) {
        if (!returnArmed) return@LaunchedEffect
        delay(2_200)
        returnArmed = false
    }

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(28.dp)
                .pointerInput(onBack, returnArmed) {
                    val triggerDistance = 42.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragStart = { dragDistance[0] = 0f },
                        onDragCancel = { dragDistance[0] = 0f },
                        onDragEnd = {
                            if (dragDistance[0] >= triggerDistance) {
                                requestBack()
                            }
                            dragDistance[0] = 0f
                        },
                    ) { change, amount ->
                        if (amount > 0f) dragDistance[0] += amount
                        change.consume()
                    }
                },
        )

        AnimatedVisibility(
            visible = returnArmed,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(110)),
            exit = fadeOut(tween(120)),
        ) {
            Text(
                text = "再次右滑返回",
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

fun formatDistance(meters: Double): String =
    if (meters >= 1_000) String.format(Locale.US, "%.2f km", meters / 1_000.0) else "${meters.roundToInt()} m"

fun formatDuration(seconds: Long): String {
    val hours = seconds / 3_600
    val minutes = (seconds % 3_600) / 60
    val remainingSeconds = seconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, remainingSeconds)
    } else {
        "%02d:%02d".format(minutes, remainingSeconds)
    }
}

fun formatPace(speedKmh: Double): String {
    if (speedKmh <= 0.0) return "--:-- /km"
    val totalSeconds = (3_600.0 / speedKmh).roundToInt()
    return "%d:%02d /km".format(Locale.US, totalSeconds / 60, totalSeconds % 60)
}

fun formatDateTime(dateTime: LocalDateTime): String = dateTime.format(DateTimeFormatter.ofPattern("MM月dd日 HH:mm"))

fun gpsColor(state: GpsState): Color = when (state) {
    GpsState.Good -> WearMapColors.Record
    GpsState.Moderate -> WearMapColors.Brand
    GpsState.Weak, GpsState.Searching -> WearMapColors.Warning
    GpsState.Lost -> WearMapColors.Danger
}

private const val MAP_ROTARY_PIXELS_PER_STEP = 18f
private const val MAP_ROTARY_ZOOM_STEP = 0.35f
