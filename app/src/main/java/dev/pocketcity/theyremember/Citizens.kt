package dev.pocketcity.theyremember

import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import com.pico.spatial.core.ecs.Entity
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** What someone does when two cars collide nearby. */
private enum class OnCrash { PHOTOGRAPH, POLICE, HELP, FLEE, GAWK, CARRY_ON }

/** One personality: how they look, how fast they walk, what they say, how they take a crash. */
private enum class Kind(
    val title: String, val names: List<String>, val shirt: Int, val legs: Int, val hair: Int,
    val speed: Float, val onCrash: OnCrash, val lines: List<String>, val crashLines: List<String>,
) {
    VENDOR("hot dogs", listOf("Sal", "Rosa"), 0xB8452F, 0x3A3A40, 0x2A1B12, 0f, OnCrash.CARRY_ON,
        listOf("HOT DOGS! Still warm-ish!", "Two for one. Don't ask why."),
        listOf("Crash special! Half price!")),
    JOGGER("jogger", listOf("Kit", "Priya", "Jo"), 0xC9E23A, 0x23262B, 0x5A3620, 0.11f, OnCrash.CARRY_ON,
        listOf("Personal best!", "Can't stop. Watch says no."),
        listOf("Not stopping for that.")),
    ELDER("retired", listOf("Walt", "Edith", "Bernard"), 0x8B7D6B, 0x4A4640, 0xD8D8D8, 0.018f, OnCrash.GAWK,
        listOf("This was all fields.", "In my day, cars had manners."),
        listOf("I SAID this would happen.")),
    BANKER("in a hurry", listOf("Grant", "Mei", "Oscar"), 0x232A3A, 0x1B1F2A, 0x1A1310, 0.065f, OnCrash.CARRY_ON,
        listOf("Sell! No, buy! Sell!", "I'm late. I'm always late."),
        listOf("Do NOT make me a witness.")),
    TOURIST("tourist", listOf("Hank", "Lotte", "Yuki"), 0xE07A3F, 0x8E7B5A, 0xC9A24B, 0.035f, OnCrash.PHOTOGRAPH,
        listOf("So many tall ones!", "Is this the famous fountain?"),
        listOf("Ooh! Hold that pose!", "This beats the museum.")),
    OFFICER("police", listOf("Officer Dana", "Officer Reyes"), 0x1F3566, 0x14203D, 0x2A1B12, 0.04f, OnCrash.POLICE,
        listOf("Move along. Or don't. I'm on break.", "Jaywalking. I saw that."),
        listOf("Drop the bat. NOW.")),
    NURSE("nurse", listOf("Amara", "Ben"), 0x4FB0A5, 0x3C8C84, 0x3B2416, 0.045f, OnCrash.HELP,
        listOf("Twelve hour shift. Fine. Fine.", "Drink some water, everyone."),
        listOf("Anyone hurt? Sit down!")),
    KID("kid", listOf("Pip", "Nia", "Theodora"), 0xE5559A, 0x3D5A99, 0x6B3E1E, 0.05f, OnCrash.GAWK,
        listOf("Look, my balloon!", "I saw a GIANT HAND once."),
        listOf("AWESOME! Do it again!")),
    DOG_WALKER("dog walker", listOf("Marlo", "Inez"), 0x5B7F4A, 0x46403A, 0x8A4B22, 0.03f, OnCrash.GAWK,
        listOf("Biscuit, leave it.", "He's friendly. Mostly."),
        listOf("Biscuit! Do NOT fetch that!")),
    WORRIER("nervous", listOf("Norm", "Tilly"), 0x8E82B8, 0x54506B, 0x4A2F1C, 0.045f, OnCrash.FLEE,
        listOf("Did I lock the door?", "Is that cloud looking at me?"),
        listOf("NOPE. Nope nope nope.")),
}

/** The townsfolk who are not part of the story: they walk the pavements and have opinions. */
class Citizens(private val root: Entity, private val palette: Palette, private val sfx: Sfx) {
    private class Path(val x1: Float, val z1: Float, val x2: Float, val z2: Float) {
        val length = hypot(x2 - x1, z2 - z1)
    }

    private class Figure(val body: Entity, val arm: Entity) {
        var x = 0f
        var z = 0f
        fun put(x: Float, z: Float, yaw: Float, lift: Float = 0f) {
            this.x = x
            this.z = z
            body.at(x, lift, z).turned(yaw)
        }

        /** Walks towards a spot; true once there. */
        fun walk(tx: Float, tz: Float, speed: Float, dt: Float, bob: Float): Boolean {
            val far = hypot(tx - x, tz - z)
            if (far <= speed * dt + 0.002f) return true
            val dx = (tx - x) / far
            val dz = (tz - z) / far
            put(x + dx * speed * dt, z + dz * speed * dt, atan2(dx, dz), bob)
            return false
        }
    }

    private class Person(val kind: Kind, val name: String, val figure: Figure, val path: Path) {
        var along = 0f
        var way = 1f
        var rest = 0f
        /** Seconds left busy with a crash, and where they are going for it. */
        var busy = 0f
        var goalX = 0f
        var goalZ = 0f
        var spoke = false
        var dog: Entity? = null
    }

    /** What each of the citizens' speech panels shows. */
    val text = mutableStateMapOf<Int, String>()
    val panels = arrayOfNulls<Entity>(SLOTS)
    private val left = FloatArray(SLOTS)
    private val speakers = arrayOfNulls<Figure>(SLOTS)

    private val random = Random(47)
    private val people = mutableListOf<Person>()
    private val rager = figure(0x8E1F1F, 0x1E1E22, 0x151010, bulk = 1.25f)
    private val other = figure(0xD9D4C7, 0x55524C, 0x6B4A2B, bulk = 1f)
    private var rage = 0f
    private var rageName = ""
    private var targetX = 0f
    private var targetZ = 0f
    private var swung = false
    private var clock = 0f
    private var nextChat = 2f

    init {
        // The bat, in the rager's swinging hand.
        rager.arm.part(palette.box(0.008f, 0.008f, 0.050f), palette.lit(0xD9A55F), 0f, -0.022f, 0.027f)
        rager.arm.part(palette.box(0.015f, 0.015f, 0.030f), palette.lit(0xE8BC72), 0f, -0.022f, 0.062f)
        rager.body.enabled = false
        other.body.enabled = false

        // Pavements round the square first (the ones you can see), then out across the city.
        val near = listOf(
            Path(-0.643f, -0.30f, -0.643f, 0.20f), Path(0.643f, -0.30f, 0.643f, 0.20f),
            Path(-0.34f, 0.350f, 0.34f, 0.350f), Path(-0.757f, -0.30f, -0.757f, 0.37f),
            Path(0.757f, -0.30f, 0.757f, 0.37f), Path(-0.60f, -0.337f, 0.60f, -0.337f),
        )
        val far = ROADS_ACROSS.flatMap { z ->
            listOf(Path(-1.35f, z + 0.048f, -0.80f, z + 0.048f), Path(-0.58f, z - 0.048f, 0.58f, z - 0.048f),
                Path(0.80f, z + 0.048f, 1.35f, z + 0.048f))
        } + ROADS_DOWN.map { Path(it + 0.058f, -1.50f, it + 0.058f, -0.65f) }
        var next = 0
        for (kind in Kind.entries) for (name in kind.names) {
            val path = if (next % 2 == 0) near[(next / 2) % near.size] else far[(next / 2) % far.size]
            next++
            val person = Person(kind, name, figure(kind.shirt, kind.legs, kind.hair, if (kind == Kind.KID) 0.72f else 1f), path)
            person.along = random.nextFloat() * path.length
            person.way = if (random.nextBoolean()) 1f else -1f
            dress(person)
            stroll(person, 0f)
            people.add(person)
        }
    }

    private fun figure(shirt: Int, legs: Int, hair: Int, bulk: Float): Figure {
        val body = root.group()
        val shape = body.group()
        for (x in listOf(-0.006f, 0.006f)) shape.part(palette.box(0.008f, 0.022f, 0.009f), palette.lit(legs), x, 0.011f, 0f)
        shape.part(palette.box(0.024f, 0.026f, 0.014f), palette.lit(shirt), y = 0.035f)
        shape.part(palette.box(0.017f, 0.017f, 0.016f), palette.lit(0xD9A882), y = 0.057f)
        shape.part(palette.box(0.019f, 0.007f, 0.018f), palette.lit(hair), y = 0.068f)
        shape.part(palette.box(0.006f, 0.022f, 0.008f), palette.lit(shirt), -0.016f, 0.034f, 0f)
        val arm = shape.group(0.016f, 0.045f, 0f)
        arm.part(palette.box(0.006f, 0.022f, 0.008f), palette.lit(shirt), 0f, -0.011f, 0f)
        body.scaled(bulk * SIZE, bulk * SIZE, bulk * SIZE)
        return Figure(body, arm)
    }

    /** The one thing you can spot each kind by. */
    private fun dress(person: Person) {
        val body = person.figure.body
        val dark = palette.lit(0x222428)
        when (person.kind) {
            Kind.VENDOR -> {
                body.part(palette.box(0.050f, 0.028f, 0.026f), palette.lit(0xC7C9CC), 0f, 0.022f, 0.030f)
                body.part(palette.rod(0.050f, 0.0015f), dark, 0f, 0.060f, 0.030f)
                body.part(palette.cone(0.016f, 0.040f), palette.lit(0xB8452F), 0f, 0.092f, 0.030f)
            }
            Kind.ELDER -> body.part(palette.box(0.003f, 0.036f, 0.003f), palette.lit(0x5E4632), 0.026f, 0.018f, 0.008f)
            Kind.BANKER -> body.part(palette.box(0.006f, 0.016f, 0.022f), palette.lit(0x4A3020), 0.024f, 0.022f, 0f)
            Kind.TOURIST -> {
                body.part(palette.box(0.016f, 0.010f, 0.008f), dark, 0f, 0.041f, 0.012f)
                body.part(palette.box(0.030f, 0.003f, 0.028f), palette.lit(0xE8DFC4), 0f, 0.083f, 0f)
            }
            Kind.OFFICER -> {
                body.part(palette.box(0.024f, 0.009f, 0.022f), palette.lit(0x14203D), 0f, 0.083f, 0f)
                body.part(palette.box(0.006f, 0.006f, 0.002f), palette.glow(0xE8C44A), -0.006f, 0.044f, 0.009f)
            }
            Kind.NURSE -> body.part(palette.box(0.016f, 0.012f, 0.010f), palette.lit(0xF2F2EE), -0.026f, 0.020f, 0f)
            Kind.KID -> {
                body.part(palette.box(0.001f, 0.040f, 0.001f), dark, 0.018f, 0.055f, 0f)
                body.part(palette.ball(0.011f), palette.glow(0xE0392F), 0.018f, 0.084f, 0f)
            }
            Kind.DOG_WALKER -> {
                val dog = root.group()
                val coat = palette.lit(0xA87A45)
                dog.part(palette.box(0.012f, 0.012f, 0.028f), coat, 0f, 0.014f, 0f)
                dog.part(palette.box(0.011f, 0.011f, 0.012f), coat, 0f, 0.024f, 0.017f)
                for (z in listOf(-0.009f, 0.009f)) dog.part(palette.box(0.010f, 0.009f, 0.004f), coat, 0f, 0.004f, z)
                dog.scaled(SIZE, SIZE, SIZE)
                person.dog = dog
            }
            Kind.WORRIER, Kind.JOGGER -> Unit
        }
    }

    private fun stroll(person: Person, dt: Float) {
        val path = person.path
        val speed = person.kind.speed
        if (person.rest > 0f) person.rest -= dt else {
            person.along += person.way * speed * dt
            if (person.along >= path.length || person.along <= 0f) {
                person.way = -person.way
                person.along = person.along.coerceIn(0f, path.length)
            }
            if (person.kind == Kind.ELDER || person.kind == Kind.TOURIST) {
                if (random.nextFloat() < dt * 0.15f) person.rest = 2f
            }
        }
        val t = person.along / path.length
        val x = path.x1 + (path.x2 - path.x1) * t
        val z = path.z1 + (path.z2 - path.z1) * t
        val moving = person.rest <= 0f && speed > 0f
        val yaw = if (speed == 0f) 0f else atan2((path.x2 - path.x1) * person.way, (path.z2 - path.z1) * person.way)
        person.figure.put(x, z, yaw, if (moving) abs(sin(clock * speed * 220f)) * 0.004f else 0f)
    }

    /** Two cars have met. [wx], [wz] is the reckless one, [hx], [hz] the one it hit. */
    fun crash(wx: Float, wz: Float, hx: Float, hz: Float) {
        // Everyone stands on the side of the road next to the square, where they can be seen.
        val side = if (wx > 0f) -1f else 1f
        rage = RAGE_SECONDS
        swung = false
        rageName = listOf("Brock", "Tina", "Marco", "Deb").random(random)
        targetX = hx + side * 0.040f
        targetZ = hz
        rager.body.enabled = true
        other.body.enabled = true
        rager.put(wx + side * 0.045f, wz, side * 1.5708f)
        other.put(hx + side * 0.075f, hz + 0.02f, -side * 1.5708f)
        say(rager, "$rageName (road rage): YOU SCRATCHED MY PAINT!", 3.5f, urgent = true)
        Log.i(TAG, "road rage $rageName")

        for (person in people) {
            val far = hypot(person.figure.x - hx, person.figure.z - hz)
            val how = person.kind.onCrash
            val reach = if (how == OnCrash.POLICE) 1.6f else 0.55f
            if (far > reach || how == OnCrash.CARRY_ON) continue
            person.busy = RAGE_SECONDS
            person.spoke = false
            val spread = random.nextFloat() * 0.12f - 0.06f
            // Onlookers keep to the far side and behind, so that the fight is not hidden.
            person.goalX = hx + when (how) {
                OnCrash.POLICE -> side * 0.075f
                else -> -side * (0.07f + random.nextFloat() * 0.04f)
            }
            person.goalZ = hz + if (how == OnCrash.POLICE) -0.06f else spread - 0.03f
            if (how == OnCrash.FLEE) {
                person.goalX = person.figure.x + side * 0.05f
                person.goalZ = person.figure.z + if (person.figure.z > hz) 0.3f else -0.3f
            }
        }
    }

    fun update(dt: Float) {
        clock += dt
        for (person in people) {
            if (person.busy > 0f) react(person, dt)
            else stroll(person, dt)
            person.dog?.at(person.figure.x + 0.025f, 0f, person.figure.z + 0.015f)
        }
        if (rage > 0f) rampage(dt)
        chatter(dt)
        for (i in 0 until SLOTS) {
            if (left[i] > 0f) {
                left[i] -= dt
                if (left[i] <= 0f) text.remove(i)
            }
            val panel = panels[i] ?: continue
            val who = speakers[i]
            panel.enabled = i in text
            if (who != null && i in text) panel.at(who.x.coerceIn(-0.62f, 0.62f), 0.125f + i * 0.095f, who.z)
        }
    }

    private fun react(person: Person, dt: Float) {
        person.busy -= dt
        // The last stretch is the walk back to where they were.
        if (person.busy < 3f) {
            val t = person.along / person.path.length
            val home = person.path
            person.figure.walk(home.x1 + (home.x2 - home.x1) * t, home.z1 + (home.z2 - home.z1) * t, 0.25f, dt, 0f)
            return
        }
        val speed = if (person.kind.onCrash == OnCrash.FLEE || person.kind.onCrash == OnCrash.POLICE) 0.22f else 0.12f
        val bob = abs(sin(clock * 20f)) * 0.004f
        if (person.figure.walk(person.goalX, person.goalZ, speed, dt, bob) && !person.spoke) {
            person.spoke = true
            val police = person.kind == Kind.OFFICER
            say(person.figure, "${person.name}: ${person.kind.crashLines.random(random)}", 3f, urgent = police)
            // A police officer on the spot ends the argument.
            if (police && rage > 4f) rage = 4f
        }
    }

    private fun rampage(dt: Float) {
        rage -= dt
        val bob = abs(sin(clock * 18f)) * 0.004f
        if (rage > 4f) {
            if (rager.walk(targetX, targetZ, 0.08f, dt, bob)) {
                if (!swung) {
                    swung = true
                    say(other, "Other driver: You hit ME!", 2.5f, urgent = true)
                }
                // Swinging the bat at the other car.
                val swing = sin(clock * 9f)
                rager.put(targetX, targetZ, if (targetX > 0f) 1.5708f else -1.5708f)
                rager.arm.turned(0f, -1.3f - swing * 1.1f)
                if (swing > 0.97f) sfx.play(Sound.SLAM, 0.3f)
            }
        } else {
            rager.arm.turned(0f, 0f)
            if (rage + dt > 4f) say(rager, "$rageName: ...It was already scratched.", 3f, urgent = true)
        }
        if (rage <= 0f) {
            rager.body.enabled = false
            other.body.enabled = false
        }
    }

    private fun chatter(dt: Float) {
        nextChat -= dt
        if (nextChat > 0f) return
        nextChat = 3f + random.nextFloat() * 2f
        // Only those close enough to be read.
        val person = people.filter { it.busy <= 0f && abs(it.figure.x) < 0.9f && it.figure.z > -0.30f }
            .randomOrNull(random) ?: return
        say(person.figure, "${person.name} (${person.kind.title}): ${person.kind.lines.random(random)}", 3f, urgent = false)
    }

    private fun say(who: Figure, line: String, seconds: Float, urgent: Boolean) {
        var slot = speakers.indices.firstOrNull { speakers[it] === who && it in text }
            ?: (0 until SLOTS).firstOrNull { it !in text }
        if (slot == null) {
            if (!urgent) return
            slot = (0 until SLOTS).minBy { left[it] }
        }
        speakers[slot] = who
        left[slot] = seconds
        text[slot] = line
        Log.i(TAG, "citizen $line")
    }

    companion object {
        const val SLOTS = 3
        private const val SIZE = 0.68f
        private const val RAGE_SECONDS = 11f
    }
}
