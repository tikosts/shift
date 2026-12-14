package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Tier
import java.time.LocalDate

/**
 * What the player has achieved on one level. The three values are independent records: best stars is the
 * highest rating ever earned, best moves and best time are the lowest ever, and they may come from
 * different attempts (the product spec §5).
 */
data class LevelRecord(val bestStars: Int, val bestMoves: Int, val bestTimeMillis: Long) {
    init {
        require(bestStars in 1..3) { "Stars must be 1..3, was $bestStars" }
        require(bestMoves > 0) { "A solved level took at least one move" }
        require(bestTimeMillis >= 0) { "Time can't be negative" }
    }
}

/** Running totals for the Progress screen: every official solve, campaign or Daily. */
data class Totals(
    val moves: Long = 0,
    val timeMillis: Long = 0,
    val solves: Int = 0,
    val dailySolves: Int = 0,
)

/** The official result of one Daily: its first completion (the product spec §4). Replays never change it. */
data class DailyRecord(val stars: Int, val moves: Int, val timeMillis: Long) {
    init {
        require(stars in 1..3) { "Stars must be 1..3, was $stars" }
        require(moves > 0) { "A solved Daily took at least one move" }
        require(timeMillis >= 0) { "Time can't be negative" }
    }
}

/** Campaign progress: records per solved level and running totals. Immutable. */
data class PlayerProgress(
    val levels: Map<Int, LevelRecord> = emptyMap(),
    val totals: Totals = Totals(),
    /** Official Daily results by UTC date. */
    val dailies: Map<LocalDate, DailyRecord> = emptyMap(),
) {
    fun daily(date: LocalDate): DailyRecord? = dailies[date]

    /** Dailies solved in the month of [date]. */
    fun dailiesSolvedInMonth(date: LocalDate): Int =
        dailies.keys.count { it.year == date.year && it.month == date.month }

    val solvedCount: Int get() = levels.size
    val totalStars: Int get() = levels.values.sumOf { it.bestStars }

    fun record(level: Int): LevelRecord? = levels[level]

    fun solvedIn(tier: Tier): Int = tier.levels.count { it in levels }
    fun starsIn(tier: Tier): Int = tier.levels.sumOf { levels[it]?.bestStars ?: 0 }
    val threeStarCount: Int get() = levels.values.count { it.bestStars == 3 }

    /** Linear unlock: level 1 is open; level N + 1 opens when level N is solved with any rating. */
    fun isUnlocked(level: Int): Boolean =
        level in 1..LevelCatalog.LEVEL_COUNT && (level == 1 || levels.containsKey(level - 1))

    /** The lowest level not solved yet, or null when the whole campaign is solved. */
    fun nextUnsolved(): Int? = (1..LevelCatalog.LEVEL_COUNT).firstOrNull { it !in levels }

    val campaignComplete: Boolean get() = solvedCount == LevelCatalog.LEVEL_COUNT
}

/** What the Results screen shows after a puzzle is solved. */
sealed interface SolveResult

/** What the Results screen shows after a level is solved. [previous] is null on a first clear. */
data class LevelResult(
    val level: Int,
    val tier: Tier,
    val moves: Int,
    val timeMillis: Long,
    val initialDistance: Int,
    val stars: Int,
    val threeStarLimit: Int,
    val twoStarLimit: Int,
    val previous: LevelRecord?,
    /** The records after this result: the best of before and now, per value. */
    val current: LevelRecord,
    /** True when this clear finished the whole campaign for the first time. */
    val campaignCompleted: Boolean,
) : SolveResult {
    val firstClear: Boolean get() = previous == null
    val improvedStars: Boolean get() = previous != null && stars > previous.bestStars
    val newBestMoves: Boolean get() = previous != null && moves < previous.bestMoves
    val newBestTime: Boolean get() = previous != null && timeMillis < previous.bestTimeMillis
    val anyNewRecord: Boolean get() = improvedStars || newBestMoves || newBestTime
    val isFinalLevel: Boolean get() = level == LevelCatalog.LEVEL_COUNT
}

/** Applies a completed level to the progress. Pure: returns the new progress and the result to show. */
fun PlayerProgress.complete(
    level: Int,
    moves: Int,
    timeMillis: Long,
    initialDistance: Int,
    rules: StarRules = StarRules.Default,
): Pair<PlayerProgress, LevelResult> {
    require(level in 1..LevelCatalog.LEVEL_COUNT) { "Unknown level $level" }
    val stars = rules.stars(moves, initialDistance)
    val previous = levels[level]
    val current = LevelRecord(
        bestStars = maxOf(stars, previous?.bestStars ?: 0),
        bestMoves = minOf(moves, previous?.bestMoves ?: Int.MAX_VALUE),
        bestTimeMillis = minOf(timeMillis, previous?.bestTimeMillis ?: Long.MAX_VALUE),
    )
    val next = copy(
        levels = levels + (level to current),
        totals = totals.copy(
            moves = totals.moves + moves,
            timeMillis = totals.timeMillis + timeMillis,
            solves = totals.solves + 1,
        ),
    )
    val result = LevelResult(
        level = level,
        tier = Tier.of(level),
        moves = moves,
        timeMillis = timeMillis,
        initialDistance = initialDistance,
        stars = stars,
        threeStarLimit = rules.maxMovesForThreeStars(initialDistance),
        twoStarLimit = rules.maxMovesForTwoStars(initialDistance),
        previous = previous,
        current = current,
        campaignCompleted = previous == null && next.campaignComplete,
    )
    return next to result
}

/**
 * What the Results screen shows after a Daily. The first solve of a date is the official result; later
 * solves of the same date are [practice] and leave the official result and the totals alone.
 */
data class DailyResult(
    val date: LocalDate,
    val number: Int,
    val moves: Int,
    val timeMillis: Long,
    val initialDistance: Int,
    val stars: Int,
    val threeStarLimit: Int,
    val twoStarLimit: Int,
    /** The official result for this date after this solve. */
    val official: DailyRecord,
    val practice: Boolean,
) : SolveResult

/** Applies a solved Daily. Pure: returns the new progress and the result to show. */
fun PlayerProgress.completeDaily(
    date: LocalDate,
    moves: Int,
    timeMillis: Long,
    initialDistance: Int,
    rules: StarRules = StarRules.Default,
): Pair<PlayerProgress, DailyResult> {
    val stars = rules.stars(moves, initialDistance)
    val existing = dailies[date]
    val record = existing ?: DailyRecord(stars, moves, timeMillis)
    val next = if (existing != null) {
        this
    } else {
        copy(
            dailies = dailies + (date to record),
            totals = totals.copy(
                moves = totals.moves + moves,
                timeMillis = totals.timeMillis + timeMillis,
                solves = totals.solves + 1,
                dailySolves = totals.dailySolves + 1,
            ),
        )
    }
    return next to DailyResult(
        date = date,
        number = DailyChallenge.number(date),
        moves = moves,
        timeMillis = timeMillis,
        initialDistance = initialDistance,
        stars = stars,
        threeStarLimit = rules.maxMovesForThreeStars(initialDistance),
        twoStarLimit = rules.maxMovesForTwoStars(initialDistance),
        official = record,
        practice = existing != null,
    )
}

/** Which level to open when the app starts: the saved game's level, else the next unsolved one. */
object StartPoint {
    fun level(progress: PlayerProgress, savedGameLevel: Int?): Int =
        savedGameLevel?.takeIf { it in 1..LevelCatalog.LEVEL_COUNT }
            ?: progress.nextUnsolved()
            ?: 1
}
