package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.Tier

/**
 * Navigation on the Levels path (the design spec §5): Left/Right walk one level at a time across page
 * boundaries; Up/Down jump to the first level of the previous/next tier. Nothing wraps.
 */
object LevelsPath {
    const val PAGE_SIZE = 10

    fun move(level: Int, direction: Direction): Int {
        val last = LevelCatalog.LEVEL_COUNT
        return when (direction) {
            Direction.Right -> (level + 1).coerceAtMost(last)
            Direction.Left -> (level - 1).coerceAtLeast(1)
            Direction.Up -> Tier.entries.getOrNull(Tier.of(level).ordinal - 1)?.levels?.first ?: level
            Direction.Down -> Tier.entries.getOrNull(Tier.of(level).ordinal + 1)?.levels?.first ?: level
        }
    }

    /** Zero-based page of ten levels that contains [level]. */
    fun page(level: Int): Int = (level - 1) / PAGE_SIZE

    fun pageLevels(page: Int): IntRange {
        val first = page * PAGE_SIZE + 1
        return first..(first + PAGE_SIZE - 1).coerceAtMost(LevelCatalog.LEVEL_COUNT)
    }

    /** The tiers that have at least one level on [page], in order. */
    fun tiersOnPage(page: Int): List<Tier> {
        val levels = pageLevels(page)
        return Tier.entries.filter { it.levels.first <= levels.last && it.levels.last >= levels.first }
    }

    /** A tier is "active" (shown in its colour) once any of its levels is solved or its first level is open. */
    fun isActive(progress: PlayerProgress, tier: Tier): Boolean =
        progress.solvedIn(tier) > 0 || progress.isUnlocked(tier.levels.first)
}
