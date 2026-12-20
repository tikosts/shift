package com.tigran.shift.domain

import com.tigran.shift.model.Direction
import com.tigran.shift.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelsPathTest {

    @Test
    fun `left and right walk one level and stop at the ends`() {
        assertEquals(6, LevelsPath.move(5, Direction.Right))
        assertEquals(4, LevelsPath.move(5, Direction.Left))
        assertEquals(1, LevelsPath.move(1, Direction.Left))
        assertEquals(50, LevelsPath.move(50, Direction.Right))
    }

    @Test
    fun `walking crosses the page boundary`() {
        assertEquals(0, LevelsPath.page(10))
        assertEquals(1, LevelsPath.page(LevelsPath.move(10, Direction.Right)))
    }

    @Test
    fun `up and down jump to the first level of the neighbouring tier`() {
        assertEquals(11, LevelsPath.move(8, Direction.Down))
        assertEquals(11, LevelsPath.move(9, Direction.Down))
        assertEquals(6, LevelsPath.move(15, Direction.Up))
        assertEquals(1, LevelsPath.move(7, Direction.Up))
    }

    @Test
    fun `up from the first tier and down from the last stay put`() {
        assertEquals(3, LevelsPath.move(3, Direction.Up))
        assertEquals(40, LevelsPath.move(40, Direction.Down))
    }

    @Test
    fun `pages hold ten levels and tiers on a page are the ones it touches`() {
        assertEquals(1..10, LevelsPath.pageLevels(0))
        assertEquals(41..50, LevelsPath.pageLevels(4))
        assertEquals(listOf(Tier.Beginner, Tier.Easy), LevelsPath.tiersOnPage(0))
        assertEquals(listOf(Tier.Normal), LevelsPath.tiersOnPage(1).filter { it == Tier.Normal })
        assertEquals(listOf(Tier.Advanced, Tier.Expert), LevelsPath.tiersOnPage(3))
        assertEquals(listOf(Tier.Expert), LevelsPath.tiersOnPage(4))
    }

    @Test
    fun `a tier is active once it is open or has a solved level`() {
        var progress = PlayerProgress()
        assertTrue(LevelsPath.isActive(progress, Tier.Beginner))
        assertFalse(LevelsPath.isActive(progress, Tier.Easy))
        for (level in 1..5) progress = progress.complete(level, 14, 1, 12, 14).first
        assertTrue(LevelsPath.isActive(progress, Tier.Easy)) // level 6 is now open
        assertFalse(LevelsPath.isActive(progress, Tier.Normal))
    }

    @Test
    fun `tier counts and stars come from the best records`() {
        var progress = PlayerProgress()
        progress = progress.complete(1, 14, 1, 12, 14).first // 3 stars
        progress = progress.complete(2, 18, 1, 12, 14).first // 2 stars
        assertEquals(2, progress.solvedIn(Tier.Beginner))
        assertEquals(5, progress.starsIn(Tier.Beginner))
        assertEquals(0, progress.solvedIn(Tier.Easy))
        assertEquals(1, progress.threeStarCount)
    }
}

class LevelsPathItemsTest {
    private fun level(n: Int) = PathItem.Level(n)
    private fun bonus(n: Int) = PathItem.Bonus(n)

    @Test
    fun `bonuses sit right after levels 5, 10, 20, 35 and 50`() {
        val items = LevelsPath.items
        assertEquals(55, items.size)
        listOf(5 to 1, 10 to 2, 20 to 3, 35 to 4, 50 to 5).forEach { (lastLevel, number) ->
            assertEquals(bonus(number), items[items.indexOf(level(lastLevel)) + 1])
        }
        assertEquals(level(1), items.first())
        assertEquals(bonus(5), items.last())
    }

    @Test
    fun `left and right step through levels and bonuses in order`() {
        assertEquals(bonus(1), LevelsPath.move(level(5), Direction.Right))
        assertEquals(level(6), LevelsPath.move(bonus(1), Direction.Right))
        assertEquals(level(5), LevelsPath.move(bonus(1), Direction.Left))
        assertEquals(bonus(2), LevelsPath.move(level(10), Direction.Right))
        assertEquals(level(11), LevelsPath.move(bonus(2), Direction.Right))
        assertEquals(bonus(5), LevelsPath.move(level(50), Direction.Right))
    }

    @Test
    fun `the ends do not wrap`() {
        assertEquals(level(1), LevelsPath.move(level(1), Direction.Left))
        assertEquals(bonus(5), LevelsPath.move(bonus(5), Direction.Right))
    }

    @Test
    fun `up and down jump chapters and a bonus counts as its own chapter`() {
        assertEquals(level(6), LevelsPath.move(bonus(1), Direction.Down))
        assertEquals(level(1), LevelsPath.move(bonus(2), Direction.Up)) // Easy's bonus: previous chapter is Beginner
        assertEquals(bonus(1), LevelsPath.move(bonus(1), Direction.Up))
        assertEquals(bonus(5), LevelsPath.move(bonus(5), Direction.Down))
        assertEquals(level(11), LevelsPath.move(level(8), Direction.Down))
        assertEquals(level(6), LevelsPath.move(level(15), Direction.Up))
    }

    @Test
    fun `pages show ten levels plus the bonuses that follow them`() {
        assertEquals(12, LevelsPath.pageItems(0).size)
        assertEquals(listOf(11, 12, 13, 14, 15, 16, 17, 18, 19, 20), (LevelsPath.pageItems(1).take(10)).map { (it as PathItem.Level).number })
        assertEquals(11, LevelsPath.pageItems(1).size)
        assertEquals(10, LevelsPath.pageItems(2).size)
        assertEquals(11, LevelsPath.pageItems(3).size)
        assertEquals(11, LevelsPath.pageItems(4).size)
        assertEquals(55, (0..4).sumOf { LevelsPath.pageItems(it).size })
        assertEquals(bonus(1), LevelsPath.pageItems(0)[5])
        assertEquals(bonus(2), LevelsPath.pageItems(0).last())
    }

    @Test
    fun `a bonus is on the page of the level it follows`() {
        assertEquals(0, LevelsPath.page(bonus(1)))
        assertEquals(0, LevelsPath.page(bonus(2)))
        assertEquals(1, LevelsPath.page(bonus(3)))
        assertEquals(3, LevelsPath.page(bonus(4)))
        assertEquals(4, LevelsPath.page(bonus(5)))
    }

    @Test
    fun `walking right across a page boundary reaches the next page`() {
        val last = LevelsPath.pageItems(0).last()
        assertEquals(1, LevelsPath.page(LevelsPath.move(last, Direction.Right)))
    }

    @Test
    fun `every item is on exactly one page and the order is preserved`() {
        val flat = (0..4).flatMap { LevelsPath.pageItems(it) }
        assertEquals(LevelsPath.items, flat)
    }
}
