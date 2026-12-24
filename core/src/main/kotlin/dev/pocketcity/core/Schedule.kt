package dev.pocketcity.core

/** A place to be, and whether being there means being indoors. */
data class Spot(val point: Point, val inside: Boolean = false)

/** Where each resident wants to be, by hour. */
object Schedule {
    fun home(id: ResidentId) = Spot(Point(id.homeX, Rules.DOOR_Z), inside = true)

    private val gusRounds = listOf(
        Point(-0.48f, Rules.OUTSIDE_Z), Point(-0.12f, 0.12f), Point(-0.24f, Rules.OUTSIDE_Z), Point(0.30f, 0.12f),
        Point(0f, Rules.OUTSIDE_Z), Point(-0.48f, 0.12f), Point(0.24f, Rules.OUTSIDE_Z), Point(0.12f, 0.12f),
    )

    fun at(id: ResidentId, hour: Float): Spot = when {
        hour >= 8f && hour < 17f -> when (id) {
            ResidentId.GUS -> Spot(gusRounds[hour.toInt() % gusRounds.size])
            ResidentId.WREN -> Spot(Point(Rules.MUSIC_X, Rules.MUSIC_Z))
            // In and just outside the door every game hour; neighbours take turns.
            else -> if ((hour.toInt() + id.ordinal) % 2 == 1) Spot(Point(id.workX, Rules.OUTSIDE_Z))
            else Spot(Point(id.workX, Rules.DOOR_Z), inside = true)
        }
        hour >= 17f && hour < 20f -> when (id) {
            ResidentId.MINA -> Spot(Point(-0.24f, 0.12f))
            ResidentId.THEO -> Spot(Point(-0.12f, 0.12f))
            ResidentId.GUS -> Spot(Point(0.48f, 0.12f))
            ResidentId.OLA -> Spot(Point(0f, Rules.DOOR_Z), inside = true)
            ResidentId.BEX -> Spot(Point(0f, Rules.OUTSIDE_Z))
            ResidentId.WREN -> Spot(Point(Rules.MUSIC_X, Rules.MUSIC_Z))
        }
        else -> home(id) // 06-08 at home, 20-22 walking there, 22-06 asleep
    }
}
