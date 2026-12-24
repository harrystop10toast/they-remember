package dev.pocketcity.core

/** Where one resident is while being picked up, carried and dropped, in town units. */
class Body(x: Float, z: Float) {
    var x = x
        private set
    var y = 0f
        private set
    var z = z
        private set
    var held = false
        private set
    var falling = false
        private set

    private var fromX = 0f
    private var fromY = 0f
    private var fromZ = 0f
    private var targetX = 0f
    private var targetY = 0f
    private var grabX = 0f
    private var elapsed = 0f

    fun grab() {
        held = true
        falling = false
        fromX = x
        fromY = y
        fromZ = z
        grabX = x
        targetX = x.coerceIn(Rules.HOLD_MIN_X, Rules.HOLD_MAX_X)
        targetY = Rules.LIFT_Y
        elapsed = 0f
    }

    /** [dx] right and [dy] up: pointer movement since the press, in town units. */
    fun carry(dx: Float, dy: Float) {
        if (!held) return
        targetX = (grabX + dx * Rules.GRAB_GAIN).coerceIn(Rules.HOLD_MIN_X, Rules.HOLD_MAX_X)
        targetY = (Rules.LIFT_Y + dy * Rules.GRAB_GAIN).coerceIn(Rules.HOLD_MIN_Y, Rules.HOLD_MAX_Y)
    }

    /** Where the hand is asking the resident to be, even if the glide has not caught up. */
    val handX get() = if (held) targetX else x
    val handY get() = if (held) targetY else y

    /** Walking: stands on the ground at this spot. */
    fun place(x: Float, z: Float) {
        this.x = x
        this.z = z
        y = 0f
        held = false
        falling = false
    }

    fun release(landX: Float? = null) {
        if (!held) return
        held = false
        falling = true
        // A quick flick can release before the glide ends: land where the hand was.
        x = landX ?: targetX
        z = Rules.HOLD_Z
        fromY = y
        elapsed = 0f
    }

    fun step(dt: Float) {
        if (held) {
            elapsed += dt
            val t = (elapsed / Rules.GLIDE_SECONDS).coerceAtMost(1f)
            x = fromX + (targetX - fromX) * t
            y = fromY + (targetY - fromY) * t
            z = fromZ + (Rules.HOLD_Z - fromZ) * t
        } else if (falling) {
            elapsed += dt
            val t = (elapsed / Rules.FALL_SECONDS).coerceAtMost(1f)
            y = fromY * (1f - t * t)
            if (t >= 1f) falling = false
        }
    }
}
