package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardInputTest {

    // ---- Navigation ----

    @Test
    fun `d-pad moves one cell in each direction`() {
        val c = Cell.at(1, 1)
        assertEquals(BoardNavigation.Select(Cell.at(0, 1)), BoardNavigator.move(c, Direction.Up))
        assertEquals(BoardNavigation.Select(Cell.at(2, 1)), BoardNavigator.move(c, Direction.Down))
        assertEquals(BoardNavigation.Select(Cell.at(1, 0)), BoardNavigator.move(c, Direction.Left))
        assertEquals(BoardNavigation.Select(Cell.at(1, 2)), BoardNavigator.move(c, Direction.Right))
    }

    @Test
    fun `no wrap at the top, bottom and left edges`() {
        (0..3).forEach { i ->
            assertEquals(BoardNavigation.Stay, BoardNavigator.move(Cell.at(0, i), Direction.Up))
            assertEquals(BoardNavigation.Stay, BoardNavigator.move(Cell.at(3, i), Direction.Down))
            assertEquals(BoardNavigation.Stay, BoardNavigator.move(Cell.at(i, 0), Direction.Left))
        }
    }

    @Test
    fun `right from column 4 exits to the action column with the row`() {
        (0..3).forEach { row ->
            assertEquals(BoardNavigation.ExitRight(row), BoardNavigator.move(Cell.at(row, 3), Direction.Right))
        }
    }

    // ---- One-press buffer ----

    private val ok = BoardAction.Ok(Cell.at(2, 3))

    @Test
    fun `idle presses run immediately`() {
        val (buffer, run) = InputBuffer().press(ok)
        assertEquals(ok, run)
        assertEquals(InputBuffer(), buffer)
    }

    @Test
    fun `during an animation the first press is held and later presses are dropped`() {
        var buffer = InputBuffer().started()
        val (b1, r1) = buffer.press(BoardAction.Undo)
        assertNull(r1)
        val (b2, r2) = b1.press(ok)
        assertNull(r2)
        buffer = b2
        assertEquals(BoardAction.Undo, buffer.pending)

        val (after, held) = buffer.finished()
        assertEquals(BoardAction.Undo, held)
        assertEquals(InputBuffer(), after)
    }

    @Test
    fun `finishing with nothing held runs nothing and clearing drops a held press`() {
        assertNull(InputBuffer().started().finished().second)
        val held = InputBuffer().started().press(ok).first
        assertEquals(InputBuffer(), held.cleared())
    }

    // ---- Accessibility description ----

    @Test
    fun `cell descriptions say what OK would do`() {
        val board = Board.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 0, 13, 14, 15, 12)
        assertEquals("Tile 8, row 2, column 4, can slide down", describeCell(board, Cell.at(1, 3)))
        assertEquals("Tile 1, row 1, column 1, not next to the empty space", describeCell(board, Cell.at(0, 0)))
        assertTrue(describeCell(board, Cell.at(2, 3)).startsWith("Empty space"))
    }
}
