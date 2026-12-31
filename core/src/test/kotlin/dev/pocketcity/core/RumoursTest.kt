package dev.pocketcity.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RumoursTest {
    /** A row of people, each just within earshot of the next. */
    private val row = List(6) { Rumours.Spot(it * 0.25f, 0f) }

    @Test
    fun onlyThoseInSightSeeIt() {
        val rumours = Rumours(6)
        rumours.see(0f, 0f, Word.FEAR, 0.30f, row)
        assertEquals(2, rumours.count(Word.FEAR))
    }

    @Test
    fun itTravelsDownTheStreetOneTellingAtATime() {
        val rumours = Rumours(6)
        rumours.see(0f, 0f, Word.AWE, 0.01f, row)
        assertTrue(rumours.step(1f, row).isEmpty())
        rumours.step(Rumours.PAUSE, row)
        assertEquals(2, rumours.count(Word.AWE))
        repeat(10) { rumours.step(Rumours.PAUSE, row) }
        assertEquals(6, rumours.count(Word.AWE))
    }

    @Test
    fun pickingUpTheOnlyGossipStopsIt() {
        val rumours = Rumours(6)
        rumours.see(0f, 0f, Word.FEAR, 0.01f, row)
        rumours.forget(0)
        repeat(5) { rumours.step(Rumours.PAUSE, row) }
        assertEquals(0, rumours.count(Word.FEAR))
    }

    @Test
    fun oppositeStoriesArgueAndNeitherGivesWay() {
        val two = listOf(Rumours.Spot(0f, 0f), Rumours.Spot(0.2f, 0f))
        val rumours = Rumours(2)
        rumours.see(0f, 0f, Word.FEAR, 0.01f, two)
        rumours.see(0.2f, 0f, Word.AWE, 0.01f, two)
        assertTrue(rumours.step(Rumours.PAUSE + 0.1f, two).all { it.argued })
        assertEquals(1, rumours.count(Word.FEAR))
        assertEquals(1, rumours.count(Word.AWE))
    }
}
