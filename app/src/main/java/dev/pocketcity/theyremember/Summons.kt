package dev.pocketcity.theyremember

import android.util.Log
import dev.pocketcity.core.Word
import androidx.compose.runtime.mutableStateOf
import com.pico.spatial.core.ecs.Entity
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** The things that can be called down from the menu, to see what the city makes of them. */
enum class Summon(val label: String, val what: String) {
    ALIENS("Aliens", "A saucer beams people and cars up. Click it to shoot it down."),
    DONUT("Giant donut", "It flattens whatever is under it, then everyone comes for a bite."),
    DUCK("Rubber duck", "Bounces across town, knocking everything flying."),
    METEOR("Meteor", "Wrecks a whole block. The builders will not be happy."),
    COWS("Cow rain", "Eight cows. No explanation."),
    QUAKE("Earthquake", "Everyone hops and roofs come down."),
    TYPHOON("Typhoon", "Sweeps people and cars up and weaves through downtown."),
    FIRE("Fire", "A building burns. Drag the fire engine to it, or make it rain."),
    BUS("Runaway bus", "No brakes. Pinch it and set it down."),
}

class Summons(
    root: Entity, private val palette: Palette, private val particles: Particles, private val sfx: Sfx,
    private val citizens: Citizens, private val traffic: Traffic, private val god: God,
    private val builders: Builders, private val emergencies: Emergencies,
) {
    private class Cow(val body: Entity) {
        var x = 0f
        var z = 0f
        var y = 0f
        var vy = 0f
        var delay = 0f
        var stay = 0f
    }

    /** What the menu says about the last thing called. */
    val note = mutableStateOf("Pick something and watch what the city does.")
    private val random = Random(97)

    private val saucer = root.group()
    private val donut = root.group()
    private val duck = root.group()
    private val meteor = root.group()
    private val cows: List<Cow>
    private val taken = mutableListOf<Loose>()

    private var alienLeft = 0f
    private var alienClock = 0f
    private var beam = 0f
    private var donutY = 0f
    private var donutSpeed = 0f
    private var donutLeft = 0f
    private var donutX = 0f
    private var duckOn = false
    private var duckX = 0f
    private var duckY = 0f
    private var duckVy = 0f
    private var meteorOn = 0f
    private var meteorX = 0f
    private var meteorZ = 0f
    private var quake = 0f
    private var tremor = 0f

    init {
        saucer.part(palette.rod(0.016f, 0.085f), palette.lit(0xB9C0C8))
        saucer.part(palette.rod(0.010f, 0.055f), palette.lit(0x6E7681), y = -0.012f)
        saucer.part(palette.ball(0.034f), palette.glow(0x7CF2C0), y = 0.016f)
        repeat(8) { saucer.part(palette.box(0.012f, 0.008f, 0.012f), palette.glow(if (it % 2 == 0) 0xFF3FA0 else 0xFFE23F),
            cos(it * 0.785f) * 0.078f, -0.006f, sin(it * 0.785f) * 0.078f) }
        saucer.handle("ufo:0", 0.20f, 0.11f, 0.20f)

        repeat(12) {
            val a = it * 0.5236f
            donut.part(palette.ball(0.036f), palette.lit(0xC98A45), cos(a) * 0.082f, 0.034f, sin(a) * 0.082f)
            donut.part(palette.ball(0.030f), palette.lit(0xF27BB0), cos(a) * 0.082f, 0.056f, sin(a) * 0.082f)
            donut.part(palette.box(0.014f, 0.004f, 0.005f), palette.glow(listOf(0xFFFFFF, 0xFFE23F, 0x5FD0FF)[it % 3]),
                cos(a) * 0.080f, 0.087f, sin(a) * 0.080f).turned(a * 2.3f)
        }

        val yellow = palette.lit(0xFFD21F)
        duck.part(palette.ball(0.085f), yellow, y = 0.070f)
        duck.part(palette.ball(0.052f), yellow, 0.052f, 0.168f, 0f)
        duck.part(palette.ball(0.035f), yellow, -0.075f, 0.100f, 0f)
        duck.part(palette.box(0.046f, 0.014f, 0.040f), palette.lit(0xF2761F), 0.108f, 0.158f, 0f)
        for (z in listOf(-0.036f, 0.036f)) duck.part(palette.ball(0.009f), palette.lit(0x141416), 0.088f, 0.186f, z)

        meteor.part(palette.ball(0.065f), palette.lit(0x4A2E24))
        for (i in 0 until 6) meteor.part(palette.ball(0.024f), palette.glow(0xFF6A1F),
            particles.spread(0.05f), particles.spread(0.05f), particles.spread(0.05f))

        cows = List(8) {
            val body = root.group()
            val white = palette.lit(0xF1EEE6)
            val black = palette.lit(0x1C1B1A)
            body.part(palette.box(0.062f, 0.034f, 0.032f), white, y = 0.034f)
            body.part(palette.box(0.022f, 0.022f, 0.034f), black, -0.008f, 0.042f, 0f)
            body.part(palette.box(0.026f, 0.024f, 0.024f), white, 0.040f, 0.052f, 0f)
            body.part(palette.box(0.008f, 0.012f, 0.026f), palette.lit(0xE9A6A0), 0.056f, 0.046f, 0f)
            for (x in listOf(-0.022f, 0.022f)) for (z in listOf(-0.010f, 0.010f)) {
                body.part(palette.box(0.008f, 0.018f, 0.008f), black, x, 0.009f, z)
            }
            body.enabled = false
            Cow(body)
        }
        for (entity in listOf(saucer, donut, duck, meteor)) entity.enabled = false
    }

    fun summon(what: Summon) {
        note.value = "${what.label}: ${what.what}"
        Log.i(TAG, "summon $what")
        when (what) {
            Summon.ALIENS -> if (alienLeft <= 0f) {
                alienLeft = 22f
                alienClock = 0f
                beam = 1f
                saucer.enabled = true
                citizens.gazette.note(Gazette.Story.ALIENS)
                citizens.witness(0f, 0.1f, Word.FEAR, 0.7f)
                citizens.sayAt(0f, 0.1f, "LOOK UP! That is NOT the Hand!")
                sfx.play(Sound.SPARKLE)
            }
            Summon.DONUT -> if (donutLeft <= 0f) {
                donutLeft = 20f
                donutX = if (random.nextBoolean()) 0.34f else -0.34f
                donutY = 0.9f
                donutSpeed = 0f
                donut.enabled = true
                sfx.play(Sound.WHOOSH, 0.6f, donutX)
                citizens.gazette.note(Gazette.Story.DONUT)
                citizens.witness(donutX, DONUT_Z, Word.AWE, 0.6f)
            }
            Summon.DUCK -> if (!duckOn) {
                duckOn = true
                duckX = -1.0f
                duckY = 0.7f
                duckVy = 0f
                duck.enabled = true
                citizens.gazette.note(Gazette.Story.DUCK)
                citizens.witness(-0.5f, 0.17f, Word.FEAR, 0.6f)
                sfx.play(Sound.HONK)
            }
            Summon.METEOR -> if (meteorOn <= 0f) {
                meteorOn = 1.5f
                meteorX = random.nextFloat() * 1.2f - 0.6f
                meteorZ = if (random.nextBoolean()) -0.45f else -0.80f
                meteor.enabled = true
                sfx.play(Sound.SCREAM)
                citizens.gazette.note(Gazette.Story.METEOR)
                citizens.witness(meteorX, meteorZ, Word.FEAR, 0.7f)
            }
            Summon.COWS -> if (cows.none { it.body.enabled }) {
                cows.forEachIndexed { i, cow ->
                    cow.x = -0.72f + i * 0.2f + particles.spread(0.05f)
                    cow.z = 0.1f + particles.spread(0.24f)
                    cow.y = 0.8f
                    cow.vy = 0f
                    cow.delay = i * 0.35f
                    cow.stay = 9f
                    cow.body.enabled = true
                    cow.body.at(cow.x, 2f, cow.z).turned(particles.spread(3.1f))
                }
                citizens.gazette.note(Gazette.Story.COWS)
                citizens.witness(-0.3f, 0.1f, Word.FEAR, 0.5f)
            }
            Summon.QUAKE -> if (quake <= 0f) {
                quake = 5f
                tremor = 0f
                citizens.gazette.note(Gazette.Story.QUAKE)
                citizens.witness(0f, 0.1f, Word.FEAR, 0.6f)
                citizens.sayAt(0f, 0.2f, "The ground! THE GROUND!")
            }
            Summon.TYPHOON -> god.summonStorm()
            Summon.FIRE -> emergencies.call(fire = true)
            Summon.BUS -> emergencies.call(fire = false)
        }
    }

    /** A finger on the saucer. */
    fun shootDown() {
        if (alienLeft <= 0f) return
        particles.burst(0x7CF2C0, saucerX, SAUCER_Y, saucerZ, 50, 0.3f, 0.2f)
        sfx.play(Sound.CRASH, 1f, saucerX)
        citizens.sayAt(saucerX, saucerZ, "The Hand got it! HOORAY!")
        leave()
    }

    private var saucerX = 0f
    private var saucerZ = 0f

    fun update(dt: Float) {
        if (alienLeft > 0f) aliens(dt)
        if (donutLeft > 0f) donut(dt)
        if (duckOn) duck(dt)
        if (meteorOn > 0f) meteor(dt)
        if (quake > 0f) shake(dt)
        for (cow in cows) if (cow.body.enabled) cow(cow, dt)
    }

    private fun aliens(dt: Float) {
        alienLeft -= dt
        alienClock += dt
        saucerX = 0.65f * sin(alienClock * 0.45f)
        saucerZ = -0.05f + 0.30f * sin(alienClock * 0.9f)
        saucer.at(saucerX, SAUCER_Y, saucerZ).turned(alienClock * 3f)
        repeat(2) {
            particles.emit(0x9CFFD8, saucerX + particles.spread(0.03f), 0.01f, saucerZ + particles.spread(0.03f),
                0f, 0.45f, 0f, 0f, 0.6f, 1.2f, 3f)
        }
        beam -= dt
        if (beam <= 0f && taken.size < 6) {
            val next = (citizens.all() + traffic.all())
                .filter { !it.loose && hypot(it.x - saucerX, it.z - saucerZ) < 0.2f }
                .minByOrNull { hypot(it.x - saucerX, it.z - saucerZ) }
            if (next != null) {
                next.loose = true
                taken.add(next)
                beam = 1.2f
                sfx.play(Sound.LIFT, 0.8f, saucerX)
                citizens.shout(next, "I DON'T WANT TO GO!")
            }
        }
        // The hand may snatch one back out of the beam.
        taken.removeAll { god.holds(it) }
        taken.forEachIndexed { i, thing ->
            val a = alienClock * 2f + i
            val y = minOf(thing.y + dt * 0.16f, SAUCER_Y - 0.06f)
            thing.place(thing.x + (saucerX + cos(a) * 0.04f - thing.x) * 0.08f, y,
                thing.z + (saucerZ + sin(a) * 0.04f - thing.z) * 0.08f, a)
        }
        if (alienLeft <= 0f) leave()
    }

    private fun leave() {
        alienLeft = 0f
        saucer.enabled = false
        for (thing in taken) god.launch(thing, particles.spread(0.5f), 0.1f, particles.spread(0.2f))
        taken.clear()
    }

    private fun donut(dt: Float) {
        donutLeft -= dt
        if (donutY > 0f) {
            donutSpeed += 1.6f * dt
            donutY -= donutSpeed * dt
            if (donutY <= 0f) {
                donutY = 0f
                sfx.stop(Sound.WHOOSH)
                sfx.play(Sound.SLAM, 1f, donutX)
                particles.burst(0xF27BB0, donutX, 0.02f, DONUT_Z, 40, 0.3f, 0.3f)
                god.blast(donutX, DONUT_Z, 0.26f, 0.9f)
                citizens.lure(donutX, DONUT_Z, 15f, listOf("DONUT!", "It's still warm!", "I call the pink bit."))
            }
        }
        // Eaten down to nothing by the end.
        val size = if (donutLeft > 14f) 1f else maxOf(0.1f, donutLeft / 14f)
        donut.at(donutX, donutY, DONUT_Z).scaled(size, size, size)
        if (donutY == 0f && donutLeft < 14f && random.nextInt(6) == 0) particles.emit(
            0xC98A45, donutX + particles.spread(0.1f * size), 0.06f, DONUT_Z + particles.spread(0.1f * size),
            particles.spread(0.1f), 0.15f, particles.spread(0.1f), 0.9f, 0.6f, 1.2f)
        if (donutLeft <= 0f) donut.enabled = false
    }

    private fun duck(dt: Float) {
        duckVy -= 1.3f * dt
        duckY += duckVy * dt
        duckX += 0.22f * dt
        if (duckY <= 0f) {
            duckY = 0f
            duckVy = 0.55f
            particles.burst(0xFFE27A, duckX, 0.02f, 0.14f, 20, 0.25f, 0.2f)
            sfx.play(Sound.BOING, 1f, duckX)
            god.blast(duckX, 0.14f, 0.24f, 0.9f)
            builders.storm(duckX, -0.3f)
            citizens.impact(duckX, 0.17f)
        }
        duck.at(duckX, duckY, 0.14f).rolled(sin(duckX * 14f) * 0.15f)
        if (duckX > 1.05f) {
            duckOn = false
            duck.enabled = false
        }
    }

    private fun meteor(dt: Float) {
        meteorOn -= dt
        val t = maxOf(0f, meteorOn / 1.5f)
        val x = meteorX + t * 0.9f
        val y = 0.04f + t * 0.9f
        meteor.at(x, y, meteorZ).rolled(meteorOn * 6f)
        repeat(3) { particles.emit(if (it == 0) 0x4A4A4A else 0xFF9A1F, x + particles.spread(0.03f), y + 0.04f, meteorZ,
            0.1f, 0.05f, 0f, 0f, 0.7f, 2.5f) }
        if (meteorOn > 0f) return
        meteor.enabled = false
        for (dx in listOf(-0.2f, 0f, 0.2f)) for (dz in listOf(-0.15f, 0.1f)) builders.storm(meteorX + dx, meteorZ + dz)
        particles.burst(0xFF6A1F, meteorX, 0.08f, meteorZ, 70, 0.45f, 0.5f)
        particles.burst(0x3A3A3A, meteorX, 0.05f, meteorZ, 40, 0.3f, 0.4f)
        sfx.play(Sound.CRASH, 1f, meteorX)
        god.blast(meteorX, meteorZ, 0.4f, 1.3f)
    }

    private fun shake(dt: Float) {
        quake -= dt
        tremor -= dt
        if (tremor > 0f) return
        tremor = 0.7f
        val x = particles.spread(0.8f)
        val z = particles.spread(0.3f)
        god.blast(x, z, 0.3f, 0.2f)
        repeat(12) { particles.burst(0xCFC6B4, particles.spread(1.2f), 0.01f, particles.spread(0.35f) - 0.1f, 3, 0.1f, 0.2f) }
        builders.candidate { abs(it.x) < 1.1f && it.z > -0.9f }?.let(builders::wreck)
        sfx.play(Sound.SLAM, 0.9f, x)
    }

    private fun cow(cow: Cow, dt: Float) {
        if (cow.delay > 0f) {
            cow.delay -= dt
            return
        }
        if (cow.y > 0f || cow.vy > 0f) {
            cow.vy -= 1.3f * dt
            cow.y += cow.vy * dt
            if (cow.y <= 0f) {
                val hard = cow.vy < -0.7f
                cow.y = 0f
                cow.vy = if (hard) -cow.vy * 0.3f else 0f
                if (hard) {
                    god.blast(cow.x, cow.z, 0.11f, 0.7f)
                    sfx.play(Sound.BOING, 0.7f, cow.x)
                    citizens.sayAt(cow.x, cow.z, "Moo.")
                }
            }
        } else {
            cow.stay -= dt
            if (cow.stay <= 0f) {
                particles.burst(0xF1EEE6, cow.x, 0.03f, cow.z, 14, 0.12f, 0.2f)
                cow.body.enabled = false
            }
        }
        cow.body.at(cow.x, cow.y, cow.z)
    }

    fun reset() {
        leave()
        donutLeft = 0f
        duckOn = false
        meteorOn = 0f
        quake = 0f
        for (entity in listOf(donut, duck, meteor)) entity.enabled = false
        for (cow in cows) cow.body.enabled = false
    }

    private companion object {
        const val SAUCER_Y = 0.28f
        const val DONUT_Z = 0.16f
    }
}
