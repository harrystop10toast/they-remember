package dev.pocketcity.theyremember

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.util.Log
import dev.pocketcity.core.Clock
import dev.pocketcity.core.GodAction
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.Rules
import dev.pocketcity.core.Simulation

/**
 * Built only with -PdevTools=true.
 * adb shell am broadcast -a dev.pocketcity.theyremember.DEV --es cmd state
 */
fun startDevTools(context: Context, sim: Simulation, step: (List<GodAction>, Boolean) -> Unit): () -> Unit {
    val main = Handler(Looper.getMainLooper())
    fun run(tenths: Int) = repeat(tenths) { step(emptyList(), true) }
    fun until(t: Float) {
        while (sim.world.t < t) step(emptyList(), true)
    }

    /** Waits for them to be out of doors, lifts them, carries them over and lets go. */
    fun drop(id: ResidentId, x: Float, y: Float, shake: Boolean = false, quiet: Boolean = false) {
        val world = sim.world
        var tries = 0
        while (tries++ < 1500 && (world[id].inside || world[id].body.falling)) step(emptyList(), true)
        val from = world[id].body.x
        fun carry(to: Float) =
            step(listOf(GodAction.Carry((to - from) / Rules.GRAB_GAIN, (y - Rules.LIFT_Y) / Rules.GRAB_GAIN)), quiet)
        step(listOf(GodAction.Grab(id)), quiet)
        carry(from)
        val moves = if (shake) listOf(0.2f, -0.1f, 0.2f, x) else listOf(x)
        moves.forEachIndexed { i, to -> main.postDelayed({ carry(to) }, 250L * (i + 1)) }
        main.postDelayed({ step(listOf(GodAction.Release()), quiet) }, 250L * moves.size + 900)
        if (quiet) {
            main.removeCallbacksAndMessages(null)
            moves.forEach(::carry)
            run(5)
            step(listOf(GodAction.Release()), true)
            run(60)
        }
    }

    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val world = sim.world
            when (val cmd = intent.getStringExtra("cmd")) {
                "gus_fountain" -> {
                    val dx = -world[ResidentId.GUS].body.x / Rules.GRAB_GAIN
                    step(listOf(GodAction.Grab(ResidentId.GUS), GodAction.Carry(dx, 0f)), false)
                    main.postDelayed({ step(listOf(GodAction.Release()), false) }, 800)
                }
                "next_morning" -> {
                    val target = Clock.at(world.day + 1, Rules.PAPER_HOUR) + 0.05f
                    while (world.t < target) step(emptyList(), true)
                }
                "see_hand" -> step(listOf(GodAction.Tap(ResidentId.OLA)), false)
                "drop_cake" -> step(listOf(GodAction.DropCake(-0.3f)), false)
                "state" -> world.residents.values.forEach {
                    Log.i(TAG, "state ${it.id} trust=%.1f fear=%.1f act=${it.act} inside=${it.inside}"
                        .format(it.trust, it.fear))
                }
                // Set-ups for the fountain comedy. They fast-forward to the moment before the drop.
                "gus_guard" -> {
                    drop(ResidentId.GUS, 0f, Rules.LIFT_Y, quiet = true)
                    until(Clock.at(world.day + 1, Rules.PAPER_HOUR) + 0.2f)
                    step(listOf(GodAction.Tap(ResidentId.OLA)), true)
                    run(20)
                    step(listOf(GodAction.DropCake(-0.3f)), true)
                    run(600)
                    until(Clock.at(world.day + 1, Rules.GUARD_FROM) + 0.5f)
                }
                "bonk" -> drop(ResidentId.MINA, 0.02f, Rules.LIFT_Y)
                "boat" -> drop(ResidentId.GUS, 0f, Rules.LIFT_Y)
                "dive_10" -> drop(ResidentId.BEX, 0f, 0.40f, shake = true)
                // Every wish granted on a date evening, to look at what that shows.
                "festival" -> {
                    val town = sim.snapshot()
                    val granted = town.residents.map { it.copy(wishGranted = true, trust = 45f, fear = 0f) }
                    sim.restore(town.copy(
                        t = Clock.at(Clock.day(town.t) + 1, 18.3f), residents = granted, affinity = 60, statue = true, dateToday = false))
                }
                else -> Log.w(TAG, "unknown dev command $cmd")
            }
            Log.i(TAG, "dev ${intent.getStringExtra("cmd")} done, t=${world.t}")
        }
    }
    context.registerReceiver(
        receiver, IntentFilter("dev.pocketcity.theyremember.DEV"), Context.RECEIVER_EXPORTED)
    return { context.unregisterReceiver(receiver) }
}
