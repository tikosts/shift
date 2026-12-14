package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Direction

/** Result of a D-pad press on the board. D-pad presses only ever move the selection, never a tile. */
sealed interface BoardNavigation {
    data class Select(val cell: Cell) : BoardNavigation

    /** At the board edge in that direction: nothing happens (no wrap). */
    data object Stay : BoardNavigation

    /** Right from column 4: focus leaves for the action column, entering beside [row]. */
    data class ExitRight(val row: Int) : BoardNavigation
}

object BoardNavigator {
    fun move(from: Cell, direction: Direction): BoardNavigation {
        from.neighbour(direction)?.let { return BoardNavigation.Select(it) }
        return if (direction == Direction.Right) BoardNavigation.ExitRight(from.row) else BoardNavigation.Stay
    }
}

/** A board action that changes the puzzle. D-pad navigation is not an action and is never buffered. */
sealed interface BoardAction {
    /** OK on [cell]: the cell selected when OK was pressed. */
    data class Ok(val cell: Cell) : BoardAction
    data object Undo : BoardAction
}

/**
 * One-press buffer for tile animations (the product spec §14.6). While a slide animates, the first OK/Undo
 * is held and the rest are dropped; when the slide ends the held action runs. Immutable.
 */
data class InputBuffer(val animating: Boolean = false, val pending: BoardAction? = null) {

    /** A press arrived. Returns the new buffer and the action to run now (null if held or dropped). */
    fun press(action: BoardAction): Pair<InputBuffer, BoardAction?> = when {
        !animating -> this to action
        pending == null -> copy(pending = action) to null
        else -> this to null
    }

    /** An action started an animation. */
    fun started(): InputBuffer = copy(animating = true)

    /** The animation ended. Returns the cleared buffer and the held action to run now, if any. */
    fun finished(): Pair<InputBuffer, BoardAction?> = InputBuffer() to pending

    /** Drops anything held (e.g. after the solving move or a restart). */
    fun cleared(): InputBuffer = InputBuffer()
}

/** Screen-reader description of the selected cell, e.g. "Tile 8, row 2, column 3, can slide right". */
fun describeCell(board: Board, cell: Cell): String {
    val value = board[cell]
    val position = "row ${cell.row + 1}, column ${cell.column + 1}"
    if (value == Board.EMPTY) return "Empty space, $position"
    val direction = PuzzleEngine.slideDirection(board, cell)
    return if (direction != null) {
        "Tile $value, $position, can slide ${direction.name.lowercase()}"
    } else {
        "Tile $value, $position, not next to the empty space"
    }
}
