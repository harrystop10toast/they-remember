package dev.pocketcity.theyremember

import android.util.Log
import dev.pocketcity.core.Word
import androidx.compose.runtime.mutableStateOf
import com.pico.spatial.core.ecs.Entity
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Trouble the hand did not start. A fire: carry the engine to it, or make it rain. A runaway bus:
 * pinch it and put it down before it hits the end of the road.
 */
class Emergencies(
    root: Entity, private val palette: Palette, private val particles: Particles, private val sfx: Sfx,
    private val citizens: Citizens, private val builders: Builders,
) {
    /** A vehicle the hand can pick up. */
    private inner class Vehicle(val body: Entity, val yaw: Float, override val flat: Boolean = false) : Loose {
        override var x = 0f
        override var y = 0f
        override var z = 0f
        override var loose = false
        var dropped = false
        var impact = 0f

        override fun place(x: Float, y: Float, z: Float, spin: Float) {
            this.x = x
            this.y = y
            this.z = z
            body.at(x, y, z).turned(yaw + spin, spin * 0.3f)
        }

        override fun landed(speed: Float) {
            dropped = true
            impact = speed
        }
    }

    /** What the top line of the orders board says while something is wrong. */
    val alert = mutableStateOf<String?>(null)
    private val random = Random(83)
    private val engine: Vehicle
    private val bus: Vehicle
    private val flames: Entity
    private val tongues: List<Entity>

    private var burning: Builders.Site? = null
    private var burnLeft = 0f
    private var douse = 0f
    private var runaway = false
    private var busLeft = 0f
    private var busWay = 1f
    private var wait = 20f
    private var next = 0
    private var clock = 0f
    private var honk = 0f

    init {
        val red = palette.lit(0xC4211A)
        val dark = palette.lit(0x141416)
        val truck = root.group()
        truck.part(palette.box(0.105f, 0.030f, 0.042f), red, y = 0.027f)
        truck.part(palette.box(0.030f, 0.022f, 0.042f), red, 0.036f, 0.052f, 0f)
        truck.part(palette.box(0.002f, 0.012f, 0.034f), palette.glass(0x5B7488), 0.052f, 0.055f, 0f)
        truck.part(palette.box(0.072f, 0.005f, 0.010f), palette.lit(0xC7C9CC), -0.016f, 0.048f, 0f) // ladder
        truck.part(palette.box(0.010f, 0.006f, 0.010f), palette.glow(0x3FA0FF), 0.036f, 0.066f, 0f)
        for (x in listOf(-0.034f, 0.034f)) truck.part(palette.box(0.020f, 0.020f, 0.048f), dark, x, 0.011f, 0f)
        truck.handle("truck:0", 0.13f, 0.09f, 0.08f, 0.035f)
        engine = Vehicle(truck, 0f, flat = true)
        park()

        val coach = root.group()
        val yellow = palette.lit(0xE8B21C)
        coach.part(palette.box(0.150f, 0.050f, 0.050f), yellow, y = 0.040f)
        for (i in -2..2) coach.part(palette.box(0.020f, 0.018f, 0.052f), palette.glass(0x26333D), i * 0.028f, 0.050f, 0f)
        coach.part(palette.box(0.152f, 0.006f, 0.052f), dark, 0f, 0.028f, 0f)
        for (x in listOf(-0.048f, 0.048f)) coach.part(palette.box(0.022f, 0.022f, 0.056f), dark, x, 0.012f, 0f)
        coach.handle("bus:0", 0.18f, 0.11f, 0.11f, 0.040f)
        coach.enabled = false
        bus = Vehicle(coach, -1.5708f)

        flames = root.group()
        tongues = List(9) {
            flames.part(
                palette.cone(0.050f, 0.016f), palette.glow(listOf(0xFF4A1F, 0xFF9A1F, 0xFFD23F)[it % 3]),
                (it % 3 - 1) * 0.042f, 0.025f, (it / 3 - 1) * 0.030f)
        }
        flames.enabled = false
    }

    fun loose(name: String): Loose? = when {
        name.startsWith("truck:") -> engine
        name.startsWith("bus:") -> bus
        else -> null
    }

    private fun park() {
        engine.place(0.80f, 0f, 0.30f, 0f)
        engine.dropped = false
    }

    fun update(dt: Float, raining: Boolean) {
        clock += dt
        val quiet = burning == null && !runaway
        if (quiet) {
            wait -= dt
            if (wait <= 0f) {
                if (next++ % 2 == 0) startFire() else startBus()
                wait = 35f + random.nextFloat() * 20f
            }
        }
        burning?.let { blaze(it, dt, raining) }
        if (runaway) drive(dt)
        // Put the engine back once its work is done, or if it was left out for nothing.
        if (burning == null && engine.dropped && !engine.loose) park()
    }

    private fun startFire() {
        // Somewhere it can be seen.
        val site = builders.candidate { abs(it.x) < 1.0f && it.z > -0.75f && it.z < 0.05f }
        if (site == null) return
        burning = site
        site.taken = true
        burnLeft = 40f
        douse = 0f
        flames.enabled = true
        flames.at(site.x, site.height, site.z)
        alert.value = "FIRE! Drag the engine to it (up = further), or make it rain"
        sfx.play(Sound.HONK, 0.8f, site.x)
        citizens.sayAt(site.x, site.z, "FIRE! Somebody! Anybody! Hand!")
        Log.i(TAG, "fire at %.2f %.2f".format(site.x, site.z))
    }

    private fun blaze(site: Builders.Site, dt: Float, raining: Boolean) {
        burnLeft -= dt
        tongues.forEachIndexed { i, tongue -> tongue.scaled(1f, 0.6f + 0.6f * abs(sin(clock * (7f + i) + i)), 1f) }
        if (random.nextInt(3) == 0) particles.emit(
            0x4A4A4A, site.x + particles.spread(0.05f), site.height + 0.05f, site.z + particles.spread(0.03f),
            0.02f, 0.14f, 0f, 0f, 1.6f, 3f)

        val near = !engine.loose && hypot(engine.x - site.x, engine.z - site.z) < 0.24f
        if (near) repeat(3) {
            // The jet from the engine up onto the roof.
            particles.emit(
                0x8FD0FF, engine.x, 0.06f, engine.z, (site.x - engine.x) * 1.6f + particles.spread(0.04f),
                (site.height + 0.10f) * 2.2f, (site.z - engine.z) * 1.6f, 0.45f / maxOf(0.1f, site.height + 0.10f), 0.65f, 1.4f)
        }
        douse += dt * ((if (near) 1f else 0f) + (if (raining) 0.4f else 0f))
        if (douse > 4f) {
            end(site)
            site.taken = false
            citizens.gazette.note(Gazette.Story.FIRE_OUT)
            citizens.witness(site.x, site.z, Word.AWE, 0.7f)
            citizens.sayAt(site.x, site.z, "It's out! Three cheers for the Hand!")
            sfx.play(Sound.CHIME, 1f, site.x)
        } else if (burnLeft <= 0f) {
            end(site)
            site.taken = false
            citizens.gazette.note(Gazette.Story.FIRE_LOST)
            builders.wreck(site)
        }
    }

    private fun end(site: Builders.Site) {
        burning = null
        flames.enabled = false
        alert.value = null
        Log.i(TAG, "fire over at %.2f douse=%.1f".format(site.x, douse))
    }

    private fun startBus() {
        runaway = true
        busLeft = 30f
        busWay = 1f
        bus.dropped = false
        bus.loose = false
        bus.body.enabled = true
        bus.place(0.678f, 0f, -0.55f, 0f)
        alert.value = "RUNAWAY BUS! Pinch it and set it down"
        citizens.sayAt(0.678f, -0.2f, "Bus driver: NO BRAKES! NO BRAKES!")
        Log.i(TAG, "runaway bus")
    }

    private fun drive(dt: Float) {
        if (bus.loose) return
        if (bus.dropped) {
            runaway = false
            alert.value = null
            bus.body.enabled = false
            if (bus.impact > 0.5f) {
                citizens.gazette.note(Gazette.Story.BUS_CRASH)
                smash(bus.x, bus.z)
            } else {
                citizens.gazette.note(Gazette.Story.BUS_STOPPED)
                citizens.witness(bus.x, bus.z, Word.AWE, 0.6f)
                citizens.sayAt(bus.x, bus.z, "Bus driver: Oh thank goodness. THANK you.")
                sfx.play(Sound.CHIME, 1f, bus.x)
            }
            return
        }
        busLeft -= dt
        var z = bus.z + busWay * 0.13f * dt
        // Up and down the road beside the square.
        if (z > 0.34f || z < -0.55f) {
            busWay = -busWay
            z = z.coerceIn(-0.55f, 0.34f)
        }
        bus.place(0.678f, 0f, z, sin(clock * 9f) * 0.12f)
        honk -= dt
        if (honk <= 0f) {
            honk = 2.5f
            sfx.play(Sound.HONK, 0.5f, bus.x)
        }
        if (busLeft <= 0f) {
            runaway = false
            alert.value = null
            bus.body.enabled = false
            citizens.gazette.note(Gazette.Story.BUS_CRASH)
            smash(bus.x, bus.z)
        }
    }

    private fun smash(x: Float, z: Float) {
        particles.burst(0xFFB02E, x, 0.04f, z, 50, 0.25f, 0.35f)
        particles.burst(0x3A3A3A, x, 0.03f, z, 30, 0.2f, 0.3f)
        sfx.play(Sound.CRASH, 1f, x)
        citizens.impact(x, z)
    }

    /** The morning's orders say which emergency has to come round next, and soon. */
    fun expect(fire: Boolean) {
        next = if (fire) 0 else 1
        wait = minOf(wait, 15f)
    }

    /** Called up from the menu; only one trouble at a time. */
    fun call(fire: Boolean) {
        if (burning != null || runaway) return
        if (fire) startFire() else startBus()
        wait = 40f
    }

    fun reset() {
        burning?.let { it.taken = false }
        burning = null
        runaway = false
        bus.body.enabled = false
        flames.enabled = false
        alert.value = null
        wait = 20f
        next = 0
        park()
    }
}
