package com.shiftpuzzle.tv.ui

import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.StarRules
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.ui.chapter.chapterCardMillis
import com.shiftpuzzle.tv.ui.chapter.chapterKicker
import com.shiftpuzzle.tv.ui.chapter.chapterTargetLine
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterCardTest {
    @Test
    fun `new chapter is announced on the first level of each tier only`() {
        assertEquals("New chapter · Beginner", chapterKicker(1))
        assertEquals("Beginner", chapterKicker(2))
        assertEquals("New chapter · Easy", chapterKicker(6))
        assertEquals("Easy", chapterKicker(10))
        assertEquals("New chapter · Expert", chapterKicker(36))
        assertEquals("Expert", chapterKicker(50))
    }

    @Test
    fun `the card is shorter when motion is reduced or off`() {
        assertEquals(900L, chapterCardMillis(MotionMode.Full))
        assertEquals(600L, chapterCardMillis(MotionMode.Reduced))
        assertEquals(400L, chapterCardMillis(MotionMode.Off))
    }

    @Test
    fun `the target line states the three star limit of that level`() {
        for (level in 1..LevelCatalog.LEVEL_COUNT) {
            val d = LevelCatalog.level(level)!!.initialDistance
            assertEquals(
                "★★★ at ${StarRules.Default.maxMovesForThreeStars(d)} moves or fewer",
                chapterTargetLine(level),
            )
        }
    }
}
