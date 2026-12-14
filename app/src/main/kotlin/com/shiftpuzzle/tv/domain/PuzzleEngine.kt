package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.Move
import kotlin.math.abs

/** Pure sliding-puzzle rules. A numbered tile may move only into the orthogonally adjacent empty cell. */
object PuzzleEngine {

    /** Cells orthogonally adjacent to [cell], in Up, Down, Left, Right order. */
    fun neighbours(cell: Cell): List<Cell> = Direction.entries.mapNotNull(cell::neighbour)

    /** Cells holding a tile that can slide right now. */
    fun movableCells(board: Board): List<Cell> = neighbours(board.emptyCell)

    fun canSlide(board: Board, cell: Cell): Boolean = slideDirection(board, cell) != null

    /** The direction the tile at [cell] would travel, or null if it can't move (or [cell] is empty). */
    fun slideDirection(board: Board, cell: Cell): Direction? =
        if (cell == board.emptyCell) null else Direction.entries.firstOrNull { cell.neighbour(it) == board.emptyCell }

    /** The move sliding the tile at [cell] into the empty cell, or null if that is illegal. */
    fun moveFor(board: Board, cell: Cell): Move? =
        if (canSlide(board, cell)) Move(from = cell, to = board.emptyCell) else null

    /** Applies a legal [move]; returns null (and changes nothing) if it isn't legal on [board]. */
    fun apply(board: Board, move: Move): Board? =
        if (move.to == board.emptyCell && canSlide(board, move.from)) board.swap(move.from, move.to) else null

    /** Slides the tile at [cell]; null if illegal. */
    fun slide(board: Board, cell: Cell): Board? = moveFor(board, cell)?.let { apply(board, it) }

    /** Sum over tiles 1..15 of |row − homeRow| + |column − homeColumn|. The empty cell is excluded. */
    fun manhattan(board: Board): Int = Cell.all.sumOf { cell ->
        val value = board[cell]
        if (value == Board.EMPTY) {
            0
        } else {
            val home = Board.homeOf(value)
            abs(cell.row - home.row) + abs(cell.column - home.column)
        }
    }

    /**
     * Whether [board] can reach the solved board by legal slides (4×4 parity rule): the inversion count
     * plus the empty cell's row counted from the bottom (1-based) must be odd.
     * Used to validate saved data; generated boards are solvable by construction.
     */
    fun isSolvable(board: Board): Boolean {
        val tiles = board.toList().filter { it != Board.EMPTY }
        var inversions = 0
        for (i in tiles.indices) for (j in i + 1 until tiles.size) if (tiles[i] > tiles[j]) inversions++
        val emptyRowFromBottom = Board.SIZE - board.emptyCell.row
        return (inversions + emptyRowFromBottom) % 2 == 1
    }
}
