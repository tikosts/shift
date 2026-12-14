package com.shiftpuzzle.tv.model

/**
 * The player's animation preference (the design spec §2 Motion).
 * On first launch it defaults from the TV's "remove animations" accessibility setting.
 */
enum class MotionMode {
    /** All motion: slides, lifts, wobbles, hops, pops. */
    Full,

    /** Shorter slides; no lifts, wobbles, hops or breathing. Rings and fades stay. */
    Reduced,

    /** Everything is instant; state changes are shown by colour, shape and text only. */
    Off,
}
