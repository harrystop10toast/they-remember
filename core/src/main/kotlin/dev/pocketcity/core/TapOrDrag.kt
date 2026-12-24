package dev.pocketcity.core

import kotlin.math.hypot

/** Drag and release offsets are measured from the press point, in dp, +y down. */
sealed interface Gesture {
    data object Tap : Gesture
    data class Drag(val dx: Float, val dy: Float) : Gesture
    data class Release(val cancelled: Boolean) : Gesture
}

/** Turns raw samples of a single pointer into Tap / Drag / Release. */
class TapOrDrag {
    private var holding = false
    private var dragging = false
    private var startX = 0f
    private var startY = 0f
    private var lastMs = 0L

    fun sample(x: Float, y: Float, pressed: Boolean, timeMs: Long): Gesture? {
        if (!holding) {
            if (pressed) {
                holding = true
                dragging = false
                startX = x
                startY = y
                lastMs = timeMs
            }
            return null
        }
        lastMs = timeMs
        val dx = x - startX
        val dy = y - startY
        if (hypot(dx, dy) >= Rules.TAP_SLOP_DP) dragging = true
        if (!pressed) {
            holding = false
            return if (dragging) Gesture.Release(cancelled = false) else Gesture.Tap
        }
        return if (dragging) Gesture.Drag(dx, dy) else null
    }

    /** Call every frame: a pointer can leave the volume without ever sending a release. */
    fun tick(timeMs: Long): Gesture? {
        if (!holding || timeMs - lastMs < Rules.LOST_RELEASE_MS) return null
        holding = false
        return if (dragging) Gesture.Release(cancelled = true) else null
    }
}
