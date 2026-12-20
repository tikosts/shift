package com.tigran.shift.domain

import com.tigran.shift.model.Board
import com.tigran.shift.model.Cell
import com.tigran.shift.model.Direction

/**
 * Live "star pace" while playing: the move limits for three and two stars from the board's minimum O and the
 * initial Manhattan distance D, and whether the current move count is still within them. Derived from [StarRules] so the
 * on-screen pace and the final rating can never disagree.
 */
data class StarPace(
    val moves: Int,
    val threeStarLimit: Int,
    val twoStarLimit: Int,
) {
    val onPaceForThree: Boolean get() = moves <= threeStarLimit
    val onPaceForTwo: Boolean get() = moves <= twoStarLimit

    /** Share of the three-star allowance already used, 0..1 (the pace bar). */
    val threeStarUsed: Float get() = (moves.toFloat() / threeStarLimit.coerceAtLeast(1)).coerceIn(0f, 1f)
}

fun StarRules.pace(moves: Int, initialDistance: Int, optimalMoves: Int): StarPace = StarPace(
    moves = moves,
    threeStarLimit = maxMovesForThreeStars(optimalMoves),
    twoStarLimit = maxMovesForTwoStars(initialDistance, optimalMoves),
)

/** What the status line under the board says about the selected cell (the design spec §5). */
sealed interface SelectionStatus {
    data object Solved : SelectionStatus
    data object Empty : SelectionStatus
    data class Movable(val value: Int, val direction: Direction) : SelectionStatus
    data class Blocked(val value: Int) : SelectionStatus
}

fun selectionStatus(board: Board, cell: Cell, solved: Boolean): SelectionStatus {
    if (solved) return SelectionStatus.Solved
    val value = board[cell]
    if (value == Board.EMPTY) return SelectionStatus.Empty
    val direction = PuzzleEngine.slideDirection(board, cell)
    return if (direction != null) SelectionStatus.Movable(value, direction) else SelectionStatus.Blocked(value)
}
