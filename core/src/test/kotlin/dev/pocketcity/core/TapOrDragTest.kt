package dev.pocketcity.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TapOrDragTest {
    private val hand = TapOrDrag()

    @Test fun smallMovementIsATap() {
        assertNull(hand.sample(100f, 100f, true, 0))
        assertNull(hand.sample(108f, 108f, true, 100))
        assertEquals(Gesture.Tap, hand.sample(108f, 108f, false, 200))
    }

    @Test fun twelveDpIsADrag() {
        hand.sample(100f, 100f, true, 0)
        assertEquals(Gesture.Drag(12f, 0f), hand.sample(112f, 100f, true, 50))
        assertEquals(Gesture.Release(cancelled = false), hand.sample(112f, 100f, false, 90))
    }

    @Test fun aDragThatReturnsToTheStartIsStillADrag() {
        hand.sample(0f, 0f, true, 0)
        hand.sample(50f, 0f, true, 10)
        assertEquals(Gesture.Release(cancelled = false), hand.sample(0f, 0f, false, 20))
    }

    @Test fun releaseThatJumpsFarIsNotATap() {
        hand.sample(0f, 0f, true, 0)
        assertEquals(Gesture.Release(cancelled = false), hand.sample(40f, 0f, false, 20))
    }

    @Test fun lostReleaseCancelsAfterThreeSeconds() {
        hand.sample(0f, 0f, true, 0)
        hand.sample(50f, 0f, true, 100)
        assertNull(hand.tick(3099))
        assertEquals(Gesture.Release(cancelled = true), hand.tick(3100))
        assertNull(hand.tick(9000))
    }

    @Test fun strayReleaseIsIgnored() {
        assertNull(hand.sample(0f, 0f, false, 0))
    }
}
