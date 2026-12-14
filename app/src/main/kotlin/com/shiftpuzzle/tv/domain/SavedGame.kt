package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.GameSession

/**
 * An unfinished game as stored: the board data ([SavedSession]) plus the play time so far and the
 * highlighted cell. Time is the accumulated active time from the monotonic clock, never a timestamp.
 */
data class SaveGame(
    val session: SavedSession,
    val elapsedMillis: Long,
    val selectedCell: Int,
)

fun GameSession.toSaved() = SavedSession(
    mode = mode,
    initialBoard = initialBoard.toList(),
    board = board.toList(),
    moves = moves.map { it.from.index to it.to.index },
    initialDistance = initialDistance,
)

/** A saved game that passed [SessionValidator] and is ready to play. */
data class RestoredGame(val session: GameSession, val elapsedMillis: Long, val selected: Cell)

sealed interface RestoreResult {
    data class Restored(val game: RestoredGame) : RestoreResult
    data class Invalid(val reason: String) : RestoreResult
}

/** Turns stored data back into a playable game, or says why it can't be trusted. */
object GameRestorer {
    fun restore(save: SaveGame): RestoreResult {
        if (save.elapsedMillis < 0) return RestoreResult.Invalid("negative play time")
        if (save.selectedCell !in 0 until com.shiftpuzzle.tv.model.Board.CELLS) {
            return RestoreResult.Invalid("selected cell off the board")
        }
        return when (val result = SessionValidator.validate(save.session)) {
            is Validation.Invalid -> RestoreResult.Invalid(result.reason)
            is Validation.Valid -> {
                if (result.session.isSolved) return RestoreResult.Invalid("saved game is already solved")
                RestoreResult.Restored(RestoredGame(result.session, save.elapsedMillis, Cell(save.selectedCell)))
            }
        }
    }
}
