package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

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
    fun `recorded campaign boards never change within ruleset v2`() {
        assertEquals("v2", Ruleset.VERSION)
        assertEquals(listOf(1, 2, 8, 3, 5, 6, 7, 4, 9, 10, 0, 12, 13, 14, 11, 15), LevelCatalog.level(1)!!.board.toList())
        assertEquals(listOf(1, 5, 0, 4, 6, 8, 3, 12, 10, 2, 14, 7, 9, 11, 13, 15), LevelCatalog.level(12)!!.board.toList())
        assertEquals(listOf(1, 8, 11, 14, 10, 2, 7, 15, 3, 12, 0, 9, 5, 4, 13, 6), LevelCatalog.level(50)!!.board.toList())
        assertEquals(
            listOf(
                6, 8, 8, 11, 11, 12, 14, 15, 17, 17, 18, 20, 19, 21, 22, 22, 23, 23, 24, 24, 25, 26, 26, 27, 28,
                28, 29, 29, 28, 29, 29, 30, 31, 31, 32, 33, 31, 33, 33, 33, 35, 35, 36, 34, 36, 36, 36, 36, 38, 38,
            ),
            LevelCatalog.levels.map { it.initialDistance },
        )
    }

    @Test
    fun `target D rises through the tiers and every level lands close to it`() {
        mapOf(1 to 6, 5 to 12, 6 to 13, 10 to 18, 11 to 19, 20 to 25, 21 to 26, 35 to 32, 36 to 33, 50 to 38)
            .forEach { (level, target) -> assertEquals("level $level", target, LevelCatalog.targetDistance(level)) }
        LevelCatalog.levels.forEach {
            val target = LevelCatalog.targetDistance(it.number)
            assertTrue("level ${it.number}: D ${it.initialDistance} vs target $target", abs(it.initialDistance - target) <= 2)
        }
        // Difficulty rises: each tier's average D is above the previous tier's highest target.
        Tier.entries.zipWithNext().forEach { (easier, harder) ->
            val avg = LevelCatalog.levels.filter { it.tier == harder }.map { it.initialDistance }.average()
            assertTrue("$harder avg $avg", avg > easier.targetDistances.last)
        }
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
        assertEquals(348, daily.number)
        assertEquals(36, daily.shuffleDepth)
        assertEquals(22, daily.initialDistance)
        assertEquals(listOf(6, 3, 7, 4, 5, 0, 2, 10, 13, 9, 1, 11, 14, 15, 12, 8), daily.board.toList())
    }

    @Test
    fun `daily number restarts every year and dates before the first Daily are unavailable`() {
        assertEquals(LocalDate.of(2026, 1, 1), DailyChallenge.EPOCH)
        assertEquals(1, DailyChallenge.number(LocalDate.of(2026, 1, 1)))
        assertEquals(365, DailyChallenge.number(LocalDate.of(2026, 12, 31)))
        assertEquals(1, DailyChallenge.number(LocalDate.of(2027, 1, 1)))
        assertEquals(366, DailyChallenge.number(LocalDate.of(2028, 12, 31)))
        // Same number in different years, different board.
        assertNotEquals(
            DailyChallenge.forDate(LocalDate.of(2026, 3, 5))!!.board,
            DailyChallenge.forDate(LocalDate.of(2027, 3, 5))!!.board,
        )
        assertTrue(DailyChallenge.isAvailable(DailyChallenge.EPOCH))
        assertFalse(DailyChallenge.isAvailable(DailyChallenge.EPOCH.minusDays(1)))
        assertNull(DailyChallenge.forDate(LocalDate.of(1970, 1, 1)))
    }

    @Test
    fun `daily boards are valid Normal-difficulty puzzles`() {
        (0L until 365L).forEach {
            val daily = DailyChallenge.forDate(DailyChallenge.EPOCH.plusDays(it))!!
            assertFalse(daily.board.isSolved)
            assertTrue("D ${daily.initialDistance}", daily.initialDistance in Tier.Normal.targetDistances)
            assertTrue(PuzzleEngine.isSolvable(daily.board))
            assertEquals(PuzzleEngine.manhattan(daily.board), daily.initialDistance)
        }
    }
}
