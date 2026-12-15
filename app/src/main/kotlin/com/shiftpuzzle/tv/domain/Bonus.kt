package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Tier

/** One gold bonus level: it follows [after] and is played against the clock (the v1.2 spec §1). */
data class BonusSpec(
    /** 1..5, the bonus's number. */
    val number: Int,
    val after: Tier,
    val shuffleDepth: Int,
    val limitMillis: Long,
) {
    val limitSeconds: Int get() = (limitMillis / 1000).toInt()

    /** Seed key for the reproducible board; separate from the campaign keys so campaign boards never change. */
    val seedKey: String get() = "shift/${Ruleset.VERSION}/bonus/$number"

    /** The bonus board: reverse-shuffled from solved by [PuzzleGenerator], the same on every device. */
    val board: Board by lazy { PuzzleGenerator.generate(ShiftRandom.hash(seedKey), shuffleDepth) }
}

/** The five bonuses, one per tier. Depths and limits live here only, so balancing is a one-line change. */
object BonusConfig {
    val all: List<BonusSpec> = listOf(
        BonusSpec(1, Tier.Beginner, shuffleDepth = 14, limitMillis = 60_000),
        BonusSpec(2, Tier.Easy, shuffleDepth = 18, limitMillis = 60_000),
        BonusSpec(3, Tier.Normal, shuffleDepth = 22, limitMillis = 75_000),
        BonusSpec(4, Tier.Advanced, shuffleDepth = 26, limitMillis = 90_000),
        BonusSpec(5, Tier.Expert, shuffleDepth = 30, limitMillis = 90_000),
    )
    val COUNT: Int get() = all.size
    const val MAX_GOLD_STARS_PER_BONUS = 3
    val MAX_GOLD_STARS: Int get() = COUNT * MAX_GOLD_STARS_PER_BONUS

    fun of(number: Int): BonusSpec = all.getOrNull(number - 1) ?: throw IllegalArgumentException("No bonus $number")

    fun after(tier: Tier): BonusSpec = all.first { it.after == tier }
}

/**
 * Gold stars from active time T against the limit L, in integer milliseconds (the v1.2 spec §1.6):
 * 3 if T ≤ 50% L, 2 if T ≤ 75% L, 1 if T ≤ L. More than L is not a solve: null.
 */
object GoldRules {
    fun stars(timeMillis: Long, limitMillis: Long): Int? {
        require(timeMillis >= 0 && limitMillis > 0) { "Time and limit must be positive" }
        return when {
            2 * timeMillis <= limitMillis -> 3
            4 * timeMillis <= 3 * limitMillis -> 2
            timeMillis <= limitMillis -> 1
            else -> null
        }
    }

    /** Time at or under which [stars] are still earned, in whole milliseconds (floor). */
    fun maxMillisFor(stars: Int, limitMillis: Long): Long = when (stars) {
        3 -> limitMillis / 2
        2 -> limitMillis * 3 / 4
        1 -> limitMillis
        else -> throw IllegalArgumentException("Gold stars are 1..3")
    }
}

/** Countdown arithmetic over active play time. Pure; the clock itself is [PlayClock]. */
object Countdown {
    fun remainingMillis(limitMillis: Long, elapsedMillis: Long): Long = (limitMillis - elapsedMillis).coerceAtLeast(0L)

    /** Whole seconds shown, rounded up so "0:01" stays until the countdown reaches 0. */
    fun displaySeconds(remainingMillis: Long): Int = ((remainingMillis.coerceAtLeast(0L) + 999) / 1000).toInt()

    /** The last ten seconds turn urgent. */
    const val URGENT_MILLIS = 10_000L
    fun isUrgent(remainingMillis: Long): Boolean = remainingMillis in 1..URGENT_MILLIS
}

/** How many numbered tiles already sit in their solved cell (the "X of 15 tiles home" line). */
fun Board.tilesHome(): Int = Cell.all.count { cell ->
    val value = this[cell]
    value != Board.EMPTY && value == cell.index + 1
}
