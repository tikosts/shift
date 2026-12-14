package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LevelsAndDailyTest {

    // ---- Campaign ----

    @Test
    fun `there are 50 levels numbered 1 to 50 in five tiers`() {
        val levels = LevelCatalog.levels
        assertEquals(50, levels.size)
        assertEquals((1..50).toList(), levels.map { it.number })
        assertEquals(5, levels.count { it.tier == Tier.Beginner })
        assertEquals(5, levels.count { it.tier == Tier.Easy })
        assertEquals(10, levels.count { it.tier == Tier.Normal })
        assertEquals(15, levels.count { it.tier == Tier.Advanced })
        assertEquals(15, levels.count { it.tier == Tier.Expert })
        assertNull(LevelCatalog.level(0))
        assertNull(LevelCatalog.level(51))
    }

    @Test
    fun `depth spans each tier's range and never decreases`() {
        mapOf(1 to 8, 5 to 15, 6 to 16, 10 to 25, 11 to 26, 20 to 40, 21 to 41, 35 to 60, 36 to 61, 50 to 90)
            .forEach { (level, depth) -> assertEquals("level $level", depth, LevelCatalog.shuffleDepth(level)) }
        LevelCatalog.levels.zipWithNext().forEach { (a, b) -> assertTrue(b.shuffleDepth >= a.shuffleDepth) }
        LevelCatalog.levels.forEach { assertTrue(it.shuffleDepth in it.tier.depths) }
    }

    @Test
    fun `no two campaign boards repeat and none is solved`() {
        val boards = LevelCatalog.levels.map { it.board }
        assertEquals(50, boards.toSet().size)
        boards.forEach { assertFalse(it.isSolved) }
    }

    @Test
    fun `stored D matches each board and every board is solvable`() {
        LevelCatalog.levels.forEach {
            assertEquals(PuzzleEngine.manhattan(it.board), it.initialDistance)
            assertTrue(it.initialDistance > 0)
            assertTrue(PuzzleEngine.isSolvable(it.board))
            assertEquals(PuzzleGenerator.generate(it.seed, it.shuffleDepth), it.board)
        }
    }

    @Test
    fun `recorded campaign boards never change within ruleset v1`() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 10, 11, 14, 12, 9, 0, 13, 15), LevelCatalog.level(1)!!.board.toList())
        assertEquals(listOf(5, 2, 3, 4, 6, 1, 14, 7, 9, 10, 15, 8, 13, 0, 12, 11), LevelCatalog.level(12)!!.board.toList())
        assertEquals(listOf(13, 9, 3, 12, 11, 4, 7, 10, 1, 5, 0, 8, 6, 2, 15, 14), LevelCatalog.level(50)!!.board.toList())
        assertEquals(30, LevelCatalog.level(50)!!.initialDistance)
    }

    // ---- Daily ----

    @Test
    fun `daily is the same for the same UTC date and differs across dates`() {
        val date = LocalDate.of(2026, 12, 14)
        assertEquals(DailyChallenge.forDate(date), DailyChallenge.forDate(date))
        val week = (0L until 30L).map { DailyChallenge.forDate(date.plusDays(it))!!.board }
        assertEquals(30, week.toSet().size)
        assertNotEquals(DailyChallenge.forDate(date)!!.board, DailyChallenge.forDate(date.plusDays(1))!!.board)
    }

    @Test
    fun `recorded daily board never changes within ruleset v1`() {
        val daily = DailyChallenge.forDate(LocalDate.of(2026, 12, 14))!!
        assertEquals(136, daily.number)
        assertEquals(36, daily.shuffleDepth)
        assertEquals(30, daily.initialDistance)
        assertEquals(listOf(4, 9, 5, 7, 1, 14, 2, 3, 10, 15, 0, 11, 13, 12, 6, 8), daily.board.toList())
    }

    @Test
    fun `daily numbering starts at the epoch and earlier dates are unavailable`() {
        assertEquals(1, DailyChallenge.number(DailyChallenge.EPOCH))
        assertEquals(366, DailyChallenge.number(DailyChallenge.EPOCH.plusYears(1)))
        assertTrue(DailyChallenge.isAvailable(DailyChallenge.EPOCH))
        assertFalse(DailyChallenge.isAvailable(DailyChallenge.EPOCH.minusDays(1)))
        assertNull(DailyChallenge.forDate(LocalDate.of(1970, 1, 1)))
    }

    @Test
    fun `daily boards are valid puzzles`() {
        (0L until 60L).forEach {
            val daily = DailyChallenge.forDate(DailyChallenge.EPOCH.plusDays(it))!!
            assertFalse(daily.board.isSolved)
            assertTrue(PuzzleEngine.isSolvable(daily.board))
            assertEquals(PuzzleEngine.manhattan(daily.board), daily.initialDistance)
        }
    }
}
