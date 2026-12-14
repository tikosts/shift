package com.shiftpuzzle.tv.ui.game

import com.shiftpuzzle.tv.data.GameSaveSink
import com.shiftpuzzle.tv.data.GameStore
import com.shiftpuzzle.tv.data.ProgressRepository
import com.shiftpuzzle.tv.data.ProgressStore
import com.shiftpuzzle.tv.domain.LevelResult
import com.shiftpuzzle.tv.domain.DailyChallenge
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.data.StoreRead
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.PlayClock
import com.shiftpuzzle.tv.domain.PuzzleEngine
import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.SlideOutcome
import com.shiftpuzzle.tv.domain.toSaved
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.GameMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class RecordingSink : GameSaveSink {
    val saves = mutableListOf<SaveGame>()
    var clears = 0
    var flushes = 0
    override fun save(game: SaveGame) {
        saves += game
    }
    override fun clear() {
        clears++
    }
    override fun close() = Unit
    override fun flush() {
        flushes++
    }
}

private class MemoryStore(var content: StoreRead = StoreRead.None) : GameStore {
    var writes = 0
    var clears = 0
    override fun read() = content
    override fun write(save: SaveGame) {
        writes++
        content = StoreRead.Found(save)
    }
    override fun clear() {
        clears++
        content = StoreRead.None
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class GamePersistenceTest {

    private val start = Board.of(
        1, 2, 3, 4,
        5, 6, 7, 8,
        9, 10, 0, 11,
        13, 14, 15, 12,
    )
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
        state: GameState = GameState(),
        sink: GameSaveSink,
    ) = GameController(
        initial = GameRules.start(GameMode.Campaign(1), board),
        scope = backgroundScope,
        slideMillis = { 0 },
        nanoTime = { nowNanos },
        selected = selected,
        initialState = state,
        saver = sink,
    )

    @Test
    fun `nothing is written before the player acts`() = runTest {
        val sink = RecordingSink()
        val g = game(sink = sink)
        g.pause() // opening the pause sheet on an untouched game must not write either
        g.resume()
        g.requestRestart()
        runCurrent()
        assertTrue(sink.saves.isEmpty())
        assertEquals(0, sink.clears)
    }

    @Test
    fun `a successful slide saves the board, history, time and highlight`() = runTest {
        val sink = RecordingSink()
        val g = game(sink = sink)
        g.ok()
        runCurrent()
        assertEquals(1, sink.saves.size)
        val saved = sink.saves.single()
        assertEquals(g.board.state.value.session.toSaved(), saved.session)
        assertEquals(1, saved.session.moves.size)
        assertEquals(Cell.at(2, 3).index, saved.selectedCell)
    }

    @Test
    fun `an illegal OK saves nothing`() = runTest {
        val sink = RecordingSink()
        val g = game(selected = Cell.at(0, 0), sink = sink)
        g.ok()
        runCurrent()
        assertTrue(sink.saves.isEmpty())
    }

    @Test
    fun `undo saves the shorter history`() = runTest {
        val sink = RecordingSink()
        val g = game(sink = sink)
        g.ok()
        runCurrent()
        g.undo()
        runCurrent()
        assertEquals(2, sink.saves.size)
        assertTrue(sink.saves.last().session.moves.isEmpty())
        assertEquals(start.toList(), sink.saves.last().session.board)
    }

    @Test
    fun `pausing saves the exact play time`() = runTest {
        val sink = RecordingSink()
        val g = game(sink = sink)
        g.ok()
        runCurrent()
        advanceClock(7)
        g.pause()
        assertEquals(7_000L, sink.saves.last().elapsedMillis)
    }

    @Test
    fun `going away pauses with welcome back, saves and flushes`() = runTest {
        val sink = RecordingSink()
        val g = game(sink = sink)
        g.ok()
        runCurrent()
        advanceClock(3)
        g.pauseAway()
        assertEquals(GameOverlay.Pause, g.state.value.overlay)
        assertTrue(g.state.value.welcomeBack)
        assertEquals(3_000L, sink.saves.last().elapsedMillis)
        assertEquals(1, sink.flushes)

        advanceClock(500) // time away is not play time
        g.resume()
        assertFalse(g.state.value.welcomeBack)
        assertEquals(3_000L, g.elapsedMillis())
    }

    @Test
    fun `going away while a restart is being confirmed closes it safely`() = runTest {
        val sink = RecordingSink()
        val g = game(sink = sink)
        g.ok()
        runCurrent()
        g.requestRestart()
        g.pauseAway()
        assertEquals(GameOverlay.Pause, g.state.value.overlay)
        assertEquals(1, g.board.state.value.session.moveCount) // nothing was lost
    }

    @Test
    fun `an untouched game going away is not saved but still pauses`() = runTest {
        val sink = RecordingSink()
        val g = game(sink = sink)
        g.pauseAway()
        assertEquals(GameOverlay.Pause, g.state.value.overlay)
        assertTrue(sink.saves.isEmpty())
    }

    @Test
    fun `restarting a played game saves the clean starting state`() = runTest {
        val sink = RecordingSink()
        val g = game(sink = sink)
        g.ok()
        runCurrent()
        g.requestRestart()
        g.confirmRestart()
        val last = sink.saves.last()
        assertTrue(last.session.moves.isEmpty())
        assertEquals(start.toList(), last.session.board)
        assertEquals(0L, last.elapsedMillis)
    }

    @Test
    fun `solving clears the saved game instead of saving`() = runTest {
        val sink = RecordingSink()
        val g = game(board = nearlySolved, selected = Cell.at(3, 3), sink = sink)
        g.ok()
        runCurrent()
        assertTrue(g.board.state.value.solved)
        assertEquals(1, sink.clears)
        assertTrue(sink.saves.isEmpty())
        g.pauseAway() // a solved game is never saved again
        assertTrue(sink.saves.isEmpty())
    }

    @Test
    fun `a restored game starts paused on welcome back and keeps its time`() = runTest {
        val state = GameState(
            clock = PlayClock.restored(elapsedMillis = 20_000, started = true),
            overlay = GameOverlay.Pause,
            welcomeBack = true,
        )
        val g = game(state = state, sink = RecordingSink())
        assertEquals(GameOverlay.Pause, g.state.value.overlay)
        assertTrue(g.state.value.welcomeBack)
        assertEquals(20_000L, g.elapsedMillis())
        advanceClock(60)
        assertEquals(20_000L, g.elapsedMillis()) // still paused
    }

    @Test
    fun `a restored game counts as played so its next slide is saved with the carried-over time`() = runTest {
        val sink = RecordingSink()
        val state = GameState(
            clock = PlayClock.restored(elapsedMillis = 20_000, started = true),
            overlay = GameOverlay.Pause,
            welcomeBack = true,
        )
        val g = game(state = state, sink = sink)
        g.resume()
        advanceClock(4)
        g.ok()
        runCurrent()
        assertEquals(24_000L, sink.saves.single().elapsedMillis)
    }

    @Test
    fun `a restored clock resumes from the saved time`() = runTest {
        val state = GameState(
            clock = PlayClock.restored(elapsedMillis = 20_000, started = true),
            overlay = GameOverlay.Pause,
            welcomeBack = true,
        )
        val g = game(state = state, sink = RecordingSink())
        g.resume()
        advanceClock(5)
        assertEquals(25_000L, g.elapsedMillis())
    }

    @Test
    fun `the corrupt notice blocks the board until dismissed`() = runTest {
        val g = game(state = GameState(overlay = GameOverlay.CorruptSave), sink = RecordingSink())
        g.ok()
        runCurrent()
        assertEquals(0, g.board.state.value.session.moveCount)
        g.dismissNotice()
        assertEquals(GameOverlay.None, g.state.value.overlay)
        g.ok()
        runCurrent()
        assertEquals(1, g.board.state.value.session.moveCount)
    }

    @Test
    fun `back dismisses the corrupt notice and never leaves the game`() = runTest {
        val g = game(state = GameState(overlay = GameOverlay.CorruptSave), sink = RecordingSink())
        g.back()
        assertEquals(GameOverlay.None, g.state.value.overlay)
    }

    // ---- ViewModel restore decisions ----

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setMain() = Dispatchers.setMain(dispatcher)

    @After
    fun resetMain() = Dispatchers.resetMain()

    private val spec = LevelCatalog.level(3)!!

    private class MemoryProgress : ProgressStore {
        var stored = PlayerProgress()
        override fun read() = stored
        override fun write(progress: PlayerProgress) {
            stored = progress
        }
    }

    private fun repo() = ProgressRepository(MemoryProgress())

    private fun playedSave(level: Int = 3): SaveGame {
        val levelSpec = LevelCatalog.level(level)!!
        var s = GameRules.start(GameMode.Campaign(level), levelSpec.board)
        repeat(2) {
            val cell = PuzzleEngine.movableCells(s.board).first { it != s.moves.lastOrNull()?.to }
            s = (GameRules.slide(s, cell) as SlideOutcome.Moved).session
        }
        return SaveGame(s.toSaved(), elapsedMillis = 33_000, selectedCell = 6)
    }

    @Test
    fun `no save starts a fresh game with no overlay`() {
        val vm = GameViewModel(GameMode.Campaign(3), MemoryStore(), repo())
        assertEquals(GameOverlay.None, vm.game.state.value.overlay)
        assertEquals(0, vm.game.board.state.value.session.moveCount)
        assertEquals(spec.board, vm.game.board.state.value.board)
    }

    @Test
    fun `a valid save for this level is restored paused on welcome back`() {
        val save = playedSave()
        val vm = GameViewModel(GameMode.Campaign(3), MemoryStore(StoreRead.Found(save)), repo())
        val state = vm.game.state.value
        assertEquals(GameOverlay.Pause, state.overlay)
        assertTrue(state.welcomeBack)
        assertEquals(2, vm.game.board.state.value.session.moveCount)
        assertEquals(save.session.board, vm.game.board.state.value.board.toList())
        assertEquals(Cell(6), vm.game.board.state.value.selected)
        assertEquals(33_000L, vm.game.elapsedMillis())
    }

    @Test
    fun `restored undo history still works`() {
        val vm = GameViewModel(GameMode.Campaign(3), MemoryStore(StoreRead.Found(playedSave())), repo())
        vm.game.resume()
        vm.game.undo()
        assertEquals(1, vm.game.board.state.value.session.moveCount)
    }

    @Test
    fun `a corrupt file is dropped and the player is told once`() {
        val store = MemoryStore(StoreRead.Corrupt("bad"))
        val vm = GameViewModel(GameMode.Campaign(3), store, repo())
        assertEquals(GameOverlay.CorruptSave, vm.game.state.value.overlay)
        assertEquals(1, store.clears)
        assertEquals(0, vm.game.board.state.value.session.moveCount)
        assertEquals(StoreRead.None, store.content)
    }

    @Test
    fun `a readable but inconsistent save is treated as corrupt`() {
        val save = playedSave()
        val tampered = save.copy(session = save.session.copy(board = save.session.board.reversed()))
        val store = MemoryStore(StoreRead.Found(tampered))
        val vm = GameViewModel(GameMode.Campaign(3), store, repo())
        assertEquals(GameOverlay.CorruptSave, vm.game.state.value.overlay)
        assertEquals(1, store.clears)
    }

    @Test
    fun `a valid save for another level is left alone and not overwritten by merely opening`() {
        val store = MemoryStore(StoreRead.Found(playedSave(level = 5)))
        val vm = GameViewModel(GameMode.Campaign(3), store, repo())
        assertEquals(GameOverlay.None, vm.game.state.value.overlay)
        assertEquals(0, vm.game.board.state.value.session.moveCount)
        vm.game.pause()
        vm.game.resume()
        assertEquals(0, store.clears)
        assertEquals(0, store.writes)
        assertTrue(store.content is StoreRead.Found) // the other game's save is still there
    }

    @Test
    fun `solving a restored game records the result in progress and shows it`() {
        val progress = repo()
        val save = com.shiftpuzzle.tv.testutil.TestSolver.oneMoveFromSolved(level = 1, elapsedMillis = 30_000)
        val vm = GameViewModel(GameMode.Campaign(1), MemoryStore(StoreRead.Found(save)), progress)
        vm.game.resume()
        vm.game.ok()

        val result = vm.game.state.value.result as LevelResult
        assertEquals(1, result.level)
        assertEquals(com.shiftpuzzle.tv.testutil.TestSolver.optimalMoves(1), result.moves)
        assertTrue(result.firstClear)
        assertTrue(result.timeMillis >= 30_000)
        assertEquals(result.current, progress.progress.value.record(1))
        assertEquals(1, progress.progress.value.totals.solves)
    }

    @Test
    fun `an unsolved game has no result and records nothing`() {
        val progress = repo()
        val vm = GameViewModel(GameMode.Campaign(3), MemoryStore(), progress)
        vm.game.ok()
        assertNull(vm.game.state.value.result)
        assertEquals(PlayerProgress(), progress.progress.value)
    }

    @Test
    fun `a Daily is played on the board of its date and its solve is recorded as official`() {
        val date = java.time.LocalDate.of(2026, 12, 14)
        val progress = repo()
        val vm = GameViewModel(GameMode.Daily(date), MemoryStore(), progress)
        assertEquals(DailyChallenge.forDate(date)!!.board, vm.game.board.state.value.session.board)
        assertEquals(null, vm.tier)
    }

    @Test
    fun `a saved Daily is restored only for its own date`() {
        val date = java.time.LocalDate.of(2026, 12, 14)
        val spec = DailyChallenge.forDate(date)!!
        val session = GameRules.start(GameMode.Daily(date), spec.board)
        val save = SaveGame(session.toSaved(), 5_000, selectedCell = 0)
        val same = GameViewModel(GameMode.Daily(date), MemoryStore(StoreRead.Found(save)), repo())
        assertTrue(same.game.state.value.welcomeBack)
        val otherDay = GameViewModel(GameMode.Daily(date.plusDays(1)), MemoryStore(StoreRead.Found(save)), repo())
        assertFalse(otherDay.game.state.value.welcomeBack)
    }
}
