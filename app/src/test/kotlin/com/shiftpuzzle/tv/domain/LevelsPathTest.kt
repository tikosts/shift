package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.Tier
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
        for (level in 1..5) progress = progress.complete(level, 14, 1, 12).first
        assertTrue(LevelsPath.isActive(progress, Tier.Easy)) // level 6 is now open
        assertFalse(LevelsPath.isActive(progress, Tier.Normal))
    }

    @Test
    fun `tier counts and stars come from the best records`() {
        var progress = PlayerProgress()
        progress = progress.complete(1, 14, 1, 12).first // 3 stars
        progress = progress.complete(2, 18, 1, 12).first // 2 stars
        assertEquals(2, progress.solvedIn(Tier.Beginner))
        assertEquals(5, progress.starsIn(Tier.Beginner))
        assertEquals(0, progress.solvedIn(Tier.Easy))
        assertEquals(1, progress.threeStarCount)
    }
}
