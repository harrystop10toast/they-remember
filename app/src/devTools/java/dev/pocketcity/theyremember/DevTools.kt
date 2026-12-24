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
                else -> Log.w(TAG, "unknown dev command $cmd")
            }
            Log.i(TAG, "dev ${intent.getStringExtra("cmd")} done, t=${world.t}")
        }
    }
    context.registerReceiver(
        receiver, IntentFilter("dev.pocketcity.theyremember.DEV"), Context.RECEIVER_EXPORTED)
    return { context.unregisterReceiver(receiver) }
}
