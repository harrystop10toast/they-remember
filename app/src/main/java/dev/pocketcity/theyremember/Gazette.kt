package dev.pocketcity.theyremember

import android.util.Log

/** The post office's notebook: everything absurd that happened in the city today, and yesterday. */
class Gazette {
    /** The bigger the [rank], the higher up the page. */
    enum class Story(val rank: Int) {
        TYPHOON(9), ARREST(8), RAGE_UNCAUGHT(7), BUILDINGS(6), PROTEST(5), WORSHIP(5), RESCUE(4),
        ROOF(3), THROWN(3), FLOOD(2), CAR_THROWN(2), CRASH(1), REPAIRED(1),
        FIRE_LOST(8), BUS_CRASH(8), FIRE_OUT(7), BUS_STOPPED(7), STOPPED_RAGE(6),
        ALIENS(9), METEOR(9), QUAKE(8), CHAIN(7), DONUT(6), DUCK(6), COWS(6),
        TOPPLED(9), MONUMENT(5),
        // Counted for the day's orders, but not news.
        GENTLE(0), GOSSIP(0),
    }

    private class Note {
        var count = 0
        var names = mutableListOf<String>()
    }

    class Edition(val lead: String, val others: List<String>, val quote: String)

    private var today = LinkedHashMap<Story, Note>()
    private var yesterday = LinkedHashMap<Story, Note>()

    /** Told of everything, news or not: the orders board listens here. */
    var onNote: (Story) -> Unit = {}

    fun note(story: Story, name: String? = null) {
        onNote(story)
        if (story.rank == 0) return
        val note = today.getOrPut(story) { Note() }
        note.count++
        if (name != null && name !in note.names) note.names.add(name)
        Log.i(TAG, "gazette $story ${name.orEmpty()}")
    }

    fun newDay() {
        yesterday = today
        today = LinkedHashMap()
    }

    fun clear() {
        today.clear()
        yesterday.clear()
    }

    fun today() = edition(today)
    fun yesterday() = if (yesterday.isEmpty()) null else edition(yesterday)

    private fun edition(notes: Map<Story, Note>): Edition {
        val order = notes.entries.sortedByDescending { it.key.rank }
        if (order.isEmpty()) return Edition(
            "NOTHING HAPPENS. CITY SUSPICIOUS", listOf("Residents report an unsettling amount of peace."),
            "\"I don't trust it.\" Norm, nervous")
        return Edition(headline(order[0].key, order[0].value), order.drop(1).take(3).map { headline(it.key, it.value) }, quote(order[0].key))
    }

    private fun headline(story: Story, note: Note): String {
        val who = note.names.take(2).joinToString(" and ").ifEmpty { "Someone" }
        val n = note.count
        val times = if (n == 1) "once" else "$n times"
        return when (story) {
            Story.TYPHOON -> "TYPHOON SUMMONED $times. THE HAND DENIES NOTHING".uppercase()
            Story.ARREST -> "POLICE NAB ${who.uppercase()} MID-SWING WITH BASEBALL BAT"
            Story.RAGE_UNCAUGHT -> "${who.uppercase()} SWINGS BAT AT CAR, STROLLS OFF UNCAUGHT"
            Story.BUILDINGS -> "$n building${if (n == 1) "" else "s"} lose their tops"
            Story.PROTEST -> "Marchers demand: HANDS OFF OUR CITY"
            Story.WORSHIP -> "Crowd declares the Hand \"basically lovely\""
            Story.RESCUE -> "Hand plucks $who from the wind"
            Story.ROOF -> "$who found stuck on a roof, blames the sky"
            Story.THROWN -> "$who took an unscheduled flight"
            Story.FLOOD -> "Hydrant bursts. Hot dogs seen sailing downtown"
            Story.CAR_THROWN -> "Parked badly: $n car${if (n == 1)  "" else "s"} arrive by air"
            Story.CRASH -> "Reckless driving: $n crash${if (n == 1) "" else "es"}"
            Story.FIRE_LOST -> "FIRE GUTS BUILDING WHILE HAND DITHERS"
            Story.BUS_CRASH -> "RUNAWAY BUS ENDS IN SPECTACULAR HEAP"
            Story.FIRE_OUT -> "HAND PUTS OUT BLAZE, ASKS FOR NOTHING"
            Story.BUS_STOPPED -> "GIANT FINGERS STOP RUNAWAY BUS"
            Story.STOPPED_RAGE -> "Road rage cut short by enormous finger"
            Story.ALIENS -> "SAUCER OVER CITY. RESIDENTS DECLINE TRIP"
            Story.METEOR -> "METEOR FLATTENS BLOCK, HAND LOOKS SHIFTY"
            Story.QUAKE -> "EARTHQUAKE REARRANGES EVERY ROOF"
            Story.CHAIN -> "ONE THING LED TO ANOTHER: ${who.uppercase()} IN A ROW"
            Story.DONUT -> "GIANT DONUT LANDS; DIETS CANCELLED"
            Story.DUCK -> "ENORMOUS DUCK BOUNCES THROUGH TOWN"
            Story.COWS -> "COWS FALL. COWS FINE. CITY CONFUSED"
            Story.TOPPLED -> "HAND TOPPLES ITS OWN STATUE"
            Story.MONUMENT -> when (note.names.lastOrNull()) {
                "HERO" -> "CITY UNVEILS GOLDEN HAND, BRINGS FLOWERS"
                "MENACE" -> "CITY UNVEILS HIDEOUS HAND, BRINGS TOMATOES"
                "BOTH" -> "NEW STATUE SPLITS CITY DOWN THE MIDDLE"
                else -> "STATUE OF HAND UNVEILED. WHOSE HAND, ASK YOUNG"
            }
            Story.GENTLE, Story.GOSSIP -> ""
            Story.REPAIRED -> "Builders restore $n roof${if (n == 1) "" else "s"}, send invoice"
        }
    }

    private fun quote(story: Story) = when (story) {
        Story.TYPHOON, Story.BUILDINGS -> "\"My office is now a balcony.\" Grant, in a hurry"
        Story.ARREST, Story.RAGE_UNCAUGHT, Story.CRASH -> "\"Best thing I've seen all week.\" Pip, kid"
        Story.PROTEST -> "\"I made the sign myself.\" Edith, retired"
        Story.WORSHIP, Story.RESCUE -> "\"Such a gentle thumb.\" Amara, nurse"
        Story.THROWN, Story.ROOF, Story.CAR_THROWN -> "\"Great view. Zero stars.\" Hank, tourist"
        Story.FLOOD -> "\"Still warm-ish!\" Sal, hot dogs"
        Story.FIRE_LOST -> "\"My sofa was in there.\" Mei, in a hurry"
        Story.FIRE_OUT -> "\"Smells like wet toast. Lovely.\" Norm, nervous"
        Story.BUS_CRASH -> "\"Still on time, technically.\" The driver"
        Story.BUS_STOPPED -> "\"Best brakes I ever had.\" The driver"
        Story.STOPPED_RAGE -> "\"I was nearly done.\" The other driver"
        Story.ALIENS -> "\"They didn't even want me.\" Walt, retired"
        Story.METEOR, Story.QUAKE -> "\"That was my good roof.\" Oscar, in a hurry"
        Story.CHAIN -> "\"I only came out for milk.\" Inez, dog walker"
        Story.DONUT -> "\"I regret nothing.\" Kit, jogger"
        Story.DUCK -> "\"It squeaked at me.\" Tilly, nervous"
        Story.COWS -> "\"Moo.\" A cow"
        Story.TOPPLED -> "\"I carved that nose myself.\" Edith, retired"
        Story.MONUMENT -> "\"I did the left foot.\" Pip, kid"
        Story.GENTLE, Story.GOSSIP -> ""
        Story.REPAIRED -> "\"We charge double for god damage.\" A builder"
    }
}
