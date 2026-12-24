package dev.pocketcity.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BodyTest {
    @Test fun liftsToTheHoldLineThenFallsToTheGround() {
        val body = Body(0.2f, 0.3f)
        body.grab()
        body.step(Rules.GLIDE_SECONDS)
        assertEquals(Rules.LIFT_Y, body.y, 1e-5f)
        assertEquals(Rules.HOLD_Z, body.z, 1e-5f)
        body.release()
        body.step(Rules.FALL_SECONDS)
        assertEquals(0f, body.y, 1e-5f)
        assertFalse(body.falling)
    }

    @Test fun carryIsClamped() {
        val body = Body(0f, 0.12f)
        body.grab()
        body.carry(9f, 9f)
        body.step(1f)
        assertEquals(Rules.HOLD_MAX_X, body.x, 1e-5f)
        assertEquals(Rules.HOLD_MAX_Y, body.y, 1e-5f)
        body.carry(-9f, -9f)
        body.step(0f)
        assertEquals(Rules.HOLD_MIN_X, body.x, 1e-5f)
        assertEquals(Rules.HOLD_MIN_Y, body.y, 1e-5f)
    }

    @Test fun aQuickFlickLandsWhereTheHandWas() {
        val body = Body(0f, 0.12f)
        body.grab()
        body.carry(0.3f, 0f)
        body.step(0.05f)
        body.release()
        body.step(1f)
        assertEquals(0.3f * Rules.GRAB_GAIN, body.x, 1e-5f)
    }
}
