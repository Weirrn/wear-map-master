package com.stillecho.wearmap.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JourneySessionTest {
    @Test
    fun combinedNavigationAndRecordingState_isExpressedWithoutCouplingModules() {
        val session = JourneySession(
            appState = AppSessionState.NavigatingAndRecording,
            navigation = NavigationState(phase = NavigationPhase.Navigating),
            recording = RecordingState(phase = RecordingPhase.Recording),
        )

        assertTrue(session.isNavigating)
        assertTrue(session.isRecording)
    }

    @Test
    fun completedStates_areNotReportedAsActive() {
        val session = JourneySession(
            navigation = NavigationState(phase = NavigationPhase.Completed),
            recording = RecordingState(phase = RecordingPhase.Completed),
        )

        assertFalse(session.isNavigating)
        assertFalse(session.isRecording)
    }

    @Test
    fun uiState_defaultsToPowerSavingDisplayModes() {
        val state = JourneyUiState()

        assertEquals(NavigationDisplayMode.INSTRUCTION, state.navigationDisplayMode)
        assertEquals(RecordingDisplayMode.METRICS, state.recordingDisplayMode)
        assertFalse(state.session.map.isVisible)
        assertFalse(state.session.map.isRenderingEnabled)
    }
}
