package com.tigran.shift.domain

import com.tigran.shift.model.Board
import com.tigran.shift.model.Cell
import com.tigran.shift.testutil.TestSolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OptimalSolverTest {

    @Test
    fun `a solved board needs no moves and a board one slide away needs one`() {
        assertEquals(0, OptimalSolver.minimumMoves(Board.Solved))
        val oneAway = PuzzleEngine.apply(Board.Solved, PuzzleEngine.moveFor(Board.Solved, Cell.at(3, 2))!!)!!
        assertEquals(1, OptimalSolver.minimumMoves(oneAway))
    }

    @Test
    fun `level 1 needs 8 moves although its Manhattan distance is 6`() {
        val level = LevelCatalog.level(1)!!
        assertEquals(6, level.initialDistance)
        assertEquals(8, OptimalSolver.minimumMoves(level.board))
    }

    @Test
    fun `agrees with the plain Manhattan search on the early levels`() {
        for (level in LevelCatalog.levels.take(12)) {
            assertEquals("level ${level.number}", TestSolver.solution(level.board).size, OptimalSolver.minimumMoves(level.board))
        }
    }

    /** The stored table is the truth the game rates stars against, so it is re-solved here for all 50 boards. */
    @Test
    fun `the stored minimum of every campaign level is the true minimum`() {
        for (level in LevelCatalog.levels) {
            val solved = OptimalSolver.minimumMoves(level.board)
            assertEquals("level ${level.number}", solved, level.optimalMoves)
            assertTrue("level ${level.number}: minimum below D", level.optimalMoves >= level.initialDistance)
            assertEquals("level ${level.number}: parity", 0, (level.optimalMoves - level.initialDistance) % 2)
        }
    }

    @Test
    fun `every Daily of a year has a minimum no lower than D with the same parity`() {
        var date = DailyChallenge.EPOCH
        repeat(366) {
            val daily = checkNotNull(DailyChallenge.forDate(date))
            assertTrue("$date", daily.optimalMoves >= daily.initialDistance)
            assertEquals("$date parity", 0, (daily.optimalMoves - daily.initialDistance) % 2)
            date = date.plusDays(1)
        }
    }

    @Test
    fun `a Daily solves to the same minimum as the plain Manhattan search`() {
        val daily = checkNotNull(DailyChallenge.forDate(LocalDate.of(2026, 12, 14)))
        assertEquals(TestSolver.solution(daily.board).size, daily.optimalMoves)
    }
}
