package com.stillecho.wearmap.feature.destination

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.JourneySession
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.PlaceSuggestion
import com.stillecho.wearmap.domain.model.RouteMode
import com.stillecho.wearmap.ui.components.PrimaryPill
import com.stillecho.wearmap.ui.components.RotaryScalingColumn
import com.stillecho.wearmap.ui.components.ScaledListItem
import com.stillecho.wearmap.ui.components.SecondaryPill
import com.stillecho.wearmap.ui.components.SimulatedMap
import com.stillecho.wearmap.ui.components.WearCard
import com.stillecho.wearmap.ui.components.formatDistance
import com.stillecho.wearmap.ui.components.rememberMapRotaryHandler
import com.stillecho.wearmap.ui.theme.WearMapColors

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
    // A category shortcut from LaunchHome supplies a new external query.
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
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    RotaryScalingColumn(
        modifier = Modifier.background(Color.Black),
        state = listState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 18.dp, end = 18.dp, top = 22.dp, bottom = 38.dp,
        ),
    ) {
        item(key = "heading") {
            Text("想去哪里？", color = Color.White, fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
        item(key = "input") {
            androidx.compose.foundation.text.BasicTextField(
                value = input, onValueChange = { input = it }, singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { search() }),
                modifier = Modifier.fillMaxWidth().height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(WearMapColors.SurfaceRaised).padding(horizontal = 14.dp, vertical = 13.dp),
                decorationBox = { field ->
                    Box {
                        if (input.isBlank()) Text("地点、地址或商户", color = WearMapColors.TextSecondary, fontSize = 12.sp)
                        field()
                    }
                },
            )
        }
        item(key = "actions") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryPill("搜索", { search() }, Modifier.weight(1f))
                SecondaryPill("语音", {
                    try {
                        voice.launch(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "说出目的地")
                        })
                    } catch (_: android.content.ActivityNotFoundException) {
                        onMessage("手表没有语音识别服务，请输入地点名称")
                    }
                }, Modifier.weight(1f))
            }
        }
        item(key = "map-pick") {
            WearCard("地图选点", "直接在地图上选择位置", "⌖", onClick = onMapPick)
        }
        if (query.isBlank() && suggestions.isEmpty() && !isSearching) {
            item(key = "categories-title") {
                Text("附近探索", color = WearMapColors.TextSecondary, fontSize = 12.sp)
            }
            itemsIndexed(listOf("餐厅", "便利店", "咖啡", "地铁站"), key = { _, category -> "category-$category" }) { _, category ->
                WearCard(category, onClick = { input = category; onSearch(category) }, trailing = "›")
            }
        }
        item(key = "results-heading") {
            Text(
                when {
                    isPlanningRoute -> "正在准备出行方案…"
                    isSearching -> "正在搜索附近地点…"
                    query.isBlank() -> "最近地点"
                    else -> "搜索结果 · ${suggestions.size} 处"
                },
                color = WearMapColors.Brand, fontSize = 11.sp,
            )
        }
        if (isSearching) {
            item(key = "loading") {
                Text("请稍候", color = WearMapColors.TextSecondary, fontSize = 12.sp)
            }
        } else if (suggestions.isEmpty() && query.isNotBlank()) {
            item(key = "empty") {
                Text("没有找到相关地点\n可尝试换个关键词", color = WearMapColors.TextSecondary,
                    fontSize = 12.sp, textAlign = TextAlign.Center)
            }
        }
        itemsIndexed(suggestions, key = { _, place -> place.id }) { _, place ->
            val meters = remember(currentLocation, place.point) {
                if (currentLocation.latitude.isFinite() && currentLocation.longitude.isFinite()
                    && place.point.latitude.isFinite() && place.point.longitude.isFinite()) {
                    val result = FloatArray(1)
                    android.location.Location.distanceBetween(currentLocation.latitude, currentLocation.longitude,
                        place.point.latitude, place.point.longitude, result)
                    result[0].toDouble()
                } else Double.NaN
            }
            val label = buildString {
                if (meters.isFinite()) append(formatDistance(meters)).append(" · ")
                append(place.address.ifBlank { place.category })
            }
            WearCard(place.name, label, "⌖", accent = WearMapColors.Navigation,
                onClick = { onSelect(place.id) }, trailing = "›")
        }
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
    val hostedCenter = com.stillecho.wearmap.ui.map.LocalMapPickerCenter.current
    LaunchedEffect(hostedCenter) { if (hostedCenter.latitude.isFinite() && hostedCenter.longitude.isFinite()) selectedPoint = hostedCenter }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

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
                followUser = session.map.cameraMode == com.stillecho.wearmap.domain.model.MapCameraState.FollowNavigation,
                bearingDegrees = session.location.bearingDegrees,
                headingUp = session.map.orientation == com.stillecho.wearmap.domain.model.MapOrientation.HeadingUp,
                onCameraCenterChanged = { selectedPoint = it },
            )
        }

        com.stillecho.wearmap.ui.map.MapControls(onClose = onBack) {
            Column(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "地图选点",
                    modifier = Modifier
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color(0xE8111412))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text("拖动地图，将准星对准目的地", color = WearMapColors.TextSecondary, fontSize = 6.sp)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(width = 24.dp, height = 1.dp).background(Color.White))
                Box(Modifier.size(width = 1.dp, height = 24.dp).background(Color.White))
                Box(Modifier.size(6.dp).clip(CircleShape).background(WearMapColors.Brand))
            }

            SecondaryPill(
                text = "◎",
                onClick = onReturnToUser,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 13.dp).size(38.dp),
                accent = WearMapColors.TextPrimary,
            )

            PrimaryPill(
                text = "选择此处",
                onClick = { onConfirm(selectedPoint) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.7f)
                    .padding(bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun VoiceSearchButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(WearMapColors.Brand)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(25.dp)) {
            val stroke = 3.2f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(size.width * 0.36f, size.height * 0.12f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.28f, size.height * 0.48f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.14f),
                style = Stroke(width = stroke),
            )
            drawArc(
                color = Color.White,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(size.width * 0.25f, size.height * 0.31f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.5f, size.height * 0.42f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawLine(
                color = Color.White,
                start = Offset(size.width * 0.5f, size.height * 0.72f),
                end = Offset(size.width * 0.5f, size.height * 0.88f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White,
                start = Offset(size.width * 0.35f, size.height * 0.88f),
                end = Offset(size.width * 0.65f, size.height * 0.88f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun DestinationShortcut(
    label: String,
    symbol: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(WearMapColors.Surface)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(19.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(symbol, color = if (enabled) WearMapColors.TextPrimary else WearMapColors.TextMuted, fontSize = 12.sp)
        Spacer(Modifier.size(5.dp))
        Text(
            label,
            color = if (enabled) WearMapColors.TextPrimary else WearMapColors.TextMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
        )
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
    Box(Modifier.fillMaxSize().onRotaryScrollEvent(rotaryZoomHandler).focusRequester(focusRequester).focusable()) {
        SimulatedMap(routeVisible = true, trackVisible = false, zoomLevel = 15f,
            modifier = Modifier.fillMaxSize().clickable(onClick = onViewRoute), onPan = {}, interactive = false,
            currentLocation = session.location.point, routePoints = route.routePoints, fitPoints = route.routePoints, followUser = false)
        com.stillecho.wearmap.ui.map.MapControls(onClose = onBack) {
            // Summary stays above the left-side close button's hit area on a circular display.
            Column(Modifier.align(Alignment.TopCenter).padding(top = 3.dp).fillMaxWidth(0.70f)
                .clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.90f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(route.destination.name, color = Color.White, fontSize = 11.sp, lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text("${route.mode.label} · ${formatDistance(route.distanceMeters.toDouble())} · 约 ${route.durationMinutes} 分钟",
                    color = WearMapColors.Brand, fontSize = 9.sp, lineHeight = 12.sp)
            }
            // Route overview always uses real geometry; transit guidance is a separate itinerary.
            Text(
                "${route.mode.label} · 查看全程",
                color = WearMapColors.Brand, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 51.dp)
                    .clip(RoundedCornerShape(16.dp)).background(Color(0xE9172830))
                    .clickable(onClick = onViewRoute).padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp).fillMaxWidth(0.71f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (route.mode != RouteMode.Transit) {
                    Text(if (recordTrack) "✓ 同时记录轨迹" else "○ 同时记录轨迹", color = Color.White, fontSize = 10.sp,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.85f))
                            .clickable { recordTrack = !recordTrack }.padding(horizontal = 9.dp, vertical = 7.dp))
                    Spacer(Modifier.height(5.dp))
                }
                Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(24.dp)).background(WearMapColors.Brand)
                    .clickable {
                        if (route.mode == RouteMode.Transit) onViewTransitSteps()
                        else onStart(recordTrack)
                    }, contentAlignment = Alignment.Center) {
                    Text(if (route.mode == RouteMode.Transit) "查看换乘步骤" else "开始${route.mode.label}导航",
                        color = Color(0xFF002A31), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
@Composable
private fun RouteTimeRing(
    minutes: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(76.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(5.dp)) {
            val stroke = 6.dp.toPx()
            drawArc(
                color = WearMapColors.SurfaceRaised,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = WearMapColors.Brand,
                startAngle = 135f,
                sweepAngle = 210f,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(minutes.toString(), color = WearMapColors.TextPrimary, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("分钟", color = WearMapColors.TextSecondary, fontSize = 8.sp)
        }
    }
}
