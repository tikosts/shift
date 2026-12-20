package com.tigran.shift.domain

import com.tigran.shift.model.DailySpec
import java.time.LocalDate

/**
 * The Daily Challenge: one board per UTC date, the same for every player with this [Ruleset],
 * generated offline; its minimum is solved when the board is built (a Normal board solves in a blink). The caller supplies the UTC date (never the device's local date).
 */
object DailyChallenge {
    /** Normal-tier depth, as in the prototype. */
    const val SHUFFLE_DEPTH = 36

    /** The Daily is a Normal-tier puzzle: aim for the middle of Normal's D range. */
    const val TARGET_DISTANCE = 22

    /** Candidate boards per day; the one with D closest to [TARGET_DISTANCE] is used. */
    const val CANDIDATES = 16

    /** The first Daily ever (confirmed by the product owner). Before it the TV clock is implausible: Daily unavailable. */
    val EPOCH: LocalDate = LocalDate.of(2026, 1, 1)

    fun isAvailable(utcDate: LocalDate): Boolean = !utcDate.isBefore(EPOCH)

    /**
     * "Daily #N" restarts every year: N is the day of the UTC year (1 January = #1, 31 December = #365 or #366).
     * The board still differs every day, because the seed uses the full date.
     */
    fun number(utcDate: LocalDate): Int = utcDate.dayOfYear

    fun seedKey(utcDate: LocalDate, attempt: Int): String = "shift/${Ruleset.VERSION}/daily/$utcDate/$attempt"

    /** The last Daily built: the Home, Daily and game screens all ask for the same day, and solving it takes a moment. */
    @Volatile
    private var latest: DailySpec? = null

    /** The Daily for [utcDate], or null if the date is before [EPOCH] (implausible TV clock). */
    fun forDate(utcDate: LocalDate): DailySpec? {
        if (!isAvailable(utcDate)) return null
        latest?.takeIf { it.date == utcDate }?.let { return it }
        return build(utcDate).also { latest = it }
    }

    private fun build(utcDate: LocalDate): DailySpec {
        val seeds = (0 until CANDIDATES).map { ShiftRandom.hash(seedKey(utcDate, it)) }
        val best = checkNotNull(PuzzleGenerator.closestTo(TARGET_DISTANCE, SHUFFLE_DEPTH, seeds))
        return DailySpec(
            date = utcDate,
            number = number(utcDate),
            shuffleDepth = SHUFFLE_DEPTH,
            seed = best.seed,
            board = best.board,
            initialDistance = best.distance,
            optimalMoves = OptimalSolver.minimumMoves(best.board),
        )
    }
}
