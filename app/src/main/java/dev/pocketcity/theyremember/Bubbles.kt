package dev.pocketcity.theyremember

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import com.pico.spatial.core.ecs.Entity
import dev.pocketcity.core.Dialogue
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.Trigger
import dev.pocketcity.core.World
import dev.pocketcity.core.WorldEvent
import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

/**
 * At most two speech bubbles at once. Lines queue so that only one joke starts at a time,
 * big moments get a beat of stillness first, and slammed doors get a moment of silence.
 */
class Bubbles(context: Context) {
    private class Line(val who: ResidentId, val text: String, val rank: Int, val readyAt: Float, val expires: Float)
    private class Bubble(val who: ResidentId, val rank: Int, var left: Float)

    /** What each resident's panel shows. */
    val text = mutableStateMapOf<ResidentId, String>()
    val panels = HashMap<ResidentId, Entity>()
    private val queue = mutableListOf<Line>()
    private val up = mutableListOf<Bubble>()
    private var time = 0f
    private var nextAt = 0f
    private val dialogue = Dialogue(load(context), Random(System.nanoTime()))

    private fun load(context: Context): Map<ResidentId, Map<Trigger, List<String>>> {
        val json = JSONObject(context.assets.open("lines.json").bufferedReader().use { it.readText() })
        return ResidentId.entries.associateWith { id ->
            val mine = json.getJSONObject(id.name.lowercase())
            Trigger.entries.filter { mine.has(it.name) }.associateWith { trigger ->
                val lines = mine.getJSONArray(trigger.name)
                List(lines.length()) { lines.getString(it) }
            }
        }
    }

    fun clear() {
        queue.clear()
        up.clear()
        text.clear()
    }

    /** Nothing new for a moment: the doors have just slammed. */
    fun hush() {
        nextAt = maxOf(nextAt, time + 0.6f)
    }

    fun onEvent(event: WorldEvent) {
        when (event) {
            is WorldEvent.Say -> say(event.who, event.trigger)
            is WorldEvent.Slice -> say(event.who, Trigger.CAKE)
            is WorldEvent.Screamed -> add(event.who, "AAAH! THE HAND!", 3, 0.4f)
            is WorldEvent.Bonk -> add(ResidentId.GUS, "BOING!", 3, 0f)
            WorldEvent.GusMissed -> add(ResidentId.GUS, "Oh, for... missed.", 3, 0.3f)
            is WorldEvent.Dive -> if (event.cards.any { it.judge == ResidentId.GUS && it.score == 5 }) {
                add(ResidentId.GUS, "It was... fine.", 3, 2.6f)
            }
            else -> Unit
        }
    }

    private fun say(who: ResidentId, trigger: Trigger) {
        val rank = when (trigger) {
            Trigger.WARN, Trigger.CAKE, Trigger.DIVE, Trigger.WISH_GRANTED -> 2
            Trigger.FOUNTAIN, Trigger.MORNING_AFTER, Trigger.PICKED_UP, Trigger.BLOCKED -> 1
            else -> 0
        }
        val wait = when (trigger) {
            Trigger.FOUNTAIN, Trigger.DIVE -> 0.4f
            Trigger.WITNESS -> 1.0f
            Trigger.SCORE -> 2.4f
            else -> 0f
        }
        dialogue.pick(who, trigger)?.let { add(who, it, rank, wait) }
    }

    private fun add(who: ResidentId, line: String, rank: Int, wait: Float) {
        // Each resident waits to say only their most important line.
        if (queue.any { it.who == who && it.rank > rank }) return
        queue.removeAll { it.who == who }
        queue.add(Line(who, line, rank, time + wait, time + wait + if (rank >= 1) 5f else 1.5f))
    }

    private fun showNext() {
        queue.removeAll { it.expires < time }
        if (time < nextAt) return
        val line = queue.filter { it.readyAt <= time }.maxByOrNull { it.rank } ?: return
        val own = up.firstOrNull { it.who == line.who }
        val victim = own ?: if (up.size >= 2) up.minBy { it.rank * 100f + it.left } else null
        // A line that has only just appeared stays long enough to be read.
        if (victim != null && (victim.rank > line.rank || victim.left > SECONDS - 1.6f)) return
        if (victim != null) {
            up.remove(victim)
            text.remove(victim.who)
        }
        queue.remove(line)
        up.add(Bubble(line.who, line.rank, SECONDS))
        text[line.who] = line.text
        nextAt = time + 0.9f
        Log.i(TAG, "bubble ${line.who}: ${line.text}")
    }

    /** [floor] keeps the bubbles above anything else being shown, such as score cards. */
    fun update(world: World, dt: Float, floor: Float) {
        time += dt
        val each = up.iterator()
        while (each.hasNext()) {
            val bubble = each.next()
            bubble.left -= dt
            if (bubble.left <= 0f) {
                text.remove(bubble.who)
                each.remove()
            }
        }
        showNext()
        panels.forEach { (who, panel) -> panel.enabled = who in text }
        val placed = mutableListOf<Pair<Float, Float>>()
        for (bubble in up) {
            val panel = panels[bubble.who] ?: continue
            val resident = world[bubble.who]
            val body = resident.body
            // Kept in from the sides so that a long line is not cut off by the volume.
            val x = body.x.coerceIn(-0.34f, 0.34f)
            var y = maxOf(floor, if (resident.inside) 0.16f else body.y + 0.155f)
            while (placed.any { abs(it.first - x) < 0.46f && abs(it.second - y) < 0.085f }) y += 0.09f
            placed.add(x to y)
            panel.at(x, y, if (resident.inside) -0.13f else body.z + 0.03f)
        }
    }

    private companion object {
        const val SECONDS = 3.5f
    }
}
