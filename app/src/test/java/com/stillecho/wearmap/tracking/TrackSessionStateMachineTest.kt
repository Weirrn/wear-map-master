package com.stillecho.wearmap.tracking

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackSessionStateMachineTest {
    @Test
    fun supportsStartPauseResumeAndFinish() {
        var state = TrackSessionState.Idle
        state = TrackSessionStateMachine.reduce(state, TrackSessionEvent.Start)
        assertEquals(TrackSessionState.Recording, state)
        state = TrackSessionStateMachine.reduce(state, TrackSessionEvent.Pause)
        assertEquals(TrackSessionState.Paused, state)
        state = TrackSessionStateMachine.reduce(state, TrackSessionEvent.Resume)
        assertEquals(TrackSessionState.Recording, state)
        state = TrackSessionStateMachine.reduce(state, TrackSessionEvent.Finish)
        assertEquals(TrackSessionState.Finished, state)
    }

    @Test
    fun finishedSessionCannotRestart() {
        val state = TrackSessionStateMachine.reduce(
            TrackSessionState.Finished,
            TrackSessionEvent.Start,
        )
        assertEquals(TrackSessionState.Finished, state)
    }
}
