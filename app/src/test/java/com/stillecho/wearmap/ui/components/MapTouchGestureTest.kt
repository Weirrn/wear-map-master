package com.stillecho.wearmap.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTouchGestureTest {
    @Test fun smallTapMovementDoesNotHideControls() {
        val gesture = MapTouchGesture(8f)
        gesture.start(100f, 100f)
        assertFalse(gesture.move(104f, 104f))
        assertFalse(gesture.move(108f, 100f))
    }

    @Test fun dragReportsInteractionOnlyOnceUntilNextTouch() {
        val gesture = MapTouchGesture(8f)
        gesture.start(100f, 100f)
        assertTrue(gesture.move(110f, 100f))
        assertFalse(gesture.move(140f, 100f))
        gesture.finish()
        gesture.start(140f, 100f)
        assertFalse(gesture.move(141f, 100f))
        assertTrue(gesture.move(150f, 100f))
    }

    @Test fun secondFingerHidesControlsWithoutWaitingForMovement() {
        val gesture = MapTouchGesture(8f)
        gesture.start(100f, 100f)
        assertTrue(gesture.multiTouch())
        assertFalse(gesture.multiTouch())
        assertFalse(gesture.move(150f, 150f))
    }

    @Test fun diagonalAndEdgeDragsUseTheSameThreshold() {
        val gesture = MapTouchGesture(8f)
        gesture.start(0f, 100f)
        assertTrue(gesture.move(6f, 106f))
        gesture.finish()
        gesture.start(383f, 100f)
        assertTrue(gesture.move(370f, 100f))
    }
}
