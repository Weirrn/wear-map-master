package com.stillecho.wearmap.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationUiReducerTest {
    @Test
    fun navigationStateTransitionsThroughGuidanceRerouteAndArrival() {
        var state = NavigationUiReducer.reduce(NavigationUiModel(), NavigationUiEvent.Started)
        assertTrue(state.active)

        state = NavigationUiReducer.reduce(
            state,
            NavigationUiEvent.GuidanceUpdated(
                nextRoadName = "测试路",
                nextActionDistanceMeters = 80,
                remainingDistanceMeters = 1_200,
                remainingTimeSeconds = 900,
            ),
        )
        assertEquals("测试路", state.nextRoadName)
        assertEquals(80, state.nextActionDistanceMeters)

        state = NavigationUiReducer.reduce(state, NavigationUiEvent.RerouteStarted)
        assertTrue(state.rerouting)
        state = NavigationUiReducer.reduce(state, NavigationUiEvent.RerouteFinished)
        assertFalse(state.rerouting)

        state = NavigationUiReducer.reduce(state, NavigationUiEvent.Arrived)
        assertFalse(state.active)
        assertTrue(state.arrived)
    }
}
