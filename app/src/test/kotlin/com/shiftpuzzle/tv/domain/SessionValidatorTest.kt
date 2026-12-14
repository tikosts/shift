package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.model.GameSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SessionValidatorTest {

    private val spec = LevelCatalog.level(7)!!

    /** A real game on level 7 with three moves played, converted to saved form. */
    private fun played(): GameSession {
        var s = GameRules.start(GameMode.Campaign(7), spec.board)
        repeat(3) {
            // Any movable tile except the one just moved, so the three moves don't cancel out.
            val cell = PuzzleEngine.movableCells(s.board).first { it != s.moves.lastOrNull()?.to }
            s = (GameRules.slide(s, cell) as SlideOutcome.Moved).session
        }
        return s
    }

    private fun GameSession.toSaved() = SavedSession(
        mode = mode,
        initialBoard = initialBoard.toList(),
        board = board.toList(),
        moves = moves.map { it.from.index to it.to.index },
        initialDistance = initialDistance,
    )

    private fun assertInvalid(saved: SavedSession) {
        val result = SessionValidator.validate(saved)
        assertTrue("expected invalid, got $result", result is Validation.Invalid)
    }

    @Test
    fun `a consistent save restores the exact session including undo history`() {
        val session = played()
        val result = SessionValidator.validate(session.toSaved())
        assertEquals(Validation.Valid(session), result)
        val restored = (result as Validation.Valid).session
        assertEquals(session.moveCount, restored.moveCount)
        assertEquals(session.initialBoard, GameRules.undo(GameRules.undo(GameRules.undo(restored)!!)!!)!!.board)
    }

    @Test
    fun `a fresh game with no moves is valid`() {
        val session = GameRules.start(GameMode.Campaign(7), spec.board)
        assertTrue(SessionValidator.validate(session.toSaved()) is Validation.Valid)
    }

    @Test
    fun `daily saves are checked against that date's board`() {
        val date = LocalDate.of(2026, 12, 14)
        val daily = DailyChallenge.forDate(date)!!
        val session = GameRules.start(GameMode.Daily(date), daily.board)
        assertTrue(SessionValidator.validate(session.toSaved()) is Validation.Valid)
        assertInvalid(session.toSaved().copy(mode = GameMode.Daily(date.plusDays(1))))
        assertInvalid(session.toSaved().copy(mode = GameMode.Daily(LocalDate.of(2020, 1, 1))))
    }

    @Test
    fun `corrupt boards are rejected`() {
        val saved = played().toSaved()
        assertInvalid(saved.copy(board = List(16) { 0 }))
        assertInvalid(saved.copy(initialBoard = (1..16).toList()))
        assertInvalid(saved.copy(board = saved.board.dropLast(1)))
    }

    @Test
    fun `mismatched distance, level or history is rejected`() {
        val saved = played().toSaved()
        assertInvalid(saved.copy(initialDistance = saved.initialDistance + 1))
        assertInvalid(saved.copy(mode = GameMode.Campaign(8)))
        assertInvalid(saved.copy(mode = GameMode.Campaign(51)))
        assertInvalid(saved.copy(moves = saved.moves.dropLast(1)))
        assertInvalid(saved.copy(moves = saved.moves + (0 to 15)))
        assertInvalid(saved.copy(moves = listOf(99 to 0)))
    }
}
