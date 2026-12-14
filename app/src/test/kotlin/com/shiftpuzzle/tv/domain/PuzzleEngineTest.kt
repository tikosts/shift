package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleEngineTest {

    // Reached from solved by sliding 12, 11, 7, 6. Empty at (1,1): only 2, 10, 5 and 6 can move.
    private val board = Board.of(
        1, 2, 3, 4,
        5, 0, 6, 8,
        9, 10, 7, 11,
        13, 14, 15, 12,
    )

    @Test
    fun `solved board is detected and nothing else is`() {
        assertTrue(Board.Solved.isSolved)
        assertEquals((1..15).toList() + 0, Board.Solved.toList())
        assertFalse(board.isSolved)
        assertFalse(Board.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 0, 15).isSolved)
    }

    @Test
    fun `boards must contain 0 to 15 exactly once`() {
        assertThrows(IllegalArgumentException::class.java) { Board.of((1..16).toList()) }
        assertThrows(IllegalArgumentException::class.java) { Board.of(List(16) { 0 }) }
        assertThrows(IllegalArgumentException::class.java) { Board.of((0..14).toList()) }
    }

    @Test
    fun `only orthogonal neighbours of the empty cell can slide`() {
        val movable = PuzzleEngine.movableCells(board).map { board[it] }.toSet()
        assertEquals(setOf(2, 10, 5, 6), movable)
        Cell.all.forEach { cell ->
            assertEquals("cell $cell", board[cell] in movable, PuzzleEngine.canSlide(board, cell))
        }
    }

    @Test
    fun `legal slide moves the tile and the empty cell swaps places`() {
        val tileCell = board.cellOf(6)
        val after = PuzzleEngine.slide(board, tileCell)!!
        assertEquals(6, after[Cell.at(1, 1)])
        assertEquals(Board.EMPTY, after[tileCell])
        assertEquals(tileCell, after.emptyCell)
        assertEquals(board.toList().count { it == 0 }, after.toList().count { it == 0 })
    }

    @Test
    fun `illegal slides return null and leave the board unchanged`() {
        val before = board.toList()
        listOf(
            Cell.at(0, 0), // diagonal
            Cell.at(3, 3), // far away
            Cell.at(1, 3), // same row, not adjacent
            board.emptyCell, // the empty cell itself
        ).forEach { assertNull("cell $it", PuzzleEngine.slide(board, it)) }
        assertEquals(before, board.toList())
    }

    @Test
    fun `apply rejects moves that don't target the empty cell`() {
        assertNull(PuzzleEngine.apply(board, Move(from = Cell.at(0, 1), to = Cell.at(0, 0))))
        assertNull(PuzzleEngine.apply(board, Move(from = Cell.at(0, 0), to = Cell.at(1, 1))))
    }

    @Test
    fun `slide direction points at the empty cell`() {
        assertEquals(Direction.Down, PuzzleEngine.slideDirection(board, board.cellOf(2)))
        assertEquals(Direction.Up, PuzzleEngine.slideDirection(board, board.cellOf(10)))
        assertEquals(Direction.Right, PuzzleEngine.slideDirection(board, board.cellOf(5)))
        assertEquals(Direction.Left, PuzzleEngine.slideDirection(board, board.cellOf(6)))
        assertNull(PuzzleEngine.slideDirection(board, board.cellOf(1)))
        assertNull(PuzzleEngine.slideDirection(board, board.emptyCell))
    }

    @Test
    fun `cells at the edge have no neighbour beyond it`() {
        assertNull(Cell.at(0, 0).neighbour(Direction.Up))
        assertNull(Cell.at(0, 0).neighbour(Direction.Left))
        assertNull(Cell.at(3, 3).neighbour(Direction.Down))
        assertNull(Cell.at(3, 3).neighbour(Direction.Right))
        assertEquals(2, PuzzleEngine.neighbours(Cell.at(0, 0)).size)
        assertEquals(4, PuzzleEngine.neighbours(Cell.at(1, 2)).size)
    }

    @Test
    fun `manhattan distance excludes the empty cell`() {
        assertEquals(0, PuzzleEngine.manhattan(Board.Solved))
        // One slide from solved: tile 15 is one column off; the empty cell's offset doesn't count.
        assertEquals(1, PuzzleEngine.manhattan(Board.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 0, 15)))
        // 6, 7, 11 and 12 are each one cell from home.
        assertEquals(4, PuzzleEngine.manhattan(board))
        // Fully reversed corners: tile 1 at (3,3) is 6 away from (0,0).
        val corner = Board.of(0, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 1)
        assertEquals(6, PuzzleEngine.manhattan(corner))
    }

    @Test
    fun `solvability uses the 4x4 parity rule`() {
        assertTrue(PuzzleEngine.isSolvable(Board.Solved))
        assertTrue(PuzzleEngine.isSolvable(board))
        LevelCatalog.levels.forEach { assertTrue(PuzzleEngine.isSolvable(it.board)) }
        // The classic impossible 14-15 swap.
        assertFalse(PuzzleEngine.isSolvable(Board.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 15, 14, 0)))
    }
}
