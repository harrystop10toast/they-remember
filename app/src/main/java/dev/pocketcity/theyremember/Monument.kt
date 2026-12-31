package dev.pocketcity.theyremember

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.Material
import dev.pocketcity.theyremember.Gazette.Story
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The townspeople's statue of the hand. Each night it becomes what the hand has been to them. */
class Monument(
    context: Context, root: Entity, private val palette: Palette, private val particles: Particles,
    private val sfx: Sfx, private val citizens: Citizens,
) {
    private enum class Mood(val plaque: String, val unveiled: String, val lines: List<String>) {
        HERO("THE HAND, our hero", "Look! We made you out of gold!",
            listOf("Flowers for the kind Hand!", "Hello up there!", "You saved us. Twice, maybe.")),
        MENACE("THE HAND. Never forget.", "We made it ugly on purpose.",
            listOf("BOO! BOO the Hand!", "Have a tomato!", "HANDS OFF OUR CITY!")),
        BOTH("THE HAND (we can't agree)", "It's... a compromise.",
            listOf("Hero!", "Menace!", "It saved my cat AND threw my car.")),
        ABSENT("THE HAND (was it ever real?)", "Has anyone actually seen it?",
            listOf("Grandma says there was a Hand.", "I think it was weather.", "It's gone a bit green.")),
    }

    /** What the statue can be holding: whatever the hand has used most. */
    private enum class Item { PERSON, CAR, DUCK, DONUT, COW, METEOR, SAUCER }

    private val prefs = context.getSharedPreferences("monument", Context.MODE_PRIVATE)
    private val random = Random(5)

    /** The words over the statue. */
    val plaque = mutableStateOf("A statue is planned")
    var panel: Entity? = null

    private var nights = prefs.getInt("nights", 0)
    private var good = prefs.getInt("good", 0)
    private var bad = prefs.getInt("bad", 0)
    private var todayGood = prefs.getInt("todayGood", 0)
    private var todayBad = prefs.getInt("todayBad", 0)
    private var moss = prefs.getInt("moss", 0)
    private val used = IntArray(Item.entries.size) { prefs.getInt("used$it", 0) }

    private val base = root.group(X, 0f, Z)
    private val statue = base.group(0f, PLINTH, 0f)
    private val figures: Map<Mood, Entity>
    private val items: List<Entity>
    private val mosses: List<Entity>
    private val scaffold = base.group(0f, PLINTH, 0f)
    private val flowers = List(14) { flower() }
    private val splats = List(8) { base.group().also { s -> s.part(palette.ball(0.007f), palette.lit(0xC4211A)).scaled(1.4f, 0.7f, 0.6f) } }
    private val tomato = base.group().also { it.part(palette.ball(0.008f), palette.lit(0xE0392F)) }

    private var knocks = 0
    private var toppled = false
    private var fall = 0f
    private var wobble = 0f
    private var clock = 0f
    private var gather = 6f
    private var next = 1.5f
    private var laid = 0
    private var splatted = 0
    private var throwing = -1f
    private var fromX = 0f
    private var fromZ = 0f

    init {
        val stone = palette.lit(0xB9B4AA)
        base.part(palette.box(0.11f, 0.014f, 0.11f), palette.lit(0x8C857A), y = 0.007f)
        base.part(palette.box(0.082f, PLINTH - 0.014f, 0.082f), stone, y = 0.014f + (PLINTH - 0.014f) / 2)
        base.part(palette.box(0.052f, 0.018f, 0.002f), palette.lit(0xB08D3C), 0f, 0.028f, 0.042f)
        base.handle("monument:0", 0.12f, 0.24f, 0.12f, 0.12f)

        val gold = palette.lit(0xE2B33C)
        val dark = palette.lit(0x45303F)
        val grey = palette.lit(0x9C9A94)
        figures = mapOf(
            Mood.HERO to figure(gold, gold) { f ->
                for (i in 0 until 10) { // a halo
                    val a = i * 0.628f
                    f.part(palette.ball(0.005f), palette.glow(0xFFE27A), cos(a) * 0.026f, 0.156f, sin(a) * 0.026f)
                }
            },
            Mood.MENACE to figure(dark, dark) { f ->
                for (x in listOf(-1f, 1f)) {
                    f.part(palette.cone(0.030f, 0.008f), palette.lit(0xC4211A), x * 0.018f, 0.146f, 0f).rolled(-x * 0.5f)
                    f.part(palette.ball(0.0045f), palette.glow(0xFF4033), x * 0.008f, 0.118f, 0.019f)
                }
            },
            Mood.BOTH to figure(gold, dark) { f ->
                f.part(palette.cone(0.030f, 0.008f), palette.lit(0xC4211A), 0.018f, 0.146f, 0f).rolled(-0.5f)
                for (i in 3..7) {
                    val a = i * 0.628f
                    f.part(palette.ball(0.005f), palette.glow(0xFFE27A), cos(a) * 0.026f, 0.152f, sin(a) * 0.026f)
                }
            },
            Mood.ABSENT to figure(grey, grey) {},
        )

        items = Item.entries.map { item(it) }
        mosses = listOf(
            Triple(-0.030f, 0.010f, 0.042f), Triple(0.018f, 0.062f, 0.018f), Triple(-0.012f, 0.108f, 0.018f),
        ).map { (x, y, z) ->
            statue.group().also { m ->
                val green = palette.lit(0x5E7C45)
                m.part(palette.ball(0.012f), green, x, y, z).scaled(1.3f, 0.7f, 0.7f)
                m.part(palette.ball(0.008f), green, x + 0.016f, y - 0.012f, z)
                m.part(palette.ball(0.007f), green, -x, y + 0.020f, z - 0.004f)
            }
        }
        // Before the first night there is only the builders' frame.
        val wood = palette.lit(0xB4773F)
        for (x in listOf(-0.030f, 0.030f)) for (z in listOf(-0.030f, 0.030f)) {
            scaffold.part(palette.box(0.004f, 0.100f, 0.004f), wood, x, 0.050f, z)
        }
        for (y in listOf(0.045f, 0.095f)) scaffold.part(palette.box(0.068f, 0.004f, 0.068f), wood, 0f, y, 0f)
        show()
    }

    /** A plain person of stone, [left] and [right] halves, with both arms raised to hold something. */
    private fun figure(left: Material, right: Material, extra: (Entity) -> Unit): Entity {
        val f = statue.group()
        for ((side, stone) in listOf(-1f to left, 1f to right)) {
            f.part(palette.box(0.018f, 0.050f, 0.022f), stone, side * 0.011f, 0.025f, 0f)
            f.part(palette.box(0.024f, 0.052f, 0.030f), stone, side * 0.012f, 0.076f, 0f)
            f.part(palette.box(0.018f, 0.032f, 0.030f), stone, side * 0.009f, 0.119f, 0f)
            f.part(palette.box(0.011f, 0.056f, 0.012f), stone, side * 0.034f, 0.120f, 0.004f).rolled(-side * 0.45f)
        }
        extra(f)
        return f
    }

    private fun item(which: Item): Entity {
        val on = statue.group(0f, 0.180f, 0.004f)
        val dark = palette.lit(0x222428)
        when (which) {
            Item.PERSON -> {
                on.part(palette.box(0.034f, 0.014f, 0.012f), palette.lit(0xE07A3F))
                on.part(palette.ball(0.009f), palette.lit(0xD9A882), 0.024f, 0.002f, 0f)
                for (z in listOf(-0.004f, 0.004f)) on.part(palette.box(0.022f, 0.005f, 0.005f), dark, -0.027f, -0.002f, z)
            }
            Item.CAR -> {
                on.part(palette.box(0.066f, 0.018f, 0.030f), palette.lit(0xC4211A))
                on.part(palette.box(0.032f, 0.014f, 0.026f), palette.glass(0x55697A), 0f, 0.015f, 0f)
                for (x in listOf(-0.022f, 0.022f)) on.part(palette.ball(0.008f), dark, x, -0.008f, 0.014f)
            }
            Item.DUCK -> {
                val yellow = palette.lit(0xF2C200)
                on.part(palette.ball(0.022f), yellow)
                on.part(palette.ball(0.013f), yellow, 0.018f, 0.022f, 0f)
                on.part(palette.box(0.012f, 0.005f, 0.008f), palette.lit(0xE8702A), 0.033f, 0.020f, 0f)
            }
            Item.DONUT -> for (i in 0 until 10) {
                val a = i * 0.628f
                on.part(palette.ball(0.009f), palette.lit(if (i < 6) 0xF28BB0 else 0xD9A55F), cos(a) * 0.022f, sin(a) * 0.022f, 0f)
            }
            Item.COW -> {
                val white = palette.lit(0xF2F2EE)
                on.part(palette.box(0.044f, 0.024f, 0.022f), white)
                on.part(palette.box(0.016f, 0.016f, 0.018f), white, 0.028f, 0.010f, 0f)
                on.part(palette.box(0.014f, 0.012f, 0.002f), dark, -0.006f, 0.004f, 0.012f)
                for (x in listOf(-0.015f, 0.015f)) on.part(palette.box(0.006f, 0.014f, 0.006f), dark, x, -0.018f, 0.006f)
            }
            Item.METEOR -> {
                on.part(palette.ball(0.022f), palette.lit(0x5A4A40))
                on.part(palette.ball(0.012f), palette.glow(0xFF7A30), 0.014f, 0.014f, 0.006f)
            }
            Item.SAUCER -> {
                on.part(palette.rod(0.008f, 0.034f), palette.lit(0xB9BEC2))
                on.part(palette.ball(0.014f), palette.glow(0x9FE8C0), 0f, 0.008f, 0f)
            }
        }
        return on
    }

    private fun flower(): Entity {
        val f = base.group()
        f.part(palette.box(0.002f, 0.012f, 0.002f), palette.lit(0x47603A), y = 0.006f)
        f.part(palette.ball(0.0055f), palette.lit(listOf(0xFF4F8B, 0xFFD400, 0xB060F0, 0xF2F2EE).random(random)), y = 0.014f)
        return f
    }

    private fun mood() = when {
        good + bad == 0 -> Mood.ABSENT
        bad >= good * 2 -> Mood.MENACE
        good >= bad * 2 -> Mood.HERO
        else -> Mood.BOTH
    }

    /** Hears of everything the post office hears of. */
    fun on(story: Story) {
        when (story) {
            Story.GENTLE -> todayGood += 1
            Story.STOPPED_RAGE -> todayGood += 2
            Story.RESCUE -> todayGood += 3
            Story.FIRE_OUT, Story.BUS_STOPPED -> todayGood += 4
            Story.CAR_THROWN -> { todayBad += 1; used[Item.CAR.ordinal]++ }
            Story.THROWN -> { todayBad += 2; used[Item.PERSON.ordinal]++ }
            Story.DUCK -> { todayBad += 1; used[Item.DUCK.ordinal]++ }
            Story.DONUT -> { todayBad += 1; used[Item.DONUT.ordinal]++ }
            Story.COWS -> { todayBad += 1; used[Item.COW.ordinal]++ }
            Story.ALIENS -> { todayBad += 3; used[Item.SAUCER.ordinal]++ }
            Story.METEOR -> { todayBad += 4; used[Item.METEOR.ordinal]++ }
            Story.TYPHOON, Story.QUAKE, Story.TOPPLED -> todayBad += 4
            Story.FIRE_LOST -> todayBad += 2
            else -> return
        }
        save()
    }

    /** A new morning: the townspeople have been at work. */
    fun night(scared: Int, amazed: Int) {
        // What the city is saying by morning weighs as much as what was done.
        todayBad += (scared + 2) / 3
        todayGood += (amazed + 2) / 3
        // A day with nothing done lets the moss in.
        moss = if (todayGood + todayBad == 0) minOf(3, moss + 1) else maxOf(0, moss - 2)
        good += todayGood
        bad += todayBad
        todayGood = 0
        todayBad = 0
        nights++
        save()
        clear()
        show()
        gather = 4f
        val mood = mood()
        citizens.gazette.note(Story.MONUMENT, mood.name)
        citizens.sayAt(X, Z, "A townsperson: ${mood.unveiled}")
        sfx.play(Sound.SPARKLE, 0.8f, X)
        particles.burst(0xFFE27A, X, 0.16f, Z, 30, 0.1f, 0.2f)
        Log.i(TAG, "monument night=$nights $mood good=$good bad=$bad moss=$moss")
    }

    fun tap() {
        if (nights == 0) {
            citizens.sayAt(X, Z, "Builder: Come back tomorrow. It's a surprise.")
            return
        }
        if (toppled) return
        knocks++
        wobble = 0.8f
        sfx.play(Sound.SLAM, 0.4f, X)
        if (knocks < 3) {
            citizens.sayAt(X, Z, if (knocks == 1) "Hey! That's our statue!" else "STOP IT. It's wobbling!")
            return
        }
        toppled = true
        fall = 0f
        splats.forEach { it.enabled = false }
        particles.burst(0xCFC6B4, X, 0.03f, Z + 0.08f, 24, 0.1f, 0.14f)
        citizens.sayAt(X, Z, "You knocked it DOWN. We will remember that.")
        citizens.gazette.note(Story.TOPPLED)
    }

    private fun clear() {
        knocks = 0
        toppled = false
        fall = 0f
        laid = 0
        splatted = 0
        throwing = -1f
        flowers.forEach { it.enabled = false }
        splats.forEach { it.enabled = false }
        tomato.enabled = false
    }

    private fun show() {
        val mood = mood()
        scaffold.enabled = nights == 0
        figures.forEach { (of, figure) -> figure.enabled = nights > 0 && of == mood }
        val grown = 1f + 0.12f * (nights - 1).coerceIn(0, 2)
        statue.scaled(grown, grown, grown)
        // From the third day it holds the thing you use most.
        val most = used.indices.maxBy { used[it] }
        items.forEachIndexed { i, item -> item.enabled = nights >= 2 && used[most] > 0 && i == most }
        mosses.forEachIndexed { i, m -> m.enabled = nights > 0 && i < moss }
        statue.rolled(0f)
        plaque.value = if (nights == 0) "A statue of THE HAND: opening tomorrow" else mood.plaque
        if (nights == 0) clear()
    }

    fun update(dt: Float) {
        clock += dt
        panel?.at(X, 0.29f, Z)
        if (toppled) {
            fall = minOf(1f, fall + dt * 2f)
            statue.rolled(-1.5708f * fall * fall)
        } else if (wobble > 0f) {
            wobble -= dt
            statue.rolled(if (wobble > 0f) sin(wobble * 24f) * wobble * 0.18f else 0f)
        }
        if (nights == 0 || toppled) {
            tomato.enabled = false
            return
        }
        val mood = mood()
        gather -= dt
        if (gather <= 0f) {
            gather = 28f
            citizens.lure(X, Z, 9f, mood.lines, wave = mood == Mood.HERO)
        }
        next -= dt
        if (next <= 0f) {
            next = 2.2f
            if (mood == Mood.HERO || mood == Mood.BOTH) lay()
            if ((mood == Mood.MENACE || mood == Mood.BOTH) && throwing < 0f) pelt()
        }
        if (throwing >= 0f) {
            throwing += dt * 1.6f
            val t = minOf(1f, throwing)
            val y = 0.05f + (0.12f - 0.05f) * t + sin(t * 3.1416f) * 0.09f
            tomato.at(fromX * (1f - t), y, fromZ * (1f - t) + 0.02f)
            if (throwing >= 1f) {
                throwing = -1f
                tomato.enabled = false
                val splat = splats[splatted++ % splats.size]
                splat.at(random.nextFloat() * 0.034f - 0.017f, PLINTH + 0.02f + random.nextFloat() * 0.10f, 0.024f)
                splat.enabled = true
                particles.burst(0xE0392F, X, 0.12f, Z + 0.02f, 8, 0.05f, 0.08f)
            }
        }
    }

    private fun lay() {
        if (laid >= flowers.size) return
        val f = flowers[laid]
        // Along the front and sides of the step.
        f.at(-0.066f + (laid % 7) * 0.022f, 0f, 0.064f + (laid / 7) * 0.016f)
        f.enabled = true
        laid++
    }

    private fun pelt() {
        throwing = 0f
        fromX = random.nextFloat() * 0.24f - 0.12f
        fromZ = 0.13f
        tomato.enabled = true
    }

    /** A new town knows nothing of you. */
    fun reset() {
        nights = 0
        good = 0
        bad = 0
        todayGood = 0
        todayBad = 0
        moss = 0
        used.fill(0)
        save()
        show()
    }

    private fun save() {
        val edit = prefs.edit()
            .putInt("nights", nights).putInt("good", good).putInt("bad", bad)
            .putInt("todayGood", todayGood).putInt("todayBad", todayBad).putInt("moss", moss)
        used.forEachIndexed { i, n -> edit.putInt("used$i", n) }
        edit.apply()
    }

    private companion object {
        const val X = 0.45f
        const val Z = 0.18f
        const val PLINTH = 0.042f
    }
}
