package dev.pocketcity.theyremember

import android.util.Log
import com.pico.spatial.core.ecs.Entity
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Storm damage, and the crews with hard hats and a crane who put it right. */
class Builders(
    private val root: Entity, private val palette: Palette, private val particles: Particles,
    private val sfx: Sfx, private val citizens: Citizens,
) {
    /** Anything that can be knocked down: [show] draws it with [whole] of it standing, 0 to 1. */
    class Site(val x: Float, val z: Float, val height: Float, val show: (Float) -> Unit) {
        var whole = 1f
        var taken = false
        internal var rubble: Entity? = null
    }

    private class Crew(val body: Entity, val workers: List<Entity>, val arms: List<Entity>) {
        var site: Site? = null
        var walk = 0f
        var shown = 0f
        val parts = mutableListOf<Entity>()
    }

    private val sites = mutableListOf<Site>()
    private val random = Random(71)
    private var clock = 0f
    private var chat = 0f
    private val crews = List(5) { crew() }

    fun add(more: List<Site>) {
        sites.addAll(more)
    }

    private fun crew(): Crew {
        val body = root.group()
        val arms = mutableListOf<Entity>()
        val workers = List(3) { i ->
            val worker = body.group()
            val vest = palette.lit(0xF07A1A)
            for (x in listOf(-0.004f, 0.004f)) worker.part(palette.box(0.006f, 0.015f, 0.006f), palette.lit(0x2E3338), x, 0.0075f, 0f)
            worker.part(palette.box(0.017f, 0.018f, 0.010f), vest, y = 0.024f)
            worker.part(palette.box(0.018f, 0.003f, 0.011f), palette.lit(0xE8E8E0), y = 0.024f)
            worker.part(palette.box(0.011f, 0.011f, 0.010f), palette.lit(0xD9A882), y = 0.039f)
            worker.part(palette.box(0.017f, 0.006f, 0.016f), palette.lit(0xF5C518), y = 0.047f) // hard hat
            val arm = worker.group(0.011f, 0.031f, 0f)
            arm.part(palette.box(0.004f, 0.016f, 0.004f), vest, 0f, -0.008f, 0f)
            arm.part(palette.box(0.005f, 0.005f, 0.014f), palette.lit(0x55585C), 0f, -0.016f, 0.005f)
            arms.add(arm)
            worker
        }
        val yellow = palette.lit(0xE8B21C)
        val crew = Crew(body, workers, arms)
        crew.parts += body.part(palette.box(0.010f, 1f, 0.010f), yellow)
        crew.parts += body.part(palette.box(0.140f, 0.007f, 0.007f), yellow)
        crew.parts += body.part(palette.box(0.002f, 0.060f, 0.002f), palette.lit(0x2E3338))
        crew.parts += body.part(palette.box(0.034f, 0.016f, 0.020f), palette.lit(0x8C4A3C))
        body.enabled = false
        return crew
    }

    /** Fits the crew's crane to a building. Entities are kept: destroying one frees shared shapes. */
    private fun crane(crew: Crew, site: Site) {
        val tall = site.height + 0.09f
        val (mast, jib, cable, load) = crew.parts
        mast.scaled(1f, tall, 1f).at(-0.095f, tall / 2, 0f)
        jib.at(-0.040f, tall, 0f)
        cable.at(0.010f, tall - 0.030f, 0f)
        load.at(0.010f, tall - 0.064f, 0f)
    }

    /** The wind is here this frame. */
    fun storm(x: Float, z: Float) {
        for (site in sites) {
            if (site.whole < 0.999f || site.taken || hypot(site.x - x, site.z - z) > 0.15f) continue
            wreck(site)
        }
    }

    /** Somewhere standing and not already in trouble. */
    fun candidate(like: (Site) -> Boolean): Site? =
        sites.filter { it.whole >= 0.999f && !it.taken && like(it) }.randomOrNull(random)

    /** Knocks the top off and leaves rubble for a crew to find. */
    fun wreck(site: Site) {
        site.whole = 0.25f + random.nextFloat() * 0.35f
        site.show(site.whole)
        val top = site.height * site.whole
        particles.burst(0x9A948A, site.x, top, site.z, 22, 0.2f, 0.25f)
        particles.burst(0x8C4A3C, site.x, top, site.z, 10, 0.25f, 0.3f)
        val heap = site.rubble ?: root.group(site.x, 0f, site.z + 0.07f).also { heap ->
            repeat(7) {
                heap.part(
                    palette.box(0.022f, 0.012f, 0.018f), palette.lit(if (it % 2 == 0) 0x8E8A82 else 0x7B5E4E),
                    particles.spread(0.06f), 0.006f + (it % 3) * 0.004f, particles.spread(0.02f)).rolled(particles.spread(0.5f))
            }
        }
        heap.enabled = true
        site.rubble = heap
        sfx.play(Sound.CRASH, 0.5f, site.x)
        citizens.impact(site.x, site.z)
        citizens.gazette.note(Gazette.Story.BUILDINGS)
        Log.i(TAG, "building hit at %.2f %.2f".format(site.x, site.z))
    }

    fun update(dt: Float) {
        clock += dt
        chat -= dt
        for (crew in crews) if (crew.site == null) {
            // The nearest to the front first, where the work can be seen.
            val site = sites.filter { it.whole < 0.999f && !it.taken }.maxByOrNull { it.z - abs(it.x) * 0.3f } ?: continue
            site.taken = true
            crew.site = site
            crew.walk = 0f
            crew.shown = site.whole
            crew.body.enabled = true
            crew.body.at(site.x, 0f, site.z + 0.085f)
            crane(crew, site)
            citizens.sayAt(site.x, site.z, "Builder: Right. Who ordered a typhoon?")
            Log.i(TAG, "builders arrived")
        }
        for (crew in crews) {
            val site = crew.site ?: continue
            crew.walk = minOf(1f, crew.walk + dt / 3f)
            crew.workers.forEachIndexed { i, worker ->
                val x = -0.045f + i * 0.045f
                // Stroll in from the side, then set to.
                val from = x + 0.16f
                worker.at(from + (x - from) * crew.walk, if (crew.walk < 1f) abs(sin(clock * 12f + i)) * 0.004f else 0f, 0f)
                    .turned(if (crew.walk < 1f) -1.5708f else 3.1416f)
                crew.arms[i].turned(0f, if (crew.walk < 1f) 0f else -1.2f - sin(clock * 11f + i * 2f) * 0.9f)
            }
            if (crew.walk < 1f) continue
            site.whole = minOf(1f, site.whole + dt * 0.05f)
            if (site.whole - crew.shown > 0.04f || site.whole >= 1f) {
                crew.shown = site.whole
                site.show(site.whole)
                sfx.play(Sound.SLAM, 0.12f, site.x)
            }
            if (chat <= 0f) {
                chat = 6f
                citizens.sayAt(site.x, site.z, "Builder: " + listOf(
                    "Measure twice. Blame the Hand once.", "Union break in five.", "Is it meant to lean like that?",
                    "We charge double for god damage.").random(random))
            }
            if (site.whole >= 1f) finish(crew, site)
        }
    }

    private fun finish(crew: Crew, site: Site) {
        site.rubble?.enabled = false
        site.taken = false
        crew.site = null
        crew.body.enabled = false
        sfx.play(Sound.DING, 0.5f, site.x)
        citizens.gazette.note(Gazette.Story.REPAIRED)
        Log.i(TAG, "building repaired")
    }

    /** A new town: everything is standing again. */
    fun reset() {
        for (crew in crews) {
            crew.site = null
            crew.body.enabled = false
        }
        for (site in sites) {
            site.whole = 1f
            site.taken = false
            site.rubble?.enabled = false
            site.show(1f)
        }
    }
}
