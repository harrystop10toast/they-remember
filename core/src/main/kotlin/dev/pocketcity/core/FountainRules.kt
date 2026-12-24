package dev.pocketcity.core

import kotlin.math.abs
import kotlin.math.roundToInt

enum class Outcome { BOAT, DIVE, BONK, FOUNTAIN }

/** 7.5: what happens to someone released over the fountain. The first matching rule wins. */
object FountainRules {
    fun isOver(x: Float) = abs(x - Rules.FOUNTAIN_X) < Rules.FOUNTAIN_RADIUS

    fun decide(who: ResidentId, trust: Float, fear: Float, gusOnGuard: Boolean, blocksToday: Int): Outcome = when {
        who == ResidentId.GUS && gusOnGuard -> Outcome.BOAT
        trust >= Rules.DIVE_TRUST_LINE && fear < Rules.DIVE_FEAR_LINE -> Outcome.DIVE
        gusOnGuard && blocksToday < Rules.MAX_BLOCKS -> Outcome.BONK
        else -> Outcome.FOUNTAIN
    }

    fun score(releaseY: Float, flips: Int): Int {
        val height = 5f * (releaseY - Rules.HOLD_MIN_Y) / (Rules.HOLD_MAX_Y - Rules.HOLD_MIN_Y)
        return (3f + height + flips.coerceAtMost(Rules.MAX_FLIPS)).roundToInt().coerceIn(3, 10)
    }

    /** Three judges; [available] says who is awake, not hiding and free to hop over. */
    fun judges(diver: ResidentId, score: Int, available: (ResidentId) -> Boolean): List<ScoreCard> {
        val usual = listOf(ResidentId.BEX, ResidentId.OLA, ResidentId.GUS)
        val spares = ArrayDeque(
            listOf(ResidentId.MINA, ResidentId.THEO, ResidentId.WREN).filter { it != diver && available(it) })
        return usual.mapNotNull { judge ->
            if (judge != diver && available(judge)) {
                ScoreCard(judge, when (judge) {
                    ResidentId.BEX -> (score + 1).coerceAtMost(10)
                    ResidentId.GUS -> if (score == 10) Rules.GUS_SCORE_FOR_TEN else Rules.GUS_SCORE
                    else -> score
                })
            } else spares.removeFirstOrNull()?.let { ScoreCard(it, score) }
        }
    }
}

/** Counts sideways direction changes while someone is held. */
class FlipCounter(private var mark: Float) {
    private var direction = 0
    var flips = 0
        private set

    fun move(x: Float) {
        if (direction == 0) {
            if (kotlin.math.abs(x - mark) >= Rules.FLIP_TRAVEL) {
                direction = if (x > mark) 1 else -1
                mark = x
            }
        } else if ((x - mark) * direction > 0f) {
            mark = x // still going the same way
        } else if (kotlin.math.abs(x - mark) >= Rules.FLIP_TRAVEL) {
            flips++
            direction = -direction
            mark = x
        }
    }
}
