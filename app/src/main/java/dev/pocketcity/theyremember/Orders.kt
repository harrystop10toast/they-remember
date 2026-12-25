package dev.pocketcity.theyremember

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import dev.pocketcity.theyremember.Gazette.Story
import kotlin.random.Random

/** Three requests a day from the post office. Each one done earns a stamp. */
class Orders(context: Context, private val sfx: Sfx) {
    private class Kind(val story: Story, val goal: Int, val text: String)

    data class Order(val story: Story, val goal: Int, val text: String, val done: Int) {
        val finished get() = done >= goal
    }

    private val prefs = context.getSharedPreferences("orders", Context.MODE_PRIVATE)
    private val random = Random(System.nanoTime())
    val list = mutableStateListOf<Order>()
    val stamps = mutableStateOf(prefs.getInt(KEY, 0))
    private var day = 0

    /** Whether today's emergency order is the fire rather than the bus. */
    val wantsFire get() = list.firstOrNull()?.story == Story.FIRE_OUT

    // One emergency, one easy job and one bit of mischief.
    private val emergencies = listOf(
        Kind(Story.FIRE_OUT, 1, "Put out a fire"),
        Kind(Story.BUS_STOPPED, 1, "Stop the runaway bus gently"))
    private val easy = listOf(
        Kind(Story.GENTLE, 3, "Set 3 people down gently"),
        Kind(Story.GOSSIP, 2, "Eavesdrop at 2 windows"),
        Kind(Story.FLOOD, 1, "Burst a hydrant"),
        Kind(Story.STOPPED_RAGE, 1, "Click a road rager before police do"))
    private val mischief = listOf(
        Kind(Story.ROOF, 1, "Land someone on a roof"),
        Kind(Story.CAR_THROWN, 2, "Send 2 cars flying"),
        Kind(Story.CHAIN, 1, "Set off a chain reaction of 5"),
        Kind(Story.TYPHOON, 1, "Circle the cloud: summon a typhoon"),
        Kind(Story.RESCUE, 1, "Pull someone out of a typhoon"),
        Kind(Story.PROTEST, 1, "Start a protest"))

    init {
        newDay()
    }

    fun newDay() {
        // The fire comes first after opening, so that the first day asks for it.
        val emergency = emergencies[day++ % emergencies.size]
        list.clear()
        for (kind in listOf(emergency, easy.random(random), mischief.random(random))) {
            list.add(Order(kind.story, kind.goal, kind.text, 0))
        }
        Log.i(TAG, "orders ${list.joinToString { it.text }}")
    }

    fun on(story: Story) {
        for (i in list.indices) {
            val order = list[i]
            if (order.story != story || order.finished) continue
            list[i] = order.copy(done = order.done + 1)
            if (!list[i].finished) continue
            // All three in a day is worth two more.
            val bonus = if (list.all { it.finished }) 2 else 0
            add(1 + bonus)
            sfx.play(if (bonus > 0) Sound.SPARKLE else Sound.DING)
            Log.i(TAG, "order done: ${order.text} stamps=${stamps.value}")
        }
    }

    fun reset() {
        stamps.value = 0
        prefs.edit().putInt(KEY, 0).apply()
        day = 0
        newDay()
    }

    private fun add(n: Int) {
        stamps.value += n
        prefs.edit().putInt(KEY, stamps.value).apply()
    }

    private companion object {
        const val KEY = "stamps"
    }
}
