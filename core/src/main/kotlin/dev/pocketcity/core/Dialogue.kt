package dev.pocketcity.core

import kotlin.random.Random

/** Picks a line, never the same one twice in a row for a resident. */
class Dialogue(private val lines: Map<ResidentId, Map<Trigger, List<String>>>, private val random: Random) {
    private val last = mutableMapOf<ResidentId, String>()

    fun pick(who: ResidentId, trigger: Trigger): String? {
        val choices = lines[who]?.get(trigger).orEmpty()
        if (choices.isEmpty()) return null
        val fresh = choices.filter { it != last[who] }.ifEmpty { choices }
        return fresh[random.nextInt(fresh.size)].also { last[who] = it }
    }

    companion object {
        /** Tapping shows the wish hint until the wish is granted, then talks about the latest memory. */
        fun tapTrigger(resident: Resident): Trigger {
            if (!resident.wishGranted) return Trigger.WISH_HINT
            return when (resident.memories.lastOrNull()?.kind) {
                MemoryKind.FOUNTAIN -> Trigger.MORNING_AFTER
                MemoryKind.CAKE -> Trigger.CAKE
                MemoryKind.WISH -> Trigger.WISH_GRANTED
                MemoryKind.DIVE -> Trigger.DIVE
                MemoryKind.PUT_DOWN -> Trigger.PUT_DOWN
                MemoryKind.RAIN -> Trigger.RAIN
                MemoryKind.PEEK, null -> Trigger.IDLE
            }
        }
    }
}
