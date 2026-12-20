package com.tigran.shift.domain

import com.tigran.shift.model.Tier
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

/**
 * What the player has achieved on one gold bonus (v1.2). Best gold stars and best time are independent
 * records and may come from different attempts. Stars are 1..3; a bonus never solved has no record.
 */
data class BonusRecord(val bestGoldStars: Int, val bestTimeMillis: Long) {
    init {
        require(bestGoldStars in 1..BonusConfig.MAX_GOLD_STARS_PER_BONUS) { "Gold stars must be 1..3, was $bestGoldStars" }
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
    /** Gold bonus records by bonus number 1..5 (v1.2). */
    val bonuses: Map<Int, BonusRecord> = emptyMap(),
) {
    fun bonus(number: Int): BonusRecord? = bonuses[number]

    /** Bonus k opens when every level of its tier has been solved with any rating (derived, never stored). */
    fun isBonusUnlocked(number: Int): Boolean {
        val tier = BonusConfig.all.getOrNull(number - 1)?.after ?: return false
        return solvedIn(tier) == tier.levels.count()
    }

    /** Gold stars earned across all bonuses, out of [BonusConfig.MAX_GOLD_STARS]. */
    val goldStarTotal: Int get() = bonuses.values.sumOf { it.bestGoldStars }
    val bonusesPlayed: Int get() = bonuses.size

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
    val optimalMoves: Int,
    val stars: Int,
    val threeStarLimit: Int,
    val twoStarLimit: Int,
    val previous: LevelRecord?,
    /** The records after this result: the best of before and now, per value. */
    val current: LevelRecord,
    /** True when this clear finished the whole campaign for the first time. */
    val campaignCompleted: Boolean,
    /** The bonus (1..5) this clear unlocked: set only when it solved the tier's last open level for the first time. */
    val unlockedBonus: Int? = null,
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
    optimalMoves: Int,
    rules: StarRules = StarRules.Default,
): Pair<PlayerProgress, LevelResult> {
    require(level in 1..LevelCatalog.LEVEL_COUNT) { "Unknown level $level" }
    val stars = rules.stars(moves, initialDistance, optimalMoves)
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
        optimalMoves = optimalMoves,
        stars = stars,
        threeStarLimit = rules.maxMovesForThreeStars(optimalMoves),
        twoStarLimit = rules.maxMovesForTwoStars(initialDistance, optimalMoves),
        previous = previous,
        current = current,
        campaignCompleted = previous == null && next.campaignComplete,
        unlockedBonus = BonusConfig.after(Tier.of(level)).number.takeIf {
            previous == null && next.isBonusUnlocked(it)
        },
    )
    return next to result
}

/** What the Bonus solved screen shows. [previous] is null on a first clear. */
data class BonusResult(
    val number: Int,
    val moves: Int,
    val timeMillis: Long,
    val limitMillis: Long,
    val goldStars: Int,
    val previous: BonusRecord?,
    /** The records after this result: the best of before and now, per value. */
    val current: BonusRecord,
    /** Gold stars across all bonuses after this result. */
    val goldStarTotal: Int,
) : SolveResult {
    val firstClear: Boolean get() = previous == null
    val improvedStars: Boolean get() = previous != null && goldStars > previous.bestGoldStars
    val newBestTime: Boolean get() = previous != null && timeMillis < previous.bestTimeMillis
    val hasNextChapter: Boolean get() = number < BonusConfig.COUNT
}

/**
 * Applies a solved bonus. Pure: returns the new progress and the result to show. Time beyond the limit is
 * not a solve (the attempt ended at 0:00), so it is rejected here.
 */
fun PlayerProgress.completeBonus(
    number: Int,
    moves: Int,
    timeMillis: Long,
): Pair<PlayerProgress, BonusResult> {
    val spec = BonusConfig.of(number)
    val stars = requireNotNull(GoldRules.stars(timeMillis, spec.limitMillis)) { "Bonus $number was not solved in time" }
    val previous = bonuses[number]
    val current = BonusRecord(
        bestGoldStars = maxOf(stars, previous?.bestGoldStars ?: 0),
        bestTimeMillis = minOf(timeMillis, previous?.bestTimeMillis ?: Long.MAX_VALUE),
    )
    val next = copy(bonuses = bonuses + (number to current))
    return next to BonusResult(
        number = number,
        moves = moves,
        timeMillis = timeMillis,
        limitMillis = spec.limitMillis,
        goldStars = stars,
        previous = previous,
        current = current,
        goldStarTotal = next.goldStarTotal,
    )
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
    val optimalMoves: Int,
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
    optimalMoves: Int,
    rules: StarRules = StarRules.Default,
): Pair<PlayerProgress, DailyResult> {
    val stars = rules.stars(moves, initialDistance, optimalMoves)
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
        optimalMoves = optimalMoves,
        stars = stars,
        threeStarLimit = rules.maxMovesForThreeStars(optimalMoves),
        twoStarLimit = rules.maxMovesForTwoStars(initialDistance, optimalMoves),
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
