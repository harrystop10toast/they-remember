package dev.pocketcity.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryTest {
    private val town = Town()

    @Test fun fountainStory() {
        town.gusFountainThenScare()
        assertEquals(listOf(ResidentId.GUS), town.all<WorldEvent.Screamed>().map { it.who })
        assertEquals(ResidentId.entries.toSet(), town.hiding())

        town.cakeAndApology()
        for (who in town.world.residents.values) {
            assertTrue("${who.id} fear ${who.fear}", who.fear < Rules.SCARED_FEAR)
            assertTrue(who.memories.any { it.kind == MemoryKind.CAKE })
        }
        assertEquals(ResidentId.BEX, town.all<WorldEvent.Peeked>().single().who)
        assertEquals(ResidentId.GUS, town.all<WorldEvent.CameOut>().last().who)
        assertEquals(ResidentId.GUS, town.all<WorldEvent.Slice>().single().who)
        assertEquals(21.75f, town.resident(ResidentId.GUS).fear, 1e-3f)
        assertEquals(10f, town.resident(ResidentId.BEX).fear, 1e-3f)
        assertEquals(25f, town.resident(ResidentId.BEX).trust, 1e-3f)
        assertEquals(null, town.world.cake)
    }

    @Test fun gusFearSurvivesNight() {
        town.drop(ResidentId.GUS, 0f)
        assertEquals(55f, town.resident(ResidentId.GUS).fear, 1e-3f)
        town.until(2, 7f)
        assertEquals(46.75f, town.resident(ResidentId.GUS).fear, 1e-3f)
    }

    @Test fun warnHappensOncePerFountain() {
        town.gusFountainThenScare()
        town.run(60f) // everyone comes out again, still no cake
        assertTrue(town.hiding().isEmpty())
        town.act(GodAction.Tap(ResidentId.OLA))
        town.run(2f)
        assertEquals(1, town.all<WorldEvent.Screamed>().size)
        assertEquals(1, town.all<WorldEvent.Warned>().size)
    }

    @Test fun rainTwiceLeadsToDate() {
        assertEquals(30, town.world.affinity)
        town.act(GodAction.TapCloud)
        town.run(Rules.RAIN_SECONDS + 1f)
        assertEquals(42, town.world.affinity)
        town.act(GodAction.TapCloud)
        town.run(Rules.RAIN_SECONDS + 1f)
        assertEquals(54, town.world.affinity)
        town.until(1, 19.5f)
        assertTrue(town.events.any { it.second == WorldEvent.DateStarted })
    }

    @Test fun sunNeverGoesBackwards() {
        town.dragSunTo(15f)
        assertEquals(15f, town.world.hour, 0.1f)
        val before = town.world.t
        town.dragSunTo(7f)
        assertTrue(town.world.t >= before)
        town.dragSunTo(22f)
        val night = town.world.t
        town.dragSunTo(8f) // the sun is gone at night
        assertTrue(town.world.t >= night && Clock.isNight(town.world.t))
    }

    @Test fun readingPaperIsNotSeen() {
        town.drop(ResidentId.GUS, 0f)
        town.until(2, 8.2f)
        assertNotNull(town.world.paper)
        assertEquals(NewsKind.FOUNTAIN, town.world.paper!!.lead.kind)
        town.act(GodAction.TapPaper)
        town.run(2f)
        assertTrue(town.all<WorldEvent.Screamed>().isEmpty())
    }

    @Test fun statueAppears() {
        // All five others stand by the fountain and see it.
        ResidentId.entries.filter { it != ResidentId.GUS }
            .forEachIndexed { i, id -> town.outside(id, -0.26f + i * 0.03f) }
        town.gusFountainThenScare()
        val saw = town.world.residents.values.filter { r -> r.memories.any { it.kind == MemoryKind.FOUNTAIN && !it.firstHand } }
        assertEquals(setOf(ResidentId.MINA, ResidentId.THEO, ResidentId.OLA, ResidentId.WREN), saw.map { it.id }.toSet())
        town.cakeAndApology()
        ResidentId.entries.forEach { town.sim.reactions.grant(it) }
        assertTrue("average ${town.world.averageTrust()}", town.world.averageTrust() >= Rules.STATUE_TRUST)
        town.until(3, 8.5f)
        assertTrue(town.world.statue)
        assertEquals(1, town.all<WorldEvent.StatueAppeared>().size)
    }

    @Test fun newsIsTrue() {
        town.drop(ResidentId.GUS, 0f)
        town.act(GodAction.TapCloud)
        town.until(2, 8.1f)
        val paper = town.world.paper!!
        val yesterday = town.world.log.filter { it.t < Clock.at(2, 6f) }
        for (story in listOfNotNull(paper.lead, paper.second)) {
            assertTrue(yesterday.any { it.kind == story.kind && it.who == story.who })
            assertTrue(story.headline < News.HEADLINES_PER_KIND)
        }
        assertEquals(yesterday.minOf { it.kind }, paper.lead.kind)
        assertTrue(paper.second!!.kind > paper.lead.kind)

        val quiet = News.compose(5, emptyList(), kotlin.random.Random(1))
        assertEquals(NewsKind.QUIET, quiet.lead.kind)
        assertEquals(null, quiet.second)
    }
}
