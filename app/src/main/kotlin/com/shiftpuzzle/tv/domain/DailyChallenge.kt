package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.DailySpec
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The Daily Challenge: one board per UTC date, the same for every player with this [Ruleset],
 * generated offline. The caller supplies the UTC date (never the device's local date).
 */
object DailyChallenge {
    /** Normal-tier depth, as in the prototype. */
    const val SHUFFLE_DEPTH = 36

    /**
     * "Daily #1". Also the earliest plausible TV clock: before it the Daily is unavailable.
     * Placeholder from the prototype until the release date is confirmed.
     */
    val EPOCH: LocalDate = LocalDate.of(2026, 8, 1)

    fun isAvailable(utcDate: LocalDate): Boolean = !utcDate.isBefore(EPOCH)

    /** Day number since [EPOCH], 1-based. */
    fun number(utcDate: LocalDate): Int = ChronoUnit.DAYS.between(EPOCH, utcDate).toInt() + 1

    fun seedKey(utcDate: LocalDate): String = "shift/${Ruleset.VERSION}/daily/$utcDate"

    /** The Daily for [utcDate], or null if the date is before [EPOCH] (implausible TV clock). */
    fun forDate(utcDate: LocalDate): DailySpec? {
        if (!isAvailable(utcDate)) return null
        val seed = ShiftRandom.hash(seedKey(utcDate))
        val board = PuzzleGenerator.generate(seed, SHUFFLE_DEPTH)
        return DailySpec(
            date = utcDate,
            number = number(utcDate),
            shuffleDepth = SHUFFLE_DEPTH,
            seed = seed,
            board = board,
            initialDistance = PuzzleEngine.manhattan(board),
        )
    }
}
