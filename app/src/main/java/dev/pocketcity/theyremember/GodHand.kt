package dev.pocketcity.theyremember

import android.os.SystemClock
import android.util.Log
import com.pico.spatial.ui.foundation.gesture.SpatialPointerInfo
import dev.pocketcity.core.Building
import dev.pocketcity.core.Gesture
import dev.pocketcity.core.GodAction
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.Rules
import dev.pocketcity.core.TapOrDrag

/** The hand on the city itself, which the story's rules know nothing about. */
sealed interface Touch {
    data class Tap(val name: String) : Touch
    data class Pick(val name: String) : Touch
    data class Carry(val dx: Float, val dy: Float) : Touch
    data class LetGo(val cancelled: Boolean) : Touch
    data class Stir(val dx: Float, val dy: Float) : Touch
    data object StirEnd : Touch
}

/** Turns the pointer into god actions. It never touches the town itself. */
class GodHand {
    private val gestures = TapOrDrag()
    private var pointer: Long? = null
    private var target = ""
    private var dragging = false
    private var sunStart = 0f
    private val queued = mutableListOf<GodAction>()
    private val touches = mutableListOf<Touch>()

    fun takeTouches() = touches.toList().also { touches.clear() }
    private val cityThing get() = listOf("npc:", "car:", "truck:", "bus:").any { target.startsWith(it) }

    /** Town units per dp of pointer movement. */
    var townPerDp = 0f
    /** Where the sun is now, so that a drag starts from it. */
    var sunX = 0f
    var cakeOnStand = true

    /** While the cake is being dragged: how far along and above the ground it is. */
    var cakeGhost: Pair<Float, Float>? = null
        private set

    fun onPointer(info: SpatialPointerInfo, density: Float) {
        val id = info.pointerId.toString().hashCode().toLong()
        if (pointer == null) {
            val name = info.targetedEntity?.getName().orEmpty()
            if (!info.pressed || name.isEmpty()) return
            target = name
            sunStart = sunX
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
        when (gesture) {
            Gesture.Tap -> tap()
            is Gesture.Drag -> drag(gesture.dx * townPerDp, -gesture.dy * townPerDp) // screen y is down
            is Gesture.Release -> release(gesture.cancelled)
            null -> Unit
        }
    }

    private fun resident() =
        if (target.startsWith("res:")) ResidentId.valueOf(target.removePrefix("res:")) else null

    private fun tap() {
        resident()?.let { return add(GodAction.Tap(it)) }
        if (cityThing || target.startsWith("gossip:") || target.startsWith("post:") || target.startsWith("rager:") || target.startsWith("ufo:") || target.startsWith("monument:")) touches.add(Touch.Tap(target))
        if (target == "paper") add(GodAction.TapPaper)
        if (target == "cloud") add(GodAction.TapCloud)
        if (target == "sun") add(GodAction.SunGrab)
        if (target.startsWith("roof:")) add(GodAction.TapRoof(Building.valueOf(target.removePrefix("roof:"))))
    }

    private fun drag(dx: Float, dy: Float) {
        val who = resident()
        val first = !dragging
        dragging = true
        when {
            cityThing -> {
                if (first) touches.add(Touch.Pick(target))
                touches.add(Touch.Carry(dx, dy))
            }
            target == "cloud" -> touches.add(Touch.Stir(dx, dy))
            who != null -> {
                if (first) add(GodAction.Grab(who))
                queued.add(GodAction.Carry(dx, dy))
            }
            target == "sun" -> {
                if (first) add(GodAction.SunGrab)
                queued.add(GodAction.SunDrag(sunStart + dx))
            }
            target == "stand" && cakeOnStand ->
                cakeGhost = (STAND_X + dx).coerceIn(Rules.HOLD_MIN_X, Rules.HOLD_MAX_X) to
                    (0.10f + dy).coerceIn(0.04f, 0.30f)
        }
    }

    private fun release(cancelled: Boolean) {
        if (dragging && cityThing) touches.add(Touch.LetGo(cancelled))
        if (dragging && target == "cloud") touches.add(Touch.StirEnd)
        dragging = false
        if (resident() != null) add(GodAction.Release(cancelled))
        cakeGhost?.let { (x, _) -> if (!cancelled) add(GodAction.DropCake(x)) }
        cakeGhost = null
    }

    private fun add(action: GodAction) {
        Log.i(TAG, "god $action")
        queued.add(action)
    }

    companion object {
        const val STAND_X = -0.50f
    }
}
