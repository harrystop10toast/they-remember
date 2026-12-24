package dev.pocketcity.core

import org.junit.Test
import java.io.File

/** Prints the signature story from real simulation events (M2 gate). Run: ./gradlew :core:test */
class FountainStoryLog {
    private val town = Town()
    private val out = StringBuilder()
    private var printed = 0

    private fun name(id: ResidentId) = id.displayName

    private fun stamp(t: Float): String {
        val h = Clock.hour(t)
        return "day %d %02d:%02d".format(Clock.day(t), h.toInt(), ((h % 1f) * 60).toInt())
    }

    private fun text(event: WorldEvent): String? = when (event) {
        is WorldEvent.Splash -> "SPLASH. ${name(event.who)} is in the fountain."
        is WorldEvent.Laughed -> "${name(event.who)} just laughs."
        is WorldEvent.Say -> if (event.trigger == Trigger.WITNESS) "${name(event.who)} saw it happen." else null
        is WorldEvent.PaperDelivered -> "The Daily Crumb lands. Lead story: ${event.paper.lead.kind}" +
            (event.paper.lead.who?.let { " (${name(it)})" } ?: "") + "."
        is WorldEvent.Screamed -> "${name(event.who)} points at the sky and SCREAMS."
        WorldEvent.Warned -> "Everybody runs indoors. Doors slam. Lights go off."
        is WorldEvent.Peeked -> "A door opens a crack. ${name(event.who)} peeks out."
        is WorldEvent.CakeLanded -> "A cake lands."
        is WorldEvent.CakeEaten -> "${name(event.who)} eats a slice and shouts that it is safe."
        is WorldEvent.CameOut -> "${name(event.who)} comes out."
        is WorldEvent.Slice -> "Last of all, ${name(event.who)} takes a slice and looks up at you."
        WorldEvent.GusOnGuard -> "Gus stands by the fountain with an umbrella, glaring upward."
        is WorldEvent.Bonk -> "BOING. Gus bats ${name(event.saved)} to safety."
        is WorldEvent.Dive -> "${name(event.who)} dives! Cards: " +
            event.cards.joinToString { "${name(it.judge)} ${it.score}" } + "."
        else -> null
    }

    private fun flush() {
        while (printed < town.events.size) {
            val (t, event) = town.events[printed++]
            text(event)?.let { out.appendLine("${stamp(t)}  $it") }
        }
    }

    private fun you(what: String) {
        flush()
        out.appendLine("${stamp(town.world.t)}  YOU $what")
    }

    private fun feelings(title: String) {
        flush()
        out.appendLine("          [$title] " + town.world.residents.values.joinToString("  ") {
            "${name(it.id)} fear %.0f trust %.0f".format(it.fear, it.trust)
        })
    }

    @Test fun printTheStory() {
        you("pick up Gus and drop him in the fountain.")
        town.drop(ResidentId.GUS, 0f)
        town.run(5f)
        feelings("after the splash")
        town.until(2, 8.2f)
        feelings("next morning")
        you("touch Ola.")
        town.act(GodAction.Tap(ResidentId.OLA))
        town.run(5f)
        you("leave a cake.")
        town.cakeAndApology()
        feelings("after the cake")
        town.until(3, 9.5f)
        flush()
        town.feelings(ResidentId.MINA, town.resident(ResidentId.MINA).trust, 0f)
        town.outside(ResidentId.MINA, 0.4f)
        you("try Mina over the fountain.")
        town.drop(ResidentId.MINA, 0f)
        town.run(2f)
        town.outside(ResidentId.BEX, 0.3f)
        you("lift Bex high and let go over the fountain.")
        town.drop(ResidentId.BEX, 0f, y = 0.35f)
        town.run(3f)
        feelings("day 3")
        File("build/fountain-story.txt").writeText(out.toString())
        println(out)
    }
}
