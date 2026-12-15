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
        return shuffleToLast(seed, depth)
    }

    /**
     * Same walk as [shuffle] (identical random draws, so identical boards) but on a bare array with no
     * per-move allocation: the campaign catalog runs this thousands of times and must stay fast on slow TVs.
     * [PuzzleGeneratorTest] checks it against [shuffle].
     */
    private fun shuffleToLast(seed: Long, depth: Int): Board {
        val random = ShiftRandom(seed)
        val cells = IntArray(Board.CELLS) { if (it == Board.CELLS - 1) Board.EMPTY else it + 1 }
        val adjacent = IntArray(DIRECTIONS)
        val choices = IntArray(DIRECTIONS)
        var empty = Board.CELLS - 1
        var previousEmpty = -1
        var step = 0
        while (step < depth || isSolved(cells)) {
            val row = empty / Board.SIZE
            val column = empty % Board.SIZE
            var count = 0
            // Same order as PuzzleEngine.neighbours: Up, Down, Left, Right.
            if (row > 0) adjacent[count++] = empty - Board.SIZE
            if (row < Board.SIZE - 1) adjacent[count++] = empty + Board.SIZE
            if (column > 0) adjacent[count++] = empty - 1
            if (column < Board.SIZE - 1) adjacent[count++] = empty + 1
            var allowed = 0
            for (i in 0 until count) if (adjacent[i] != previousEmpty) choices[allowed++] = adjacent[i]
            val tile = if (allowed > 0) choices[random.nextInt(allowed)] else adjacent[random.nextInt(count)]
            cells[empty] = cells[tile]
            cells[tile] = Board.EMPTY
            previousEmpty = empty
            empty = tile
            step++
        }
        return Board.of(cells.toList())
    }

    private fun isSolved(cells: IntArray): Boolean {
        if (cells[Board.CELLS - 1] != Board.EMPTY) return false
        for (i in 0 until Board.CELLS - 1) if (cells[i] != i + 1) return false
        return true
    }

    private const val DIRECTIONS = 4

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
