package com.tigran.shift.domain

import com.tigran.shift.model.Board

/**
 * The true minimum number of moves that solves a board: IDA* with the Manhattan distance plus linear
 * conflicts, both admissible, so the first solution found is optimal. Pure and allocation-light.
 *
 * Used for the Daily Challenge, whose board is only known on the day. The 50 campaign minimums are stored
 * in [LevelCatalog] and checked against this solver in a unit test.
 */
object OptimalSolver {
    private const val SIZE = 4
    private const val CELLS = 16

    /** Fewest slides that solve [board]. Boards built by legal moves from the solved board always have an answer. */
    fun minimumMoves(board: Board): Int = Search(board.toList().toIntArray()).solve()

    private class Search(private val cells: IntArray) {
        private var blank = cells.indexOf(0)
        private var bound = 0

        fun solve(): Int {
            bound = heuristic()
            while (true) {
                val result = search(0, -1)
                if (result == FOUND) return bound
                check(result != Int.MAX_VALUE) { "No solution" }
                bound = result
            }
        }

        private fun search(cost: Int, previousBlank: Int): Int {
            val h = heuristic()
            if (cost + h > bound) return cost + h
            if (h == 0) return FOUND
            var minimum = Int.MAX_VALUE
            for (step in STEPS) {
                val next = blank + step
                if (next < 0 || next >= CELLS || next == previousBlank) continue
                if (step == 1 && blank % SIZE == SIZE - 1) continue
                if (step == -1 && blank % SIZE == 0) continue
                val old = blank
                cells[old] = cells[next]
                cells[next] = 0
                blank = next
                val result = search(cost + 1, old)
                blank = old
                cells[next] = cells[old]
                cells[old] = 0
                if (result == FOUND) return FOUND
                if (result < minimum) minimum = result
            }
            return minimum
        }

        private fun heuristic(): Int {
            var h = 0
            for (i in 0 until CELLS) {
                val tile = cells[i]
                if (tile == 0) continue
                h += kotlin.math.abs(i / SIZE - (tile - 1) / SIZE) + kotlin.math.abs(i % SIZE - (tile - 1) % SIZE)
            }
            val line = IntArray(SIZE)
            for (r in 0 until SIZE) {
                for (c in 0 until SIZE) {
                    val tile = cells[r * SIZE + c]
                    line[c] = if (tile != 0 && (tile - 1) / SIZE == r) (tile - 1) % SIZE else -1
                }
                h += conflicts(line)
            }
            for (c in 0 until SIZE) {
                for (r in 0 until SIZE) {
                    val tile = cells[r * SIZE + c]
                    line[r] = if (tile != 0 && (tile - 1) % SIZE == c) (tile - 1) / SIZE else -1
                }
                h += conflicts(line)
            }
            return h
        }

        /** Linear conflict of one line: 2 moves for each tile that must leave the line so the rest can pass. */
        private fun conflicts(line: IntArray): Int {
            val conflict = Array(SIZE) { BooleanArray(SIZE) }
            val degree = IntArray(SIZE)
            for (i in 0 until SIZE) {
                if (line[i] < 0) continue
                for (j in i + 1 until SIZE) {
                    if (line[j] >= 0 && line[i] > line[j]) {
                        conflict[i][j] = true
                        conflict[j][i] = true
                        degree[i]++
                        degree[j]++
                    }
                }
            }
            var removed = 0
            while (true) {
                var worst = -1
                var worstDegree = 0
                for (i in 0 until SIZE) if (degree[i] > worstDegree) { worstDegree = degree[i]; worst = i }
                if (worst < 0) return 2 * removed
                removed++
                for (j in 0 until SIZE) {
                    if (conflict[worst][j]) {
                        conflict[worst][j] = false
                        conflict[j][worst] = false
                        degree[j]--
                    }
                }
                degree[worst] = 0
            }
        }
    }

    private const val FOUND = -1
    private val STEPS = intArrayOf(-4, 4, -1, 1)
}
