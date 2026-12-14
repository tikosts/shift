package com.shiftpuzzle.tv.ui.game

import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.GameMode
import org.junit.Assert.assertEquals
import org.junit.Test

class GameStatusTest {

    // Empty at (2,2); 7 (1,2) can slide down; 1 (0,0) cannot move.
    private val board = Board.of(
        1, 2, 3, 4,
        5, 6, 7, 8,
        9, 10, 0, 11,
        13, 14, 15, 12,
    )

    private fun state(selected: Cell, board: Board = this.board, invalid: InvalidPress? = null) =
        BoardUiState(GameRules.start(GameMode.Campaign(1), board), selected, invalid)

    @Test
    fun `board focus describes the selected cell`() {
        assertEquals(
            StatusMessage("Tile 7 · press OK to slide ▼"),
            statusMessage(GameFocus.Board, state(Cell.at(1, 2))),
        )
        assertEquals(
            StatusMessage("Tile 1 · not next to the empty space"),
            statusMessage(GameFocus.Board, state(Cell.at(0, 0))),
        )
        assertEquals(
            StatusMessage("Empty space · highlight a tile next to it"),
            statusMessage(GameFocus.Board, state(Cell.at(2, 2))),
        )
    }

    @Test
    fun `an invalid press explains the rule as a warning and wins over the selection text`() {
        val message = statusMessage(GameFocus.Board, state(Cell.at(0, 0), invalid = InvalidPress(Cell.at(0, 0), 1)))
        assertEquals("Tile 1 can't move · only tiles next to the empty space slide", message.text)
        assertEquals(StatusTone.Warning, message.tone)
    }

    @Test
    fun `action buttons describe themselves`() {
        val s = state(Cell.at(1, 2))
        assertEquals("Nothing to undo yet", statusMessage(GameFocus.Undo, s).text)
        assertEquals("Return to the starting layout", statusMessage(GameFocus.Restart, s).text)
        assertEquals("Pause the game", statusMessage(GameFocus.Pause, s).text)
    }

    @Test
    fun `undo offers itself once there is a move to undo`() {
        val moved = (GameRules.slide(GameRules.start(GameMode.Campaign(1), board), Cell.at(1, 2))
            as com.shiftpuzzle.tv.domain.SlideOutcome.Moved).session
        val s = BoardUiState(moved, Cell.at(1, 2))
        assertEquals("Undo your last move", statusMessage(GameFocus.Undo, s).text)
    }

    @Test
    fun `move counts are pluralised`() {
        assertEquals("0 moves", moveCountText(0))
        assertEquals("1 move", moveCountText(1))
        assertEquals("2 moves", moveCountText(2))
    }
}
