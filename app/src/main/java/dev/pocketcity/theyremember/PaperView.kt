package dev.pocketcity.theyremember

import com.pico.spatial.core.ecs.Entity
import dev.pocketcity.core.World
import kotlin.math.PI
import kotlin.math.sin

/** The folded paper: it flies out of the row house, lies by the fence and floats up to be read. */
class PaperView {
    private val palette = Palette()
    val root = Entity().also { paper ->
        paper.part(palette.box(0.07f, 0.012f, 0.09f), palette.lit(0xFBF7EA), y = 0.006f)
        paper.part(palette.box(0.052f, 0.002f, 0.014f), palette.lit(0x2A2A2A), 0f, 0.013f, -0.028f)
        for (i in 0..3) paper.part(
            palette.box(0.052f, 0.002f, 0.003f), palette.lit(0x8A8A8A), 0f, 0.013f, -0.008f + i * 0.012f)
        paper.enabled = false
    }
    var panel: Entity? = null
    var open = false
        private set
    private var openLeft = 0f
    private var flight = FLIGHT

    fun deliver() {
        flight = 0f
        open = false
    }

    fun open() {
        open = true
        openLeft = 10f
    }

    fun close() {
        open = false
    }

    fun reset() {
        open = false
        flight = FLIGHT
    }

    fun update(world: World, dt: Float) {
        if (open) {
            openLeft -= dt
            if (openLeft <= 0f) open = false
        }
        root.enabled = world.paper != null && !open
        panel?.let {
            it.enabled = open
            it.at(0f, 0.30f, 0.38f)
        }
        flight = (flight + dt).coerceAtMost(FLIGHT)
        val s = flight / FLIGHT
        root.at(POST_X + (0.50f - POST_X) * s, sin(s * PI.toFloat()) * 0.20f, POST_Z + (0.32f - POST_Z) * s).turned((1f - s) * 9f)
    }

    private companion object {
        const val FLIGHT = 1.1f
    }
}
