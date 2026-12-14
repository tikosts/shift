package com.shiftpuzzle.tv.testutil

import com.shiftpuzzle.tv.domain.DailyChallenge
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.PuzzleEngine
import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.SlideOutcome
import com.shiftpuzzle.tv.domain.toSaved
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.model.Move
import java.time.LocalDate

/** Optimal solutions by IDA* with the Manhattan heuristic, for tests only. */
object TestSolver {
    fun solution(start: Board): List<Move> {
        val path = ArrayList<Move>()
        var bound = PuzzleEngine.manhattan(start)
        while (true) {
            val result = search(start, 0, bound, null, path)
            if (result == FOUND) return path.toList()
            check(result != Int.MAX_VALUE) { "No solution" }
            bound = result
        }
    }

    private const val FOUND = -1

    private fun search(board: Board, cost: Int, bound: Int, previous: Move?, path: ArrayList<Move>): Int {
        val estimate = cost + PuzzleEngine.manhattan(board)
        if (estimate > bound) return estimate
        if (board.isSolved) return FOUND
        var minimum = Int.MAX_VALUE
        for (cell in PuzzleEngine.movableCells(board)) {
            val move = PuzzleEngine.moveFor(board, cell) ?: continue
            if (previous != null && move.from == previous.to && move.to == previous.from) continue // no immediate undo
            val next = PuzzleEngine.apply(board, move) ?: continue
            path += move
            val result = search(next, cost + 1, bound, move, path)
            if (result == FOUND) return FOUND
            path.removeAt(path.lastIndex)
            if (result < minimum) minimum = result
        }
        return minimum
    }

    /** A saved game one slide from solved, with the highlight on the tile that finishes it. */
    fun oneMoveFromSolved(mode: GameMode, startBoard: Board, elapsedMillis: Long = 30_000): SaveGame {
        val path = solution(startBoard)
        var session = GameRules.start(mode, startBoard)
        for (move in path.dropLast(1)) {
            session = (GameRules.slide(session, move.from) as SlideOutcome.Moved).session
        }
        return SaveGame(session.toSaved(), elapsedMillis, selectedCell = path.last().from.index)
    }

    fun oneMoveFromSolved(level: Int, elapsedMillis: Long = 30_000): SaveGame =
        oneMoveFromSolved(GameMode.Campaign(level), LevelCatalog.level(level)!!.board, elapsedMillis)

    fun dailyOneMoveFromSolved(date: LocalDate, elapsedMillis: Long = 30_000): SaveGame =
        oneMoveFromSolved(GameMode.Daily(date), DailyChallenge.forDate(date)!!.board, elapsedMillis)

    /** Moves in an optimal solution of [level]. */
    fun optimalMoves(level: Int): Int = solution(LevelCatalog.level(level)!!.board).size

    fun optimalDailyMoves(date: LocalDate): Int = solution(DailyChallenge.forDate(date)!!.board).size
}
