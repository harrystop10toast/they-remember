package dev.pocketcity.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComedyTest {
    private val town = Town()

    /** Gus has been dunked and apologised to, and it is the next working day. */
    private fun guardDuty() {
        town.gusFountainThenScare()
        town.cakeAndApology()
        town.until(3, 9.5f)
    }

    @Test fun fountainOrder() {
        val gus = ResidentId.GUS
        val mina = ResidentId.MINA
        assertEquals(Outcome.BOAT, FountainRules.decide(gus, 30f, 0f, true, 0))
        assertEquals(Outcome.DIVE, FountainRules.decide(mina, 25f, 29f, true, 0))
        assertEquals(Outcome.BONK, FountainRules.decide(mina, 24f, 0f, true, 1))
        assertEquals(Outcome.BONK, FountainRules.decide(mina, 90f, 30f, true, 0))
        assertEquals(Outcome.FOUNTAIN, FountainRules.decide(mina, 24f, 0f, true, 2))
        assertEquals(Outcome.FOUNTAIN, FountainRules.decide(mina, 0f, 0f, false, 0))
        assertEquals(Outcome.DIVE, FountainRules.decide(gus, 30f, 0f, false, 0))
    }

    private fun bexDives(standsNear: Boolean) {
        town.outside(ResidentId.BEX, if (standsNear) -0.2f else 0.5f)
        town.gusFountainThenScare()
        town.cakeAndApology()
        town.until(2, 12f)
        town.outside(ResidentId.BEX, 0.3f)
        town.drop(ResidentId.BEX, 0f, y = 0.3f)
        assertEquals(ResidentId.BEX, town.all<WorldEvent.Dive>().single().who)
    }

    @Test fun bexCanDiveAfterApologyHavingStoodNear() = bexDives(true)

    @Test fun bexCanDiveAfterApologyHavingStoodFar() = bexDives(false)

    @Test fun gusGuardsOnlyAfterApology() {
        town.drop(ResidentId.GUS, 0f)
        town.until(2, 10f)
        assertTrue(town.all<WorldEvent.GusOnGuard>().isEmpty())

        val apologised = Town()
        apologised.gusFountainThenScare()
        apologised.cakeAndApology()
        assertTrue(apologised.all<WorldEvent.GusOnGuard>().isEmpty())
        apologised.until(3, 10f)
        assertEquals(1, apologised.all<WorldEvent.GusOnGuard>().size)

        apologised.feelings(ResidentId.GUS, 40f, 0f)
        apologised.run(0.5f)
        assertTrue(apologised.world.gusRetired)
        apologised.until(4, 10f)
        assertEquals(1, apologised.all<WorldEvent.GusOnGuard>().size)
    }

    @Test fun gusBlocksTwiceThenMisses() {
        guardDuty()
        fun tryMina() {
            town.feelings(ResidentId.MINA, 0f, 0f)
            town.outside(ResidentId.MINA, 0.4f)
            town.drop(ResidentId.MINA, 0.02f)
        }
        tryMina()
        tryMina()
        assertEquals(listOf(1, 2), town.all<WorldEvent.Bonk>().map { it.block })
        assertEquals(0f, town.resident(ResidentId.MINA).fear, 1e-3f)
        assertEquals(0.12f, town.resident(ResidentId.MINA).body.x, 0.05f)
        tryMina()
        assertEquals(1, town.events.count { it.second == WorldEvent.GusMissed })
        assertEquals(55f, town.resident(ResidentId.MINA).fear, 1e-3f)

        town.until(4, 10f)
        assertEquals(0, town.world.gusBlocks)
        assertFalse(town.world.umbrellaDropped)
    }

    @Test fun gusOnGuardSails() {
        guardDuty()
        val trust = town.resident(ResidentId.GUS).trust
        town.drop(ResidentId.GUS, 0f)
        assertEquals(1, town.events.count { it.second == WorldEvent.Boat })
        assertEquals(trust + 5f, town.resident(ResidentId.GUS).trust, 1e-3f)
    }

    @Test fun diveScores() {
        assertEquals(3, FountainRules.score(0.10f, 0))
        assertEquals(10, FountainRules.score(0.40f, 2))
        val everyone = { _: ResidentId -> true }
        fun gus(score: Int) =
            FountainRules.judges(ResidentId.MINA, score, everyone).single { it.judge == ResidentId.GUS }.score
        assertEquals(4, gus(3))
        assertEquals(5, gus(10))
        val gusDives = FountainRules.judges(ResidentId.GUS, 7, everyone)
        assertEquals(listOf(8, 7, 7), gusDives.map { it.score })
        assertEquals(ResidentId.MINA, gusDives.last().judge)
    }

    @Test fun aShakenHighDiveScoresTen() {
        town.feelings(ResidentId.THEO, 30f, 0f)
        town.outside(ResidentId.THEO, 0.3f)
        town.drop(ResidentId.THEO, 0f, y = 0.4f, shake = listOf(0.2f, -0.1f, 0.2f))
        val dive = town.all<WorldEvent.Dive>().single()
        assertEquals(2, dive.flips)
        assertEquals(10, dive.score)
    }
}
