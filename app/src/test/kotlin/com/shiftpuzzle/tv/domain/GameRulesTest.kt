package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.model.GameSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesTest {

    // One slide from solved: empty at (2,3); sliding 12 up solves it. 8 (above) and 11 (left) can also move.
    private val start = Board.of(
        1, 2, 3, 4,
        5, 6, 7, 8,
        9, 10, 11, 0,
        13, 14, 15, 12,
    )
    private val mode = GameMode.Campaign(1)

    private fun session() = GameRules.start(mode, start)

    private fun GameSession.slide(cell: Cell): GameSession =
        (GameRules.slide(this, cell) as SlideOutcome.Moved).session

    @Test
    fun `start records the initial board and its distance`() {
        val s = session()
        assertEquals(start, s.initialBoard)
        assertEquals(start, s.board)
        assertEquals(0, s.moveCount)
        assertEquals(1, s.initialDistance)
        assertThrows(IllegalArgumentException::class.java) { GameRules.start(mode, Board.Solved) }
    }

    @Test
    fun `a legal slide adds one move and updates the empty cell`() {
        val outcome = GameRules.slide(session(), Cell.at(1, 3)) as SlideOutcome.Moved
        assertEquals(1, outcome.session.moveCount)
        assertEquals(Cell.at(1, 3), outcome.session.board.emptyCell)
        assertEquals(8, outcome.session.board[Cell.at(2, 3)])
        assertEquals(Cell.at(1, 3), outcome.move.from)
        assertEquals(Cell.at(2, 3), outcome.move.to)
        assertFalse(outcome.solved)
    }

    @Test
    fun `an illegal slide changes neither board nor move count`() {
        val s = session().slide(Cell.at(2, 2))
        listOf(Cell.at(0, 0), Cell.at(3, 0), s.board.emptyCell).forEach { cell ->
            assertSame(SlideOutcome.Rejected, GameRules.slide(s, cell))
        }
        assertEquals(1, s.moveCount)
    }

    @Test
    fun `solving move is reported and later input is rejected`() {
        val outcome = GameRules.slide(session(), Cell.at(3, 3)) as SlideOutcome.Moved
        assertTrue(outcome.solved)
        assertTrue(outcome.session.isSolved)
        val solved = outcome.session
        PuzzleEngine.movableCells(solved.board).forEach {
            assertSame(SlideOutcome.Rejected, GameRules.slide(solved, it))
        }
        assertNull(GameRules.undo(solved))
        assertFalse(GameRules.canUndo(solved))
    }

    @Test
    fun `undo steps back one move at a time to the start`() {
        val s0 = session()
        val s1 = s0.slide(Cell.at(2, 2))
        val s2 = s1.slide(Cell.at(1, 2))
        val s3 = s2.slide(Cell.at(1, 3))

        val u1 = GameRules.undo(s3)!!
        assertEquals(s2.board, u1.board)
        assertEquals(2, u1.moveCount)
        val u2 = GameRules.undo(u1)!!
        assertEquals(s1.board, u2.board)
        val u3 = GameRules.undo(u2)!!
        assertEquals(s0.board, u3.board)
        assertEquals(0, u3.moveCount)
        assertNull(GameRules.undo(u3))
        assertFalse(GameRules.canUndo(u3))
    }

    @Test
    fun `restart returns to the starting board and clears history`() {
        val played = session().slide(Cell.at(2, 2)).slide(Cell.at(1, 2))
        val restarted = GameRules.restart(played)
        assertEquals(start, restarted.board)
        assertEquals(0, restarted.moveCount)
        assertEquals(played.initialDistance, restarted.initialDistance)
        assertNull(GameRules.undo(restarted))
    }

    @Test
    fun `campaign boards can be solved by reversing the generator's walk`() {
        val spec = LevelCatalog.level(3)!!
        val path = PuzzleGenerator.shuffle(spec.seed, spec.shuffleDepth)
        var s = GameRules.start(GameMode.Campaign(3), spec.board)
        var solved = false
        for (target in path.dropLast(1).asReversed()) {
            val cell = PuzzleEngine.movableCells(s.board).first { PuzzleEngine.slide(s.board, it) == target }
            val outcome = GameRules.slide(s, cell) as SlideOutcome.Moved
            s = outcome.session
            solved = outcome.solved
        }
        assertTrue(solved)
        assertEquals(spec.shuffleDepth, s.moveCount)
    }

    @Test
    fun `initial selection is a tile next to the empty cell`() {
        LevelCatalog.levels.forEach { spec ->
            assertTrue(PuzzleEngine.canSlide(spec.board, GameRules.initialSelection(spec.board)))
        }
    }
}
