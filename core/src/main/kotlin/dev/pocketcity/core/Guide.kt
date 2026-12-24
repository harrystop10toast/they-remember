package dev.pocketcity.core

enum class GuideStep { TAP, DROP_GUS, SUN, MORNING, CAKE, BEX, TOWN, DONE }

/** 7.4: one step at a time, moving on when it is done. */
class Guide {
    var step = GuideStep.TAP
        private set
    private var timer = 0f

    /** Gus waits by the fountain until he has been asked for. */
    val wantsGus get() = step <= GuideStep.DROP_GUS

    internal fun restore(saved: GuideStep) {
        go(saved)
    }

    internal fun skip() {
        step = GuideStep.DONE
    }

    private fun go(next: GuideStep) {
        step = next
        timer = 0f
    }

    internal fun tapped() {
        if (step == GuideStep.TAP) go(GuideStep.DROP_GUS)
    }

    internal fun gusDunked() {
        if (step <= GuideStep.DROP_GUS) go(GuideStep.SUN)
    }

    internal fun nightFell() {
        if (step == GuideStep.SUN) go(GuideStep.MORNING)
    }

    internal fun handSeen(t: Float) {
        if (step == GuideStep.MORNING && Clock.day(t) >= 2 && t >= Clock.at(Clock.day(t), Rules.PAPER_HOUR)) {
            go(GuideStep.CAKE)
        }
    }

    internal fun cakeLanded() {
        if (step == GuideStep.CAKE) go(GuideStep.BEX)
    }

    internal fun dived() {
        if (step == GuideStep.BEX) go(GuideStep.TOWN)
    }

    internal fun update(dt: Float) {
        timer += dt
        if (step == GuideStep.BEX && timer >= Rules.BEX_HINT_SECONDS) go(GuideStep.TOWN)
        else if (step == GuideStep.TOWN && timer >= Rules.TOWN_HINT_SECONDS) go(GuideStep.DONE)
    }
}
