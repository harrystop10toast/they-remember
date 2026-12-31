package dev.pocketcity.core

import kotlin.math.hypot

/** What someone is saying about the Hand. */
enum class Word { FEAR, AWE }

/**
 * Who saw what, and who they have told. People are numbered, and where they stand is passed in,
 * so that this knows nothing about how they are drawn.
 */
class Rumours(private val people: Int) {
    class Spot(val x: Float, val z: Float)

    /** [from] has just told [to]; or, if [argued], they disagree and neither has changed their mind. */
    class Telling(val from: Int, val to: Int, val argued: Boolean)

    private val words = arrayOfNulls<Word>(people)
    private val wait = FloatArray(people)
    private val tellsLeft = IntArray(people)

    fun word(who: Int): Word? = words[who]

    fun count(word: Word) = words.count { it == word }

    /** Everyone within [reach] saw it with their own eyes, whatever they had heard before. */
    fun see(x: Float, z: Float, word: Word, reach: Float, spots: List<Spot>) {
        for (i in 0 until people) if (hypot(spots[i].x - x, spots[i].z - z) <= reach) learn(i, word)
    }

    /** The Hand has picked this one up: whatever they were about to say is forgotten. */
    fun forget(who: Int) {
        words[who] = null
    }

    fun clear() = words.fill(null)

    /** Each gossip tells the nearest person who has not heard, a few times at most. */
    fun step(dt: Float, spots: List<Spot>): List<Telling> {
        val told = mutableListOf<Telling>()
        // Only those who already knew may speak, or it crosses the city in a single step.
        val gossips = (0 until people).filter { words[it] != null }
        for (i in gossips) {
            val word = words[i] ?: continue
            wait[i] -= dt
            if (wait[i] > 0f || tellsLeft[i] <= 0) continue
            var near = -1
            var best = EARSHOT
            for (j in 0 until people) {
                if (j == i || words[j] == word) continue
                val far = hypot(spots[j].x - spots[i].x, spots[j].z - spots[i].z)
                // Those who have heard nothing are told before anyone is argued with.
                val score = if (words[j] == null) far else far + EARSHOT / 2
                if (far <= EARSHOT && score < best) {
                    near = j
                    best = score
                }
            }
            if (near < 0) continue
            wait[i] = PAUSE
            tellsLeft[i]--
            val argued = words[near] != null
            if (!argued) learn(near, word)
            told.add(Telling(i, near, argued))
        }
        return told
    }

    private fun learn(who: Int, word: Word) {
        words[who] = word
        wait[who] = PAUSE
        tellsLeft[who] = TELLS
    }

    companion object {
        const val EARSHOT = 0.30f
        const val PAUSE = 3f
        const val TELLS = 3
    }
}
