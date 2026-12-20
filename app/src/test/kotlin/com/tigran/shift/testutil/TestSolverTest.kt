package com.tigran.shift.testutil

import com.tigran.shift.domain.DailyChallenge
import com.tigran.shift.domain.PuzzleEngine
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TestSolverTest {
    @Test
    fun `the solver's path really solves a Daily board and is at least as long as Manhattan`() {
        val spec = DailyChallenge.forDate(LocalDate.of(2026, 12, 14))!!
        val path = TestSolver.solution(spec.board)
        var board = spec.board
        for (move in path) board = PuzzleEngine.apply(board, move)!!
        assertTrue(board.isSolved)
        assertTrue(path.size >= spec.initialDistance)
    }
}
