package com.shiftpuzzle.tv.ui.game

import com.shiftpuzzle.tv.domain.SelectionStatus
import com.shiftpuzzle.tv.domain.selectionStatus
import com.shiftpuzzle.tv.model.Direction

/** Where D-pad focus is on the gameplay screen (the board is one focus target; the others are the action buttons). */
enum class GameFocus { Board, Undo, Restart, Pause }

enum class StatusTone { Normal, Warning, Success }

/** The line under the board (the design spec §5). Never colour alone: [tone] only tints the words. */
data class StatusMessage(val text: String, val tone: StatusTone = StatusTone.Normal)

/** The arrow glyph for a slide direction, as used in hints and tile prompts. */
fun Direction.arrow(): String = when (this) {
    Direction.Up -> "▲"
    Direction.Down -> "▼"
    Direction.Left -> "◀"
    Direction.Right -> "▶"
}

/**
 * What the status line says right now: an invalid press wins, then "Solved", then a description of
 * whatever has focus (the selected cell, or an action button).
 */
fun statusMessage(focus: GameFocus, board: BoardUiState): StatusMessage {
    board.invalid?.let { press ->
        val value = board.board[press.cell]
        return StatusMessage(
            "Tile $value can't move · only tiles next to the empty space slide",
            StatusTone.Warning,
        )
    }
    if (board.solved) return StatusMessage("✓ Solved", StatusTone.Success)
    return when (focus) {
        GameFocus.Board -> when (val status = selectionStatus(board.board, board.selected, board.solved)) {
            SelectionStatus.Solved -> StatusMessage("✓ Solved", StatusTone.Success)
            SelectionStatus.Empty -> StatusMessage("Empty space · highlight a tile next to it")
            is SelectionStatus.Movable ->
                StatusMessage("Tile ${status.value} · press OK to slide ${status.direction.arrow()}")
            is SelectionStatus.Blocked -> StatusMessage("Tile ${status.value} · not next to the empty space")
        }
        GameFocus.Undo ->
            StatusMessage(if (board.canUndo()) "Undo your last move" else "Nothing to undo yet")
        GameFocus.Restart -> StatusMessage("Return to the starting layout")
        GameFocus.Pause -> StatusMessage("Pause the game")
    }
}

/** "1 move", "7 moves". */
fun moveCountText(count: Int): String = if (count == 1) "1 move" else "$count moves"

/** Toast wording (the design spec §7). */
fun ToastKind.text(): String = when (this) {
    ToastKind.NothingToUndo -> "Nothing to undo yet"
    ToastKind.AlreadyAtStart -> "Already at the starting layout"
}
