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

    // 5 The town (layout units)
    const val FOUNTAIN_X = 0f
    const val FOUNTAIN_Z = 0.12f
    const val FOUNTAIN_RADIUS = 0.07f
    const val DOOR_Z = -0.15f
    const val OUTSIDE_Z = -0.13f
    const val SIDEWALK_Z = -0.08f
    const val AWNING_Z = -0.12f
    const val SHARED_AWNING_X = -0.36f
    const val CAFE_AWNING_X = 0f
    const val MUSIC_X = 0.30f
    const val MUSIC_Z = 0.12f
    const val DATE_Z = 0.24f
    const val STATUE_X = -0.24f
    const val GUARD_X = 0.12f
    const val WALK_SPEED = 0.08f
    const val RUN_SPEED = 0.20f

    // 5 Time
    const val START_HOUR = 10f
    const val DAY_SECONDS_PER_HOUR = 7.5f
    const val NIGHT_SPEEDUP = 4f
    const val MORNING_HOUR = 6f
    const val PAPER_HOUR = 8f
    const val NIGHT_HOUR = 22f
    const val SUN_MIN_X = -0.6f
    const val SUN_MAX_X = 0.6f

    // 6.1 Feelings and memories
    const val TRUST_MIN = -100f
    const val TRUST_MAX = 100f
    const val FEAR_MAX = 100f
    const val MORNING_FEAR_FACTOR = 0.85f
    const val MEMORY_LIMIT = 12

    // 6.3 Rain, cake, peeking
    const val RAIN_SECONDS = 20f
    const val CAKE_MIN_X = 0.11f
    const val ROOF_SECONDS = 8f
    const val PEEK_FEAR = 5f

    // 7.1 The signature story
    const val DUNK_FEAR = 55f
    const val DUNK_TRUST = -30f
    const val UNDERWATER_SECONDS = 1.5f
    const val FIST_SECONDS = 1f
    const val WITNESS_RADIUS = 0.35f
    const val WITNESS_FEAR = 20f
    const val WITNESS_TRUST = -8f
    const val SCARED_FEAR = 40f
    const val WARN_DELAY = 1f
    const val WARN_FEAR = 45f
    const val HIDE_BASE = 20f
    const val HIDE_BRAVERY = 1.5f
    const val PEEK_AT_SECONDS = 3f
    const val WALK_AT_SECONDS = 7f
    const val PEEKER_SPEED = 0.05f
    const val EAT_SECONDS = 3f
    const val EATER_FEAR = -35f
    const val EATER_TRUST = 25f
    const val SAFE_FEAR = -25f
    const val SAFE_TRUST = 10f
    const val VICTIM_DELAY = 4f
    const val SLICE_TRUST = 20f
    const val LOOK_UP_SECONDS = 2f
    const val LONE_CAKE_TRUST = 10f

    // 7.2 Other reactions
    const val GENTLE_TRUST_LINE = 20f
    const val GENTLE_TRUST = 2f
    const val GENTLE_FEAR = 5f
    const val START_AFFINITY = 30
    const val SHELTER_AFFINITY = 12
    const val DATE_AFFINITY = 50
    const val DATE_FROM = 18f
    const val DATE_TO = 20f
    const val WISH_TRUST = 20f
    const val OLA_WISH_TRUST = 30f
    const val OLA_HIGH_Y = 0.30f
    const val OLA_HIGH_SECONDS = 3f
    const val FLOWER_RAIN_SECONDS = 5f
    const val SUNSET_BEFORE = 18f
    const val SUNSET_TARGET = 20f
    const val BEX_MIN_X = 0.07f
    const val BEX_MAX_X = 0.15f
    const val WREN_RADIUS = 0.12f
    const val STATUE_TRUST = 25f
    const val GATHER_SECONDS = 5f

    // 7.4 Guide
    const val GUIDE_GUS_RADIUS = 0.15f
    const val BEX_HINT_SECONDS = 30f
    const val TOWN_HINT_SECONDS = 6f

    // 7.5 Fountain comedy
    const val GUARD_FROM = 8f
    const val GUARD_TO = 17f
    const val GUARD_RETIRE_TRUST = 40f
    const val MAX_BLOCKS = 2
    const val BOUNCE_X = 0.12f
    const val BOAT_SECONDS = 4f
    const val BOAT_TRUST = 5f
    const val DIVE_TRUST_LINE = 25f
    const val DIVE_FEAR_LINE = 30f
    const val DIVE_TRUST = 5f
    const val FLIP_TRAVEL = 0.05f
    const val MAX_FLIPS = 2
    const val GUS_SCORE = 4
    const val GUS_SCORE_FOR_TEN = 5
    const val CARD_STEP_SECONDS = 0.5f
    const val CARD_SECONDS = 3f

    /** Tunable: seconds between idle remarks. */
    const val IDLE_SECONDS = 8f
}
