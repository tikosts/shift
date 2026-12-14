package com.shiftpuzzle.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class StarRulesTest {

    private val rules = StarRules.Default

    @Test
    fun `thresholds are 1_25 D and 1_75 D inclusive`() {
        // D = 8: three stars up to 10 moves, two stars up to 14.
        assertEquals(3, rules.stars(moves = 8, initialDistance = 8))
        assertEquals(3, rules.stars(moves = 10, initialDistance = 8))
        assertEquals(2, rules.stars(moves = 11, initialDistance = 8))
        assertEquals(2, rules.stars(moves = 14, initialDistance = 8))
        assertEquals(1, rules.stars(moves = 15, initialDistance = 8))
        assertEquals(1, rules.stars(moves = 500, initialDistance = 8))
    }

    @Test
    fun `fractional limits round down`() {
        // D = 7: 1.25 D = 8.75 → 8 moves; 1.75 D = 12.25 → 12 moves.
        assertEquals(8, rules.maxMovesForThreeStars(7))
        assertEquals(12, rules.maxMovesForTwoStars(7))
        assertEquals(3, rules.stars(8, 7))
        assertEquals(2, rules.stars(9, 7))
        assertEquals(2, rules.stars(12, 7))
        assertEquals(1, rules.stars(13, 7))
    }

    @Test
    fun `integer rule matches 4M le 5D and 4M le 7D for every case`() {
        for (d in 1..80) for (m in 0..200) {
            val expected = if (4 * m <= 5 * d) 3 else if (4 * m <= 7 * d) 2 else 1
            assertEquals("M=$m D=$d", expected, rules.stars(m, d))
        }
    }

    @Test
    fun `thresholds are configurable`() {
        val strict = StarRules(threeStarNumerator = 1, threeStarDenominator = 1, twoStarNumerator = 3, twoStarDenominator = 2)
        assertEquals(3, strict.stars(10, 10))
        assertEquals(2, strict.stars(11, 10))
        assertEquals(2, strict.stars(15, 10))
        assertEquals(1, strict.stars(16, 10))
    }

    @Test
    fun `invalid configurations and inputs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { StarRules(threeStarNumerator = 2, threeStarDenominator = 1) }
        assertThrows(IllegalArgumentException::class.java) { StarRules(twoStarDenominator = 0) }
        assertThrows(IllegalArgumentException::class.java) { rules.stars(-1, 5) }
        assertThrows(IllegalArgumentException::class.java) { rules.stars(5, 0) }
    }
}
