package com.tigran.shift.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class StarRulesTest {

    private val rules = StarRules.Default

    @Test
    fun `three stars needs the board's minimum or fewer and two stars is 1_75 D`() {
        // D = 6, minimum 8 (level 1): three stars only with a perfect 8-move solution, two stars up to 10.
        assertEquals(3, rules.stars(moves = 8, initialDistance = 6, optimalMoves = 8))
        assertEquals(2, rules.stars(moves = 9, initialDistance = 6, optimalMoves = 8))
        assertEquals(2, rules.stars(moves = 10, initialDistance = 6, optimalMoves = 8))
        assertEquals(1, rules.stars(moves = 11, initialDistance = 6, optimalMoves = 8))
        assertEquals(1, rules.stars(moves = 500, initialDistance = 6, optimalMoves = 8))
    }

    @Test
    fun `the three-star limit is exactly the minimum, so a perfect solution always earns three stars`() {
        for (optimal in 1..80) assertEquals(optimal, rules.maxMovesForThreeStars(optimal))
        for (level in LevelCatalog.levels) {
            assertEquals(
                "level ${level.number}",
                3,
                rules.stars(level.optimalMoves, level.initialDistance, level.optimalMoves),
            )
        }
    }

    @Test
    fun `two stars is 1_75 D rounded down, and never below the three-star limit`() {
        // D = 7: 1.75 D = 12.25 → 12 moves.
        assertEquals(12, rules.maxMovesForTwoStars(initialDistance = 7, optimalMoves = 9))
        assertEquals(2, rules.stars(12, 7, 9))
        assertEquals(1, rules.stars(13, 7, 9))
        // A minimum above 1.75 D (not seen in the campaign) keeps two stars from sitting below three.
        assertEquals(20, rules.maxMovesForTwoStars(initialDistance = 10, optimalMoves = 20))
    }

    @Test
    fun `thresholds are configurable`() {
        val relaxed = StarRules(threeStarNumerator = 9, threeStarDenominator = 8, twoStarNumerator = 3, twoStarDenominator = 2)
        assertEquals(3, relaxed.stars(11, 10, 10)) // floor(9 × 10 / 8) = 11
        assertEquals(2, relaxed.stars(12, 10, 10))
        assertEquals(2, relaxed.stars(15, 10, 10))
        assertEquals(1, relaxed.stars(16, 10, 10))
    }

    @Test
    fun `invalid configurations and inputs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { StarRules(threeStarNumerator = 0) }
        assertThrows(IllegalArgumentException::class.java) { StarRules(twoStarDenominator = 0) }
        assertThrows(IllegalArgumentException::class.java) { rules.stars(-1, 5, 5) }
        assertThrows(IllegalArgumentException::class.java) { rules.stars(5, 0, 5) }
        assertThrows(IllegalArgumentException::class.java) { rules.stars(5, 6, 5) } // minimum below D is impossible
    }
}
