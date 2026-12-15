package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.model.GameSession
import com.shiftpuzzle.tv.model.Move

/**
 * Raw saved-game data as read from storage, before it is trusted. The data layer (M5) maps its
 * stored format to this and only restores a game if [SessionValidator.validate] accepts it.
 */
data class SavedSession(
    val mode: GameMode,
    val initialBoard: List<Int>,
    val board: List<Int>,
    /** Undo history as (from, to) cell index pairs. */
    val moves: List<Pair<Int, Int>>,
    val initialDistance: Int,
)

sealed interface Validation {
    data class Valid(val session: GameSession) : Validation
    data class Invalid(val reason: String) : Validation
}

/**
 * Accepts a saved game only if it is internally consistent: valid boards, a solvable unsolved start,
 * the stored D matching the start, and an undo history that replays legally from the start to the
 * stored board. Campaign starts must equal the catalog board for that level in this ruleset.
 */
object SessionValidator {

    fun validate(saved: SavedSession): Validation {
        if (!Board.isPermutation(saved.initialBoard)) return invalid("initial board is not 0..15")
        if (!Board.isPermutation(saved.board)) return invalid("current board is not 0..15")
        val initial = Board.of(saved.initialBoard)
        val current = Board.of(saved.board)
        if (initial.isSolved) return invalid("initial board is already solved")
        if (!PuzzleEngine.isSolvable(initial)) return invalid("initial board is unsolvable")
        if (saved.initialDistance != PuzzleEngine.manhattan(initial)) return invalid("stored D doesn't match")

        when (val mode = saved.mode) {
            is GameMode.Campaign -> {
                val spec = LevelCatalog.level(mode.level) ?: return invalid("unknown level ${mode.level}")
                if (spec.board != initial) return invalid("level ${mode.level} board changed")
            }
            is GameMode.Daily -> {
                val spec = DailyChallenge.forDate(mode.date) ?: return invalid("daily ${mode.date} unavailable")
                if (spec.board != initial) return invalid("daily ${mode.date} board changed")
            }
            is GameMode.Bonus -> return invalid("a gold bonus attempt is never saved")
        }

        val moves = ArrayList<Move>(saved.moves.size)
        var board = initial
        for ((index, pair) in saved.moves.withIndex()) {
            val (from, to) = pair
            if (from !in 0 until Board.CELLS || to !in 0 until Board.CELLS) return invalid("move $index off the board")
            val move = Move(Cell(from), Cell(to))
            board = PuzzleEngine.apply(board, move) ?: return invalid("move $index is illegal")
            moves += move
            if (board.isSolved && index != saved.moves.lastIndex) return invalid("moves continue after solving")
        }
        if (board != current) return invalid("history doesn't lead to the saved board")

        return Validation.Valid(
            GameSession(
                mode = saved.mode,
                initialBoard = initial,
                board = current,
                moves = moves,
                initialDistance = saved.initialDistance,
            ),
        )
    }

    private fun invalid(reason: String) = Validation.Invalid(reason)
}
