package dev.pocketcity.theyremember

import androidx.compose.runtime.mutableStateListOf
import com.pico.spatial.core.ecs.Entity
import dev.pocketcity.core.Act
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.Rules
import dev.pocketcity.core.ScoreCard
import dev.pocketcity.core.World
import dev.pocketcity.core.WorldEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 7.5: the umbrella guard, the boat and the judges with their score cards. */
class Comedy(private val root: Entity, palette: Palette, private val sfx: Sfx) {
    /** What each score card panel shows; null while it is down. */
    val cards = mutableStateListOf<String?>(null, null, null)
    val panels = arrayOfNulls<Entity>(3)

    private val umbrella = root.group()
    private var swingLeft = 0f
    private var boatTime = -1f
    private var judges = emptyList<ScoreCard>()
    private var showTime = 0f
    private var shown = 0
    private var diver: ResidentId? = null

    init {
        umbrella.part(palette.rod(0.070f, 0.0025f), palette.lit(0x6B4A2E), y = 0.035f)
        umbrella.part(palette.cone(0.028f, 0.052f), palette.lit(0xE8423A), y = 0.080f)
        umbrella.part(palette.cone(0.019f, 0.034f), palette.lit(0xFFF6E6), y = 0.088f)
        umbrella.part(palette.cone(0.010f, 0.018f), palette.lit(0xE8423A), y = 0.096f)
        umbrella.part(palette.ball(0.0045f), palette.lit(0xFFD24A), y = 0.102f)
        umbrella.enabled = false
    }

    fun onEvent(event: WorldEvent, residents: Map<ResidentId, ResidentView>) {
        when (event) {
            is WorldEvent.Bonk -> {
                sfx.play(Sound.BOING)
                swingLeft = 0.7f
                residents.getValue(ResidentId.GUS).jumpLeft = 0.7f
            }
            WorldEvent.Boat -> {
                sfx.play(Sound.SPLASH)
                boatTime = 0f
            }
            is WorldEvent.Dive -> {
                judges = event.cards
                diver = event.who
                showTime = 0f
                shown = 0
            }
            else -> Unit
        }
    }

    private fun judging() = judges.isNotEmpty() && showTime < LAST

    /** Where this performance wants someone to stand, if it does. */
    fun mark(id: ResidentId): Mark? {
        if (boatTime >= 0f && id == ResidentId.GUS) {
            val a = boatTime / Rules.BOAT_SECONDS * 2f * PI.toFloat()
            return Mark(sin(a) * 0.032f, 0.050f + sin(boatTime * 6f) * 0.003f, Rules.FOUNTAIN_Z + cos(a) * 0.032f)
        }
        if (!judging()) return null
        val index = judges.indexOfFirst { it.judge == id }
        if (index < 0) return null
        val card = judges[index]
        val hop = if (showTime < HOP) sin(showTime / HOP * PI.toFloat() * 3f) * 0.03f else 0f
        // Gus gives 5 to a perfect dive, and will not look at it.
        val sulk = id == ResidentId.GUS && card.score == 5 && showTime > HOP
        return Mark(SPOTS[index], kotlin.math.abs(hop), 0.245f, sulk)
    }

    fun draw(world: World, dt: Float) {
        if (boatTime >= 0f) {
            boatTime += dt
            if (boatTime >= Rules.BOAT_SECONDS) boatTime = -1f
        }
        swingLeft = (swingLeft - dt).coerceAtLeast(0f)
        if (judges.isNotEmpty()) {
            showTime += dt
            while (shown < judges.size && showTime >= HOP + shown * 0.5f) {
                sfx.play(Sound.DING)
                shown++
            }
            if (showTime >= LAST) judges = emptyList()
        }
        for (i in 0..2) {
            val up = judging() && i < shown && i < judges.size
            cards[i] = if (up) judges[i].score.toString() else null
            panels[i]?.let {
                it.enabled = up
                if (up) it.at(SPOTS[i], 0.140f, 0.255f)
            }
        }
        if (diver != null && world[diver!!].act != Act.DIVED) diver = null

        val gus = world[ResidentId.GUS]
        val body = gus.body
        umbrella.enabled = true
        when {
            boatTime >= 0f -> { // upside down, with Gus in it
                val at = mark(ResidentId.GUS)!!
                umbrella.at(at.x, at.y + 0.095f, at.z).rolled(PI.toFloat())
            }
            world.gusOnGuard || swingLeft > 0f -> {
                val swing = sin(swingLeft / 0.7f * PI.toFloat()) * 2.2f
                val jump = sin((swingLeft / 0.7f).coerceIn(0f, 1f) * PI.toFloat()) * 0.07f
                umbrella.scaled(0.65f, 0.65f, 0.65f).at(body.x - 0.020f, body.y + jump + 0.012f, body.z + 0.008f).rolled(swing + 0.12f)
            }
            world.umbrellaDropped -> umbrella.at(0.15f, 0.050f, 0.175f).rolled(1.9f)
            world.gusRetired -> umbrella.at(0.085f, 0.004f, 0.165f).rolled(0.35f)
            else -> umbrella.enabled = false
        }
    }

    private companion object {
        const val HOP = 0.9f
        const val LAST = HOP + 1.0f + Rules.CARD_SECONDS
        val SPOTS = floatArrayOf(-0.13f, 0.0f, 0.13f)
    }
}
