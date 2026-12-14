package com.shiftpuzzle.tv.model

import java.time.LocalDate

/** Difficulty tiers of the campaign (the product spec §4). "Master" (51+) is not part of v1. */
enum class Tier(val label: String, val levels: IntRange, val depths: IntRange) {
    Beginner("Beginner", 1..5, 8..15),
    Easy("Easy", 6..10, 16..25),
    Normal("Normal", 11..20, 26..40),
    Advanced("Advanced", 21..35, 41..60),
    Expert("Expert", 36..50, 61..90),
    ;

    companion object {
        fun of(level: Int): Tier =
            entries.firstOrNull { level in it.levels } ?: throw IllegalArgumentException("No tier for level $level")
    }
}

/** A campaign level: its generated starting board and the initial Manhattan distance D. */
data class LevelSpec(
    val number: Int,
    val tier: Tier,
    val shuffleDepth: Int,
    val seed: Long,
    val board: Board,
    val initialDistance: Int,
)

/** The Daily Challenge for one UTC date. [number] is "Daily #N". */
data class DailySpec(
    val date: LocalDate,
    val number: Int,
    val shuffleDepth: Int,
    val seed: Long,
    val board: Board,
    val initialDistance: Int,
)

sealed interface GameMode {
    data class Campaign(val level: Int) : GameMode
    data class Daily(val date: LocalDate) : GameMode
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
