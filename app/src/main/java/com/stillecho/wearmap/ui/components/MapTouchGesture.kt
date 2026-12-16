package com.stillecho.wearmap.ui.components

import kotlin.math.hypot

internal class MapTouchGesture(private val touchSlop: Float) {
    private var originX = 0f
    private var originY = 0f
    private var interacting = false

    fun start(positionX: Float, positionY: Float) {
        originX = positionX
        originY = positionY
        interacting = false
    }

    fun move(positionX: Float, positionY: Float): Boolean =
        if (hypot(positionX - originX, positionY - originY) > touchSlop) multiTouch() else false

    fun multiTouch(): Boolean {
        if (interacting) return false
        interacting = true
        return true
    }

    fun finish() {
        interacting = false
    }
}
