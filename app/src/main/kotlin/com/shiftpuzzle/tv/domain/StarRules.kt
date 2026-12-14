package com.shiftpuzzle.tv.domain

/**
 * Star rating from moves M and initial Manhattan distance D (the product spec §5, §14.7).
 * Integer math only: 3 stars if `den3 × M ≤ num3 × D`, 2 stars if `den2 × M ≤ num2 × D`, else 1.
 * Defaults are 5/4 (M ≤ 1.25 D) and 7/4 (M ≤ 1.75 D). Rounding: the move limits are the floor of
 * the exact product, e.g. D = 7 → 3 stars up to 8 moves (8.75 rounded down). Time never matters.
 */
data class StarRules(
    val threeStarNumerator: Int = 5,
    val threeStarDenominator: Int = 4,
    val twoStarNumerator: Int = 7,
    val twoStarDenominator: Int = 4,
) {
    init {
        require(threeStarNumerator > 0 && threeStarDenominator > 0 && twoStarNumerator > 0 && twoStarDenominator > 0)
        require(threeStarNumerator.toLong() * twoStarDenominator <= twoStarNumerator.toLong() * threeStarDenominator) {
            "The three-star limit must not exceed the two-star limit"
        }
    }

    fun stars(moves: Int, initialDistance: Int): Int {
        requireValid(moves, initialDistance)
        return when {
            moves <= maxMovesForThreeStars(initialDistance) -> 3
            moves <= maxMovesForTwoStars(initialDistance) -> 2
            else -> 1
        }
    }

    /** Most moves that still earn three stars: floor(num3 × D / den3). */
    fun maxMovesForThreeStars(initialDistance: Int): Int =
        (threeStarNumerator.toLong() * initialDistance / threeStarDenominator).toInt()

    /** Most moves that still earn two stars: floor(num2 × D / den2). */
    fun maxMovesForTwoStars(initialDistance: Int): Int =
        (twoStarNumerator.toLong() * initialDistance / twoStarDenominator).toInt()

    private fun requireValid(moves: Int, initialDistance: Int) {
        require(moves >= 0) { "Moves can't be negative" }
        require(initialDistance > 0) { "A generated puzzle always has D > 0" }
    }

    companion object {
        val Default = StarRules()
    }
}
