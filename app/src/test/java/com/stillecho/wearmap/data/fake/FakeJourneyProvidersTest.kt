package com.stillecho.wearmap.data.fake

import com.stillecho.wearmap.domain.model.ActivityType
import com.stillecho.wearmap.domain.model.Destination
import com.stillecho.wearmap.domain.model.GeoPoint
import com.stillecho.wearmap.domain.model.LocationState
import com.stillecho.wearmap.domain.model.MapCameraState
import com.stillecho.wearmap.domain.model.MapOrientation
import com.stillecho.wearmap.domain.model.NavigationPhase
import com.stillecho.wearmap.domain.model.RecordingPhase
import com.stillecho.wearmap.domain.repository.LocationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeJourneyProvidersTest {
    private val destination = Destination(
        id = "guangzhou-east",
        name = "广州东站",
        address = "天河区林和西路",
        point = GeoPoint(23.1497, 113.3241),
    )

    @Test
    fun navigationEngine_calculatesAdvancesReroutesAndCompletes() = runBlocking {
        val engine = FakeNavigationEngine()
        val route = engine.calculateWalkingRoute(destination)

        assertEquals(2_400, route.distanceMeters)
        assertEquals(5, route.steps.size)
        assertEquals(route.distanceMeters, route.steps.sumOf { it.distanceMeters })
        assertEquals(NavigationPhase.Preview, engine.state.value.phase)

        engine.start(route)
        engine.advanceStep()
        assertEquals(1, engine.state.value.currentStepIndex)
        assertEquals(1_950, engine.state.value.remainingDistanceMeters)

        engine.simulateOffRoute()
        assertTrue(engine.state.value.isOffRoute)
        assertEquals(NavigationPhase.Rerouting, engine.state.value.phase)

        engine.restore(route, route.steps.lastIndex, 580, 0, isOffRoute = false)
        assertEquals(NavigationPhase.Completed, engine.state.value.phase)

        engine.reroute()
        assertFalse(engine.state.value.isOffRoute)
        assertEquals(NavigationPhase.Navigating, engine.state.value.phase)

        engine.complete()
        assertEquals(NavigationPhase.Completed, engine.state.value.phase)
        assertEquals(0, engine.state.value.remainingDistanceMeters)

        engine.restore(route, 3, 620, 280, isOffRoute = true)
        assertEquals(3, engine.state.value.currentStepIndex)
        assertEquals(620, engine.state.value.remainingDistanceMeters)
        assertEquals(280, engine.state.value.remainingSeconds)
        assertEquals(NavigationPhase.Rerouting, engine.state.value.phase)
    }

    @Test
    fun trackRecorder_onlyGrowsWhileRecording() {
        val recorder = FakeTrackRecorder(StubLocationProvider())

        recorder.start(ActivityType.Walking)
        recorder.tick(10)
        val beforePause = recorder.state.value
        assertEquals(RecordingPhase.Recording, beforePause.phase)
        assertEquals(10, beforePause.durationSeconds)
        assertTrue(beforePause.distanceMeters > 0.0)

        recorder.pause()
        recorder.tick(10)
        assertEquals(beforePause.durationSeconds, recorder.state.value.durationSeconds)

        recorder.resume()
        recorder.tick(5)
        assertEquals(15, recorder.state.value.durationSeconds)
        recorder.addMarker()
        assertEquals(1, recorder.state.value.markerCount)
        assertEquals(1, recorder.state.value.markerPoints.size)

        recorder.finish()
        assertEquals(RecordingPhase.Completed, recorder.state.value.phase)
        recorder.discard()
        assertEquals(RecordingPhase.Idle, recorder.state.value.phase)

        recorder.restore(ActivityType.Hiking, 1_935, 3_840.0, paused = true)
        assertEquals(ActivityType.Hiking, recorder.state.value.activityType)
        assertEquals(1_935, recorder.state.value.durationSeconds)
        assertEquals(3_840.0, recorder.state.value.distanceMeters, 0.0)
        assertEquals(RecordingPhase.Paused, recorder.state.value.phase)
    }

    @Test
    fun mapController_handlesExploreZoomReturnAndOrientation() {
        val controller = FakeMapController()

        controller.setVisibility(isVisible = true, isRenderingEnabled = true)
        assertEquals(true, controller.state.value.isVisible)
        assertEquals(true, controller.state.value.isRenderingEnabled)

        controller.onUserInteraction()
        assertEquals(MapCameraState.FreeExplore, controller.state.value.cameraMode)

        controller.zoomBy(100f)
        assertEquals(20f, controller.state.value.zoomLevel)
        controller.requestCameraFit()
        assertEquals(1, controller.state.value.cameraRequestId)
        controller.beginReturnToNavigation(2)
        assertEquals(MapCameraState.ReturningToNavigation(2), controller.state.value.cameraMode)

        controller.returnToNavigation()
        assertEquals(MapCameraState.FollowNavigation, controller.state.value.cameraMode)
        controller.toggleOrientation()
        assertEquals(MapOrientation.NorthUp, controller.state.value.orientation)

        controller.setVisibility(isVisible = false, isRenderingEnabled = true)
        assertEquals(false, controller.state.value.isVisible)
        assertEquals(false, controller.state.value.isRenderingEnabled)
    }
}

private class StubLocationProvider : LocationProvider {
    private val mutableState = MutableStateFlow(
        LocationState(
            point = GeoPoint(23.1327, 113.3268, 42.0),
            speedKmh = 5.2,
        ),
    )
    override val state: StateFlow<LocationState> = mutableState
    override fun start() = Unit
    override fun stop() = Unit
    override fun simulateGpsCycle() = Unit
}
