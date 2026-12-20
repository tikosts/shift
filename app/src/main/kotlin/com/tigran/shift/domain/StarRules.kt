package com.tigran.shift.domain

/**
 * Star rating from the moves M, the board's true minimum O (the fewest moves that solve it) and the initial
 * Manhattan distance D (the product spec §5, §14.7). Integer math only.
 *
 * - Three stars: M ≤ O × num3 / den3, rounded down. The default is 1/1: three stars means a perfect solution.
 *   (D is only a lower bound on O, and 1.25 × D is often below O, so a D-based limit could not be reached.)
 * - Two stars: 4 × M ≤ 7 × D by default (M ≤ 1.75 D, rounded down), and never below the three-star limit.
 * - One star: any completed puzzle. Time never matters.
 */
data class StarRules(
    val threeStarNumerator: Int = 1,
    val threeStarDenominator: Int = 1,
    val twoStarNumerator: Int = 7,
    val twoStarDenominator: Int = 4,
) {
    init {
        require(threeStarNumerator > 0 && threeStarDenominator > 0 && twoStarNumerator > 0 && twoStarDenominator > 0)
    }

    fun stars(moves: Int, initialDistance: Int, optimalMoves: Int): Int {
        requireValid(moves, initialDistance, optimalMoves)
        return when {
            moves <= maxMovesForThreeStars(optimalMoves) -> 3
            moves <= maxMovesForTwoStars(initialDistance, optimalMoves) -> 2
            else -> 1
        }
    }

    /** Most moves that still earn three stars: floor(num3 × O / den3). */
    fun maxMovesForThreeStars(optimalMoves: Int): Int =
        (threeStarNumerator.toLong() * optimalMoves / threeStarDenominator).toInt()

    /** Most moves that still earn two stars: floor(num2 × D / den2), but at least the three-star limit. */
    fun maxMovesForTwoStars(initialDistance: Int, optimalMoves: Int): Int =
        maxOf(
            (twoStarNumerator.toLong() * initialDistance / twoStarDenominator).toInt(),
            maxMovesForThreeStars(optimalMoves),
        )

    private fun requireValid(moves: Int, initialDistance: Int, optimalMoves: Int) {
        require(moves >= 0) { "Moves can't be negative" }
        require(initialDistance > 0) { "A generated puzzle always has D > 0" }
        require(optimalMoves >= initialDistance) { "The minimum can't be below the Manhattan distance" }
    }

    companion object {
        val Default = StarRules()
    }
}
