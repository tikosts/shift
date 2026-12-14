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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameControllerTest {

    // Empty at (2,2). Movable: 7 (1,2), 15 (3,2), 10 (2,1), 11 (2,3).
    private val start = Board.of(
        1, 2, 3, 4,
        5, 6, 7, 8,
        9, 10, 0, 11,
        13, 14, 15, 12,
    )

    // One slide from solved: tile 15 at (3,3) slides left into the empty (3,2).
    private val nearlySolved = Board.of(
        1, 2, 3, 4,
        5, 6, 7, 8,
        9, 10, 11, 12,
        13, 14, 0, 15,
    )

    private var nowNanos = 0L
    private fun advanceClock(seconds: Long) {
        nowNanos += seconds * 1_000_000_000L
    }

    private fun TestScope.game(
        board: Board = start,
        selected: Cell = Cell.at(2, 3),
        slideMs: Int = 0,
    ) = GameController(
        initial = GameRules.start(GameMode.Campaign(1), board),
        scope = backgroundScope,
        slideMillis = { slideMs },
        nanoTime = { nowNanos },
        selected = selected,
    )

    private fun GameController.moves() = board.state.value.session.moveCount
    private fun GameController.overlay() = state.value.overlay

    @Test
    fun `the clock starts on the first slide and not before`() = runTest {
        val g = game()
        advanceClock(5)
        assertEquals(0L, g.elapsedMillis())
        assertFalse(g.state.value.clock.started)

        g.ok()
        runCurrent()
        assertTrue(g.state.value.clock.started)
        advanceClock(3)
        assertEquals(3_000L, g.elapsedMillis())
    }

    @Test
    fun `an illegal OK does not start the clock`() = runTest {
        val g = game(selected = Cell.at(0, 0))
        g.ok()
        runCurrent()
        advanceClock(4)
        assertEquals(0, g.moves())
        assertFalse(g.state.value.clock.started)
        assertEquals(0L, g.elapsedMillis())
    }

    @Test
    fun `pausing stops the clock and resuming continues it`() = runTest {
        val g = game()
        g.ok()
        runCurrent()
        advanceClock(2)
        g.pause()
        assertEquals(GameOverlay.Pause, g.overlay())
        advanceClock(60) // time away is not counted
        assertEquals(2_000L, g.elapsedMillis())

        g.resume()
        assertEquals(GameOverlay.None, g.overlay())
        advanceClock(1)
        assertEquals(3_000L, g.elapsedMillis())
    }

    @Test
    fun `back pauses, then resumes`() = runTest {
        val g = game()
        g.back()
        assertEquals(GameOverlay.Pause, g.overlay())
        g.back()
        assertEquals(GameOverlay.None, g.overlay())
    }

    @Test
    fun `the board takes no input while paused`() = runTest {
        val g = game()
        val selected = g.board.state.value.selected
        g.pause()
        g.ok()
        g.undo()
        assertEquals(BoardNavigation.Stay, g.navigate(Direction.Up))
        runCurrent()
        assertEquals(0, g.moves())
        assertEquals(start, g.board.state.value.board)
        assertEquals(selected, g.board.state.value.selected)
    }

    @Test
    fun `a held OK or Undo is dropped when the game is paused`() = runTest {
        val g = game(slideMs = 160)
        g.ok() // slides 11 left; animating
        g.undo() // held until the slide ends
        g.pause()
        advanceTimeBy(500)
        runCurrent()
        assertEquals(1, g.moves()) // the undo never ran
    }

    @Test
    fun `restart at zero moves only shows a toast`() = runTest {
        val g = game()
        g.requestRestart()
        assertEquals(GameOverlay.None, g.overlay())
        assertEquals(ToastKind.AlreadyAtStart, g.state.value.toast?.kind)
    }

    @Test
    fun `restart with moves asks first and changes nothing until confirmed`() = runTest {
        val g = game()
        g.ok()
        runCurrent()
        advanceClock(4)
        g.requestRestart()
        assertEquals(GameOverlay.RestartConfirm(fromPause = false), g.overlay())
        assertEquals(1, g.moves())
        advanceClock(30) // the dialog is a pause: this time is not counted
        assertEquals(4_000L, g.elapsedMillis())

        g.confirmRestart()
        assertEquals(GameOverlay.None, g.overlay())
        assertEquals(0, g.moves())
        assertEquals(start, g.board.state.value.board)
        assertFalse(g.state.value.clock.started)
        assertEquals(0L, g.elapsedMillis())
    }

    @Test
    fun `cancelling a restart returns to where it was opened from`() = runTest {
        val g = game()
        g.ok()
        runCurrent()

        g.requestRestart()
        g.cancelRestart()
        assertEquals(GameOverlay.None, g.overlay())
        assertEquals(1, g.moves())

        g.pause()
        g.requestRestart()
        assertEquals(GameOverlay.RestartConfirm(fromPause = true), g.overlay())
        g.back() // Back on a dialog is its safe action
        assertEquals(GameOverlay.Pause, g.overlay())
        assertEquals(1, g.moves())
    }

    @Test
    fun `undo with nothing to undo shows a toast that clears itself`() = runTest {
        val g = game()
        g.undo()
        runCurrent()
        assertEquals(ToastKind.NothingToUndo, g.state.value.toast?.kind)
        advanceTimeBy(GameController.TOAST_MS + 1)
        runCurrent()
        assertNull(g.state.value.toast)
    }

    @Test
    fun `solving stops the clock and locks pause and back`() = runTest {
        val g = game(board = nearlySolved, selected = Cell.at(3, 3))
        advanceClock(1)
        g.ok()
        runCurrent()
        assertTrue(g.board.state.value.solved)
        assertTrue(g.state.value.clock.stopped)

        advanceClock(50)
        val frozen = g.elapsedMillis()
        advanceClock(50)
        assertEquals(frozen, g.elapsedMillis())

        g.pause()
        g.back()
        assertEquals(GameOverlay.None, g.overlay())
    }

    @Test
    fun `restart does nothing once the board is solved`() = runTest {
        val g = game(board = nearlySolved, selected = Cell.at(3, 3))
        g.ok()
        runCurrent()
        g.requestRestart()
        g.confirmRestart()
        assertEquals(GameOverlay.None, g.overlay())
        assertTrue(g.board.state.value.solved)
        assertEquals(1, g.moves())
    }

    @Test
    fun `the result is recorded once, with the final moves and time, on the solving slide`() = runTest {
        val calls = mutableListOf<Pair<Int, Long>>()
        val g = GameController(
            initial = GameRules.start(GameMode.Campaign(1), nearlySolved),
            scope = backgroundScope,
            slideMillis = { 0 },
            nanoTime = { nowNanos },
            selected = Cell.at(3, 3),
            onSolved = { session, elapsed ->
                calls += session.moveCount to elapsed
                null
            },
        )
        g.ok()
        runCurrent()
        advanceClock(50)
        g.ok() // locked: no second result
        runCurrent()
        assertEquals(listOf(1 to 0L), calls)
    }

    @Test
    fun `an unsolved move never records a result`() = runTest {
        var called = false
        val g = GameController(
            initial = GameRules.start(GameMode.Campaign(1), start),
            scope = backgroundScope,
            slideMillis = { 0 },
            nanoTime = { nowNanos },
            selected = Cell.at(2, 3),
            onSolved = { _, _ -> called = true; null },
        )
        g.ok()
        runCurrent()
        assertFalse(called)
        assertNull(g.state.value.result)
    }

    @Test
    fun `main menu from the pause sheet asks first and cancel returns to the pause sheet`() = runTest {
        val g = game()
        g.pause()
        g.requestLeave()
        assertEquals(GameOverlay.LeaveConfirm, g.overlay())
        g.cancelLeave()
        assertEquals(GameOverlay.Pause, g.overlay())
    }

    @Test
    fun `back on the leave dialog is the safe action`() = runTest {
        val g = game()
        g.pause()
        g.requestLeave()
        g.back()
        assertEquals(GameOverlay.Pause, g.overlay())
    }

    @Test
    fun `leaving can only be requested from the pause sheet and keeps the clock stopped`() = runTest {
        val g = game()
        g.requestLeave()
        assertEquals(GameOverlay.None, g.overlay())
        g.pause()
        g.requestLeave()
        assertTrue(!g.state.value.clock.isRunning)
    }
}
