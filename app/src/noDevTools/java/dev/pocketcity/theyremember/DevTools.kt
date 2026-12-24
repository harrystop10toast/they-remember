package dev.pocketcity.theyremember

import android.content.Context
import dev.pocketcity.core.GodAction
import dev.pocketcity.core.Simulation

/** Normal builds have no developer commands at all. */
@Suppress("UNUSED_PARAMETER")
fun startDevTools(context: Context, sim: Simulation, step: (List<GodAction>, Boolean) -> Unit): () -> Unit = {}
