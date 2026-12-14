package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.model.GameSession
import com.shiftpuzzle.tv.model.Move

sealed interface SlideOutcome {
    /** The tile moved; [solved] is true if this move completed the puzzle. */
    data class Moved(val session: GameSession, val move: Move, val solved: Boolean) : SlideOutcome

    /** Nothing changed: the cell isn't next to the empty space, is empty, or the game is already solved. */
    data object Rejected : SlideOutcome
}

/** Game actions on an immutable [GameSession]. Illegal actions never change the session. */
object GameRules {

    fun start(mode: GameMode, board: Board): GameSession {
        require(!board.isSolved) { "A game can't start on a solved board" }
        return GameSession(
            mode = mode,
            initialBoard = board,
            board = board,
            moves = emptyList(),
            initialDistance = PuzzleEngine.manhattan(board),
        )
    }

    fun slide(session: GameSession, cell: Cell): SlideOutcome {
        if (session.isSolved) return SlideOutcome.Rejected
        val move = PuzzleEngine.moveFor(session.board, cell) ?: return SlideOutcome.Rejected
        val board = PuzzleEngine.apply(session.board, move) ?: return SlideOutcome.Rejected
        val next = session.copy(board = board, moves = session.moves + move)
        return SlideOutcome.Moved(next, move, solved = board.isSolved)
    }

    /** Reverses the last move (one less move); null if there is nothing to undo or the game is solved. */
    fun undo(session: GameSession): GameSession? {
        if (session.isSolved) return null
        val last = session.moves.lastOrNull() ?: return null
        val board = checkNotNull(PuzzleEngine.apply(session.board, Move(from = last.to, to = last.from))) {
            "Undo history doesn't match the board"
        }
        return session.copy(board = board, moves = session.moves.dropLast(1))
    }

    fun canUndo(session: GameSession): Boolean = !session.isSolved && session.moves.isNotEmpty()

    /** Back to the starting board with no moves and no undo history. */
    fun restart(session: GameSession): GameSession = session.copy(board = session.initialBoard, moves = emptyList())

    /** The cell the highlight starts on: a tile next to the empty cell (the product spec §14.4). */
    fun initialSelection(board: Board): Cell = PuzzleEngine.movableCells(board).first()
}
