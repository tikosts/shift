package com.tigran.shift.domain

import com.tigran.shift.model.Board
import com.tigran.shift.model.LevelSpec
import com.tigran.shift.model.Tier

/**
 * The 50 campaign levels, identical on every device for this [Ruleset].
 *
 * Random shuffles partly cancel themselves out, so shuffle depth alone gives uneven difficulty.
 * For each level the catalog therefore generates [CANDIDATES] boards (seed keys with attempts
 * 0 until [CANDIDATES], all at the level's depth) and keeps the one whose Manhattan distance D is
 * closest to [targetDistance]. Ties prefer the lower D, then the earlier attempt. Boards already used
 * by an earlier level are skipped, so no two campaign boards are the same.
 */
object LevelCatalog {
    const val LEVEL_COUNT = 50
    const val CANDIDATES = 64

    val levels: List<LevelSpec> by lazy { build() }

    /**
     * The true minimum number of moves for each level's board (index 0 = level 1), found offline with an exact
     * optimal solver. The boards are fixed for this [Ruleset], so these are constants; a unit test re-solves
     * every board and fails if one of them, or a board, ever changes. Three stars needs this many moves or fewer.
     */
    private val OPTIMAL_MOVES = intArrayOf(
        8, 10, 12, 13, 11, 16, 18, 19, 19, 25,
        24, 26, 27, 27, 28, 28, 29, 27, 28, 40,
        37, 36, 38, 41, 40, 42, 39, 45, 44, 45,
        37, 38, 45, 51, 48, 39, 41, 47, 49, 47,
        49, 49, 46, 44, 52, 48, 48, 42, 44, 50,
    )

    fun level(number: Int): LevelSpec? = levels.getOrNull(number - 1)

    /**
     * Depth grows linearly across a tier, from its lowest to its highest depth, rounded half up
     * with integer math. Level 1 = 8, level 5 = 15, level 50 = 90.
     */
    fun shuffleDepth(level: Int): Int = interpolate(level, Tier.of(level).depths)

    /** Target D grows linearly across a tier's [Tier.targetDistances], rounded half up. */
    fun targetDistance(level: Int): Int = interpolate(level, Tier.of(level).targetDistances)

    fun seedKey(level: Int, attempt: Int): String = "shift/${Ruleset.VERSION}/campaign/$level/$attempt"

    private fun interpolate(level: Int, range: IntRange): Int {
        val tier = Tier.of(level)
        val span = range.last - range.first
        val steps = maxOf(1, tier.levels.last - tier.levels.first)
        val numerator = span * (level - tier.levels.first)
        return range.first + (2 * numerator + steps) / (2 * steps)
    }

    private fun build(): List<LevelSpec> {
        val used = HashSet<Board>()
        return (1..LEVEL_COUNT).map { number ->
            val depth = shuffleDepth(number)
            val target = targetDistance(number)
            val seeds = (0 until CANDIDATES).map { ShiftRandom.hash(seedKey(number, it)) }
            val best = checkNotNull(PuzzleGenerator.closestTo(target, depth, seeds, exclude = used)) {
                "Level $number: every candidate board was already used"
            }
            used += best.board
            LevelSpec(
                number = number,
                tier = Tier.of(number),
                shuffleDepth = depth,
                seed = best.seed,
                board = best.board,
                initialDistance = best.distance,
                optimalMoves = OPTIMAL_MOVES[number - 1],
            )
        }
    }
}

/** Version of the generation rules. Changing seeds, depths, targets or the generator must bump it. */
object Ruleset {
    const val VERSION = "v2"
}
