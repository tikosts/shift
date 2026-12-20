package com.tigran.shift.model

import java.time.LocalDate

/**
 * Difficulty tiers of the campaign (the product spec §4). "Master" (51+) is not part of v1.
 * [depths] are shuffle depths; [targetDistances] are the Manhattan distances D the catalog aims for,
 * so difficulty rises steadily (D is a difficulty signal, not the optimal solution length).
 */
enum class Tier(val label: String, val levels: IntRange, val depths: IntRange, val targetDistances: IntRange) {
    Beginner("Beginner", 1..5, 8..15, 6..12),
    Easy("Easy", 6..10, 16..25, 13..18),
    Normal("Normal", 11..20, 26..40, 19..25),
    Advanced("Advanced", 21..35, 41..60, 26..32),
    Expert("Expert", 36..50, 61..90, 33..38),
    ;

    companion object {
        fun of(level: Int): Tier =
            entries.firstOrNull { level in it.levels } ?: throw IllegalArgumentException("No tier for level $level")
    }
}

/**
 * A campaign level: its generated starting board, the initial Manhattan distance D, and the board's true
 * minimum [optimalMoves] (the fewest moves that solve it; three stars needs exactly that many or fewer).
 */
data class LevelSpec(
    val number: Int,
    val tier: Tier,
    val shuffleDepth: Int,
    val seed: Long,
    val board: Board,
    val initialDistance: Int,
    val optimalMoves: Int,
)

/** The Daily Challenge for one UTC date. [number] is "Daily #N". */
data class DailySpec(
    val date: LocalDate,
    val number: Int,
    val shuffleDepth: Int,
    val seed: Long,
    val board: Board,
    val initialDistance: Int,
    val optimalMoves: Int,
)

sealed interface GameMode {
    data class Campaign(val level: Int) : GameMode
    data class Daily(val date: LocalDate) : GameMode

    /** A timed gold bonus level, 1..5 (v1.2). Never saved as an unfinished game. */
    data class Bonus(val number: Int) : GameMode
}

/** One successful slide: the tile at [from] moved into the empty cell [to]. */
data class Move(val from: Cell, val to: Cell)

/**
 * An unfinished or just-solved game. Immutable; the rules in `domain.GameRules` return new copies.
 * [moves] is the full undo history; the move count is its size.
 */
data class GameSession(
    val mode: GameMode,
    val initialBoard: Board,
    val board: Board,
    val moves: List<Move>,
    /** Manhattan distance of [initialBoard], computed once when the game starts. */
    val initialDistance: Int,
) {
    val moveCount: Int get() = moves.size
    val isSolved: Boolean get() = board.isSolved
}
