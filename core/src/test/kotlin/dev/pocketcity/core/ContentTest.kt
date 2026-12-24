package dev.pocketcity.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** 7.3 and 7.6: the words shipped with the app. */
class ContentTest {
    private fun text(name: String) = File("../app/src/main/assets/$name").readText()

    /** Every quoted string that is not a key. */
    private fun values(json: String) =
        Regex("\"((?:[^\"\\\\]|\\\\.)*)\"(\\s*:)?").findAll(json)
            .filter { it.groupValues[2].isEmpty() }.map { it.groupValues[1] }.toList()

    @Test
    fun linesAreCompleteShortAndDifferent() {
        val json = text("lines.json")
        val lines = values(json)
        assertEquals(270, lines.size)
        assertEquals(270, lines.toSet().size)
        assertTrue(lines.all { it.length <= 60 })
        for (trigger in Trigger.entries) assertEquals(6, Regex("\"${trigger.name}\"\\s*:").findAll(json).count())
    }

    @Test
    fun headlinesAndFooters() {
        val json = text("news.json")
        val all = values(json)
        assertEquals(36 + 12, all.size)
        assertEquals(all.size, all.toSet().size)
        assertTrue(all.take(36).all { it.replace("{name}", "WREN").length <= 48 })
        assertTrue(all.takeLast(12).all { it.length <= 60 })
        for (kind in NewsKind.entries) assertTrue(json.contains("\"${kind.name}\""))
    }

    @Test
    fun aSavedTownComesBackTheSame() {
        val first = Simulation(Random(5))
        repeat(20) { first.step(0.1f) }
        first.step(0.1f, listOf(GodAction.Tap(ResidentId.GUS), GodAction.Grab(ResidentId.GUS)))
        first.step(0.1f, listOf(GodAction.Carry(-0.12f, 0f)))
        repeat(5) { first.step(0.1f) }
        first.step(0.1f, listOf(GodAction.Release()))
        repeat(2000) { first.step(0.1f) }
        val saved = first.snapshot()
        assertTrue(saved.residents.any { it.memories.isNotEmpty() })
        val second = Simulation(Random(5))
        second.restore(saved)
        assertEquals(saved, second.snapshot())
        repeat(3000) { second.step(0.1f) }
    }
}
