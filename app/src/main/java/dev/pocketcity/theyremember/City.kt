package dev.pocketcity.theyremember

import com.pico.spatial.core.ecs.Entity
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
class City(private val root: Entity, private val palette: Palette, private val lights: Entity) {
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
    }

    private fun streets() {
        val depth = CITY_FRONT - CITY_BACK
        for (z in ROADS_ACROSS) {
            root.part(palette.box(CITY_HALF * 2 - 0.02f, 0.003f, 0.075f), asphalt, 0f, 0.0014f, z)
            var x = -CITY_HALF + 0.05f
            while (x < CITY_HALF) {
                root.part(palette.box(0.035f, 0.001f, 0.004f), paint, x, 0.0034f, z)
                x += 0.12f
            }
        }
        for (x in ROADS_DOWN) {
            root.part(palette.box(0.10f, 0.003f, depth - 0.02f), asphalt, x, 0.0018f, CITY_BACK + depth / 2)
            var z = CITY_BACK + 0.05f
            while (z < CITY_FRONT - 0.03f) {
                root.part(palette.box(0.004f, 0.001f, 0.035f), paint, x, 0.0038f, z)
                z += 0.12f
            }
        }
        for (x in listOf(-0.70f, 0.70f)) for (i in -3..3) {
            root.part(palette.box(0.009f, 0.001f, 0.055f), paint, x + i * 0.013f, 0.0042f, -0.095f) // crossing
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
        when {
            z > -0.34f -> if (z > -0.02f) gabled(x, z) else block(x, z, 0.15f, 0.12f, 0.11f + random.nextFloat() * 0.07f)
            roll == 0 -> park(x, z)
            z < -0.62f && roll < (if (z < -1.1f) 7 else 4) -> tower(x, z, 0.28f + random.nextFloat() * 0.32f)
            else -> block(x, z, 0.14f, 0.11f, 0.10f + random.nextFloat() * 0.14f)
        }
    }

    private fun park(x: Float, z: Float) {
        root.part(palette.box(0.16f, 0.004f, 0.12f), palette.lit(0x56683F), x, 0.002f, z)
        for (dx in listOf(-0.045f, 0f, 0.05f)) streetTree(x + dx, z + random.nextFloat() * 0.06f - 0.03f)
    }

    private fun block(x: Float, z: Float, w: Float, d: Float, h: Float) {
        val walls = listOf(0x8C4A3C, 0xA9A59C, 0xB7A48B, 0x6F747A, 0xC4BBAA, 0x7B5E4E)
        root.part(palette.box(w, h, d), palette.lit(walls[random.nextInt(walls.size)]), x, h / 2, z)
        root.part(palette.box(w + 0.006f, 0.007f, d + 0.006f), kerb, x, h + 0.002f, z)
        root.part(palette.box(w * 0.3f, 0.018f, d * 0.3f), palette.lit(0x8E9294), x - w * 0.2f, h + 0.014f, z)
        var y = 0.028f
        while (y < h - 0.016f) {
            root.part(palette.box(w * 0.88f, 0.018f, 0.002f), palette.glass(0x55697A), x, y, z + d / 2 + 0.001f)
            if (random.nextInt(3) == 0) lights.part(
                palette.box(w * 0.3f, 0.016f, 0.001f), palette.glow(0xF2D79A), x - w * 0.25f + random.nextInt(3) * w * 0.25f, y, z + d / 2 + 0.003f)
            y += 0.046f
        }
    }

    private fun tower(x: Float, z: Float, h: Float) {
        val glass = palette.glass(if (random.nextBoolean()) 0x4F6B80 else 0x3D5560)
        val steel = palette.lit(0xB9BEC2)
        root.part(palette.box(0.12f, h, 0.10f), glass, x, h / 2, z)
        var y = 0.05f
        while (y < h) {
            root.part(palette.box(0.123f, 0.004f, 0.103f), steel, x, y, z)
            if (random.nextInt(3) == 0) lights.part(
                palette.box(0.03f + random.nextFloat() * 0.05f, 0.018f, 0.001f), palette.glow(0xCFE3F2), x, y - 0.02f, z + 0.0515f)
            y += 0.065f
        }
        root.part(palette.box(0.07f, 0.022f, 0.055f), steel, x, h + 0.011f, z)
        root.part(palette.rod(0.055f, 0.0018f), iron, x, h + 0.048f, z)
        lights.part(palette.ball(0.004f), palette.glow(0xFF4033), x, h + 0.078f, z)
    }

    private fun gabled(x: Float, z: Float) {
        val wall = palette.lit(if (random.nextBoolean()) 0xC9C0AE else 0x8E6A55)
        root.part(palette.box(0.13f, 0.065f, 0.10f), wall, x, 0.0325f, z)
        val tiles = palette.lit(0x4A4643)
        root.part(palette.box(0.079f, 0.007f, 0.112f), tiles, x - 0.033f, 0.082f, z).rolled(0.50f)
        root.part(palette.box(0.079f, 0.007f, 0.112f), tiles, x + 0.033f, 0.082f, z).rolled(-0.50f)
        root.part(palette.box(0.07f, 0.022f, 0.098f), wall, x, 0.074f, z)
        root.part(palette.box(0.024f, 0.040f, 0.002f), frame, x, 0.020f, z + 0.051f)
        for (dx in listOf(-0.040f, 0.040f)) {
            root.part(palette.box(0.028f, 0.024f, 0.002f), palette.glass(0x55697A), x + dx, 0.040f, z + 0.051f)
            lights.part(palette.box(0.022f, 0.018f, 0.001f), palette.glow(0xF2D79A), x + dx, 0.040f, z + 0.053f)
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
        root.part(palette.rod(0.10f, 0.0022f), iron, x, 0.05f, z)
        root.part(palette.box(0.012f, 0.004f, 0.008f), paint, x, 0.101f, z)
        lights.part(palette.box(0.011f, 0.003f, 0.007f), palette.glow(0xFFE2A0), x, 0.098f, z)
    }

    private fun trashCan(x: Float, z: Float) {
        root.part(palette.rod(0.026f, 0.009f), palette.lit(0x35503F), x, 0.013f, z)
        root.part(palette.rod(0.004f, 0.0105f), iron, x, 0.028f, z)
    }

    private fun hydrant(x: Float, z: Float) {
        val red = palette.lit(0xA5302A)
        root.part(palette.rod(0.020f, 0.0055f), red, x, 0.010f, z)
        root.part(palette.ball(0.0058f), red, x, 0.021f, z)
        root.part(palette.box(0.018f, 0.004f, 0.004f), red, x, 0.013f, z)
    }

    private fun trafficLight(x: Float, z: Float) {
        root.part(palette.rod(0.085f, 0.0025f), iron, x, 0.0425f, z)
        root.part(palette.box(0.012f, 0.032f, 0.010f), frame, x, 0.099f, z)
        for ((dy, colour) in listOf(0.009f to 0xE0392F, 0f to 0xE8A92C, -0.009f to 0x35B45A)) {
            root.part(palette.box(0.006f, 0.006f, 0.002f), palette.glow(colour), x, 0.099f + dy, z + 0.006f)
        }
    }

    private fun streetTree(x: Float, z: Float) {
        root.part(palette.rod(0.035f, 0.004f), palette.lit(0x54402F), x, 0.0175f, z)
        root.part(palette.ball(0.022f), palette.lit(0x47603A), x, 0.047f, z)
        root.part(palette.ball(0.016f), palette.lit(0x536E42), x + 0.010f, 0.058f, z)
    }
}
