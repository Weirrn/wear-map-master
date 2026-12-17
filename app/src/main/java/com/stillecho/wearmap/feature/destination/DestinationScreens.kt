package com.stillecho.wearmap.feature.destination

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.PlaceSuggestion
import com.stillecho.wearmap.domain.model.RouteMode
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.PulsingStatusDot
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.WearGlyph
import com.stillecho.wearmap.ui.components.WearIconType
import com.stillecho.wearmap.ui.components.WearSectionLabel
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.map.LocalMapPickerCenter
import com.stillecho.wearmap.ui.map.MapActionCircle
import com.stillecho.wearmap.ui.map.MapControls
import com.stillecho.wearmap.ui.theme.WearMapColors
import com.stillecho.wearmap.ui.theme.wearAuraBackground

@Composable
fun DestinationPickerScreen(
    suggestions: List<PlaceSuggestion>,
    onSelect: (String) -> Unit,
    onMapPick: () -> Unit,
    onSearch: (String) -> Unit = {},
    isSearching: Boolean = false,
    isPlanningRoute: Boolean = false,
    query: String = "",
    onMessage: (String) -> Unit = {},
    currentLocation: GeoPoint = GeoPoint(Double.NaN, Double.NaN),
) {
    var input by remember { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (query.isNotBlank() && query != input) input = query
    }
    val voice = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val text = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == android.app.Activity.RESULT_OK && !text.isNullOrBlank()) {
            input = text
            onSearch(text)
        }
    }
    fun search() = onSearch(input.trim())
    val listState = rememberLazyListState()

    RotaryScalingColumn(
        modifier = Modifier.wearAuraBackground(WearMapColors.Navigation, 0.18f),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 44.dp),
    ) {
        item(key = "heading") {
            Text(
                text = "想去哪里？",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
        // Compact pill search field paired with inline round voice button.
        item(key = "input-row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    cursorBrush = SolidColor(WearMapColors.Brand),
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(WearMapColors.SurfaceRaised)
                        .border(0.85.dp, WearMapColors.Brand.copy(alpha = 0.25f), RoundedCornerShape(23.dp))
                        .padding(horizontal = 12.dp),
                    decorationBox = { field ->
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WearGlyph(icon = WearIconType.Search, tint = WearMapColors.Brand, size = 15.dp)
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.weight(1f)) {
                                if (input.isBlank()) {
                                    Text(
                                        text = "搜地点/地址",
                                        color = WearMapColors.TextMuted,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                    )
                                }
                                field()
                            }
                        }
                    },
                )
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(WearMapColors.Brand)
                        .semantics { contentDescription = "语音" }
                        .clickable {
                            try {
                                voice.launch(
                                    android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                        )
                                        putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                                        putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "说出目的地")
                                    },
                                )
                            } catch (_: android.content.ActivityNotFoundException) {
                                onMessage("手表没有语音识别服务，请输入地点名称")
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    WearGlyph(icon = WearIconType.Mic, tint = WearMapColors.OnBrand, size = 19.dp)
                }
            }
        }
        if (input.isNotBlank()) {
            item(key = "search-cta") {
                PrimaryPill("搜索「$input」", { search() }, Modifier.fillMaxWidth(), icon = WearIconType.Search)
            }
        }
        item(key = "map-pick") {
            WearCard(
                title = "地图选点",
                subtitle = "拖动地图落针定终点",
                icon = WearIconType.Pin,
                accent = WearMapColors.Brand,
                showChevron = true,
                onClick = onMapPick,
            )
        }
        if (query.isBlank() && suggestions.isEmpty() && !isSearching) {
            item(key = "categories-title") {
                WearSectionLabel("快捷探索")
            }
            item(key = "cat-row-1") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    QuickCategoryButton("餐厅", WearIconType.Food, WearMapColors.CategoryFood, Modifier.weight(1f)) {
                        input = "餐厅"; onSearch("餐厅")
                    }
                    QuickCategoryButton("便利店", WearIconType.Shop, WearMapColors.CategoryShop, Modifier.weight(1f)) {
                        input = "便利店"; onSearch("便利店")
                    }
                }
            }
            item(key = "cat-row-2") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    QuickCategoryButton("咖啡", WearIconType.Coffee, WearMapColors.CategoryCoffee, Modifier.weight(1f)) {
                        input = "咖啡"; onSearch("咖啡")
                    }
                    QuickCategoryButton("地铁站", WearIconType.Subway, WearMapColors.CategorySubway, Modifier.weight(1f)) {
                        input = "地铁站"; onSearch("地铁站")
                    }
                }
            }
        }
        item(key = "results-heading") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(top = 2.dp),
            ) {
                if (isSearching || isPlanningRoute) {
                    PulsingStatusDot(color = WearMapColors.Brand, active = true, size = 6.dp)
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    when {
                        isPlanningRoute -> "正在准备出行方案…"
                        isSearching -> "正在搜索附近地点…"
                        query.isBlank() -> "最近地点"
                        else -> "搜索结果 · ${suggestions.size} 处"
                    },
                    color = WearMapColors.Brand,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        if (!isSearching && suggestions.isEmpty() && query.isNotBlank()) {
            item(key = "empty") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    WearGlyph(icon = WearIconType.Search, tint = WearMapColors.TextMuted, size = 24.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "没有找到相关地点\n试试换个关键词或地图选点",
                        color = WearMapColors.TextSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        itemsIndexed(suggestions, key = { _, place -> place.id }) { _, place ->
            val meters = remember(currentLocation, place.point) {
                if (currentLocation.latitude.isFinite() && currentLocation.longitude.isFinite() &&
                    place.point.latitude.isFinite() && place.point.longitude.isFinite()) {
                    val result = FloatArray(1)
                    android.location.Location.distanceBetween(
                        currentLocation.latitude, currentLocation.longitude,
                        place.point.latitude, place.point.longitude, result,
                    )
                    result[0].toDouble()
                } else Double.NaN
            }
            val label = buildString {
                if (meters.isFinite()) append(formatDistance(meters)).append(" · ")
                append(place.address.ifBlank { place.category })
            }
            WearCard(
                title = place.name,
                subtitle = label,
                icon = WearIconType.Pin,
                accent = WearMapColors.Navigation,
                showChevron = true,
                onClick = { onSelect(place.id) },
            )
        }
    }
}

@Composable
private fun QuickCategoryButton(
    label: String,
    icon: WearIconType,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(WearMapColors.Surface)
            .border(0.75.dp, accent.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WearGlyph(icon = icon, tint = accent, size = 14.dp)
        Spacer(Modifier.width(5.dp))
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun DestinationMapPickerScreen(
    session: JourneySession,
    onPan: () -> Unit,
    onZoom: (Float) -> Unit,
    onReturnToUser: () -> Unit,
    onConfirm: (GeoPoint) -> Unit,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val rotaryZoomHandler = rememberMapRotaryHandler(onZoom)
    var selectedPoint by remember(session.location.point) { mutableStateOf(session.location.point) }
    val hostedCenter = LocalMapPickerCenter.current
    LaunchedEffect(hostedCenter) {
        if (hostedCenter.latitude.isFinite() && hostedCenter.longitude.isFinite()) selectedPoint = hostedCenter
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    // Playful subtle floating bob for the center teardrop destination pin.
    val pinTransition = rememberInfiniteTransition(label = "pin-bob")
    val pinLift by pinTransition.animateFloat(
        initialValue = 0f,
        targetValue = -4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pin-lift",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent(rotaryZoomHandler)
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        if (session.map.isRenderingEnabled) {
            SimulatedMap(
                routeVisible = false,
                trackVisible = false,
                zoomLevel = session.map.zoomLevel,
                modifier = Modifier.fillMaxSize(),
                onPan = onPan,
                currentLocation = session.location.point,
                followUser = session.map.cameraMode == MapCameraState.FollowNavigation,
                bearingDegrees = session.location.bearingDegrees,
                headingUp = session.map.orientation == MapOrientation.HeadingUp,
                onCameraCenterChanged = { selectedPoint = it },
            )
        }

        // Always keep the teardrop pin anchored at map center even while dragging!
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val shadowRadius = 5.dp.toPx() * (1f + pinLift / 20f)
                drawOval(
                    color = Color.Black.copy(alpha = 0.48f),
                    topLeft = Offset(center.x - shadowRadius, center.y - 2.dp.toPx()),
                    size = Size(shadowRadius * 2f, 4.dp.toPx()),
                )
                drawCircle(
                    color = WearMapColors.Brand,
                    radius = 2.5.dp.toPx(),
                    center = center,
                )
            }
            Canvas(
                modifier = Modifier
                    .size(28.dp)
                    .offset(y = (-14 + pinLift).dp),
            ) {
                val w = size.width
                val h = size.height
                val pinPath = Path().apply {
                    moveTo(w * 0.50f, h * 0.96f)
                    cubicTo(w * 0.16f, h * 0.62f, w * 0.14f, h * 0.36f, w * 0.22f, h * 0.22f)
                    cubicTo(w * 0.34f, h * 0.04f, w * 0.66f, h * 0.04f, w * 0.78f, h * 0.22f)
                    cubicTo(w * 0.86f, h * 0.36f, w * 0.84f, h * 0.62f, w * 0.50f, h * 0.96f)
                    close()
                }
                drawPath(
                    path = pinPath,
                    brush = Brush.verticalGradient(listOf(WearMapColors.BrandBright, WearMapColors.Brand)),
                )
                drawCircle(WearMapColors.OnBrand, radius = w * 0.14f, center = Offset(w * 0.50f, h * 0.38f))
            }
        }

        MapControls(onClose = onBack, closeAtCenter = true) {
            Text(
                text = "拖动对准目的地",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            )

            MapActionCircle(
                icon = WearIconType.Locate,
                tint = WearMapColors.Brand,
                label = "回到当前位置",
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp),
                onClick = onReturnToUser,
            )

            PrimaryPill(
                text = "选择此处",
                icon = WearIconType.Check,
                onClick = { onConfirm(selectedPoint) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.66f)
                    .padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
fun RoutePreviewScreen(
    session: JourneySession,
    autoRecordDefault: Boolean,
    onStart: (recordTrack: Boolean) -> Unit,
    onViewRoute: () -> Unit,
    onBack: () -> Unit,
    onZoom: (Float) -> Unit,
    onViewTransitSteps: () -> Unit = {},
) {
    val route = session.navigation.route ?: return
    var recordTrack by remember(autoRecordDefault) { mutableStateOf(autoRecordDefault) }
    val focusRequester = remember { FocusRequester() }
    val rotaryZoomHandler = rememberMapRotaryHandler(onZoom)
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val recordBg by animateColorAsState(
        targetValue = if (recordTrack) WearMapColors.RecordDim.copy(alpha = 0.90f) else WearMapColors.SurfaceGlass,
        animationSpec = tween(180),
        label = "rec-bg",
    )
    val recordBorder by animateColorAsState(
        targetValue = if (recordTrack) WearMapColors.Record.copy(alpha = 0.55f) else WearMapColors.SurfaceBorder,
        animationSpec = tween(180),
        label = "rec-border",
    )

    Box(
        Modifier
            .fillMaxSize()
            .onRotaryScrollEvent(rotaryZoomHandler)
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        SimulatedMap(
            routeVisible = true,
            trackVisible = false,
            zoomLevel = 15f,
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onViewRoute),
            onPan = {},
            interactive = false,
            currentLocation = session.location.point,
            routePoints = route.routePoints,
            fitPoints = route.routePoints,
            followUser = false,
        )
        MapControls(onClose = onBack) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .fillMaxWidth(0.70f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.75.dp, WearMapColors.SurfaceBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    route.destination.name,
                    color = Color.White,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${formatDistance(route.distanceMeters.toDouble())} · 约 ${route.durationMinutes} 分钟",
                    color = WearMapColors.Brand,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(WearMapColors.SurfaceGlass)
                    .border(0.75.dp, WearMapColors.Brand.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onViewRoute)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WearGlyph(icon = WearIconType.Route, tint = WearMapColors.Brand, size = 12.dp)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${route.mode.label} · 查看全程",
                    color = WearMapColors.Brand,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .fillMaxWidth(0.70f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (route.mode != RouteMode.Transit) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(15.dp))
                            .background(recordBg)
                            .border(0.75.dp, recordBorder, RoundedCornerShape(15.dp))
                            .clickable { recordTrack = !recordTrack }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (recordTrack) WearMapColors.Record else Color.Transparent)
                                .border(1.2.dp, if (recordTrack) WearMapColors.Record else WearMapColors.TextSecondary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (recordTrack) {
                                WearGlyph(icon = WearIconType.Check, tint = WearMapColors.OnRecord, size = 9.dp)
                            }
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "同时记录轨迹",
                            color = if (recordTrack) WearMapColors.Record else Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }
                PrimaryPill(
                    text = if (route.mode == RouteMode.Transit) "查看换乘步骤" else "开始${route.mode.label}导航",
                    icon = if (route.mode == RouteMode.Transit) WearIconType.ListView else WearIconType.Compass,
                    onClick = {
                        if (route.mode == RouteMode.Transit) onViewTransitSteps()
                        else onStart(recordTrack)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
