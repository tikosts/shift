package com.shiftpuzzle.tv.testutil

import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.PuzzleEngine
import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.SlideOutcome
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.toSaved
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.model.Move

/** Breadth-first shortest solution, for tests only (fine for the small boards of the first levels). */
object TestSolver {
    fun solution(start: Board): List<Move> {
        if (start.isSolved) return emptyList()
        val parent = HashMap<Board, Pair<Board, Move>>()
        val seen = HashSet<Board>().apply { add(start) }
        val queue = ArrayDeque<Board>().apply { add(start) }
        while (queue.isNotEmpty()) {
            val board = queue.removeFirst()
            for (cell in PuzzleEngine.movableCells(board)) {
                val move = PuzzleEngine.moveFor(board, cell) ?: continue
                val next = PuzzleEngine.apply(board, move) ?: continue
                if (!seen.add(next)) continue
                parent[next] = board to move
                if (next.isSolved) {
                    val path = ArrayList<Move>()
                    var cursor = next
                    while (cursor != start) {
                        val (before, m) = parent.getValue(cursor)
                        path += m
                        cursor = before
                    }
                    return path.reversed()
                }
                queue.add(next)
            }
        }
        error("No solution found")
    }

    /**
     * A saved game on [level] that is one slide from solved, highlight on the tile that finishes it:
     * pressing OK once solves the puzzle in an optimal number of moves.
     */
    fun oneMoveFromSolved(level: Int, elapsedMillis: Long = 30_000): SaveGame {
        val spec = LevelCatalog.level(level)!!
        val path = solution(spec.board)
        var session = GameRules.start(GameMode.Campaign(level), spec.board)
        for (move in path.dropLast(1)) {
            session = (GameRules.slide(session, move.from) as SlideOutcome.Moved).session
        }
        return SaveGame(session.toSaved(), elapsedMillis, selectedCell = path.last().from.index)
    }

    /** Moves in an optimal solution of [level]. */
    fun optimalMoves(level: Int): Int = solution(LevelCatalog.level(level)!!.board).size
}
