package dev.pocketcity.theyremember

import android.util.Log
import com.pico.spatial.core.ecs.Entity
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** Cars that drive the streets, stop at the lights, and now and then one that does neither. */
class Traffic(private val root: Entity, private val palette: Palette, private val particles: Particles, private val sfx: Sfx) {
    /** [across]: drives left to right. [line]: its fixed coordinate. [way]: +1 or -1 along the road. */
    private class Lane(val across: Boolean, val line: Float, val way: Float) {
        val start = if (across) -CITY_HALF + 0.05f else CITY_BACK + 0.05f
        val end = if (across) CITY_HALF - 0.05f else CITY_FRONT - 0.05f
        val crossings = if (across) ROADS_DOWN else ROADS_ACROSS
        /** East, west, south (towards you), north. */
        val yaw = if (across) (if (way > 0) 0f else 3.1416f) else (if (way > 0) -1.5708f else 1.5708f)
    }

    private inner class Car(var lane: Lane, val body: Entity, val beacon: Entity, val cruise: Float) : Loose {
        var at = 0f
        var reckless = false
        var wreck = 0f
        override var x = 0f
        override var y = 0f
        override var z = 0f
        override var loose = false
        override fun place(x: Float, y: Float, z: Float, spin: Float) {
            this.x = x
            this.y = y
            this.z = z
            body.at(x, y, z).turned(lane.yaw + spin, if (y > 0.01f) spin * 0.3f else 0f)
        }

        override fun landed(speed: Float) {
            y = 0f
            val off = if (lane.across) abs(z - lane.line) else abs(x - lane.line)
            if (speed < 0.3f && off < 0.12f) {
                at = if (lane.across) x else z
                drive(this)
            } else {
                wreck = 6f
                particles.burst(0xFFB02E, x, 0.03f, z, 24, 0.18f, 0.26f)
                sfx.play(Sound.CRASH, 0.8f, x)
                onImpact(x, z)
            }
        }

        fun place() {
            x = if (lane.across) at else lane.line
            z = if (lane.across) lane.line else at
        }
    }

    private val random = Random(31)
    private val cars = mutableListOf<Car>()
    private var clock = 0f
    private var nextReckless = 8f
    /** Where the reckless car and the one it hit came to rest. */
    var onCrash: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> }
    /** A thrown car has come down here. */
    var onImpact: (Float, Float) -> Unit = { _, _ -> }
    /** Where each story house stands and how high its roof is, for things that land on them. */
    var roofs: List<Pair<Float, Float>> = emptyList()

    fun all(): List<Loose> = cars
    fun loose(index: Int): Loose? = cars.getOrNull(index)

    init {
        val lanes = ROADS_ACROSS.flatMap { listOf(Lane(true, it + 0.018f, 1f), Lane(true, it - 0.018f, -1f)) } +
            ROADS_DOWN.flatMap { listOf(Lane(false, it + 0.022f, -1f), Lane(false, it - 0.022f, 1f)) }
        val colours = listOf(0x7A1F1F, 0xD9D9D6, 0x1F3352, 0x2B2D30, 0x8C8F93, 0xB08A2E, 0x35503F)
        for (lane in lanes) repeat(2) { i ->
            val body = root.group()
            val colour = colours[random.nextInt(colours.size)]
            val paint = palette.metal(colour)
            val glass = palette.glass(0x1E2B36)
            val trim = palette.lit(0x141416)
            body.part(palette.soft(0.068f, 0.015f, 0.031f), paint, y = 0.0155f)
            body.part(palette.soft(0.038f, 0.015f, 0.028f), glass, -0.005f, 0.027f, 0f)
            body.part(palette.soft(0.030f, 0.005f, 0.029f), paint, -0.006f, 0.0345f, 0f)
            body.part(palette.box(0.002f, 0.012f, 0.0292f), paint, -0.005f, 0.027f, 0f) // door pillar
            for (end in listOf(-0.034f, 0.034f)) body.part(palette.soft(0.005f, 0.006f, 0.030f), trim, end, 0.010f, 0f)
            val hub = palette.metal(0xC8CCD0)
            for (wx in listOf(-0.021f, 0.021f)) for (wz in listOf(-0.0145f, 0.0145f)) {
                body.part(palette.rod(0.006f, 0.0075f), trim, wx, 0.0075f, wz).turned(0f, 1.5708f)
                body.part(palette.rod(0.0068f, 0.0032f), hub, wx, 0.0075f, wz).turned(0f, 1.5708f)
            }
            for (side in listOf(-0.0095f, 0.0095f)) {
                body.part(palette.box(0.002f, 0.005f, 0.006f), palette.glow(0xFFF2C0), 0.0345f, 0.017f, side)
                body.part(palette.box(0.002f, 0.004f, 0.006f), palette.glow(0xD0261E), -0.0345f, 0.017f, side)
            }
            val beacon = body.part(palette.ball(0.009f), palette.glow(0xFF2A1F), 0f, 0.045f, 0f)
            beacon.enabled = false
            body.scaled(1.5f, 1.15f, 1.15f)
            val car = Car(lane, body, beacon, 0.13f + random.nextFloat() * 0.05f)
            car.at = lane.start + (lane.end - lane.start) * (i + random.nextFloat() * 0.6f) / 2f
            drive(car)
            body.handle("car:${cars.size}", 0.07f, 0.05f, 0.045f, 0.02f)
            cars.add(car)
        }
    }

    fun update(dt: Float) {
        clock += dt
        nextReckless -= dt
        if (nextReckless <= 0f && cars.none { it.reckless }) {
            val wild = cars.firstOrNull(::wouldCrashInView)
            if (wild == null) nextReckless = 0.5f else {
                wild.reckless = true
                wild.beacon.enabled = true
                sfx.play(Sound.HONK, 0.6f, wild.x)
                Log.i(TAG, "reckless driver")
                nextReckless = 12f + random.nextFloat() * 14f
            }
        }
        for (car in cars) if (!car.loose) { if (car.wreck > 0f) smoulder(car, dt) else move(car, dt) }
        val wild = cars.firstOrNull { it.reckless && it.wreck <= 0f && !it.loose } ?: return
        val hit = cars.firstOrNull { it !== wild && !it.loose && hypot(it.x - wild.x, it.z - wild.z) < 0.075f } ?: return
        crash(wild, hit)
    }

    /** Speeding from here, would it run into the car ahead beside the square? */
    private fun wouldCrashInView(car: Car): Boolean {
        val lane = car.lane
        if (lane.across || abs(lane.line) > 0.8f || car.wreck > 0f || car.loose) return false
        return cars.any { ahead ->
            val gap = (ahead.at - car.at) * lane.way
            ahead !== car && !ahead.loose && ahead.lane === lane && ahead.wreck <= 0f && gap > 0.1f &&
                ahead.at + lane.way * gap / 2.2f in 0.04f..0.30f
        }
    }

    private fun move(car: Car, dt: Float) {
        val lane = car.lane
        if (car.reckless || clear(car)) car.at += lane.way * car.cruise * (if (car.reckless) 3.2f else 1f) * dt
        if (car.at > lane.end) car.at = lane.start
        if (car.at < lane.start) car.at = lane.end
        drive(car)
        // The reckless one swerves.
        if (car.reckless) car.body.turned(lane.yaw + 0.22f * kotlin.math.sin(clock * 11f))
    }

    private fun drive(car: Car) {
        car.place()
        car.body.at(car.x, 0f, car.z).turned(car.lane.yaw)
    }

    /** No car just ahead, and not at a red light. */
    private fun clear(car: Car): Boolean {
        val lane = car.lane
        val queued = cars.any { other ->
            val gap = (other.at - car.at) * lane.way
            other !== car && !other.loose && other.lane === lane && gap > 0f && gap < 0.14f
        }
        if (queued) return false
        val phase = clock % 8f
        val green = if (lane.across) phase < 3.5f else phase in 4f..7.5f
        return green || lane.crossings.none { (it - car.at) * lane.way in 0.10f..0.13f }
    }

    private fun crash(wild: Car, hit: Car) {
        for ((car, spin) in listOf(wild to 1.1f, hit to -0.7f)) {
            car.wreck = 11f
            car.body.turned(car.lane.yaw + spin, 0.35f * spin)
        }
        val x = (wild.x + hit.x) / 2
        val z = (wild.z + hit.z) / 2
        particles.burst(0xFFB02E, x, 0.03f, z, 40, 0.22f, 0.32f)
        particles.burst(0xFF4A1F, x, 0.02f, z, 20, 0.12f, 0.2f)
        particles.burst(0x3A3A3A, x, 0.02f, z, 20, 0.18f, 0.25f)
        sfx.play(Sound.CRASH, 1f, x)
        onCrash(wild.x, wild.z, hit.x, hit.z)
        Log.i(TAG, "crash at %.2f %.2f".format(x, z))
    }

    private fun smoulder(car: Car, dt: Float) {
        car.wreck -= dt
        if (random.nextInt(5) == 0) particles.emit(
            if (random.nextInt(4) == 0) 0xFF7A1F else 0x5A5A5A, car.x + particles.spread(0.015f), 0.035f, car.z,
            particles.spread(0.01f), 0.07f, particles.spread(0.01f), 0f, 1.4f, 2.2f)
        if (car.wreck > 0f) return
        // Towed away: it comes back in from the end of its road, behaving.
        car.reckless = false
        car.beacon.enabled = false
        car.at = if (car.lane.way > 0) car.lane.start else car.lane.end
        drive(car)
    }
}
