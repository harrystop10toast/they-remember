package dev.pocketcity.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WishTest {
    private val town = Town()

    private fun granted(id: ResidentId, trust: Float) {
        val who = town.resident(id)
        assertTrue("$id wish", who.wishGranted)
        assertEquals("$id trust", trust, who.trust, 1e-3f)
        assertEquals(1, who.memories.count { it.kind == MemoryKind.WISH })
    }

    private fun rain() {
        town.act(GodAction.TapCloud)
        town.run(Rules.RAIN_SECONDS + 1f)
    }

    @Test fun eachWishCanBeGrantedOnceMinaAndTheo() {
        rain()
        rain()
        granted(ResidentId.MINA, 20f)
        granted(ResidentId.THEO, 20f)
    }

    @Test fun eachWishCanBeGrantedOnceGus() {
        town.dragSunTo(20.5f)
        granted(ResidentId.GUS, 20f)
        town.until(2, 9f)
        town.dragSunTo(20.5f)
        granted(ResidentId.GUS, 20f)
    }

    @Test fun eachWishCanBeGrantedOnceOla() {
        town.outside(ResidentId.OLA, 0.3f)
        town.drop(ResidentId.OLA, 0.3f, y = 0.35f, holdSeconds = 3.6f)
        granted(ResidentId.OLA, 30f)
        assertEquals(0f, town.resident(ResidentId.OLA).fear, 1e-3f)
        town.outside(ResidentId.OLA, 0.3f)
        town.drop(ResidentId.OLA, 0.3f, y = 0.35f, holdSeconds = 3.6f)
        granted(ResidentId.OLA, 32f) // only the ordinary kind put-down the second time
    }

    @Test fun eachWishCanBeGrantedOnceBex() {
        town.outside(ResidentId.MINA, 0.3f)
        town.drop(ResidentId.MINA, 0.1f)
        assertTrue(!town.resident(ResidentId.BEX).wishGranted)
        town.outside(ResidentId.THEO, 0.3f)
        town.drop(ResidentId.THEO, -0.1f)
        granted(ResidentId.BEX, 20f)
        town.outside(ResidentId.OLA, 0.3f)
        town.drop(ResidentId.OLA, 0.1f)
        granted(ResidentId.BEX, 20f)
    }

    @Test fun eachWishCanBeGrantedOnceWren() {
        town.run(8f) // Wren is already at the music spot
        town.outside(ResidentId.MINA, 0.4f)
        town.drop(ResidentId.MINA, 0.35f)
        granted(ResidentId.WREN, 20f)
        town.outside(ResidentId.THEO, 0.4f)
        town.drop(ResidentId.THEO, 0.25f)
        granted(ResidentId.WREN, 20f)
    }
}
