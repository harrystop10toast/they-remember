package dev.pocketcity.core

enum class ResidentId(val bravery: Float, val homeX: Float, val workX: Float) {
    MINA(0.4f, -0.48f, -0.48f),
    THEO(0.5f, -0.24f, -0.24f),
    GUS(0.2f, 0.48f, 0.48f),
    OLA(0.6f, 0.24f, 0.24f),
    BEX(0.9f, 0f, 0f),
    WREN(0.7f, 0.48f, 0.48f);

    val displayName get() = name.lowercase().replaceFirstChar { it.uppercase() }
}

enum class Building(val x: Float) {
    BAKERY(-0.48f), FLOWER_SHOP(-0.24f), CAFE(0f), LIBRARY(0.24f), ROW_HOUSE(0.48f)
}

enum class MemoryKind(val permanent: Boolean = false) {
    FOUNTAIN(true), CAKE(true), WISH(true), DIVE, PUT_DOWN, PEEK, RAIN
}

data class Memory(val kind: MemoryKind, val day: Int, val hour: Float, val aboutId: ResidentId?, val firstHand: Boolean)

/** What a resident is doing when it is not simply following the day. */
enum class Act {
    ROUTINE, HELD, FALLING, DUNKED, FIST, BOAT, DIVED, SCREAM, HIDING, PEEK, TO_CAKE, EATING, TO_SLICE, LOOK_UP
}

class Resident(val id: ResidentId, x: Float, z: Float) {
    val body = Body(x, z)
    var trust = 0f
        internal set
    var fear = 0f
        internal set
    val memories: List<Memory> get() = remembered
    internal val remembered = mutableListOf<Memory>()

    var act = Act.ROUTINE
        internal set
    var inside = false
        internal set
    var wishGranted = false
        internal set

    /** Seconds left in a timed act. */
    var actLeft = 0f
        internal set
    internal var hideLeft = 0f
    internal var sentHomeUntil = 0f
    internal var slice: Point? = null

    /** Dunked and not allowed out again yet. */
    fun sentHome(t: Float) = sentHomeUntil > t
    var goal: Spot? = null
        internal set
    internal val route = ArrayDeque<Point>()
    internal var sheltering = false

    internal fun feel(fearBy: Float = 0f, trustBy: Float = 0f) {
        fear = (fear + fearBy).coerceIn(0f, Rules.FEAR_MAX)
        trust = (trust + trustBy).coerceIn(Rules.TRUST_MIN, Rules.TRUST_MAX)
    }

    /** Keeps the newest memories, but never drops a fountain, cake or wish. */
    internal fun remember(memory: Memory) {
        remembered.add(memory)
        while (remembered.size > Rules.MEMORY_LIMIT) {
            val oldest = remembered.indexOfFirst { !it.kind.permanent }
            if (oldest < 0) break
            remembered.removeAt(oldest)
        }
    }
}

/** A fountain drop that has not been made up for yet. */
data class Grudge(val victim: ResidentId, val day: Int, var warned: Boolean = false)

/** Everything the god can do. The scene sends these and never changes state itself. */
sealed interface GodAction {
    data class Tap(val who: ResidentId) : GodAction
    data class Grab(val who: ResidentId) : GodAction
    /** Pointer movement since the grab, in town units, +y up. */
    data class Carry(val dx: Float, val dy: Float) : GodAction
    data class Release(val cancelled: Boolean = false) : GodAction
    data object TapCloud : GodAction
    data object SunGrab : GodAction
    data class SunDrag(val x: Float) : GodAction
    data class DropCake(val x: Float) : GodAction
    data class TapRoof(val building: Building) : GodAction
    data object TapPaper : GodAction
    data object SkipGuide : GodAction
}

enum class Trigger {
    IDLE, WISH_HINT, PICKED_UP, PUT_DOWN, FOUNTAIN, WITNESS, WARN, HIDE, CAKE, RAIN, WISH_GRANTED,
    MORNING_AFTER, BLOCKED, DIVE, SCORE
}

data class ScoreCard(val judge: ResidentId, val score: Int)

/** What happened, for the scene to draw and sound. */
sealed interface WorldEvent {
    data class Say(val who: ResidentId, val trigger: Trigger) : WorldEvent
    data class Splash(val who: ResidentId) : WorldEvent
    data class Laughed(val who: ResidentId) : WorldEvent
    data class Bonk(val saved: ResidentId, val block: Int) : WorldEvent
    data object GusMissed : WorldEvent
    data object Boat : WorldEvent
    data class Dive(val who: ResidentId, val score: Int, val flips: Int, val cards: List<ScoreCard>) : WorldEvent
    data class Screamed(val who: ResidentId) : WorldEvent
    data object Warned : WorldEvent
    data class Hid(val who: ResidentId) : WorldEvent
    data class CameOut(val who: ResidentId) : WorldEvent
    data class CakeLanded(val x: Float) : WorldEvent
    data class Peeked(val who: ResidentId) : WorldEvent
    data class CakeEaten(val who: ResidentId) : WorldEvent
    data class Slice(val who: ResidentId) : WorldEvent
    data class LookedUp(val who: ResidentId) : WorldEvent
    data class Waved(val who: ResidentId) : WorldEvent
    data class WishGranted(val who: ResidentId) : WorldEvent
    data class Rain(val on: Boolean) : WorldEvent
    data object DateStarted : WorldEvent
    data object StatueAppeared : WorldEvent
    data object GusOnGuard : WorldEvent
    data object GusRetired : WorldEvent
    data class PaperDelivered(val paper: Paper) : WorldEvent
}
