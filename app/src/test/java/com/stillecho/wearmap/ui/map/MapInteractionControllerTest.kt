package com.stillecho.wearmap.ui.map

import com.stillecho.wearmap.domain.model.MapCameraState
import org.junit.Assert.*
import org.junit.Test

class MapInteractionControllerTest {
    @Test fun crownKeepsFollowAndPinchBecomesNextCrownBaseline() {
        val camera = MapInteractionController()
        camera.zoomBy(0.5f)
        assertEquals(MapCameraState.FollowNavigation, camera.state.value.cameraMode)
        camera.onUserInteraction()
        camera.onCameraZoomChanged(10.25f)
        camera.zoomBy(0.5f)
        assertEquals(10.75f, camera.state.value.zoomLevel, 0.001f)
        assertEquals(MapCameraState.FreeExplore, camera.state.value.cameraMode)
        camera.returnToNavigation()
        assertEquals(10.75f, camera.state.value.zoomLevel, 0.001f)
        assertEquals(MapCameraState.FollowNavigation, camera.state.value.cameraMode)
    }
    @Test fun repeatedRecenterRequestsAndInvalidZoomAreSafe() {
        val camera = MapInteractionController()
        camera.returnToNavigation()
        camera.returnToNavigation()
        assertEquals(2, camera.state.value.cameraRequestId)
        camera.zoomBy(Float.NaN)
        camera.onCameraZoomChanged(Float.POSITIVE_INFINITY)
        assertEquals(16f, camera.state.value.zoomLevel, 0.001f)
        camera.zoomBy(-100f)
        assertEquals(3f, camera.state.value.zoomLevel, 0.001f)
    }
}
