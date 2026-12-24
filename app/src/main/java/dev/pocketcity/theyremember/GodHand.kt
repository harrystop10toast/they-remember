package dev.pocketcity.theyremember

import android.os.SystemClock
import android.util.Log
import com.pico.spatial.ui.foundation.gesture.SpatialPointerInfo
import dev.pocketcity.core.Gesture
import dev.pocketcity.core.GodAction
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.TapOrDrag

/** Turns the pointer into god actions. It never touches the town itself. */
class GodHand {
    private val gestures = TapOrDrag()
    private var pointer: Long? = null
    private var target: ResidentId? = null
    private var dragging = false
    private val queued = mutableListOf<GodAction>()

    /** Town units per dp of pointer movement. */
    var townPerDp = 0f

    fun onPointer(info: SpatialPointerInfo, density: Float) {
        val id = info.pointerId.toString().hashCode().toLong()
        if (pointer == null) {
            val name = info.targetedEntity?.getName().orEmpty()
            if (!info.pressed || !name.startsWith("res:")) return
            target = ResidentId.valueOf(name.removePrefix("res:"))
            pointer = id
        }
        if (pointer != id) return
        apply(gestures.sample(info.x / density, info.y / density, info.pressed, SystemClock.uptimeMillis()))
        if (!info.pressed) pointer = null
    }

    /** The actions gathered since the last frame, including a release the pointer never sent. */
    fun take(): List<GodAction> {
        gestures.tick(SystemClock.uptimeMillis())?.let {
            apply(it)
            pointer = null
        }
        return queued.toList().also { queued.clear() }
    }

    private fun apply(gesture: Gesture?) {
        val who = target ?: return
        when (gesture) {
            Gesture.Tap -> add(GodAction.Tap(who))
            is Gesture.Drag -> {
                if (!dragging) {
                    dragging = true
                    add(GodAction.Grab(who))
                }
                queued.add(GodAction.Carry(gesture.dx * townPerDp, -gesture.dy * townPerDp)) // screen y is down
            }
            is Gesture.Release -> {
                dragging = false
                add(GodAction.Release(gesture.cancelled))
            }
            null -> Unit
        }
    }

    private fun add(action: GodAction) {
        Log.i(TAG, "god $action")
        queued.add(action)
    }
}
