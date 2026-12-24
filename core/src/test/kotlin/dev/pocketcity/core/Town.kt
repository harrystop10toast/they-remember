package dev.pocketcity.core

import kotlin.random.Random

/** Test driver: plays the town the way a god would, and keeps every event. */
class Town(seed: Int = 1) {
    val sim = Simulation(Random(seed))
    val world get() = sim.world
    val events = mutableListOf<Pair<Float, WorldEvent>>()

    fun act(vararg actions: GodAction) {
        sim.step(0.05f, actions.toList()).forEach { events.add(world.t to it) }
    }

    fun run(seconds: Float) {
        repeat((seconds / 0.05f).toInt()) { act() }
    }

    fun until(day: Int, hour: Float) {
        val target = Clock.at(day, hour)
        while (world.t < target) act()
    }

    inline fun <reified T : WorldEvent> all() = events.map { it.second }.filterIsInstance<T>()

    fun resident(id: ResidentId) = world[id]

    /** Test set-up: stand someone outdoors at a spot. */
    fun outside(id: ResidentId, x: Float, z: Float = 0.12f) {
        val who = world[id]
        who.body.place(x, z)
        who.inside = false
        who.goal = null
    }

    fun feelings(id: ResidentId, trust: Float, fear: Float) {
        world[id].trust = trust
        world[id].fear = fear
    }

    /** Pick up, hold at (x, y), optionally shaking first, and let go. */
    fun drop(id: ResidentId, x: Float, y: Float = Rules.LIFT_Y, holdSeconds: Float = 0.5f, shake: List<Float> = emptyList()) {
        val body = world[id].body
        if (world[id].inside || body.y != 0f) outside(id, body.x.takeIf { !world[id].inside } ?: 0.4f)
        val fromX = body.x
        act(GodAction.Grab(id))
        check(world.held == id) { "could not grab $id: ${world[id].act} fear=${world[id].fear}" }
        fun carry(tx: Float) =
            act(GodAction.Carry((tx - fromX) / Rules.GRAB_GAIN, (y - Rules.LIFT_Y) / Rules.GRAB_GAIN))
        shake.forEach(::carry)
        carry(x)
        run(holdSeconds)
        act(GodAction.Release())
        run(0.6f)
    }

    fun dragSunTo(hour: Float) {
        val share = (hour - Rules.MORNING_HOUR) / (Rules.NIGHT_HOUR - Rules.MORNING_HOUR)
        act(GodAction.SunGrab)
        act(GodAction.SunDrag(Rules.SUN_MIN_X + share * (Rules.SUN_MAX_X - Rules.SUN_MIN_X)))
    }

    fun hiding() = world.residents.values.filter { it.act == Act.HIDING }.map { it.id }.toSet()

    /** Day 1: Gus goes in. Day 2: the hand is seen and the town hides. */
    fun gusFountainThenScare() {
        drop(ResidentId.GUS, 0f)
        until(2, 8.2f)
        act(GodAction.Tap(ResidentId.OLA))
        run(1.5f)
    }

    fun cakeAndApology() {
        act(GodAction.DropCake(-0.3f))
        run(60f)
    }
}
