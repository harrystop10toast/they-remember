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

/** At most two speech bubbles at once, 3.5 s each. WARN and CAKE come first. */
class Bubbles(context: Context) {
    private class Bubble(val who: ResidentId, val rank: Int, var left: Float)

    /** What each resident's panel shows. */
    val text = mutableStateMapOf<ResidentId, String>()
    val panels = HashMap<ResidentId, Entity>()
    private val up = mutableListOf<Bubble>()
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

    fun onEvent(event: WorldEvent) {
        when (event) {
            is WorldEvent.Say -> dialogue.pick(event.who, event.trigger)?.let {
                show(event.who, it, rank(event.trigger))
            }
            is WorldEvent.Screamed -> show(event.who, "AAAH! THE HAND!", 3)
            else -> Unit
        }
    }

    private fun rank(trigger: Trigger) = when (trigger) {
        Trigger.WARN, Trigger.CAKE -> 2
        Trigger.FOUNTAIN, Trigger.MORNING_AFTER, Trigger.PICKED_UP -> 1
        else -> 0
    }

    private fun show(who: ResidentId, line: String, rank: Int) {
        // A line that has only just appeared is not pushed aside by a lesser one, so it can be read.
        val own = up.firstOrNull { it.who == who }
        if (own != null) {
            if (own.rank > rank && own.left > SECONDS - READ_SECONDS) return
            up.remove(own)
            text.remove(who)
        }
        if (up.size >= 2) {
            val weakest = up.minBy { it.rank * 100f + it.left }
            if (weakest.rank > rank || weakest.rank == rank && weakest.left > SECONDS - 0.5f) return
            up.remove(weakest)
            text.remove(weakest.who)
        }
        up.add(Bubble(who, rank, SECONDS))
        text[who] = line
        Log.i(TAG, "bubble $who: $line")
    }

    fun update(world: World, dt: Float) {
        val each = up.iterator()
        while (each.hasNext()) {
            val bubble = each.next()
            bubble.left -= dt
            if (bubble.left <= 0f) {
                text.remove(bubble.who)
                each.remove()
            }
        }
        panels.forEach { (who, panel) -> panel.enabled = who in text }
        val placed = mutableListOf<Pair<Float, Float>>()
        for (bubble in up) {
            val panel = panels[bubble.who] ?: continue
            val resident = world[bubble.who]
            val body = resident.body
            // Kept in from the sides so that a long line is not cut off by the volume.
            val x = body.x.coerceIn(-0.40f, 0.40f)
            var y = if (resident.inside) 0.13f else body.y + 0.10f
            while (placed.any { abs(it.first - x) < 0.36f && abs(it.second - y) < 0.045f }) y += 0.05f
            placed.add(x to y)
            panel.at(x, y, if (resident.inside) -0.14f else body.z + 0.02f)
        }
    }

    private companion object {
        const val SECONDS = 3.5f
        const val READ_SECONDS = 2f
    }
}
