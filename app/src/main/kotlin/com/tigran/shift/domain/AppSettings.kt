package com.tigran.shift.domain

import com.tigran.shift.model.MotionMode

/**
 * The player's preferences (the product spec §6 Settings). Sound effects and music are on by default; animations default to the
 * TV's own "remove animations" setting on first launch (see [defaults]).
 */
data class AppSettings(
    val soundEffects: Boolean = true,
    val music: Boolean = true,
    val animations: Boolean = true,
    val reducedMotion: Boolean = false,
    /** False until the player has been through Welcome and How to play once. Kept by Reset progress. */
    val welcomeSeen: Boolean = false,
) {
    /** Animations off wins; otherwise reduced motion picks the calmer set. */
    val motionMode: MotionMode
        get() = when {
            !animations -> MotionMode.Off
            reducedMotion -> MotionMode.Reduced
            else -> MotionMode.Full
        }

    companion object {
        /** First-launch settings: animations start off if the TV has system animations removed. */
        fun defaults(systemAnimationsRemoved: Boolean) = AppSettings(animations = !systemAnimationsRemoved)
    }
}

/** Play time as the Progress screen shows it: `3h 07m`, or `12m` under an hour. */
fun formatPlayTime(millis: Long): String {
    val totalMinutes = (millis.coerceAtLeast(0L) + 30_000L) / 60_000L
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours == 0L) "${minutes}m" else "${hours}h ${minutes.toString().padStart(2, '0')}m"
}
