package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.Tier

/** One stop on the Levels path: a campaign level, or the gold bonus that follows a chapter (v1.2). */
sealed interface PathItem {
    data class Level(val number: Int) : PathItem
    data class Bonus(val number: Int) : PathItem

    /** The chapter this stop belongs to; a bonus belongs to the tier it follows. */
    val tier: Tier
        get() = when (this) {
            is Level -> Tier.of(number)
            is Bonus -> BonusConfig.of(number).after
        }
}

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

    // ---- Items: levels and gold bonus nodes in play order (… 4, 5, Bonus 1, 6 …) ----

    /** Every stop in order: the levels, with bonus k right after the last level of its tier. */
    val items: List<PathItem> by lazy {
        buildList {
            (1..LevelCatalog.LEVEL_COUNT).forEach { level ->
                add(PathItem.Level(level))
                BonusConfig.all.firstOrNull { it.after.levels.last == level }?.let { add(PathItem.Bonus(it.number)) }
            }
        }
    }

    /**
     * Left/Right step through [items] (levels and bonuses) across pages; Up/Down jump to the first level of the
     * previous/next chapter, where a bonus counts as part of its own chapter. Nothing wraps.
     */
    fun move(item: PathItem, direction: Direction): PathItem {
        val index = items.indexOf(item)
        return when (direction) {
            Direction.Right -> items.getOrElse(index + 1) { item }
            Direction.Left -> items.getOrElse(index - 1) { item }
            Direction.Up -> Tier.entries.getOrNull(item.tier.ordinal - 1)?.let { PathItem.Level(it.levels.first) } ?: item
            Direction.Down -> Tier.entries.getOrNull(item.tier.ordinal + 1)?.let { PathItem.Level(it.levels.first) } ?: item
        }
    }

    /** The page of ten levels that shows [item]; a bonus sits on the page of the level it follows. */
    fun page(item: PathItem): Int = when (item) {
        is PathItem.Level -> page(item.number)
        is PathItem.Bonus -> page(BonusConfig.of(item.number).after.levels.last)
    }

    /** What [page] shows, in order: its ten levels plus any bonus that follows one of them (10 to 12 nodes). */
    fun pageItems(page: Int): List<PathItem> = items.filter { page(it) == page }

    /** A tier is "active" (shown in its colour) once any of its levels is solved or its first level is open. */
    fun isActive(progress: PlayerProgress, tier: Tier): Boolean =
        progress.solvedIn(tier) > 0 || progress.isUnlocked(tier.levels.first)
}
