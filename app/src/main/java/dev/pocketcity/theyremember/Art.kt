package dev.pocketcity.theyremember

import com.pico.spatial.core.ecs.Entity
import dev.pocketcity.core.Building
import dev.pocketcity.core.Rules
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.random.Random

/** The things that never move: ground, houses, fountain, garden. All primitives. */
class Art(private val root: Entity, private val palette: Palette) {
    class House(
        val roof: Entity, val roofHeight: Float, val door: Entity, val lit: Entity, val dark: Entity)

    val houses = HashMap<Building, House>()
    /** Lamp posts: the glowing bulbs and the unlit ones. */
    val lampsOn = root.group()
    /** City windows that come on later in the evening. */
    val laterLights = listOf(root.group(), root.group())
    val lampsOff = root.group()
    lateinit var city: City
        private set

    private val random = Random(11)
    private val white = 0xFFFDF6
    private val stone = 0xC9C2B4
    private val wood = 0x5E4632

    init {
        ground()
        Building.entries.forEach(::house)
        awnings()
        fountain()
        garden()
        musicSpot()
        base()
        city = City(root, palette, listOf(lampsOn) + laterLights)
    }

    private fun ground() {
        root.part(palette.box(CITY_HALF * 2, 0.022f, 2.40f), palette.lit(0x6E716C), 0f, -0.011f, -0.79f)
        root.part(palette.box(3.96f, 0.030f, 2.36f), palette.lit(0x4A4540), 0f, -0.036f, -0.79f) // soil
        // The square: pavement, lawn strips and the plaza round the fountain.
        root.part(palette.box(1.16f, 0.002f, 0.56f), palette.lit(0x9C9A94), 0f, 0.0008f, 0.11f)
        root.part(palette.box(1.14f, 0.003f, 0.07f), palette.lit(0xB9B6AE), 0f, 0.0016f, -0.095f)
        root.part(palette.box(1.10f, 0.003f, 0.14f), palette.lit(0xAAA296), 0f, 0.0018f, 0.12f)
        root.part(palette.rod(0.003f, 0.15f), palette.lit(0xB4AB9D), 0f, 0.0022f, 0.12f)
        for (x in listOf(-0.34f, 0.34f)) root.part(palette.box(0.34f, 0.003f, 0.11f), palette.lit(0x56683F), x, 0.0018f, 0.27f)
        // Paving joints.
        val joint = palette.lit(0x8C857A)
        var x = -0.52f
        while (x <= 0.53f) {
            if (kotlin.math.abs(x) > 0.15f) root.part(palette.box(0.002f, 0.001f, 0.14f), joint, x, 0.0036f, 0.12f)
            x += 0.052f
        }
        for (path in listOf(-0.48f, -0.24f, 0f, 0.24f, 0.48f)) {
            root.part(palette.box(0.05f, 0.003f, 0.035f), palette.lit(0x8C857A), path, 0.0022f, -0.145f)
        }
    }

    /** The model-maker's base: bands of earth, a wooden frame and a brass nameplate. */
    private fun base() {
        val depth = CITY_FRONT - CITY_BACK
        val mid = CITY_BACK + depth / 2
        fun slab(colour: Int, grow: Float, h: Float, y: Float) =
            root.part(palette.box(CITY_HALF * 2 + grow, h, depth + grow), palette.lit(colour), 0f, y, mid)
        slab(0x6B4A32, 0f, 0.022f, -0.062f) // clay
        slab(0x77726B, 0f, 0.018f, -0.082f) // rock
        slab(0x7A4E2D, 0.07f, 0.030f, -0.106f) // wood
        slab(0x5C3820, 0.09f, 0.010f, -0.126f)
        val front = CITY_FRONT + 0.036f
        root.part(palette.box(0.36f, 0.024f, 0.004f), palette.glass(0xC9A24B), 0f, -0.106f, front)
        letters("THEY REMEMBER", -0.106f, front + 0.003f)
        for (x in listOf(-0.165f, 0.165f)) root.part(palette.ball(0.004f), palette.glass(0x8A6D2F), x, -0.106f, front + 0.002f)
    }

    /** Small raised letters, three blocks wide and five tall. */
    private fun letters(text: String, y: Float, z: Float) {
        val shapes = mapOf(
            'T' to "111010010010010", 'H' to "101101111101101", 'E' to "111100110100111",
            'Y' to "101101010010010", 'R' to "110101110101101", 'M' to "101111111101101",
            'B' to "110101110101110",
        )
        val dot = 0.0030f
        val ink = palette.lit(0x33230F)
        var x = -(text.length * 4 - 1) * dot / 2
        for (letter in text) {
            shapes[letter]?.forEachIndexed { i, bit ->
                if (bit == '1') root.part(palette.box(dot, dot, 0.002f), ink, x + (i % 3) * dot + dot / 2, y + (2 - i / 3) * dot, z)
            }
            x += 4 * dot
        }
    }

    private class Look(val height: Float, val wall: Int, val trim: Int, val roof: Int, val door: Int)

    private fun house(which: Building) {
        val look = when (which) {
            Building.BAKERY -> Look(0.16f, 0x9E5A45, 0xD8D0C2, 0x55504C, 0x3E2B22)
            Building.FLOWER_SHOP -> Look(0.14f, 0x7F8B7A, 0xD9D8CF, 0x4B4F4C, 0x2F3B33)
            Building.CAFE -> Look(0.16f, 0xB7A48B, 0x5A4A40, 0x57514C, 0x2C2422)
            Building.LIBRARY -> Look(0.20f, 0xBDBAB2, 0x87837B, 0x5E5B56, 0x33302C)
            Building.ROW_HOUSE -> Look(0.22f, 0x8C4A3C, 0xCFC6B6, 0x45403D, 0x26333A)
        }
        val house = root.group(which.x, 0f, -0.24f)
        val wall = palette.lit(look.wall)
        val trim = palette.lit(look.trim)
        val frame = palette.lit(0x2E3338)
        val h = look.height - 0.035f

        house.part(palette.box(0.18f, 0.004f, 0.16f), palette.lit(0x7A6652), y = 0.002f)
        house.part(palette.box(0.18f, h, 0.008f), wall, 0f, h / 2, -0.076f)
        for (side in listOf(-0.086f, 0.086f)) house.part(palette.box(0.008f, h, 0.16f), wall, side, h / 2, 0f)
        for (side in listOf(-0.0575f, 0.0575f)) house.part(palette.box(0.065f, h, 0.008f), wall, side, h / 2, 0.076f)
        house.part(palette.box(0.050f, h - 0.066f, 0.008f), wall, 0f, (h + 0.066f) / 2, 0.076f)
        // Stone plinth, floor band and cornice.
        for (x in listOf(-0.0575f, 0.0575f)) house.part(palette.box(0.066f, 0.012f, 0.004f), trim, x, 0.008f, 0.081f)
        house.part(palette.box(0.184f, 0.005f, 0.005f), trim, 0f, 0.098f, 0.080f)
        house.part(palette.box(0.190f, 0.008f, 0.010f), trim, 0f, h - 0.004f, 0.080f)

        for (x in listOf(-0.026f, 0.026f)) house.part(palette.box(0.004f, 0.066f, 0.004f), frame, x, 0.033f, 0.081f)
        house.part(palette.box(0.060f, 0.006f, 0.018f), palette.lit(stone), 0f, 0.003f, 0.088f)
        val door = house.group(-0.024f, 0f, 0.075f)
        door.part(palette.box(0.048f, 0.064f, 0.006f), palette.lit(look.door), 0.024f, 0.032f, 0f)
        door.part(palette.box(0.034f, 0.026f, 0.002f), palette.glass(0x6F8796), 0.024f, 0.045f, 0.0035f)
        door.part(palette.box(0.003f, 0.018f, 0.004f), palette.lit(0xB8BCC0), 0.040f, 0.030f, 0.005f)

        house.part(palette.box(0.09f, 0.028f, 0.035f), palette.lit(0x8A6A4C), -0.03f, 0.018f, -0.045f)
        house.part(palette.box(0.09f, 0.005f, 0.04f), palette.lit(0xD8D6D0), -0.03f, 0.034f, -0.045f)
        house.part(palette.box(0.028f, 0.028f, 0.028f), trim, 0.05f, 0.018f, -0.04f)

        val lit = house.group()
        val dark = house.group()
        val windows = mutableListOf(-0.058f to 0.056f, 0.058f to 0.056f)
        if (look.height >= 0.16f) windows.addAll(listOf(-0.058f to 0.113f, 0f to 0.113f, 0.058f to 0.113f))
        if (look.height >= 0.2f) windows.addAll(listOf(-0.058f to 0.148f, 0f to 0.148f, 0.058f to 0.148f))
        for ((x, y) in windows) {
            if (y + 0.014f > h) continue
            val tall = if (y < 0.1f) 0.046f else 0.024f
            house.part(palette.box(0.036f, tall + 0.005f, 0.003f), frame, x, y, 0.0805f)
            lit.part(palette.box(0.031f, tall, 0.002f), palette.glow(0xF2D79A), x, y, 0.0825f)
            dark.part(palette.box(0.031f, tall, 0.002f), palette.glass(0x5B7488), x, y, 0.0825f)
            house.part(palette.box(0.002f, tall, 0.001f), frame, x, y, 0.0842f)
            house.part(palette.box(0.042f, 0.004f, 0.007f), trim, x, y - tall / 2 - 0.004f, 0.082f)
        }
        lit.enabled = false

        // Flat roof with a parapet, plant and a chimney stack.
        val roof = house.group(0f, h, 0f)
        val felt = palette.lit(look.roof)
        roof.part(palette.box(0.184f, 0.006f, 0.164f), felt, 0f, 0.003f, 0f)
        for (z in listOf(-0.079f, 0.079f)) roof.part(palette.box(0.188f, 0.016f, 0.007f), wall, 0f, 0.012f, z)
        for (x in listOf(-0.090f, 0.090f)) roof.part(palette.box(0.007f, 0.016f, 0.158f), wall, x, 0.012f, 0f)
        roof.part(palette.box(0.192f, 0.003f, 0.011f), trim, 0f, 0.021f, 0.079f)
        roof.part(palette.box(0.038f, 0.020f, 0.030f), palette.lit(0xA8ACAE), -0.040f, 0.016f, -0.030f)
        roof.part(palette.rod(0.004f, 0.010f), frame, -0.040f, 0.029f, -0.030f)
        roof.part(palette.box(0.022f, 0.034f, 0.022f), palette.lit(0x6E4438), 0.052f, 0.023f, -0.040f)

        sign(which, house)
        houses[which] = House(roof, h, door, lit, dark)
    }

    /** A little picture over the door says what each house is. */
    private fun sign(which: Building, house: Entity) {
        val y = if (which == Building.LIBRARY || which == Building.ROW_HOUSE) 0.168f else 0.084f
        if (y > 0.12f) return
        when (which) {
            Building.BAKERY -> house.part(palette.ball(0.012f), palette.lit(0xD98E3A), 0f, y, 0.084f).scaled(1.6f, 0.8f, 0.6f)
            Building.FLOWER_SHOP -> {
                for (i in 0..4) house.part(
                    palette.ball(0.0052f), palette.lit(0xFF6F91),
                    kotlin.math.cos(i * 1.2566f) * 0.008f, y + kotlin.math.sin(i * 1.2566f) * 0.008f, 0.084f)
                house.part(palette.ball(0.0048f), palette.lit(0xFFD84D), 0f, y, 0.087f)
            }
            Building.CAFE -> {
                house.part(palette.rod(0.016f, 0.009f), palette.lit(white), 0f, y, 0.086f)
                house.part(palette.rod(0.003f, 0.0075f), palette.lit(0x5A3620), 0f, y + 0.008f, 0.086f)
                house.part(palette.box(0.006f, 0.010f, 0.003f), palette.lit(white), 0.012f, y, 0.086f)
            }
            else -> Unit
        }
    }

    private fun awnings() {
        for ((x, width) in listOf(Rules.SHARED_AWNING_X to 0.30f, Rules.CAFE_AWNING_X to 0.16f)) {
            val stripes = (width / 0.03f).toInt()
            val each = width / stripes
            for (i in 0 until stripes) {
                val cloth = palette.lit(if (i % 2 == 0) 0x6E2F2C else 0xCFC7B8)
                val sx = x - width / 2 + each * (i + 0.5f)
                root.part(palette.box(each, 0.006f, 0.066f), cloth, sx, 0.118f, -0.126f).turned(0f, 0.28f)
                root.part(palette.ball(each * 0.5f), cloth, sx, 0.108f, -0.094f).scaled(1f, 0.7f, 0.25f)
            }
        }
    }

    private fun fountain() {
        val f = root.group(Rules.FOUNTAIN_X, 0f, Rules.FOUNTAIN_Z)
        f.part(palette.rod(0.010f, 0.082f), palette.lit(0xAFA797), y = 0.005f)
        f.part(palette.rod(0.036f, Rules.FOUNTAIN_RADIUS), palette.lit(stone), y = 0.022f)
        f.part(palette.rod(0.006f, 0.076f), palette.lit(0xE4DED0), y = 0.041f)
        f.part(palette.rod(0.004f, 0.062f), palette.metal(0x5FA3C0), y = 0.0445f)
        f.part(palette.rod(0.040f, 0.010f), palette.lit(stone), y = 0.063f)
        f.part(palette.rod(0.008f, 0.028f), palette.lit(0xE4DED0), y = 0.084f)
        f.part(palette.rod(0.003f, 0.022f), palette.lit(0x9DC0CC), y = 0.089f)
        f.part(palette.ball(0.009f), palette.lit(stone), y = 0.095f)
    }

    private fun tree(x: Float, z: Float, size: Float, round: Boolean) {
        val tree = root.group(x, 0f, z)
        tree.part(palette.rod(0.050f, 0.008f), palette.lit(wood), y = 0.025f)
        if (round) {
            val leaf = palette.lit(0x4C6B38)
            tree.part(palette.ball(0.038f), leaf, 0f, 0.078f, 0f)
            tree.part(palette.ball(0.028f), palette.lit(0x5E7C45), -0.024f, 0.066f, 0.012f)
            tree.part(palette.ball(0.028f), leaf, 0.024f, 0.068f, -0.006f)
            tree.part(palette.ball(0.024f), palette.lit(0x3F5C30), -0.006f, 0.064f, -0.022f)
            tree.part(palette.ball(0.022f), palette.lit(0x6C8A4E), -0.008f, 0.102f, 0.010f)
            tree.part(palette.ball(0.018f), palette.lit(0x5E7C45), 0.022f, 0.093f, 0.014f)
        } else {
            tree.part(palette.cone(0.070f, 0.038f), palette.lit(0x2F4F38), y = 0.075f)
            tree.part(palette.cone(0.058f, 0.030f), palette.lit(0x38593F), y = 0.104f)
            tree.part(palette.cone(0.046f, 0.022f), palette.lit(0x426447), y = 0.131f)
        }
        tree.scaled(size, size, size)
    }

    private fun lamp(x: Float, z: Float) {
        val iron = palette.lit(0x3B3F55)
        root.part(palette.rod(0.11f, 0.0035f), iron, x, 0.055f, z)
        root.part(palette.cone(0.016f, 0.016f), iron, x, 0.132f, z)
        lampsOn.part(palette.ball(0.011f), palette.glow(0xFFE9A8), x, 0.117f, z)
        lampsOff.part(palette.ball(0.011f), palette.lit(0xE8EEF2), x, 0.117f, z)
        lampsOn.part(palette.rod(0.0006f, 0.075f), palette.veil(0xFFC766, 0.18f), x, 0.0056f, z)
        lampsOn.part(palette.rod(0.0006f, 0.040f), palette.veil(0xFFD98A, 0.24f), x, 0.0064f, z)
    }

    private fun garden() {
        tree(-0.575f, -0.04f, 1.0f, false)
        tree(0.575f, -0.04f, 1.0f, false)
        tree(-0.57f, 0.21f, 0.8f, true)
        tree(0.57f, 0.21f, 0.85f, true)
        tree(-0.57f, -0.33f, 1.3f, true)
        tree(0.57f, -0.34f, 1.4f, false)
        for (x in listOf(-0.36f, -0.12f, 0.12f, 0.36f)) {
            root.part(palette.ball(0.022f), palette.lit(0x4A6238), x, 0.014f, -0.19f)
            root.part(palette.ball(0.015f), palette.lit(0x587244), x + 0.016f, 0.010f, -0.175f)
        }
        lamp(-0.37f, 0.035f)
        lamp(0.39f, 0.035f)
        for (x in listOf(-0.22f, 0.22f)) { // benches
            val bench = root.group(x, 0f, 0.295f)
            bench.part(palette.box(0.075f, 0.006f, 0.022f), palette.lit(0xB4773F), y = 0.022f)
            bench.part(palette.box(0.075f, 0.020f, 0.004f), palette.lit(0xB4773F), 0f, 0.040f, -0.012f)
            for (leg in listOf(-0.030f, 0.030f)) bench.part(palette.box(0.006f, 0.022f, 0.018f), palette.lit(0x3B3F55), leg, 0.011f, 0f)
        }
        var x = -0.36f
        while (x <= 0.37f) { // iron bollards along the front
            root.part(palette.rod(0.026f, 0.004f), palette.lit(0x2E3338), x, 0.013f, 0.385f)
            x += 0.060f
        }
    }

    private fun musicSpot() {
        root.part(palette.rod(0.004f, 0.034f), palette.lit(0x6B5F56), Rules.MUSIC_X, 0.004f, Rules.MUSIC_Z)
        root.part(palette.rod(0.005f, 0.026f), palette.lit(0x857A70), Rules.MUSIC_X, 0.005f, Rules.MUSIC_Z)
    }
}
