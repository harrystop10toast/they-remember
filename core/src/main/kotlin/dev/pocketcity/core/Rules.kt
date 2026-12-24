package dev.pocketcity.core

/** Every game number lives here. Values marked tunable may be adjusted (log it in docs/DECISIONS.md). */
object Rules {
    // 6.2 Reading the hand
    const val TAP_SLOP_DP = 12f
    const val LOST_RELEASE_MS = 3000L

    // 6.3 Pick up
    const val LIFT_Y = 0.18f
    const val HOLD_Z = 0.12f
    const val HOLD_MIN_X = -0.55f
    const val HOLD_MAX_X = 0.55f
    const val HOLD_MIN_Y = 0.10f
    const val HOLD_MAX_Y = 0.40f
    const val GLIDE_SECONDS = 0.3f
    const val FALL_SECONDS = 0.35f

    /** Tunable: how far the resident moves for each metre the pointer moves. */
    const val GRAB_GAIN = 0.9f
}
