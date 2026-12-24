package dev.pocketcity.core

import kotlin.math.floor

/**
 * Time is counted in game hours since 06:00 on day 1, so a "day" runs morning to morning
 * and the night belongs to the day before it.
 */
object Clock {
    fun day(t: Float) = floor(t / 24f).toInt() + 1

    fun hour(t: Float) = (Rules.MORNING_HOUR + t.mod(24f)).mod(24f)

    fun at(day: Int, hour: Float) = (day - 1) * 24f + (hour - Rules.MORNING_HOUR).mod(24f)

    fun isNight(t: Float) = t.mod(24f) >= Rules.NIGHT_HOUR - Rules.MORNING_HOUR

    fun secondsPerHour(t: Float) =
        if (isNight(t)) Rules.DAY_SECONDS_PER_HOUR / Rules.NIGHT_SPEEDUP else Rules.DAY_SECONDS_PER_HOUR
}
