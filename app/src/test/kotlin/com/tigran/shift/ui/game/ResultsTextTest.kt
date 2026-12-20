package com.tigran.shift.ui.game

import com.tigran.shift.domain.LevelCatalog
import com.tigran.shift.domain.LevelResult
import com.tigran.shift.domain.PlayerProgress
import com.tigran.shift.domain.complete
import com.tigran.shift.domain.completeDaily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultsTextTest {

    private val d = 12
    private val optimal = 14 // three stars ≤ 14 moves (the minimum), two stars ≤ 21 (1.75 × D)

    private fun PlayerProgress.solve(level: Int, moves: Int, time: Long) = complete(level, moves, time, d, optimal)

    private fun first(moves: Int, time: Long = 65_000, level: Int = 1): LevelResult =
        PlayerProgress().solve(level, moves, time).second

    @Test
    fun `a first clear says so and nothing else`() {
        assertEquals(listOf("First clear"), resultBadges(first(14)))
    }

    @Test
    fun `an improved rating names both ratings`() {
        val before = PlayerProgress().solve(1, 18, 90_000).first // 2 stars
        val result = before.solve(1, 14, 95_000).second // 3 stars, slower
        assertEquals(listOf("Improved ★★ → ★★★", "New best · 14 moves"), resultBadges(result))
    }

    @Test
    fun `new best moves and time are separate badges`() {
        val before = PlayerProgress().solve(1, 14, 90_000).first
        val result = before.solve(1, 12, 80_000).second
        assertEquals(listOf("New best · 12 moves", "New best time · 1:20"), resultBadges(result))
    }

    @Test
    fun `no new record states the standing record without negative words`() {
        val before = PlayerProgress().solve(1, 14, 65_000).first
        val badges = resultBadges(before.solve(1, 15, 70_000).second)
        assertEquals(listOf("No new record · best stays 14 moves, 1:05"), badges)
        assertFalse(badges.single().contains("fail", ignoreCase = true))
    }

    @Test
    fun `advice tells how to reach the next rating`() {
        assertEquals("Excellent efficiency.", resultAdvice(first(14)))
        assertEquals("Three stars needs 14 moves or fewer. Replay to try again.", resultAdvice(first(18)))
        assertEquals(
            "Three stars needs 14 moves or fewer; two stars needs 21. Replay to try again.",
            resultAdvice(first(30)),
        )
    }

    @Test
    fun `the title names the level and the last one is special`() {
        assertEquals("Level 7 solved", resultTitle(first(14, level = 7)))
        assertEquals("Final level solved", resultTitle(first(14, level = LevelCatalog.LEVEL_COUNT)))
        assertTrue(first(14, level = LevelCatalog.LEVEL_COUNT).isFinalLevel)
    }

    @Test
    fun `an official Daily result is badged as such and a practice run keeps the official result in view`() {
        val official = PlayerProgress().completeDaily(java.time.LocalDate.of(2026, 12, 14), 18, 65_000, d, optimal)
        assertEquals(listOf("Official result", "Saved for today"), dailyBadges(official.second))
        assertEquals("Daily #348 solved", dailyTitle(official.second))
        val practice = official.first.completeDaily(java.time.LocalDate.of(2026, 12, 14), 14, 40_000, d, optimal).second
        assertEquals(
            listOf("Practice · official result stays ★★ 18 moves, 1:05"),
            dailyBadges(practice),
        )
    }

    @Test
    fun `advice is shared between levels and Dailies`() {
        assertEquals("Excellent efficiency.", adviceFor(3, 15, 21))
        assertEquals("Three stars needs 15 moves or fewer. Replay to try again.", adviceFor(2, 15, 21))
    }
}
