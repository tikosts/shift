package com.shiftpuzzle.tv.ui.game

import com.shiftpuzzle.tv.domain.BoardNavigation
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.GameMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BoardControllerTest {

    // Reached from solved by sliding 12 up then 11 right: empty at (2,2).
    // Movable: 7 (1,2), 15 (3,2), 10 (2,1), 11 (2,3).
    private val start = Board.of(
        1, 2, 3, 4,
        5, 6, 7, 8,
        9, 10, 0, 11,
        13, 14, 15, 12,
    )

    private fun TestScope.controller(slideMs: Int = 160, selected: Cell = Cell.at(2, 3)) = BoardController(
        initial = GameRules.start(GameMode.Campaign(1), start),
        scope = backgroundScope,
        slideMillis = { slideMs },
        selected = selected,
    )

    @Test
    fun `d-pad moves the selection and never a tile`() = runTest {
        val c = controller()
        listOf(Direction.Up, Direction.Left, Direction.Left, Direction.Down, Direction.Down, Direction.Up).forEach {
            c.navigate(it)
        }
        assertEquals(start, c.state.value.board)
        assertEquals(0, c.state.value.session.moveCount)
        assertEquals(Cell.at(2, 1), c.state.value.selected)
    }

    @Test
    fun `right from the last column reports an exit and keeps the selection`() = runTest {
        val c = controller(selected = Cell.at(2, 3))
        assertEquals(BoardNavigation.ExitRight(2), c.navigate(Direction.Right))
        assertEquals(Cell.at(2, 3), c.state.value.selected)
    }

    @Test
    fun `OK slides the selected tile and the highlight stays on its now-empty cell`() = runTest {
        val c = controller(selected = Cell.at(2, 3))
        c.ok()
        val s = c.state.value
        assertEquals(1, s.session.moveCount)
        assertEquals(11, s.board[Cell.at(2, 2)])
        assertEquals(Cell.at(2, 3), s.board.emptyCell)
        assertEquals(Cell.at(2, 3), s.selected)
    }

    @Test
    fun `invalid OK shows feedback without changing the game, then clears`() = runTest {
        val c = controller(selected = Cell.at(0, 0))
        c.ok()
        val s = c.state.value
        assertEquals(start, s.board)
        assertEquals(0, s.session.moveCount)
        assertEquals(Cell.at(0, 0), s.invalid?.cell)
        advanceTimeBy(BoardController.INVALID_FEEDBACK_MS + 1)
        assertNull(c.state.value.invalid)
    }

    @Test
    fun `repeated invalid presses get new ids so the wobble replays`() = runTest {
        val c = controller(selected = Cell.at(0, 0))
        c.ok()
        val first = c.state.value.invalid!!.id
        c.ok()
        assertTrue(c.state.value.invalid!!.id > first)
    }

    @Test
    fun `during a slide one OK is buffered for the cell selected at press time`() = runTest {
        val c = controller(selected = Cell.at(2, 3))
        c.ok() // 11 slides left; empty now at (2,3)
        c.navigate(Direction.Up) // select (1,3): tile 8, now next to the empty cell
        c.ok() // buffered: targets (1,3)
        c.navigate(Direction.Left) // the D-pad is never blocked
        assertEquals(Cell.at(1, 2), c.state.value.selected)
        assertEquals(1, c.state.value.session.moveCount)

        advanceTimeBy(161)
        runCurrent()
        val s = c.state.value
        assertEquals(2, s.session.moveCount)
        assertEquals(8, s.board[Cell.at(2, 3)])
    }

    @Test
    fun `extra presses during a slide are dropped`() = runTest {
        val c = controller(selected = Cell.at(2, 3))
        c.ok()
        c.ok() // held: OK on (2,3), which is now empty → invalid when it runs
        c.undo() // dropped
        c.undo() // dropped
        advanceTimeBy(161)
        runCurrent()
        val s = c.state.value
        assertEquals(1, s.session.moveCount) // undo never ran
        assertEquals(Cell.at(2, 3), s.invalid?.cell)
    }

    @Test
    fun `undo during a slide is buffered and then reverses the move`() = runTest {
        val c = controller(selected = Cell.at(2, 3))
        c.ok()
        c.undo()
        assertEquals(1, c.state.value.session.moveCount)
        advanceTimeBy(161)
        runCurrent()
        assertEquals(start, c.state.value.board)
        assertEquals(0, c.state.value.session.moveCount)
    }

    @Test
    fun `with animations off nothing is buffered`() = runTest {
        val c = controller(slideMs = 0, selected = Cell.at(2, 3))
        c.ok()
        c.undo()
        assertEquals(start, c.state.value.board)
        c.ok()
        c.ok() // (2,3) is empty now: invalid, not a second slide
        assertEquals(1, c.state.value.session.moveCount)
        assertNotNull(c.state.value.invalid)
    }

    @Test
    fun `after the solving move all board input is ignored`() = runTest {
        // Solve: 11 back right... empty (2,2): slide 11 left → empty (2,3); then 12 up → solved.
        val c = controller(slideMs = 0, selected = Cell.at(2, 3))
        c.ok()
        c.navigate(Direction.Down)
        c.ok()
        assertTrue(c.state.value.solved)
        val solved = c.state.value
        c.ok()
        c.undo()
        assertEquals(BoardNavigation.Stay, c.navigate(Direction.Up))
        assertEquals(solved, c.state.value)
    }

    @Test
    fun `a press buffered behind the solving move is dropped`() = runTest {
        val c = controller(selected = Cell.at(2, 3))
        c.ok() // empty → (2,3)
        advanceTimeBy(161)
        runCurrent()
        c.navigate(Direction.Down)
        c.ok() // solves
        c.undo() // must not undo the solved board
        advanceTimeBy(500)
        runCurrent()
        assertTrue(c.state.value.solved)
        assertEquals(2, c.state.value.session.moveCount)
    }

    @Test
    fun `restart resets the board, moves and highlight and drops held input`() = runTest {
        val c = controller(selected = Cell.at(2, 3))
        c.ok()
        c.undo() // held
        c.restart()
        advanceTimeBy(500)
        runCurrent()
        val s = c.state.value
        assertEquals(start, s.board)
        assertEquals(0, s.session.moveCount)
        assertEquals(1, s.layoutVersion)
        assertFalse(GameRules.canUndo(s.session))
        assertEquals(GameRules.initialSelection(start), s.selected)
    }
}
