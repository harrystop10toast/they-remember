package dev.pocketcity.theyremember

import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import com.pico.spatial.core.ecs.Entity
import dev.pocketcity.core.Rumours
import dev.pocketcity.core.Word
import kotlin.math.abs
import kotlin.math.cos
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

/** Things the hand has done that people talk about. */
enum class Deed(val fear: Int, val awe: Int, val rumour: String) {
    THREW_PERSON(2, 0, "the Hand THREW someone"),
    THREW_CAR(1, 0, "the Hand threw a car"),
    GENTLE(0, 1, "the Hand set someone down gently"),
    RESCUE(0, 3, "the Hand plucked someone out of the wind"),
    TYPHOON(4, 0, "the Hand stirred up a typhoon"),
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

    /** Marks a townsperson, as opposed to a car, to the rest of the app. */
    interface Townsperson : Loose

    private inner class Person(val kind: Kind, val name: String, val figure: Figure, val path: Path) : Townsperson {
        override val x get() = figure.x
        override var y = 0f
        override val z get() = figure.z
        override var loose = false
        override fun place(x: Float, y: Float, z: Float, spin: Float) {
            this.y = y
            figure.x = x
            figure.z = z
            figure.body.at(x, y, z).turned(spin, if (y > 0.01f) spin * 0.5f else 0f)
        }

        override fun landed(speed: Float) {
            y = 0f
            // Sit for a moment, then walk back to the route.
            busy = 3f
            dizzy = if (speed > 0.3f) 2f else 0.4f
            spoke = true
            val line = if (speed > 0.3f) listOf("Ow. OW.", "I saw stars.", "I'm suing that hand.").random(random)
                else listOf("Oh! Thank you.", "Gentle. I like that.", "Again! No. Maybe.").random(random)
            say(figure, "$name: $line", 2.5f, urgent = true)
            impact(figure.x, figure.z, hard = speed > 0.3f)
        }

        var dizzy = 0f
        /** What this one holds for or against the hand: below zero is a grudge. */
        var feeling = 0
        var throws = 0
        var placard: Entity? = null
        var along = 0f
        var way = 1f
        var rest = 0f
        /** Seconds left busy with a crash, and where they are going for it. */
        var busy = 0f
        var goalX = 0f
        var goalZ = 0f
        var spoke = false
        var lureLines: List<String>? = null
        var wave = false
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

    // What the city thinks of the hand, and the things that set each other off.
    private class Cart(val owner: Townsperson, val body: Entity) {
        var x = 0f
        var z = 0f
        var washed = 0f
    }

    private val carts = mutableListOf<Cart>()
    private var fear = 0
    private var awe = 0
    private var lastDeed: Deed? = null
    private var calm = 0f
    private val rally = mutableListOf<Person>()
    private var protest = false
    private var chant = 0f
    private val hydrants = listOf(-0.62f to 0.17f, 0.62f to 0.17f)
    private val spraying = FloatArray(2)

    private val windows = List(6) { Figure(Entity(), Entity()) }

    val gazette = Gazette()
    private var arrested = false

    init {
        // The bat, in the rager's swinging hand.
        rager.arm.part(palette.box(0.008f, 0.008f, 0.050f), palette.lit(0xD9A55F), 0f, -0.022f, 0.027f)
        rager.arm.part(palette.box(0.015f, 0.015f, 0.030f), palette.lit(0xE8BC72), 0f, -0.022f, 0.062f)
        rager.body.enabled = false
        other.body.enabled = false
        rager.body.handle("rager:0", 0.07f, 0.11f, 0.07f, 0.045f)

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
            var path = if (next % 2 == 0) near[(next / 2) % near.size] else far[(next / 2) % far.size]
            next++
            if (kind == Kind.VENDOR) {
                val x = if (name == "Sal") -0.643f else 0.643f
                path = Path(x, 0.10f, x, 0.101f)
            }
            val person = Person(kind, name, figure(kind.shirt, kind.legs, kind.hair, if (kind == Kind.KID) 0.72f else 1f), path)
            person.along = random.nextFloat() * path.length
            person.way = if (random.nextBoolean()) 1f else -1f
            dress(person)
            person.figure.body.handle("npc:${people.size}", 0.05f, 0.095f, 0.05f, 0.042f)
            stroll(person, 0f)
            people.add(person)
        }
    }

    private fun figure(shirt: Int, legs: Int, hair: Int, bulk: Float): Figure {
        val body = root.group()
        val shape = body.group()
        val skin = palette.lit(0xD9A882)
        for (x in listOf(-0.006f, 0.006f)) {
            shape.part(palette.soft(0.008f, 0.022f, 0.009f), palette.lit(legs), x, 0.012f, 0f)
            shape.part(palette.soft(0.009f, 0.005f, 0.013f), palette.lit(0x26211E), x, 0.0025f, 0.002f)
        }
        shape.part(palette.soft(0.024f, 0.028f, 0.015f), palette.lit(shirt), y = 0.035f)
        shape.part(palette.ball(0.0100f), skin, y = 0.058f)
        shape.part(palette.ball(0.0104f), palette.lit(hair), 0f, 0.0625f, -0.0022f).scaled(1.02f, 0.82f, 1f)
        for (x in listOf(-0.0036f, 0.0036f)) shape.part(palette.ball(0.0014f), palette.lit(0x1C1A18), x, 0.0585f, 0.0093f)
        shape.part(palette.soft(0.006f, 0.022f, 0.008f), palette.lit(shirt), -0.016f, 0.034f, 0f)
        shape.part(palette.ball(0.0034f), skin, -0.016f, 0.021f, 0f)
        val arm = shape.group(0.016f, 0.045f, 0f)
        arm.part(palette.soft(0.006f, 0.022f, 0.008f), palette.lit(shirt), 0f, -0.011f, 0f)
        arm.part(palette.ball(0.0034f), skin, 0f, -0.024f, 0f)
        body.scaled(bulk * SIZE, bulk * SIZE, bulk * SIZE)
        return Figure(body, arm)
    }

    /** The one thing you can spot each kind by. */
    private fun dress(person: Person) {
        val body = person.figure.body
        val dark = palette.lit(0x222428)
        when (person.kind) {
            Kind.VENDOR -> {
                // The cart stands on its own, so that water can carry it off.
                val cart = root.group()
                cart.part(palette.box(0.050f, 0.028f, 0.026f), palette.lit(0xC7C9CC), 0f, 0.022f, 0f)
                cart.part(palette.rod(0.050f, 0.0015f), dark, 0f, 0.060f, 0f)
                cart.part(palette.cone(0.016f, 0.040f), palette.lit(0xB8452F), 0f, 0.092f, 0f)
                cart.scaled(SIZE, SIZE, SIZE)
                carts.add(Cart(person, cart))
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

    /** Who is saying what about the Hand, shown as a light over each head. */
    private val rumours by lazy { Rumours(people.size) }

    private class Mark(val fear: Entity, val awe: Entity)

    private val marks by lazy {
        people.map {
            fun light(hex: Int) = root.group().also { mark ->
                mark.part(palette.ball(0.013f), palette.glow(hex), y = 0.076f)
                mark.part(palette.rod(0.0006f, 0.042f), palette.veil(hex, 0.55f), y = 0.0062f)
                mark.enabled = false
            }
            Mark(light(FEAR_COLOUR), light(AWE_COLOUR))
        }
    }

    /** Someone in the air tells nobody. */
    private fun spots() = people.map {
        if (it.loose) Rumours.Spot(99f, 99f) else Rumours.Spot(it.figure.x, it.figure.z)
    }

    /** The Hand did something here, and whoever is within [reach] saw it. */
    fun witness(x: Float, z: Float, word: Word, reach: Float = 0.40f) {
        rumours.see(x, z, word, reach, people.map { Rumours.Spot(it.figure.x, it.figure.z) })
        Log.i(TAG, "witness $word scared=${scared()} amazed=${amazed()}")
    }

    fun scared() = rumours.count(Word.FEAR)
    fun amazed() = rumours.count(Word.AWE)
    fun sleepOnIt() = rumours.clear()

    private fun gossiping(dt: Float, particles: Particles) {
        for (telling in rumours.step(dt, spots())) {
            val from = people[telling.from].figure
            val to = people[telling.to].figure
            val word = rumours.word(telling.from) ?: continue
            if (telling.argued) {
                sayAt(to.x, to.z, listOf("That is NOT what I heard!", "No no no. You've got it all wrong.").random(random))
                continue
            }
            // A thread of light from the teller to the told.
            val colour = if (word == Word.FEAR) FEAR_COLOUR else AWE_COLOUR
            for (i in 0..9) {
                val t = i / 9f
                particles.emit(colour, from.x + (to.x - from.x) * t, 0.055f + sin(t * 3.14f) * 0.05f,
                    from.z + (to.z - from.z) * t, 0f, 0.012f, 0f, 0f, 0.5f + t * 0.5f, 0.9f)
            }
        }
        people.forEachIndexed { i, person ->
            val word = rumours.word(i)
            val mark = marks[i]
            mark.fear.enabled = word == Word.FEAR
            mark.awe.enabled = word == Word.AWE
            val shown = when (word) { Word.FEAR -> mark.fear; Word.AWE -> mark.awe; null -> return@forEachIndexed }
            shown.at(person.figure.x, person.y + 0.004f * sin(clock * 4f + i), person.figure.z)
        }
    }

    fun all(): List<Loose> = people
    fun loose(index: Int): Loose? = people.getOrNull(index)

    /** Each person keeps their own account of the hand, apart from what the city thinks. */
    fun remember(thing: Loose, thrown: Boolean) {
        val person = thing as? Person ?: return
        if (thrown) {
            person.feeling -= 2
            person.throws++
            gazette.note(Gazette.Story.THROWN, person.name)
        } else {
            gazette.note(Gazette.Story.GENTLE)
            if (person.feeling < 0) person.feeling++ else person.feeling = minOf(2, person.feeling + 1)
        }
    }

    fun rescued(thing: Loose) {
        val person = thing as? Person ?: return
        person.feeling += 3
        witness(person.x, person.z, Word.AWE, 0.5f)
        gazette.note(Gazette.Story.RESCUE, person.name)
        say(person.figure, "${person.name}: You SAVED me!", 3f, urgent = true)
    }

    fun grabbed(thing: Loose) {
        val person = thing as? Person ?: return
        // Picked up mid-story: what happens to them next is all they will talk about.
        rumours.forget(people.indexOf(person))
        when {
            person.feeling < 0 -> say(person.figure, "${person.name}: NOT AGAIN!", 2f, urgent = true)
            person.feeling > 0 -> say(person.figure, "${person.name}: Up we go, friend!", 2f, urgent = true)
        }
    }

    private val spot = Figure(Entity(), Entity())

    /** A line from somewhere that has no townsperson of its own. */
    fun sayAt(x: Float, z: Float, line: String) {
        spot.x = x
        spot.z = z
        say(spot, line, 3f, urgent = false)
    }

    fun deed(deed: Deed) {
        fear += deed.fear
        awe += deed.awe
        lastDeed = deed
        if (deed == Deed.TYPHOON) gazette.note(Gazette.Story.TYPHOON)
        if (deed == Deed.THREW_CAR) gazette.note(Gazette.Story.CAR_THROWN)
        Log.i(TAG, "deed $deed fear=$fear awe=$awe")
    }

    fun forget() {
        fear = 0
        awe = 0
        lastDeed = null
        rumours.clear()
        gazette.clear()
        for (person in people) {
            person.feeling = 0
            person.throws = 0
        }
    }

    fun shout(thing: Loose, line: String) {
        val person = thing as? Person ?: return
        say(person.figure, "${person.name}: $line", 3f, urgent = true)
    }

    fun tap(index: Int) {
        val person = people.getOrNull(index) ?: return
        val opinion = when {
            person.throws > 1 -> "That's ${person.throws} times you've thrown me. I'm counting."
            person.feeling < 0 -> "You. You THREW me."
            person.feeling > 1 -> "My favourite hand!"
            fear >= RALLY && fear >= awe -> "Stay away from me, Hand."
            awe >= RALLY -> "Oh, great Hand! Hi!"
            else -> person.kind.lines.random(random)
        }
        say(person.figure, "${person.name} (${person.kind.title}): $opinion", 3f, urgent = true)
    }

    /** A window of one of the six houses: whatever the neighbours are saying inside. */
    fun gossip(index: Int, x: Float) {
        val news = lastDeed?.rumour
        val line = when {
            news == null -> listOf("...and THEN the bin lid blew off.", "...he wears socks with sandals. I'm just saying.",
                "...the hot dog man? Undercover. Trust me.").random(random)
            fear > awe -> listOf("Psst... I heard $news.", "Lock the windows. They say $news.").random(random)
            else -> listOf("Psst... apparently $news!", "My cousin swears $news. Lovely hand.").random(random)
        }
        val window = windows[index % windows.size]
        window.x = x
        window.z = -0.15f
        gazette.note(Gazette.Story.GOSSIP)
        say(window, "(through a window) $line", 3.5f, urgent = true)
    }

    /** Everyone near enough drops what they are doing and crowds round. */
    fun lure(x: Float, z: Float, seconds: Float, lines: List<String>, wave: Boolean = false) {
        for (person in people) {
            if (person.loose || person in rally || hypot(person.figure.x - x, person.figure.z - z) > 0.8f) continue
            val a = random.nextFloat() * 6.28f
            person.busy = seconds + 3f
            person.spoke = false
            person.lureLines = lines
            person.wave = wave
            person.dizzy = 0f
            person.goalX = x + cos(a) * 0.14f
            person.goalZ = z + sin(a) * 0.10f
        }
    }

    /** A hydrant has just gone up here. */
    var onHydrant: (Float, Float) -> Unit = { _, _ -> }

    /** Something hit the ground hard here: it may burst a hydrant, which floods the hot dogs. */
    fun impact(x: Float, z: Float, hard: Boolean = true) {
        if (!hard) return
        for ((i, spot) in hydrants.withIndex()) {
            if (spraying[i] > 0f || hypot(x - spot.first, z - spot.second) > 0.25f) continue
            spraying[i] = 9f
            sfx.play(Sound.SPLASH, 1f, spot.first)
            gazette.note(Gazette.Story.FLOOD)
            Log.i(TAG, "hydrant burst")
            onHydrant(spot.first, spot.second)
            for (cart in carts) if (abs(cart.x - spot.first) < 0.2f) {
                cart.washed = 9f
                shout(cart.owner, "MY CART! COME BACK!")
            }
        }
    }

    private fun chain(dt: Float, particles: Particles) {
        for ((i, spot) in hydrants.withIndex()) {
            if (spraying[i] <= 0f) continue
            spraying[i] -= dt
            repeat(2) {
                particles.emit(0x8FD0FF, spot.first, 0.02f, spot.second, particles.spread(0.05f), 0.32f,
                    particles.spread(0.05f), 0.7f, 0.9f, 1.3f, 2f)
            }
        }
        for (cart in carts) {
            val owner = cart.owner as Person
            if (cart.washed > 0f) {
                cart.washed -= dt
                // Down the gutter towards you, then back.
                cart.z = minOf(cart.z + dt * 0.05f, 0.36f)
                cart.body.at(cart.x, 0.004f + abs(sin(clock * 6f)) * 0.006f, cart.z).turned(cart.washed * 2f)
                if (!owner.loose) owner.figure.walk(cart.x, cart.z - 0.04f, 0.04f, dt, abs(sin(clock * 18f)) * 0.004f)
            } else {
                cart.x = owner.path.x1
                cart.z = owner.path.z1 + 0.035f
                cart.body.at(cart.x, 0f, cart.z).turned(0f)
            }
        }
    }

    /** Enough wonder and they gather to worship; enough fright and they march. */
    private fun rallies(dt: Float) {
        calm += dt
        if (calm > 30f) {
            calm = 0f
            if (fear > 0) fear--
            if (awe > 0) awe--
        }
        val wanted = fear >= RALLY || awe >= RALLY
        if (wanted && rally.isNotEmpty() && protest != (fear >= awe)) disband()
        if (wanted && rally.isEmpty()) {
            protest = fear >= awe
            gazette.note(if (protest) Gazette.Story.PROTEST else Gazette.Story.WORSHIP)
            rally.addAll(people.filter { !it.loose && it.kind != Kind.VENDOR && it.kind != Kind.OFFICER }.shuffled(random).take(6))
            for (person in rally) if (protest) {
                val sign = person.placard ?: person.figure.body.group(0.018f, 0f, 0.004f).also {
                    it.part(palette.box(0.003f, 0.085f, 0.003f), palette.lit(0x5E4632), 0f, 0.045f, 0f)
                    it.part(palette.box(0.042f, 0.028f, 0.003f), palette.lit(0xF2F2EE), 0f, 0.095f, 0f)
                    it.part(palette.box(0.030f, 0.005f, 0.001f), palette.lit(0xC0302A), 0f, 0.100f, 0.0025f)
                }
                sign.enabled = true
                person.placard = sign
            }
            chant = 0f
        }
        if (!wanted && rally.isNotEmpty()) disband()
        chant -= dt
        rally.forEachIndexed { i, person ->
            if (person.loose || person.busy > 0f) return@forEachIndexed
            val x = -0.20f + i * 0.08f + if (protest) 0.06f * sin(clock * 0.8f) else 0f
            val there = person.figure.walk(x, 0.28f, 0.14f, dt, abs(sin(clock * 14f + i)) * 0.004f)
            if (there) {
                person.figure.put(x, 0.28f, 0f, abs(sin(clock * (if (protest) 7f else 3f) + i)) * 0.006f)
                person.figure.arm.turned(0f, -2.8f + 0.4f * sin(clock * 5f + i))
            }
        }
        if (chant <= 0f && rally.isNotEmpty()) {
            chant = 4f
            val leader = rally.random(random)
            say(leader.figure, if (protest) "${leader.name}: HANDS OFF OUR CITY!" else "${leader.name}: ALL HAIL THE HAND!", 3f, urgent = true)
        }
    }

    private fun disband() {
        for (person in rally) {
            person.placard?.enabled = false
            person.figure.arm.turned(0f, 0f)
            person.busy = 3f
        }
        rally.clear()
    }

    /** The hand has put a finger on the one with the bat. */
    fun calmRager() {
        if (rage <= 4f || arrested) return
        rage = 4f
        arrested = true
        gazette.note(Gazette.Story.STOPPED_RAGE, rageName)
        say(rager, "$rageName: Sorry. Sorry! Putting it down.", 3f, urgent = true)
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
        impact(wx, wz)
        arrested = false
        gazette.note(Gazette.Story.CRASH)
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
            if (far > reach || how == OnCrash.CARRY_ON || person.loose || person in rally) continue
            person.busy = RAGE_SECONDS
            person.spoke = false
            person.lureLines = null
            person.wave = false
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

    fun update(dt: Float, particles: Particles) {
        clock += dt
        rallies(dt)
        chain(dt, particles)
        for (person in people) {
            if (person.loose || person in rally && person.busy <= 0f || carts.any { it.owner === person && it.washed > 0f }) Unit
            else if (person.dizzy > 0f) person.dizzy -= dt
            else if (person.busy > 0f) react(person, dt)
            else stroll(person, dt)
            person.dog?.at(person.figure.x + 0.025f, 0f, person.figure.z + 0.015f)
        }
        if (rage > 0f) rampage(dt)
        chatter(dt)
        gossiping(dt, particles)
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
            if (person.wave) {
                person.wave = false
                person.figure.arm.turned(0f, 0f)
            }
            val t = person.along / person.path.length
            val home = person.path
            person.figure.walk(home.x1 + (home.x2 - home.x1) * t, home.z1 + (home.z2 - home.z1) * t, 0.25f, dt, 0f)
            return
        }
        val speed = when (person.kind.onCrash) { OnCrash.FLEE -> 0.22f; OnCrash.POLICE -> 0.07f; else -> 0.12f }
        val bob = abs(sin(clock * 20f)) * 0.004f
        val there = person.figure.walk(person.goalX, person.goalZ, speed, dt, bob)
        if (there && person.wave) person.figure.arm.turned(0f, -2.7f + 0.4f * sin(clock * 6f))
        if (there && !person.spoke) {
            person.spoke = true
            val police = person.kind == Kind.OFFICER
            say(person.figure, "${person.name}: ${(person.lureLines ?: person.kind.crashLines).random(random)}", 3f, urgent = police)
            // A police officer on the spot ends the argument.
            if (police && rage > 4f) {
                rage = 4f
                arrested = true
                gazette.note(Gazette.Story.ARREST, rageName)
            }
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
            if (!arrested) gazette.note(Gazette.Story.RAGE_UNCAUGHT, rageName)
            rager.body.enabled = false
            other.body.enabled = false
        }
    }

    private fun chatter(dt: Float) {
        nextChat -= dt
        if (nextChat > 0f) return
        nextChat = 3f + random.nextFloat() * 2f
        // Only those close enough to be read.
        val person = people.filter { it.busy <= 0f && !it.loose && abs(it.figure.x) < 0.9f && it.figure.z > -0.30f }
            .randomOrNull(random) ?: return
        val line = lastDeed?.takeIf { random.nextBoolean() }?.let { "Did you hear? ${it.rumour.replaceFirstChar(Char::uppercase)}!" }
            ?: person.kind.lines.random(random)
        say(person.figure, "${person.name} (${person.kind.title}): $line", 3f, urgent = false)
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
        private const val FEAR_COLOUR = 0xFF3B30
        private const val AWE_COLOUR = 0xFFC933
        private const val RALLY = 6
        private const val SIZE = 0.68f
        private const val RAGE_SECONDS = 11f
    }
}
