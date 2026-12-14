package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.LevelSpec
import com.shiftpuzzle.tv.model.Tier

/**
 * The 50 campaign levels. Each level's board is derived from a readable seed key and its shuffle
 * depth, so it is identical on every device for this [Ruleset]. If a board repeats an earlier level,
 * the next attempt seed is used, so no two campaign boards are the same.
 */
object LevelCatalog {
    const val LEVEL_COUNT = 50

    val levels: List<LevelSpec> by lazy { build() }

    fun level(number: Int): LevelSpec? = levels.getOrNull(number - 1)

    /**
     * Depth grows linearly across a tier, from its lowest to its highest depth, rounded half up
     * with integer math. Level 1 = 8, level 5 = 15, level 50 = 90.
     */
    fun shuffleDepth(level: Int): Int {
        val tier = Tier.of(level)
        val span = tier.depths.last - tier.depths.first
        val steps = maxOf(1, tier.levels.last - tier.levels.first)
        val numerator = span * (level - tier.levels.first)
        return tier.depths.first + (2 * numerator + steps) / (2 * steps)
    }

    fun seedKey(level: Int, attempt: Int): String = "shift/${Ruleset.VERSION}/campaign/$level/$attempt"

    private fun build(): List<LevelSpec> {
        val seen = HashSet<Board>()
        return (1..LEVEL_COUNT).map { number ->
            val depth = shuffleDepth(number)
            var attempt = 0
            var seed: Long
            var board: Board
            do {
                seed = ShiftRandom.hash(seedKey(number, attempt++))
                board = PuzzleGenerator.generate(seed, depth)
            } while (!seen.add(board))
            LevelSpec(
                number = number,
                tier = Tier.of(number),
                shuffleDepth = depth,
                seed = seed,
                board = board,
                initialDistance = PuzzleEngine.manhattan(board),
            )
        }
    }
}

/** Version of the generation rules. Changing seeds, depths or the generator must bump it. */
object Ruleset {
    const val VERSION = "v1"
}
