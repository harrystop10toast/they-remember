package dev.pocketcity.core

import kotlin.random.Random

/** In headline priority order. */
enum class NewsKind {
    STATUE, FOUNTAIN, APOLOGY, DATE, BOAT, PERFECT_DIVE, DIVE, BLOCKED, WISH, RAIN, CAKE, QUIET
}

data class LogEntry(val t: Float, val kind: NewsKind, val who: ResidentId?)

/** Which headline to print; the words themselves live in news.json. */
data class Story(val kind: NewsKind, val who: ResidentId?, val headline: Int)

data class Paper(val day: Int, val lead: Story, val second: Story?, val footer: Int)

/** 7.6 The Daily Crumb. */
object News {
    const val HEADLINES_PER_KIND = 3
    const val FOOTERS = 12

    /** Stories run from 06:00 yesterday to 06:00 today. */
    fun compose(day: Int, log: List<LogEntry>, random: Random): Paper {
        val from = Clock.at(day - 1, Rules.MORNING_HOUR)
        val to = Clock.at(day, Rules.MORNING_HOUR)
        val events = log.filter { it.t >= from && it.t < to }.sortedWith(compareBy({ it.kind }, { it.t }))
        fun story(entry: LogEntry) = Story(entry.kind, entry.who, random.nextInt(HEADLINES_PER_KIND))
        val lead = events.firstOrNull()
        val second = events.firstOrNull { it.kind != lead?.kind }
        return Paper(
            day,
            lead?.let(::story) ?: story(LogEntry(from, NewsKind.QUIET, null)),
            second?.let(::story),
            random.nextInt(FOOTERS),
        )
    }
}
