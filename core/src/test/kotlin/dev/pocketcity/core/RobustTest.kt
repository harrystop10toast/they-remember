package dev.pocketcity.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class RobustTest {
    @Test fun pathsNeverCrossFountain() {
        PathGraph.segments.forEach { (a, b) -> assertFalse("$a $b", PathGraph.crossesFountain(a, b)) }
        val random = Random(7)
        val places = PathGraph.nodes + List(300) { Point(random.nextFloat() * 1.1f - 0.55f, 0.12f) }
            .filter { abs(it.x) >= Rules.FOUNTAIN_RADIUS }
        repeat(3000) {
            val from = places[random.nextInt(places.size)]
            val to = places[random.nextInt(places.size)]
            var here = from
            for (next in PathGraph.route(from, to)) {
                assertFalse("$from -> $to via $here $next", PathGraph.crossesFountain(here, next))
                here = next
            }
            assertTrue("$from -> $to stops at $here", here.to(to) < 1e-4f)
        }
    }

    private fun randomAction(random: Random, town: Town): GodAction? {
        if (random.nextInt(25) != 0) return null
        val who = ResidentId.entries[random.nextInt(6)]
        val x = random.nextFloat() * 1.2f - 0.6f
        if (town.world.held != null) {
            return if (random.nextBoolean()) GodAction.Carry(x, random.nextFloat() - 0.5f)
            else GodAction.Release(cancelled = random.nextInt(8) == 0)
        }
        return when (random.nextInt(8)) {
            0 -> GodAction.Tap(who)
            1, 2 -> GodAction.Grab(who)
            3 -> GodAction.TapCloud
            4 -> GodAction.SunGrab
            5 -> GodAction.SunDrag(x)
            6 -> GodAction.DropCake(x)
            else -> GodAction.TapRoof(Building.entries[random.nextInt(5)])
        }
    }

    @Test fun noOneGetsStuck() {
        for (seed in 1..50) {
            val town = Town(seed)
            val random = Random(seed * 31)
            val world = town.world
            val wentHome = mutableSetOf<ResidentId>()
            var night = false
            val excused = mutableSetOf<ResidentId>() // picked up, or at a cake, during this night
            while (world.t < Clock.at(21, 6f)) {
                town.sim.step(0.1f, listOfNotNull(randomAction(random, town)))
                for (who in world.residents.values) {
                    assertTrue(who.trust in -100f..100f && who.fear in 0f..100f)
                    assertTrue("seed $seed ${who.id} at ${who.body.x}", who.body.x in -0.6f..0.6f)
                    assertTrue(who.body.y in 0f..0.4f)
                    if (who.inside && abs(who.body.x - who.id.homeX) < 1e-3f) wentHome.add(who.id)
                }
                val dark = Clock.isNight(world.t)
                if (dark && !night) {
                    wentHome.clear()
                    excused.clear()
                }
                if (dark) {
                    world.held?.let(excused::add)
                    val atCake = setOf(Act.TO_CAKE, Act.EATING, Act.TO_SLICE, Act.LOOK_UP)
                    excused.addAll(world.residents.values.filter { it.act in atCake }.map { it.id })
                }
                if (!dark && night) {
                    // The god's hand and the slow walk to a cake can both outlast a short night.
                    val missing = ResidentId.entries.toSet() - wentHome - excused
                    assertEquals("seed $seed day ${world.day}", emptySet<ResidentId>(), missing)
                }
                night = dark
            }
        }
    }

    @Test fun sameSeedSameResult() {
        fun play(): List<Any> {
            val town = Town(3)
            val random = Random(99)
            repeat(20000) { town.sim.step(0.1f, listOfNotNull(randomAction(random, town))).forEach { town.events.add(town.world.t to it) } }
            return town.events + town.world.residents.values.map { listOf(it.trust, it.fear, it.body.x, it.body.z, it.memories) }
        }
        assertEquals(play(), play())
    }

    @Test fun dialogueNeverRepeatsALine() {
        val dialogue = Dialogue(
            mapOf(ResidentId.GUS to mapOf(Trigger.IDLE to listOf("a", "b", "c"))), Random(5))
        var last: String? = null
        repeat(200) {
            val line = dialogue.pick(ResidentId.GUS, Trigger.IDLE)
            assertTrue(line != null && line != last)
            last = line
        }
    }

    @Test fun guideRunsItsFiveSteps() {
        val town = Town()
        val guide = town.world.guide
        town.act(GodAction.Tap(ResidentId.GUS))
        assertEquals(GuideStep.DROP_GUS, guide.step)
        town.drop(ResidentId.GUS, 0f)
        assertEquals(GuideStep.SUN, guide.step)
        town.dragSunTo(22f)
        assertEquals(GuideStep.MORNING, guide.step)
        town.until(2, 8.2f)
        town.act(GodAction.Tap(ResidentId.OLA))
        assertEquals(GuideStep.CAKE, guide.step)
        town.run(1.5f)
        town.cakeAndApology()
        assertTrue(guide.step >= GuideStep.TOWN)
    }
}
