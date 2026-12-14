package com.shiftpuzzle.tv.domain

/**
 * Active play time (the product spec §14.3 and §9). Immutable; every call takes "now" from a monotonic
 * source (`System.nanoTime`), never wall-clock time, so sleep and clock changes can't distort a session.
 *
 * Starts on the first slide, pauses and resumes with overlays and backgrounding, stops for good when the
 * puzzle is solved. Pausing or resuming before the first slide does nothing: the clock only starts by [start].
 */
data class PlayClock(
    val accumulatedNanos: Long = 0L,
    val runningSinceNanos: Long? = null,
    val started: Boolean = false,
    val stopped: Boolean = false,
) {
    val isRunning: Boolean get() = runningSinceNanos != null

    /** The first slide: starts the clock. Later calls, and calls after [stop], change nothing. */
    fun start(nowNanos: Long): PlayClock =
        if (started || stopped) this else copy(started = true, runningSinceNanos = nowNanos)

    fun pause(nowNanos: Long): PlayClock {
        val since = runningSinceNanos ?: return this
        return copy(accumulatedNanos = accumulatedNanos + (nowNanos - since).coerceAtLeast(0L), runningSinceNanos = null)
    }

    /** Continues a started, unfinished clock that is paused. */
    fun resume(nowNanos: Long): PlayClock =
        if (!started || stopped || isRunning) this else copy(runningSinceNanos = nowNanos)

    /** The puzzle is solved: freezes the time. */
    fun stop(nowNanos: Long): PlayClock = pause(nowNanos).copy(stopped = true)

    fun elapsedMillis(nowNanos: Long): Long {
        val since = runningSinceNanos
        val total = accumulatedNanos + if (since != null) (nowNanos - since).coerceAtLeast(0L) else 0L
        return total / NANOS_PER_MILLI
    }

    companion object {
        private const val NANOS_PER_MILLI = 1_000_000L

        /** A paused clock holding [elapsedMillis] of play time, e.g. after restoring a saved game. */
        fun restored(elapsedMillis: Long, started: Boolean): PlayClock =
            PlayClock(accumulatedNanos = elapsedMillis * NANOS_PER_MILLI, started = started)
    }
}

/** "m:ss", or "h:mm:ss" from one hour on. */
fun formatElapsed(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L)) / 1000
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3600
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(totalSeconds / 60, seconds)
    }
}
