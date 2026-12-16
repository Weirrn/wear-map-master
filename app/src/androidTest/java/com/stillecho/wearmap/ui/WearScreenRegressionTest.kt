package com.stillecho.wearmap.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.wear.compose.material3.Text
import com.stillecho.wearmap.domain.model.*
import com.stillecho.wearmap.feature.destination.PlaceDetailScreen
import com.stillecho.wearmap.feature.destination.RoutePreviewScreen
import com.stillecho.wearmap.feature.navigation.JourneyNavigationMapScreen
import com.stillecho.wearmap.feature.navigation.NavigationInstructionScreen
import com.stillecho.wearmap.feature.navigation.NavigationMoreScreen
import com.stillecho.wearmap.feature.home.HomeScreen
import com.stillecho.wearmap.feature.recording.RecordingDashboardScreen
import com.stillecho.wearmap.feature.recording.TrackMapScreen
import com.stillecho.wearmap.feature.recording.SaveTrackScreen
import com.stillecho.wearmap.data.local.WearMapDatabase
import com.stillecho.wearmap.data.repository.RoomTrackHistoryRepository
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import com.stillecho.wearmap.ui.map.LocalJourneyMapHosted
import com.stillecho.wearmap.ui.theme.WearMapTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.hypot

/** 仅验证独立页面的布局和回调；所有截图显式标记测试数据，不调用真实导航服务。 */
@RunWith(AndroidJUnit4::class)
class WearScreenRegressionTest {
    @get:Rule val compose = createComposeRule()
    private val destination = Destination("ui-fixture", "界面测试目的地", "这是一条用于验证长地址换行的界面测试数据", GeoPoint(Double.NaN, Double.NaN))
    private val route = RoutePlan(destination, 1200, 15, "12:30", listOf(
        NavigationStep("ui-step", Maneuver.TurnRight, 120, "界面测试道路", "右转进入界面测试道路")
    ), emptyList())
    private fun session() = JourneySession(destination = destination, navigation = NavigationState(
        phase = NavigationPhase.Navigating, route = route, remainingDistanceMeters = 1200, remainingSeconds = 900, estimatedArrival = "12:30"
    ))

    @Composable private fun Fixture(content: @Composable () -> Unit) {
        WearMapTheme {
            CompositionLocalProvider(LocalJourneyMapHosted provides true) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    content()
                    Text("UI 测试数据\n非真实导航", color = Color(0xFFFFC857), fontSize = 7.sp, lineHeight = 8.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp).background(Color.Black))
                }
            }
        }
    }
    private fun screenshot(name: String) {
        compose.waitForIdle()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.getExternalFilesDir(null), "ui-regression").apply { mkdirs() }
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    private fun assertInsideCircle(node: SemanticsNodeInteraction) {
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val radius = root.width / 2f
        for (x in listOf(bounds.left, bounds.right)) for (y in listOf(bounds.top, bounds.bottom)) {
            assertTrue("控件超出圆屏安全区域", hypot(x - root.center.x, y - root.center.y) <= radius + 1f)
        }
    }
    @Test fun homeMenuRetainsScrollAndLocationErrorCanRetry() {
        var retries = 0
        val fixture = JourneySession(location = LocationState(errorMessage = "定位失败（4）"))
        compose.setContent { Fixture { HomeScreen(
            session = fixture, locationPermissionGranted = true,
            onContinueNavigation = {}, onContinueRecording = {}, onOpenDestination = {},
            onStartRecording = {}, onOpenHistory = {}, onOpenSettings = {},
            onRequestLocationPermission = {}, onZoom = {}, onReturnToUser = { retries++ }
        ) } }
        compose.onNodeWithText("定位失败（4） · 点按重试").performClick()
        assertEquals(1, retries)
        compose.onNodeWithText("更多").performClick()
        compose.onNodeWithText("搜索目的地").assertDoesNotExist()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("返回地图"))
        screenshot("home-menu-fixture")
        compose.onNodeWithText("返回地图").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("搜索目的地").assertIsDisplayed()
        compose.onNodeWithText("更多").performClick()
        compose.onNodeWithText("返回地图").assertIsDisplayed()
    }
    @Test fun placeDetailsAndPlanningFeedback() {
        var requests = 0
        val planning = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent { Fixture { PlaceDetailScreen(destination, false, planning.value, { requests++; planning.value = true }, {}) } }
        compose.onNodeWithText(destination.name).assertIsDisplayed()
        compose.onNodeWithText("选择出行方式").performScrollTo()
        screenshot("place-detail-fixture")
        compose.onNodeWithText("选择出行方式").performClick()
        assertEquals(1, requests)
        compose.onNodeWithText("正在查询出行方案…").assertIsDisplayed()
        screenshot("place-planning-fixture")
    }
    @Test fun routePreviewStartsOnlyAfterExplicitTap() {
        var started = false
        var overview = false
        compose.setContent { Fixture { RoutePreviewScreen(session(), false, { started = true }, { overview = true }, {}, {}) } }
        compose.onNodeWithText("步行 · 查看全程").performClick()
        assertTrue(overview)
        val start = compose.onNodeWithText("开始步行导航")
        start.assertIsDisplayed()
        assertFalse(started)
        screenshot("route-preview-fixture")
        assertInsideCircle(start)
        start.performClick()
        assertTrue(started)
    }
    @Test fun navigationKeepsExitAndLocateInsideRoundScreen() {
        var closed = false
        var located = false
        compose.setContent { Fixture { JourneyNavigationMapScreen(session(), {}, { located = true }, { closed = true }, {}) } }
        val close = compose.onNodeWithContentDescription("关闭地图")
        val locate = compose.onNodeWithContentDescription("导航定位与方向")
        assertInsideCircle(close)
        assertInsideCircle(locate)
        compose.onNodeWithText("等待定位更新").assertIsDisplayed()
        screenshot("navigation-waiting-fix-fixture")
        locate.performClick()
        assertTrue(located)
        close.performClick()
        assertTrue(closed)
    }
    @Test fun navigationShowsInstructionAndRerouteFeedback() {
        val fixture = session().copy(location = LocationState(
            point = GeoPoint(23.1, 113.3), gpsState = GpsState.Good, lastUpdateEpochMillis = System.currentTimeMillis()
        ))
        val navigation = androidx.compose.runtime.mutableStateOf(fixture)
        compose.setContent { Fixture { JourneyNavigationMapScreen(navigation.value, {}, {}, {}, {}) } }
        compose.onNodeWithText("右转进入界面测试道路").assertIsDisplayed()
        screenshot("navigation-instruction-fixture")
        compose.runOnIdle { navigation.value = fixture.copy(navigation = fixture.navigation.copy(phase = NavigationPhase.Rerouting)) }
        compose.onNodeWithText("正在重新规划").assertIsDisplayed()
        screenshot("navigation-rerouting-fixture")
        compose.runOnIdle { navigation.value = fixture.copy(navigation = fixture.navigation.copy(phase = NavigationPhase.Paused)) }
        compose.onNodeWithText("Ⅱ  导航已暂停").assertIsDisplayed()
        compose.onNodeWithText("已暂停").assertIsDisplayed()
        screenshot("navigation-paused-fixture")
    }
    @Test fun navigationGlanceableActionsUseFixtureOnly() {
        var mapCount = 0
        var moreCount = 0
        compose.setContent {
            Fixture { NavigationInstructionScreen(session(), { mapCount++ }, { moreCount++ }, {}) }
        }
        compose.onNodeWithText("120 m").assertIsDisplayed()
        compose.onNodeWithText("地图").performClick()
        compose.onNodeWithText("选项").performClick()
        assertEquals(1, mapCount)
        assertEquals(1, moreCount)
        screenshot("phase3-instruction-fixture")
    }

    @Test fun navigationMenuDoesNotEndWithoutConfirmation() {
        var pauses = 0
        var ends = 0
        compose.setContent {
            Fixture {
                NavigationMoreScreen(
                    session = session(), onTripData = {}, onRouteOverview = {},
                    onToggleVoice = {}, onToggleHaptics = {},
                    onPauseResume = { pauses++ }, onAdvanceStep = {},
                    onSimulateOffRoute = {}, onEnd = { ends++ },
                )
            }
        }
        compose.onNodeWithText("暂停导航").performClick()
        assertEquals(1, pauses)
        assertEquals(0, ends)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("结束导航"))
        compose.onNodeWithText("结束导航").performClick()
        assertEquals(1, ends) // callback opens confirmation; fixture does not stop a real session
        screenshot("phase3-menu-fixture")
    }

    @Test fun recordingPauseResumeControlsStayInsideCircle() {
        val fixture = androidx.compose.runtime.mutableStateOf(JourneySession(recording = RecordingState(
            phase = RecordingPhase.Recording, distanceMeters = 1234.0, durationSeconds = 321)))
        var finished = false
        compose.setContent { Fixture { RecordingDashboardScreen(fixture.value, true, {
            fixture.value = fixture.value.copy(recording = fixture.value.recording.copy(phase = RecordingPhase.Paused))
        }, { finished = true }, {}) } }
        assertInsideCircle(compose.onNodeWithText("暂停"))
        assertInsideCircle(compose.onNodeWithText("地图"))
        compose.onNodeWithText("暂停").performClick()
        compose.onNodeWithText("已暂停").assertIsDisplayed()
        assertInsideCircle(compose.onNodeWithText("结束"))
        screenshot("recording-paused-fixture")
        compose.onNodeWithText("结束").performClick()
        assertTrue(finished)
    }
    @Test fun recordingMapControlsAndSavingFeedback() {
        var marked = false
        val saving = androidx.compose.runtime.mutableStateOf(false)
        var saveCalls = 0
        compose.setContent { Fixture {
            if (!saving.value) TrackMapScreen(JourneySession(recording = RecordingState(phase = RecordingPhase.Recording)),
                {}, {}, {}, { marked = true }, {}, { saving.value = true }, {})
            else SaveTrackScreen(JourneySession(), { saveCalls++ }, {}, {}, isSaving = true)
        } }
        assertInsideCircle(compose.onNodeWithText("暂停"))
        assertInsideCircle(compose.onNodeWithContentDescription("添加轨迹标记"))
        compose.onNodeWithContentDescription("添加轨迹标记").performClick()
        assertTrue(marked)
        screenshot("recording-map-fixture")
        compose.onNodeWithText("数据").performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("正在保存…"))
        compose.onNodeWithText("正在保存…").assertIsNotEnabled()
        compose.onNodeWithText("正在保存…").performClick()
        assertEquals(0, saveCalls)
        screenshot("recording-saving-fixture")
    }
    @Test fun recordingHistoryPersistsSegmentsAndMarkers() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, WearMapDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val repository = RoomTrackHistoryRepository(database.trackDao(), scope)
            val point = GeoPoint(30.0, 120.0)
            val points = listOf(point, GeoPoint(Double.NaN, Double.NaN), GeoPoint(30.001, 120.0))
            val id = repository.save(RecordingState(startedAtEpochMillis = System.currentTimeMillis(),
                phase = RecordingPhase.Paused, trackPoints = points, markerPoints = listOf(point), markerCount = 1))
            val restored = withTimeout(5000) { repository.tracks.first { it.any { track -> track.id == id } } }.single()
            assertEquals(3, restored.trackPoints.size)
            assertTrue(restored.trackPoints[1].latitude.isNaN())
            assertEquals(listOf(point), restored.markerPoints)
        } finally { scope.cancel(); database.close() }
    }
}
