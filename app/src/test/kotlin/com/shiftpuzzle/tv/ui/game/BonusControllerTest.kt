package com.shiftpuzzle.tv.ui.game

import com.shiftpuzzle.tv.data.GameSaveSink
import com.shiftpuzzle.tv.domain.BonusResult
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.SolveResult
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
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

private class CountingSink : GameSaveSink {
    var saves = 0
    var clears = 0
    override fun save(game: SaveGame) { saves++ }
    override fun clear() { clears++ }
    override fun flush() = Unit
    override fun close() = Unit
}

/** The gold bonus countdown, driven by the test scheduler's virtual clock so time is exact. */
@OptIn(ExperimentalCoroutinesApi::class)
class BonusControllerTest {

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

    private val limit = 60_000L
    private var solvedWith: Pair<Int, Long>? = null
    private val sink = CountingSink()

    private fun TestScope.bonus(board: Board = start, selected: Cell = Cell.at(2, 3)) = GameController(
        initial = GameRules.start(GameMode.Bonus(1), board),
        scope = backgroundScope,
        slideMillis = { 0 },
        nanoTime = { testScheduler.currentTime * 1_000_000L },
        selected = selected,
        saver = sink,
        limitMillis = limit,
        onSolved = { session, elapsed ->
            solvedWith = session.moveCount to elapsed
            null as SolveResult?
        },
    )

    private fun TestScope.elapse(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun `the countdown starts when the board appears, before any move`() = runTest {
        val game = bonus()
        assertEquals(limit, game.remainingMillis())
        elapse(10_000)
        assertEquals(50_000L, game.remainingMillis())
        assertEquals(0, game.board.state.value.session.moveCount)
    }

    @Test
    fun `pausing stops the countdown and resuming continues it`() = runTest {
        val game = bonus()
        elapse(5_000)
        game.pause()
        elapse(100_000)
        assertEquals(55_000L, game.remainingMillis())
        assertFalse(game.state.value.timeUp)
        game.resume()
        elapse(5_000)
        assertEquals(50_000L, game.remainingMillis())
    }

    @Test
    fun `leaving the app pauses the countdown and lands on the pause sheet`() = runTest {
        val game = bonus()
        elapse(20_000)
        game.pauseAway()
        elapse(600_000) // asleep or in the background for ten minutes
        assertEquals(GameOverlay.Pause, game.state.value.overlay)
        assertEquals(40_000L, game.remainingMillis())
        game.resume()
        elapse(10_000)
        assertEquals(30_000L, game.remainingMillis())
    }

    @Test
    fun `reaching zero locks the board and ignores every input`() = runTest {
        val game = bonus()
        elapse(59_999)
        assertFalse(game.state.value.timeUp)
        elapse(1)
        assertTrue(game.state.value.timeUp)
        assertEquals(0L, game.remainingMillis())

        game.ok()
        game.undo()
        game.pause()
        game.back()
        game.pauseAway()
        runCurrent()
        assertEquals(0, game.board.state.value.session.moveCount)
        assertEquals(GameOverlay.None, game.state.value.overlay)
    }

    @Test
    fun `an input that arrives before a late timer still cannot slip in`() = runTest {
        val game = bonus()
        // Jump the clock past the limit without letting the scheduler run the expiry timer.
        testScheduler.advanceTimeBy(60_500)
        game.ok()
        assertEquals(0, game.board.state.value.session.moveCount)
        assertTrue(game.state.value.timeUp)
    }

    @Test
    fun `a move before time is up is accepted`() = runTest {
        val game = bonus()
        elapse(10_000)
        game.ok()
        runCurrent()
        assertEquals(1, game.board.state.value.session.moveCount)
    }

    @Test
    fun `undo works and never adds time`() = runTest {
        val game = bonus()
        game.ok()
        runCurrent()
        elapse(12_000)
        game.undo()
        runCurrent()
        assertEquals(0, game.board.state.value.session.moveCount)
        assertEquals(48_000L, game.remainingMillis())
    }

    @Test
    fun `restart resets the board and the countdown, even at zero moves`() = runTest {
        val game = bonus()
        elapse(20_000)
        game.requestRestart() // no moves yet, but the countdown is running, so it still asks
        assertEquals(GameOverlay.RestartConfirm, game.state.value.overlay)
        elapse(30_000) // the dialog is open: the clock is paused
        assertEquals(40_000L, game.remainingMillis())
        game.confirmRestart()
        assertEquals(limit, game.remainingMillis())
        elapse(1_000)
        assertEquals(59_000L, game.remainingMillis())
        assertFalse(game.state.value.timeUp)
    }

    @Test
    fun `restarting from the pause sheet restarts the countdown at once`() = runTest {
        val game = bonus()
        game.ok()
        runCurrent()
        elapse(25_000)
        game.pause()
        game.requestRestart()
        assertEquals(GameOverlay.None, game.state.value.overlay)
        assertEquals(0, game.board.state.value.session.moveCount)
        assertEquals(limit, game.remainingMillis())
    }

    @Test
    fun `restart after the old countdown would have expired does not expire the new one`() = runTest {
        val game = bonus()
        elapse(50_000)
        game.requestRestart()
        game.confirmRestart()
        elapse(30_000) // 80 s since the first start: the old timer would have fired
        assertFalse(game.state.value.timeUp)
        assertEquals(30_000L, game.remainingMillis())
    }

    @Test
    fun `solving in time records the time and stops the countdown`() = runTest {
        val game = bonus(board = nearlySolved, selected = Cell.at(3, 3))
        elapse(27_000)
        game.ok()
        runCurrent()
        assertEquals(1 to 27_000L, solvedWith)
        elapse(120_000)
        assertFalse(game.state.value.timeUp) // the old timer must not fire after a solve
    }

    @Test
    fun `a solving slide accepted at the last moment still counts, clamped to the limit`() = runTest {
        val game = bonus(board = nearlySolved, selected = Cell.at(3, 3))
        elapse(59_999)
        game.ok()
        runCurrent()
        assertNotNull(solvedWith)
        assertTrue(solvedWith!!.second <= limit)
        assertFalse(game.state.value.timeUp)
    }

    @Test
    fun `a bonus attempt is never saved and never clears the saved game`() = runTest {
        val game = bonus()
        game.ok()
        runCurrent()
        game.undo()
        game.pause()
        game.pauseAway()
        game.resume()
        game.requestRestart()
        elapse(61_000)
        assertEquals(0, sink.saves)
        assertEquals(0, sink.clears)
    }

    @Test
    fun `a solved bonus reports through onSolved only once`() = runTest {
        var calls = 0
        val game = GameController(
            initial = GameRules.start(GameMode.Bonus(1), nearlySolved),
            scope = backgroundScope,
            slideMillis = { 0 },
            nanoTime = { testScheduler.currentTime * 1_000_000L },
            selected = Cell.at(3, 3),
            limitMillis = limit,
            onSolved = { _, _ -> calls++; null },
        )
        game.ok()
        game.ok()
        runCurrent()
        assertEquals(1, calls)
        assertNull(game.state.value.result)
    }

    @Test
    fun `campaign games have no countdown`() = runTest {
        val game = GameController(
            initial = GameRules.start(GameMode.Campaign(1), start),
            scope = backgroundScope,
            slideMillis = { 0 },
            nanoTime = { testScheduler.currentTime * 1_000_000L },
        )
        assertNull(game.remainingMillis())
        elapse(1_000_000)
        assertFalse(game.state.value.timeUp)
        assertEquals(BonusResult::class, BonusResult::class)
    }
}
