package dev.pocketcity.core

enum class CakeState { FALLING, WAITING, CLAIMED }

class Cake(val x: Float) {
    var state = CakeState.FALLING
        internal set
    var fallLeft = Rules.FALL_SECONDS
        internal set
    val spot get() = Point(x, Rules.HOLD_Z)
}

/** The whole town. Only the simulation writes to it. */
class World {
    var t = Clock.at(1, Rules.START_HOUR)
        internal set
    val day get() = Clock.day(t)
    val hour get() = Clock.hour(t)

    val residents: Map<ResidentId, Resident> = ResidentId.entries.associateWith { id ->
        if (id == ResidentId.GUS) Resident(id, Rules.GUARD_X, 0.12f)
        else {
            val spot = Schedule.at(id, Rules.START_HOUR)
            Resident(id, spot.point.x, spot.point.z).also { it.inside = spot.inside }
        }
    }

    operator fun get(id: ResidentId) = residents.getValue(id)

    var rainLeft = 0f
        internal set
    var cake: Cake? = null
        internal set
    var cakeOnStand = true
        internal set
    var affinity = Rules.START_AFFINITY
        internal set
    var statue = false
        internal set

    var held: ResidentId? = null
        internal set
    var gusGuardFrom: Float? = null
        internal set
    var gusRetired = false
        internal set
    var gusBlocks = 0
        internal set
    /** Gus is standing by the fountain with his umbrella right now. */
    var gusOnGuard = false
        internal set
    /** Sideways shakes of whoever is being held, for their spin. */
    var heldFlips = 0
        internal set
    var umbrellaDropped = false
        internal set
    var roof: Building? = null
        internal set
    internal var roofLeft = 0f
    var paper: Paper? = null
        internal set

    val grudges = mutableListOf<Grudge>()
    val log = mutableListOf<LogEntry>()
    val guide = Guide()

    val raining get() = rainLeft > 0f

    fun averageTrust() = residents.values.map { it.trust }.average().toFloat()
}
