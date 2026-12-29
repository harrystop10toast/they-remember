package dev.pocketcity.theyremember

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.Material
import kotlin.math.abs
import kotlin.random.Random

/** Half the city's width, and its back and front edges. The square sits at the front. */
const val CITY_HALF = 2.0f
const val CITY_BACK = -1.99f
const val CITY_FRONT = 0.41f
/** Road centre lines: the ones running left to right, and the ones running front to back. */
val ROADS_ACROSS = listOf(-0.385f, -0.575f, -1.08f, -1.58f)
val ROADS_DOWN = listOf(-1.45f, -0.70f, 0.70f, 1.45f)

/**
 * The city round the square: streets, houses, towers and street furniture. Scenery only;
 * the rules never look at it. [lights] is shown from dusk till morning.
 */
class City(root: Entity, private val palette: Palette, lights: List<Entity>) {
    /** A building that a storm can cut down and builders can put back up. */
    class Block(val x: Float, val z: Float, val height: Float) {
        val parts = mutableListOf<Batch.Part>()
    }

    val blocks = mutableListOf<Block>()
    private val solid = Batch("city")
    /** The first wave holds the street lamps; the other two are people coming home. */
    private val lit = List(3) { Batch("citylights$it-") }
    private val evening = Random(5)
    /** For trimmings only, so that adding some does not move any building. */
    private val detail = Random(9)
    private var building: Block? = null
    private val random = Random(23)
    private val asphalt = palette.lit(0x2F3134)
    private val paint = palette.lit(0xD6D3C8)
    private val kerb = palette.lit(0xA6A39B)
    private val iron = palette.lit(0x34383D)
    private val frame = palette.lit(0x2E3338)

    init {
        streets()
        buildings()
        furniture()
        solid.flush(root)
        lit.forEachIndexed { i, batch -> batch.flush(lights[i]) }
    }

    private fun box(material: Material, w: Float, h: Float, d: Float, x: Float, y: Float, z: Float, roll: Float = 0f) {
        val part = solid.box(material, w, h, d, x, y, z, roll)
        building?.parts?.add(part)
    }

    private fun window(material: Material, w: Float, h: Float, d: Float, x: Float, y: Float, z: Float, wave: Int = 0) {
        val part = lit[wave].box(material, w, h, d, x, y, z)
        building?.parts?.add(part)
    }

    private fun shape(shape: Shape, material: Material, height: Float, radius: Float, x: Float, y: Float, z: Float) {
        val part = solid.add(shape, material, x, y, z, radius * 2, height, radius * 2)
        building?.parts?.add(part)
    }

    private fun ball(material: Material, radius: Float, x: Float, y: Float, z: Float) =
        shape(Shape.BALL, material, radius * 2, radius, x, y, z)

    private fun shade(w: Float, d: Float, x: Float, z: Float) {
        box(palette.veil(0x000000, 0.16f), w + 0.020f, 0.001f, d + 0.022f, x, 0.0012f, z + 0.004f)
        box(palette.veil(0x000000, 0.18f), w + 0.008f, 0.001f, d + 0.010f, x, 0.0020f, z + 0.002f)
    }

    private fun standing(x: Float, z: Float, height: Float, draw: () -> Unit) {
        val block = Block(x, z, height)
        building = block
        draw()
        building = null
        blocks.add(block)
    }

    private fun streets() {
        val depth = CITY_FRONT - CITY_BACK
        val pavement = palette.lit(0xAEABA2)
        // Pavements sit just under the roads, which cover them where they cross.
        for (z in ROADS_ACROSS) for (side in listOf(-0.046f, 0.046f)) {
            box(pavement, CITY_HALF * 2 - 0.02f, 0.0024f, 0.016f, 0f, 0.0013f, z + side)
        }
        for (x in ROADS_DOWN) for (side in listOf(-0.059f, 0.059f)) {
            box(pavement, 0.016f, 0.0024f, depth - 0.02f, x + side, 0.0013f, CITY_BACK + depth / 2)
        }
        for (z in ROADS_ACROSS) {
            box(asphalt, CITY_HALF * 2 - 0.02f, 0.003f, 0.075f, 0f, 0.0014f, z)
            var x = -CITY_HALF + 0.05f
            while (x < CITY_HALF) {
                box(paint, 0.035f, 0.001f, 0.004f, x, 0.0034f, z)
                x += 0.12f
            }
        }
        for (x in ROADS_DOWN) {
            box(asphalt, 0.10f, 0.003f, depth - 0.02f, x, 0.0018f, CITY_BACK + depth / 2)
            var z = CITY_BACK + 0.05f
            while (z < CITY_FRONT - 0.03f) {
                box(paint, 0.004f, 0.001f, 0.035f, x, 0.0038f, z)
                z += 0.12f
            }
        }
        for (x in listOf(-0.70f, 0.70f)) for (i in -3..3) {
            box(paint, 0.009f, 0.001f, 0.055f, x + i * 0.013f, 0.0042f, -0.095f) // crossing
        }
    }

    /** Fills every lot that is neither road nor square. Towers gather towards the back. */
    private fun buildings() {
        var z = CITY_BACK + 0.10f
        while (z < CITY_FRONT - 0.06f) {
            var x = -CITY_HALF + 0.11f
            while (x < CITY_HALF - 0.08f) {
                val road = ROADS_DOWN.any { abs(x - it) < 0.13f } || ROADS_ACROSS.any { abs(z - it) < 0.095f }
                val square = abs(x) < 0.70f && z > -0.36f
                if (!road && !square) lot(x, z)
                x += 0.19f
            }
            z += 0.17f
        }
    }

    private fun lot(x: Float, z: Float) {
        val roll = random.nextInt(20)
        if (x in 0.9f..1.0f && z in 0.1f..0.2f) return // the post office stands here
        fun low(w: Float, d: Float, h: Float) = standing(x, z, h) { block(x, z, w, d, h) }
        when {
            z > -0.34f -> if (z > -0.02f) standing(x, z, 0.09f) { gabled(x, z) } else low(0.15f, 0.12f, 0.11f + random.nextFloat() * 0.07f)
            roll == 0 -> park(x, z)
            z < -0.62f && roll < (if (z < -1.1f) 7 else 4) -> {
                val h = 0.28f + random.nextFloat() * 0.32f
                standing(x, z, h) { tower(x, z, h) }
            }
            else -> low(0.14f, 0.11f, 0.10f + random.nextFloat() * 0.14f)
        }
    }

    private fun park(x: Float, z: Float) {
        box(palette.lit(0x56683F), 0.16f, 0.004f, 0.12f, x, 0.002f, z)
        for (dx in listOf(-0.045f, 0f, 0.05f)) streetTree(x + dx, z + random.nextFloat() * 0.06f - 0.03f)
    }

    private fun block(x: Float, z: Float, w: Float, d: Float, h: Float) {
        shade(w, d, x, z)
        val walls = listOf(0x8C4A3C, 0xA9A59C, 0xB7A48B, 0x6F747A, 0xC4BBAA, 0x7B5E4E)
        box(palette.lit(walls[random.nextInt(walls.size)]), w, h, d, x, h / 2, z)
        box(kerb, w + 0.006f, 0.007f, d + 0.006f, x, h + 0.002f, z)
        box(palette.lit(0x8E9294), w * 0.3f, 0.018f, d * 0.3f, x - w * 0.2f, h + 0.014f, z)
        var y = 0.028f
        while (y < h - 0.016f) {
            box(palette.glass(0x55697A), w * 0.88f, 0.018f, 0.002f, x, y, z + d / 2 + 0.001f)
            val first = random.nextInt(3) == 0
            if (first || evening.nextBoolean()) {
                val pane = if (first) random.nextInt(3) else evening.nextInt(3)
                window(palette.glow(0xF2D79A), w * 0.3f, 0.016f, 0.001f, x - w * 0.25f + pane * w * 0.25f, y, z + d / 2 + 0.003f,
                    wave = evening.nextInt(3))
            }
            for (side in listOf(-1f, 1f)) {
                box(palette.glass(0x4C5E6E), 0.002f, 0.018f, d * 0.72f, x + side * (w / 2 + 0.001f), y, z)
                if (detail.nextInt(4) == 0) window(palette.glow(0xF2D79A), 0.001f, 0.016f, d * 0.24f,
                    x + side * (w / 2 + 0.003f), y, z + (detail.nextInt(3) - 1) * d * 0.24f, wave = detail.nextInt(3))
            }
            box(kerb, w * 0.92f, 0.003f, 0.005f, x, y - 0.011f, z + d / 2 + 0.002f) // sill
            var post = -w * 0.22f
            while (post <= w * 0.23f) {
                box(frame, 0.003f, 0.018f, 0.001f, x + post, y, z + d / 2 + 0.0025f)
                post += w * 0.22f
            }
            y += 0.046f
        }
        // A door, sometimes under a shop awning.
        box(frame, 0.026f, 0.020f, 0.003f, x, 0.010f, z + d / 2 + 0.002f)
        if (detail.nextInt(3) > 0) {
            val cloth = listOf(0x8E3B36, 0x2F5D62, 0xC08A2D, 0x4B6340)[detail.nextInt(4)]
            box(palette.lit(cloth), w * 0.7f, 0.004f, 0.018f, x, 0.0215f, z + d / 2 + 0.009f)
        }
        // Corner stones and what people keep on flat roofs.
        for (side in listOf(-1f, 1f)) box(kerb, 0.006f, h, 0.006f, x + side * w / 2, h / 2, z + d / 2)
        if (detail.nextInt(3) == 0) {
            shape(Shape.ROD, palette.lit(0x6E4F38), 0.022f, 0.014f, x + w * 0.22f, h + 0.022f, z)
            shape(Shape.CONE, iron, 0.010f, 0.015f, x + w * 0.22f, h + 0.038f, z)
        } else {
            box(palette.metal(0xAEB4B8), 0.022f, 0.012f, 0.018f, x + w * 0.22f, h + 0.012f, z + d * 0.15f)
        }
    }

    private fun tower(x: Float, z: Float, h: Float) {
        val glass = palette.glass(if (random.nextBoolean()) 0x4F6B80 else 0x3D5560)
        val steel = palette.lit(0xB9BEC2)
        shade(0.12f, 0.10f, x, z)
        box(glass, 0.12f, h, 0.10f, x, h / 2, z)
        var y = 0.05f
        while (y < h) {
            box(steel, 0.123f, 0.004f, 0.103f, x, y, z)
            val first = random.nextInt(3) == 0
            if (first || evening.nextBoolean()) {
                val wide = 0.03f + (if (first) random.nextFloat() else evening.nextFloat()) * 0.05f
                window(palette.glow(0xCFE3F2), wide, 0.018f, 0.001f, x, y - 0.02f, z + 0.0515f, wave = evening.nextInt(3))
            }
            y += 0.065f
        }
        for (dx in listOf(-0.060f, -0.020f, 0.020f, 0.060f)) box(steel, 0.003f, h, 0.003f, x + dx, h / 2, z + 0.051f)
        for (dz in listOf(-0.017f, 0.017f)) for (side in listOf(-0.061f, 0.061f)) {
            box(steel, 0.003f, h, 0.003f, x + side, h / 2, z + dz)
        }
        box(frame, 0.050f, 0.026f, 0.004f, x, 0.013f, z + 0.052f) // lobby
        box(steel, 0.064f, 0.004f, 0.022f, x, 0.029f, z + 0.060f)
        box(steel, 0.07f, 0.022f, 0.055f, x, h + 0.011f, z)
        shape(Shape.ROD, iron, 0.055f, 0.0018f, x, h + 0.048f, z)
        window(palette.glow(0xFF4033), 0.007f, 0.007f, 0.007f, x, h + 0.078f, z)
    }

    private fun gabled(x: Float, z: Float) {
        val wall = palette.lit(if (random.nextBoolean()) 0xC9C0AE else 0x8E6A55)
        shade(0.13f, 0.10f, x, z)
        box(wall, 0.13f, 0.065f, 0.10f, x, 0.0325f, z)
        val tiles = palette.lit(0x4A4643)
        box(tiles, 0.079f, 0.007f, 0.112f, x - 0.033f, 0.082f, z, 0.50f)
        box(tiles, 0.079f, 0.007f, 0.112f, x + 0.033f, 0.082f, z, -0.50f)
        box(wall, 0.07f, 0.022f, 0.098f, x, 0.074f, z)
        box(frame, 0.024f, 0.040f, 0.002f, x, 0.020f, z + 0.051f)
        for (dx in listOf(-0.040f, 0.040f)) {
            box(palette.glass(0x55697A), 0.028f, 0.024f, 0.002f, x + dx, 0.040f, z + 0.051f)
            window(palette.glow(0xF2D79A), 0.022f, 0.018f, 0.001f, x + dx, 0.040f, z + 0.053f, wave = evening.nextInt(3))
        }
    }

    private fun furniture() {
        for (z in ROADS_ACROSS) {
            var x = -1.86f
            while (x < 1.9f) {
                if (ROADS_DOWN.none { abs(x - it) < 0.08f }) streetLamp(x, z + 0.047f)
                x += 0.37f
            }
        }
        for (x in listOf(-0.42f, -0.06f, 0.33f, 0.80f)) trashCan(x, -0.33f)
        for (x in listOf(-0.62f, 0.62f)) {
            trashCan(x, 0.05f)
            hydrant(x, 0.17f)
            trafficLight(x * 1.02f, -0.335f)
        }
        for (x in ROADS_DOWN) for (z in ROADS_ACROSS) trafficLight(x - 0.062f, z + 0.048f)
        for (x in listOf(-0.15f, 0.42f)) hydrant(x, -0.53f)
        for (x in listOf(-0.78f, -0.30f, 0.30f, 0.78f)) streetTree(x, -0.33f)
        for (z in listOf(-0.17f, 0.03f, 0.20f)) for (x in listOf(-0.775f, 0.775f)) streetTree(x, z)
    }

    private fun streetLamp(x: Float, z: Float) {
        shape(Shape.ROD, iron, 0.10f, 0.0022f, x, 0.05f, z)
        box(paint, 0.012f, 0.004f, 0.008f, x, 0.101f, z)
        window(palette.glow(0xFFE2A0), 0.011f, 0.003f, 0.007f, x, 0.098f, z)
        lit[0].add(Shape.ROD, palette.veil(0xFFC766, 0.16f), x, 0.0052f, z, 0.13f, 0.0006f, 0.13f)
        lit[0].add(Shape.ROD, palette.veil(0xFFD98A, 0.22f), x, 0.0058f, z, 0.070f, 0.0006f, 0.070f)
    }

    private fun trashCan(x: Float, z: Float) {
        shape(Shape.ROD, palette.lit(0x35503F), 0.026f, 0.009f, x, 0.013f, z)
        shape(Shape.ROD, iron, 0.004f, 0.0105f, x, 0.028f, z)
    }

    private fun hydrant(x: Float, z: Float) {
        val red = palette.lit(0xA5302A)
        shape(Shape.ROD, red, 0.020f, 0.0055f, x, 0.010f, z)
        ball(red, 0.0058f, x, 0.021f, z)
        box(red, 0.018f, 0.004f, 0.004f, x, 0.013f, z)
    }

    private fun trafficLight(x: Float, z: Float) {
        shape(Shape.ROD, iron, 0.085f, 0.0025f, x, 0.0425f, z)
        box(frame, 0.012f, 0.032f, 0.010f, x, 0.099f, z)
        for ((dy, colour) in listOf(0.009f to 0xE0392F, 0f to 0xE8A92C, -0.009f to 0x35B45A)) {
            box(palette.glow(colour), 0.006f, 0.006f, 0.002f, x, 0.099f + dy, z + 0.006f)
        }
    }

    private fun streetTree(x: Float, z: Float) {
        shape(Shape.ROD, palette.lit(0x54402F), 0.035f, 0.004f, x, 0.0175f, z)
        ball(palette.lit(0x47603A), 0.022f, x, 0.047f, z)
        ball(palette.lit(0x536E42), 0.016f, x + 0.010f, 0.058f, z)
        ball(palette.lit(0x3C5432), 0.015f, x - 0.014f, 0.043f, z + 0.006f)
        ball(palette.lit(0x5F7D48), 0.012f, x - 0.006f, 0.062f, z + 0.004f)
        ball(palette.lit(0x47603A), 0.012f, x + 0.014f, 0.042f, z - 0.008f)
    }
}
