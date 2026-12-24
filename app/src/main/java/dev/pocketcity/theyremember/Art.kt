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
    val lampsOff = root.group()

    private val random = Random(11)
    private val white = 0xFFFDF6
    private val stone = 0xC9C2B4
    private val wood = 0x8A5A36

    init {
        ground()
        Building.entries.forEach(::house)
        awnings()
        fountain()
        garden()
        newspaper()
        musicSpot()
    }

    private fun ground() {
        root.part(palette.box(1.20f, 0.022f, 0.80f), palette.lit(0x7FBF5A), y = -0.011f)
        root.part(palette.box(1.17f, 0.030f, 0.77f), palette.lit(0x9A6B45), y = -0.036f) // soil
        root.part(palette.box(1.14f, 0.003f, 0.07f), palette.lit(0xD8D0C0), 0f, 0.0012f, -0.095f)
        root.part(palette.box(1.10f, 0.003f, 0.14f), palette.lit(0xE3C79C), 0f, 0.0012f, 0.12f)
        root.part(palette.rod(0.003f, 0.15f), palette.lit(0xE3C79C), 0f, 0.0016f, 0.12f)
        // Cobbles.
        val cobbles = listOf(0xD2B48A, 0xEED8B2, 0xC9A97E)
        var x = -0.52f
        var column = 0
        while (x <= 0.53f) {
            for (row in 0..3) {
                val cx = x + random.nextFloat() * 0.012f + if (row % 2 == 0) 0f else 0.018f
                val cz = 0.07f + row * 0.033f + random.nextFloat() * 0.006f
                if (hypot(cx, cz - 0.12f) > 0.09f) root.part(
                    palette.rod(0.002f, 0.012f), palette.lit(cobbles[(column + row) % 3]), cx, 0.0033f, cz)
            }
            x += 0.042f
            column++
        }
        for (path in listOf(-0.48f, -0.24f, 0f, 0.24f, 0.48f)) {
            root.part(palette.box(0.05f, 0.003f, 0.035f), palette.lit(0xC9C0AE), path, 0.0018f, -0.145f)
        }
        // Grass tufts and small flowers on the open lawn.
        val petals = listOf(0xFF8FB3, 0xFFD84D, 0xFFFFFF, 0xB18CF0)
        repeat(70) {
            val fx = random.nextFloat() * 1.12f - 0.56f
            val fz = if (it % 3 == 0) 0.0f + random.nextFloat() * 0.03f - 0.03f else 0.23f + random.nextFloat() * 0.15f
            val nearThings = (fz > 0.25f && (fx < -0.42f || fx > 0.42f)) || (hypot(fx, fz - 0.12f) < 0.11f)
            if (!nearThings) {
                if (it % 2 == 0) {
                    root.part(palette.ball(0.004f), palette.lit(petals[it % petals.size]), fx, 0.006f, fz)
                    root.part(palette.rod(0.006f, 0.001f), palette.lit(0x4F8A3A), fx, 0.003f, fz)
                } else root.part(palette.cone(0.012f, 0.005f), palette.lit(0x5FA545), fx, 0.006f, fz)
            }
        }
    }

    private class Look(val height: Float, val wall: Int, val trim: Int, val roof: Int, val door: Int)

    private fun house(which: Building) {
        val look = when (which) {
            Building.BAKERY -> Look(0.16f, 0xFFE3AD, 0xE9B96E, 0xD9603B, 0x8C4A2F)
            Building.FLOWER_SHOP -> Look(0.14f, 0xCDEBC5, 0x8FC98A, 0x3F9C6B, 0x3C7D5A)
            Building.CAFE -> Look(0.16f, 0xFFC9BC, 0xF09A8B, 0xB9423F, 0x7A2F35)
            Building.LIBRARY -> Look(0.20f, 0xC8D3FA, 0x93A5E0, 0x4C53A8, 0x34407E)
            Building.ROW_HOUSE -> Look(0.22f, 0xFFE27C, 0xE8BC4A, 0x8A5A8E, 0x2F6F77)
        }
        val house = root.group(which.x, 0f, -0.24f)
        val wall = palette.lit(look.wall)
        val trim = palette.lit(look.trim)
        val h = look.height - 0.035f

        house.part(palette.box(0.18f, 0.004f, 0.16f), palette.lit(0xB98A5E), y = 0.002f)
        house.part(palette.box(0.18f, h, 0.008f), wall, 0f, h / 2, -0.076f)
        for (side in listOf(-0.086f, 0.086f)) house.part(palette.box(0.008f, h, 0.16f), wall, side, h / 2, 0f)
        for (side in listOf(-0.0575f, 0.0575f)) house.part(palette.box(0.065f, h, 0.008f), wall, side, h / 2, 0.076f)
        house.part(palette.box(0.050f, h - 0.095f, 0.008f), wall, 0f, (h + 0.095f) / 2, 0.076f)
        // Corner posts, base and eaves.
        for (x in listOf(-0.089f, 0.089f)) house.part(palette.box(0.008f, h, 0.008f), trim, x, h / 2, 0.079f)
        for (x in listOf(-0.0575f, 0.0575f)) house.part(palette.box(0.066f, 0.010f, 0.004f), trim, x, 0.008f, 0.081f)
        house.part(palette.box(0.184f, 0.007f, 0.006f), trim, 0f, h - 0.003f, 0.080f)
        // Door frame, step and door.
        for (x in listOf(-0.026f, 0.026f)) house.part(palette.box(0.004f, 0.097f, 0.004f), palette.lit(white), x, 0.048f, 0.081f)
        house.part(palette.box(0.056f, 0.004f, 0.004f), palette.lit(white), 0f, 0.097f, 0.081f)
        house.part(palette.box(0.060f, 0.006f, 0.018f), palette.lit(stone), 0f, 0.003f, 0.088f)
        val door = house.group(-0.024f, 0f, 0.075f)
        door.part(palette.box(0.048f, 0.094f, 0.006f), palette.lit(look.door), 0.024f, 0.047f, 0f)
        door.part(palette.box(0.030f, 0.026f, 0.002f), palette.lit(look.trim), 0.024f, 0.070f, 0.0035f)
        door.part(palette.ball(0.0038f), palette.lit(0xFFD24A), 0.039f, 0.045f, 0.005f)

        // Inside: a counter or bed, a shelf and one coloured prop.
        house.part(palette.box(0.09f, 0.028f, 0.035f), palette.lit(0xC9965F), -0.03f, 0.018f, -0.045f)
        house.part(palette.box(0.09f, 0.005f, 0.04f), palette.lit(white), -0.03f, 0.034f, -0.045f)
        house.part(palette.box(0.028f, 0.028f, 0.028f), palette.lit(look.roof), 0.05f, 0.018f, -0.04f)
        house.part(palette.ball(0.011f), palette.lit(0xFFC24A), 0.05f, 0.043f, -0.04f)

        val lit = house.group()
        val dark = house.group()
        val windows = mutableListOf(-0.060f to 0.062f, 0.060f to 0.062f)
        if (look.height >= 0.2f) windows.addAll(listOf(-0.045f to 0.130f, 0.045f to 0.130f))
        for ((x, y) in windows) {
            house.part(palette.box(0.042f, 0.042f, 0.003f), palette.lit(white), x, y, 0.0805f)
            lit.part(palette.box(0.034f, 0.034f, 0.002f), palette.glow(0xFFE08A), x, y, 0.0825f)
            dark.part(palette.box(0.034f, 0.034f, 0.002f), palette.lit(0x5C86B8), x, y, 0.0825f)
            house.part(palette.box(0.0025f, 0.035f, 0.001f), palette.lit(white), x, y, 0.0842f)
            house.part(palette.box(0.035f, 0.0025f, 0.001f), palette.lit(white), x, y, 0.0842f)
            house.part(palette.box(0.048f, 0.005f, 0.008f), trim, x, y - 0.024f, 0.083f)
        }
        lit.enabled = false
        // Flower boxes under the ground-floor windows.
        for (x in listOf(-0.060f, 0.060f)) {
            house.part(palette.box(0.042f, 0.010f, 0.012f), palette.lit(wood), x, 0.030f, 0.087f)
            for (i in 0..3) house.part(
                palette.ball(0.0055f), palette.lit(if (i % 2 == 0) 0xFF6F91 else 0xFFD84D),
                x - 0.015f + i * 0.010f, 0.039f, 0.088f)
        }

        val roof = house.group(0f, h, 0f)
        val rise = 0.050f
        val half = 0.102f
        val slope = hypot(half, rise)
        val angle = atan2(rise, half)
        val tiles = palette.lit(look.roof)
        roof.part(palette.box(slope, 0.012f, 0.182f), tiles, -half / 2, rise / 2 + 0.004f, 0f).rolled(angle)
        roof.part(palette.box(slope, 0.012f, 0.182f), tiles, half / 2, rise / 2 + 0.004f, 0f).rolled(-angle)
        roof.part(palette.box(0.014f, 0.012f, 0.188f), trim, 0f, rise + 0.006f, 0f)
        for (i in 0..5) { // the gables
            val width = 0.180f * (1f - (i + 0.7f) / 6.4f)
            for (z in listOf(-0.076f, 0.076f)) roof.part(
                palette.box(width, rise / 6f + 0.001f, 0.008f), wall, 0f, rise * (i + 0.5f) / 6f, z)
        }
        roof.part(palette.rod(0.010f, 0.0095f), palette.lit(white), 0f, 0.018f, 0.081f).turned(0f, 1.5708f)
        roof.part(palette.rod(0.012f, 0.007f), palette.lit(0x5C86B8), 0f, 0.018f, 0.081f).turned(0f, 1.5708f)
        roof.part(palette.box(0.022f, 0.045f, 0.022f), palette.lit(0xB5654A), 0.052f, 0.042f, -0.035f)
        roof.part(palette.box(0.027f, 0.007f, 0.027f), palette.lit(stone), 0.052f, 0.067f, -0.035f)

        sign(which, house)
        houses[which] = House(roof, h, door, lit, dark)
    }

    /** A little picture over the door says what each house is. */
    private fun sign(which: Building, house: Entity) {
        val y = if (which == Building.LIBRARY || which == Building.ROW_HOUSE) 0.168f else 0.112f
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
                val cloth = palette.lit(if (i % 2 == 0) 0xE8554D else 0xFFF6E6)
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
        f.part(palette.rod(0.004f, 0.062f), palette.lit(0x4FC3EF), y = 0.0445f)
        f.part(palette.rod(0.040f, 0.010f), palette.lit(stone), y = 0.063f)
        f.part(palette.rod(0.008f, 0.028f), palette.lit(0xE4DED0), y = 0.084f)
        f.part(palette.rod(0.003f, 0.022f), palette.lit(0x7FD6F5), y = 0.089f)
        f.part(palette.ball(0.009f), palette.lit(stone), y = 0.095f)
    }

    private fun tree(x: Float, z: Float, size: Float, round: Boolean) {
        val tree = root.group(x, 0f, z)
        tree.part(palette.rod(0.050f, 0.008f), palette.lit(wood), y = 0.025f)
        if (round) {
            val leaf = palette.lit(0x55A845)
            tree.part(palette.ball(0.038f), leaf, 0f, 0.078f, 0f)
            tree.part(palette.ball(0.028f), palette.lit(0x6FC257), -0.024f, 0.066f, 0.012f)
            tree.part(palette.ball(0.028f), leaf, 0.024f, 0.068f, -0.006f)
            tree.part(palette.ball(0.006f), palette.lit(0xE8453C), 0.012f, 0.078f, 0.034f)
            tree.part(palette.ball(0.006f), palette.lit(0xE8453C), -0.026f, 0.062f, 0.036f)
        } else {
            tree.part(palette.cone(0.070f, 0.038f), palette.lit(0x2F8A57), y = 0.075f)
            tree.part(palette.cone(0.058f, 0.030f), palette.lit(0x3A9D64), y = 0.104f)
            tree.part(palette.cone(0.046f, 0.022f), palette.lit(0x48B073), y = 0.131f)
        }
        tree.scaled(size, size, size)
    }

    private fun lamp(x: Float, z: Float) {
        val iron = palette.lit(0x3B3F55)
        root.part(palette.rod(0.11f, 0.0035f), iron, x, 0.055f, z)
        root.part(palette.cone(0.016f, 0.016f), iron, x, 0.132f, z)
        lampsOn.part(palette.ball(0.011f), palette.glow(0xFFE9A8), x, 0.117f, z)
        lampsOff.part(palette.ball(0.011f), palette.lit(0xE8EEF2), x, 0.117f, z)
    }

    private fun garden() {
        tree(-0.575f, -0.04f, 1.0f, false)
        tree(0.575f, -0.04f, 1.0f, false)
        tree(-0.57f, 0.21f, 0.8f, true)
        tree(0.57f, 0.21f, 0.85f, true)
        tree(-0.57f, -0.33f, 1.3f, true)
        tree(0.57f, -0.34f, 1.4f, false)
        for (x in listOf(-0.36f, -0.12f, 0.12f, 0.36f)) {
            root.part(palette.ball(0.022f), palette.lit(0x5FA545), x, 0.014f, -0.19f)
            root.part(palette.ball(0.015f), palette.lit(0x78BE59), x + 0.016f, 0.010f, -0.175f)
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
        while (x <= 0.37f) { // a low fence along the front
            root.part(palette.box(0.009f, 0.028f, 0.006f), palette.lit(white), x, 0.014f, 0.385f)
            x += 0.030f
        }
        root.part(palette.box(0.73f, 0.005f, 0.004f), palette.lit(white), 0f, 0.020f, 0.385f)
    }

    private fun newspaper() {
        root.part(palette.box(0.07f, 0.010f, 0.09f), palette.lit(0xFBF7EA), 0.50f, 0.006f, 0.32f)
        root.part(palette.box(0.052f, 0.002f, 0.012f), palette.lit(0x2A2A2A), 0.50f, 0.012f, 0.292f)
        for (i in 0..3) root.part(palette.box(0.052f, 0.002f, 0.003f), palette.lit(0x8A8A8A), 0.50f, 0.012f, 0.310f + i * 0.012f)
    }

    private fun musicSpot() {
        root.part(palette.rod(0.004f, 0.034f), palette.lit(0x8E62C9), Rules.MUSIC_X, 0.004f, Rules.MUSIC_Z)
        root.part(palette.rod(0.005f, 0.026f), palette.lit(0xB794E8), Rules.MUSIC_X, 0.005f, Rules.MUSIC_Z)
    }
}
