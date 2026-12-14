package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRestorerTest {

    private val spec = LevelCatalog.level(7)!!

    private fun played(moves: Int = 3): com.shiftpuzzle.tv.model.GameSession {
        var s = GameRules.start(GameMode.Campaign(7), spec.board)
        repeat(moves) {
            val cell = PuzzleEngine.movableCells(s.board).first { it != s.moves.lastOrNull()?.to }
            s = (GameRules.slide(s, cell) as SlideOutcome.Moved).session
        }
        return s
    }

    private fun save(session: com.shiftpuzzle.tv.model.GameSession = played(), elapsed: Long = 42_000, selected: Int = 5) =
        SaveGame(session.toSaved(), elapsed, selected)

    @Test
    fun `a good save restores board, undo history, time and highlight`() {
        val session = played()
        val result = GameRestorer.restore(save(session, elapsed = 42_000, selected = 5))
        val restored = (result as RestoreResult.Restored).game
        assertEquals(session, restored.session)
        assertEquals(42_000L, restored.elapsedMillis)
        assertEquals(Cell(5), restored.selected)
    }

    @Test
    fun `negative time and an off-board highlight are rejected`() {
        assertTrue(GameRestorer.restore(save(elapsed = -1)) is RestoreResult.Invalid)
        assertTrue(GameRestorer.restore(save(selected = 16)) is RestoreResult.Invalid)
        assertTrue(GameRestorer.restore(save(selected = -1)) is RestoreResult.Invalid)
    }

    @Test
    fun `a tampered board is rejected`() {
        val saved = save()
        val tampered = saved.copy(session = saved.session.copy(board = saved.session.board.reversed()))
        assertTrue(GameRestorer.restore(tampered) is RestoreResult.Invalid)
    }

    @Test
    fun `a saved game that is already solved is rejected`() {
        val s = GameRules.start(GameMode.Campaign(7), spec.board)
        val solved = s.toSaved().copy(board = (1..15).toList() + 0, moves = emptyList())
        assertTrue(GameRestorer.restore(SaveGame(solved, 0, 0)) is RestoreResult.Invalid)
    }

    @Test
    fun `a save from a changed level board is rejected`() {
        val saved = save()
        val other = LevelCatalog.level(8)!!
        val wrong = saved.copy(session = saved.session.copy(initialBoard = other.board.toList()))
        assertTrue(GameRestorer.restore(wrong) is RestoreResult.Invalid)
    }
}
