package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import kotlin.math.abs

/**
 * Generates puzzles by reverse-shuffling the solved board with legal moves (the product spec §4), so every
 * result is solvable. Never immediately undoes the previous shuffle move when another move exists,
 * and keeps going past [depth] while the board is still solved.
 *
 * [depth] is the number of shuffle moves, not the optimal solution length.
 */
object PuzzleGenerator {

    fun generate(seed: Long, depth: Int): Board {
        require(depth >= 1) { "Shuffle depth must be at least 1, was $depth" }
        return shuffle(seed, depth).last()
    }

    /** A generated board with the seed that produced it and its Manhattan distance D. */
    data class Generated(val seed: Long, val board: Board, val distance: Int)

    /**
     * Generates one board per seed (all at [depth]) and keeps the one whose D is closest to
     * [targetDistance]. Ties prefer the lower D, then the earlier seed. Boards in [exclude] are skipped.
     * Returns null only if every candidate is excluded.
     */
    fun closestTo(
        targetDistance: Int,
        depth: Int,
        seeds: List<Long>,
        exclude: Set<Board> = emptySet(),
    ): Generated? = seeds
        .map { seed -> generate(seed, depth).let { Generated(seed, it, PuzzleEngine.manhattan(it)) } }
        .filter { it.board !in exclude }
        // minByOrNull keeps the first of equal keys, i.e. the earliest seed.
        .minByOrNull { abs(it.distance - targetDistance) * 2 + if (it.distance > targetDistance) 1 else 0 }

    /** Every board along the shuffle, starting with the solved board; exposed for tests. */
    internal fun shuffle(seed: Long, depth: Int): List<Board> {
        val random = ShiftRandom(seed)
        var board = Board.Solved
        var previousEmpty: Cell? = null
        val boards = mutableListOf(board)
        var step = 0
        while (step < depth || board.isSolved) {
            val candidates = PuzzleEngine.movableCells(board)
            val choices = candidates.filter { it != previousEmpty }.ifEmpty { candidates }
            val tile = choices[random.nextInt(choices.size)]
            previousEmpty = board.emptyCell
            board = checkNotNull(PuzzleEngine.slide(board, tile)) { "Generator chose an illegal move" }
            boards += board
            step++
        }
        return boards
    }
}
