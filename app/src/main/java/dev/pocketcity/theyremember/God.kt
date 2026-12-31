package dev.pocketcity.theyremember

import android.util.Log
import dev.pocketcity.core.Word
import androidx.compose.runtime.mutableStateOf
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Vector3
import dev.pocketcity.core.Rules
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Something in the city that the hand, or the wind, can pick up. */
interface Loose {
    val x: Float
    val y: Float
    val z: Float
    /** While true its owner leaves it alone. */
    var loose: Boolean
    /** Slid about the table instead of lifted: dragging up takes it further away. */
    val flat: Boolean get() = false
    fun place(x: Float, y: Float, z: Float, spin: Float)
    /** Back on the ground; [speed] is how hard it hit. */
    fun landed(speed: Float)
}

/** Lets the pointer find an entity by [name]. */
fun Entity.handle(name: String, w: Float, h: Float, d: Float, up: Float = 0f) {
    setName(name)
    components.set(
        CollisionComponent(
            collisionShape = listOf(ShapeResource.createBox(Vector3(w, h, d)).offsetByTranslation(Vector3(0f, up, 0f))),
            physicsMaterial = PhysicsMaterialResource()))
    components.set(InteractableComponent())
    components.set(HoverEffectComponent())
}

/** What the hand does to the city itself: pinching, flinging and stirring up a typhoon. */
class God(
    private val root: Entity, private val palette: Palette, private val particles: Particles,
    private val sfx: Sfx, private val citizens: Citizens, private val traffic: Traffic,
) {
    private class Flight(val thing: Loose, val name: String = "") {
        var x = thing.x
        var y = thing.y
        var z = thing.z
        var vx = 0f
        var vy = 0f
        var vz = 0f
        var spin = 0f
        var angle = 0f
        var perched = 0f
        /** How many knocks away from whatever started it. */
        var gen = 0
    }

    val chain = Chain(citizens.gazette, sfx)
    private val pending = mutableListOf<Flight>()

    private val random = Random(61)
    /** Called every frame a typhoon is blowing, with where it is. */
    var onStorm: (Float, Float) -> Unit = { _, _ -> }
    /** Vehicles that belong to the emergencies. */
    var others: (String) -> Loose? = { null }
    private var held: Flight? = null
    private var startX = 0f
    private var startY = 0f
    private var startZ = 0f
    private var stillFor = 0f
    private var moved = false
    private val flying = mutableListOf<Flight>()
    private val caught = mutableListOf<Flight>()

    private val funnel = root.group()
    private val rings = List(8) { funnel.group(0f, 0.02f + it * 0.042f, 0f) }
    private var storm = 0f
    private var stormX = 0f
    private var anchorX = 0f
    private var stormZ = 0f
    private var clock = 0f
    private var turned = 0f
    private var lastAngle = Float.NaN
    private var lastX = 0f
    private var lastY = 0f

    init {
        rings.forEachIndexed { i, ring ->
            val radius = 0.025f + i * 0.020f
            for (k in 0 until 7) {
                val a = k * 0.8976f
                ring.part(
                    palette.box(radius * 0.7f, 0.010f, 0.008f), palette.lit(if (i % 2 == 0) 0x9AA3AB else 0xC3CAD0),
                    cos(a) * radius, (k % 3) * 0.008f, sin(a) * radius).turned(-a - 1.5708f)
            }
        }
        funnel.enabled = false
    }

    private fun thing(name: String): Loose? {
        others(name)?.let { return it }
        val index = name.substringAfter(':').toIntOrNull() ?: return null
        return if (name.startsWith("npc:")) citizens.loose(index) else traffic.loose(index)
    }

    fun holds(thing: Loose) = held?.thing === thing

    /** Sends one thing flying. */
    fun launch(thing: Loose, vx: Float, vy: Float, vz: Float, gen: Int = 0) {
        thing.loose = true
        pending.add(Flight(thing).also {
            it.y = maxOf(it.y, 0.01f)
            it.vx = vx
            it.vy = vy
            it.vz = vz
            it.gen = gen
        })
    }

    /** Everything within [radius] of the spot is thrown outwards, and may knock on into more. */
    fun blast(x: Float, z: Float, radius: Float, power: Float, gen: Int = 0) {
        if (gen > 4) return
        for (thing in citizens.all() + traffic.all()) {
            if (flying.size + pending.size >= 18) return
            if (thing.loose || hypot(thing.x - x, thing.z - z) > radius) continue
            val away = atan2(thing.z - z, thing.x - x) + (random.nextFloat() - 0.5f)
            val push = power * (0.6f + random.nextFloat() * 0.4f)
            launch(thing, cos(away) * push * 0.6f, 0.3f + power * 0.6f, sin(away) * push * 0.3f, gen + 1)
            chain.link()
        }
    }

    fun summonStorm() {
        if (storm <= 0f) begin(random.nextFloat() * 0.8f - 0.4f)
    }

    fun pick(name: String) {
        val thing = thing(name) ?: return
        val rescued = caught.removeAll { it.thing === thing }
        flying.removeAll { it.thing === thing }
        thing.loose = true
        citizens.grabbed(thing)
        held = Flight(thing, name).also {
            startX = it.x
            startY = maxOf(it.y, 0.06f)
            startZ = it.z
            it.y = startY
        }
        stillFor = 0f
        moved = false
        if (rescued) {
            citizens.deed(Deed.RESCUE)
            citizens.rescued(thing)
        }
        sfx.play(Sound.LIFT, 0.7f, thing.x)
    }

    /** [dx], [dy] are how far the hand has gone since it took hold, in town units. */
    fun carry(dx: Float, dy: Float) {
        val it = held ?: return
        val x = (startX + dx).coerceIn(-CITY_HALF + 0.05f, CITY_HALF - 0.05f)
        if (it.thing.flat) {
            it.x = x
            it.y = 0.05f
            it.z = (startZ - dy * 3f).coerceIn(CITY_BACK + 0.05f, CITY_FRONT - 0.05f)
            stillFor = 0f
            return
        }
        val y = (startY + dy).coerceIn(0f, 0.55f)
        // Remembered so that letting go while moving throws.
        val gap = maxOf(stillFor, 1f / 60f)
        it.vx = it.vx * 0.4f + (x - it.x) / gap * 0.6f
        it.vy = it.vy * 0.4f + (y - it.y) / gap * 0.6f
        it.x = x
        it.y = y
        stillFor = 0f
        moved = true
    }

    fun letGo(cancelled: Boolean) {
        val it = held ?: return
        held = null
        if (it.thing.flat) {
            it.thing.place(it.x, 0f, it.z, 0f)
            it.thing.loose = false
            it.thing.landed(0f)
            sfx.play(Sound.SLAM, 0.3f, it.x)
            return
        }
        if (cancelled || stillFor > 0.18f || !moved) {
            it.vx = 0f
            it.vy = 0f
        }
        it.vx = it.vx.coerceIn(-1.6f, 1.6f)
        it.vy = it.vy.coerceIn(-1.2f, 1.6f)
        // A flick upwards also sends it away from you, over the city.
        it.vz = -maxOf(0f, it.vy) * 0.6f
        val thrown = hypot(it.vx, it.vy) > 0.35f
        citizens.remember(it.thing, thrown)
        // Handling the fire engine and the bus is help, not mischief.
        if (others(it.name) == null) {
            if (thrown) citizens.witness(it.x, it.z, Word.FEAR)
            else if (it.thing is Citizens.Townsperson) citizens.witness(it.x, it.z, Word.AWE, 0.30f)
            citizens.deed(if (thrown) { if (it.thing is Citizens.Townsperson) Deed.THREW_PERSON else Deed.THREW_CAR } else Deed.GENTLE)
        }
        if (thrown) sfx.play(Sound.BOING, 0.8f, it.x)
        Log.i(TAG, "let go thrown=$thrown v=%.2f %.2f".format(it.vx, it.vy))
        flying.add(it)
    }

    /** The hand is dragging the cloud. Going round in circles whips up a typhoon. */
    fun stir(dx: Float, dy: Float) {
        anchorX = (0.35f + dx).coerceIn(-0.8f, 0.8f)
        if (hypot(dx - lastX, dy - lastY) < 0.012f) return
        val angle = atan2(dy - lastY, dx - lastX)
        if (!lastAngle.isNaN()) turned += atan2(sin(angle - lastAngle), cos(angle - lastAngle))
        lastAngle = angle
        lastX = dx
        lastY = dy
        if (abs(turned) > 9f && storm <= 0f) begin(anchorX)
    }

    fun stirEnd() {
        turned = 0f
        lastAngle = Float.NaN
        lastX = 0f
        lastY = 0f
    }

    private fun begin(x: Float) {
        storm = STORM_SECONDS
        anchorX = x
        stormX = x
        clock = 0f
        funnel.enabled = true
        sfx.play(Sound.WHOOSH)
        citizens.deed(Deed.TYPHOON)
        citizens.witness(x, 0.1f, Word.FEAR, 0.6f)
        Log.i(TAG, "typhoon")
    }

    fun update(dt: Float) {
        stillFor += dt
        held?.let { it.thing.place(it.x, it.y, it.z, 0f) }
        if (storm > 0f) blow(dt)
        val each = flying.iterator()
        while (each.hasNext()) if (fly(each.next(), dt)) each.remove()
        flying.addAll(pending)
        pending.clear()
        chain.update(dt)
    }

    private fun blow(dt: Float) {
        storm -= dt
        clock += dt
        // Out from the square, back through downtown, weaving.
        stormX = anchorX + 0.65f * sin(clock * 0.7f)
        stormZ = -0.50f + 0.62f * cos(clock * 0.34f)
        onStorm(stormX, stormZ)
        funnel.at(stormX, 0f, stormZ)
        rings.forEachIndexed { i, ring ->
            ring.turned(clock * (9f - i * 0.6f))
            ring.at(sin(clock * 3f + i * 0.5f) * i * 0.004f, 0.02f + i * 0.042f, 0f)
        }
        if (random.nextInt(2) == 0) particles.emit(
            listOf(0xC9C2B4, 0x6B5A4A, 0x4C6B38).random(random), stormX + particles.spread(0.1f), 0.02f,
            stormZ + particles.spread(0.1f), particles.spread(0.2f), 0.25f, particles.spread(0.2f), 0.2f, 1f, 1.3f)

        for (thing in citizens.all() + traffic.all()) {
            if (caught.size >= 10) break
            if (thing.loose || hypot(thing.x - stormX, thing.z - stormZ) > 0.17f) continue
            thing.loose = true
            caught.add(Flight(thing).also {
                it.angle = atan2(it.z - stormZ, it.x - stormX)
                it.y = 0.02f
            })
        }
        for (it in caught) {
            it.angle += dt * 2.6f
            it.y = minOf(it.y + dt * 0.08f, 0.10f + (it.angle * it.angle % 1f) * 0.18f)
            it.spin += dt * 5f
            val radius = 0.05f + it.y * 0.35f
            it.x = stormX + cos(it.angle) * radius
            it.z = stormZ + sin(it.angle) * radius
            it.thing.place(it.x, it.y, it.z, it.spin)
        }
        if (storm <= 0f) {
            funnel.enabled = false
            sfx.stop(Sound.WHOOSH)
            for (it in caught) {
                it.vx = -sin(it.angle) * 0.25f
                it.vz = cos(it.angle) * 0.15f
                it.vy = 0.1f
                flying.add(it)
            }
            caught.clear()
        }
    }

    /** True once it has come to rest. */
    private fun fly(it: Flight, dt: Float): Boolean {
        if (it.perched > 0f) {
            it.perched -= dt
            it.thing.place(it.x, it.y, it.z, it.spin)
            if (it.perched <= 0f) {
                it.z += 0.11f // and off the front edge
                it.vy = 0.1f
            }
            return false
        }
        val was = it.y
        it.vy -= 1.3f * dt
        it.x += it.vx * dt
        it.y += it.vy * dt
        it.z += it.vz * dt
        if (abs(it.x) > CITY_HALF - 0.05f) {
            it.x = it.x.coerceIn(-CITY_HALF + 0.05f, CITY_HALF - 0.05f)
            it.vx = -it.vx * 0.5f
        }
        it.z = it.z.coerceIn(CITY_BACK + 0.05f, CITY_FRONT - 0.03f)
        if (abs(it.vx) + abs(it.vy) > 0.4f) it.spin += dt * 9f

        if (it.vy < 0f && crossed(was, it.y, 0.118f) && it.z in -0.19f..-0.06f &&
            (abs(it.x - Rules.SHARED_AWNING_X) < 0.15f || abs(it.x - Rules.CAFE_AWNING_X) < 0.08f)) {
            it.y = 0.118f
            it.vy = -it.vy * 0.8f
            it.vz += 0.15f
            sfx.play(Sound.BOING, 1f, it.x)
        }
        for ((building, height) in traffic.roofs) {
            if (it.vy < 0f && crossed(was, it.y, height) && abs(it.x - building) < 0.095f && it.z in -0.33f..-0.155f) {
                it.y = height
                it.perched = 4f
                citizens.shout(it.thing, "Stuck on a roof! GET ME DOWN!")
                if (it.thing is Citizens.Townsperson) citizens.gazette.note(Gazette.Story.ROOF)
                sfx.play(Sound.SLAM, 0.6f, it.x)
                return false
            }
        }
        // Fast and low: bowl over whatever is in the way.
        if (it.gen < 4 && it.y < 0.09f && hypot(it.vx, it.vy) > 0.45f) blast(it.x, it.z, 0.075f, 0.6f, it.gen)
        if (it.y <= 0f) {
            val speed = hypot(it.vx, it.vy)
            if (speed > 0.9f) {
                it.y = 0.001f
                it.vy = -it.vy * 0.35f
                it.vx *= 0.5f
                it.vz *= 0.5f
                particles.burst(0xCFC6B4, it.x, 0.01f, it.z, 10, 0.08f, 0.1f)
                sfx.play(Sound.SLAM, 0.6f, it.x)
                citizens.impact(it.x, it.z)
                blast(it.x, it.z, 0.11f, 0.65f, it.gen)
            } else {
                it.thing.place(it.x, 0f, it.z, 0f)
                it.thing.loose = false
                it.thing.landed(speed)
                return true
            }
        }
        it.thing.place(it.x, it.y, it.z, it.spin)
        return false
    }

    private fun crossed(from: Float, to: Float, level: Float) = from >= level && to < level

    private companion object {
        const val STORM_SECONDS = 20f
    }
}

/** Counts knock-on effects that follow close on one another. */
class Chain(private val gazette: Gazette, private val sfx: Sfx) {
    /** Shown in big letters while a chain is running. */
    val banner = mutableStateOf<String?>(null)
    private var count = 0
    private var left = 0f

    fun link() {
        count++
        left = 3f
        if (count >= 3) banner.value = "CHAIN REACTION x$count"
        if (count % 5 == 0) sfx.play(Sound.SPARKLE, 0.7f)
    }

    fun update(dt: Float) {
        if (left <= 0f) return
        left -= dt
        if (left > 0f) return
        if (count >= 5) gazette.note(Gazette.Story.CHAIN, "$count")
        if (count >= 3) Log.i(TAG, "chain $count")
        count = 0
        banner.value = null
    }
}
