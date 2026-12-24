package dev.pocketcity.core

/** Everything worth keeping between two sittings. Passing moments (a cake, a fall) are not kept. */
data class SavedResident(
    val id: ResidentId,
    val trust: Float,
    val fear: Float,
    val memories: List<Memory>,
    val wishGranted: Boolean,
    val sentHomeUntil: Float,
    val x: Float,
    val z: Float,
    val inside: Boolean,
)

data class Snapshot(
    val t: Float,
    val residents: List<SavedResident>,
    val affinity: Int,
    val statue: Boolean,
    val gusGuardFrom: Float?,
    val gusRetired: Boolean,
    val gusBlocks: Int,
    val umbrellaDropped: Boolean,
    val grudges: List<Grudge>,
    val log: List<LogEntry>,
    val paper: Paper?,
    val guide: GuideStep,
    val cakeOnStand: Boolean,
    val peeked: Set<ResidentId>,
    val dived: Set<ResidentId>,
    val boated: Boolean,
    val putByCafe: Set<ResidentId>,
    val dateToday: Boolean,
    val rainLogged: Boolean,
)
