package com.tigran.shift.ui

import com.tigran.shift.domain.LevelCatalog
import com.tigran.shift.domain.StarRules
import com.tigran.shift.model.MotionMode
import com.tigran.shift.ui.chapter.chapterCardMillis
import com.tigran.shift.ui.chapter.chapterKicker
import com.tigran.shift.ui.chapter.chapterTargetLine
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
            val optimal = LevelCatalog.level(level)!!.optimalMoves
            assertEquals(
                "★★★ at ${StarRules.Default.maxMovesForThreeStars(optimal)} moves or fewer",
                chapterTargetLine(level),
            )
        }
    }
}
