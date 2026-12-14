package com.shiftpuzzle.tv.ui

import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.complete
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.ui.home.ContinueInfo
import com.shiftpuzzle.tv.ui.home.PrimaryAction
import com.shiftpuzzle.tv.domain.DailyRecord
import com.shiftpuzzle.tv.ui.home.dailyCallToAction
import com.shiftpuzzle.tv.ui.home.dateLine
import com.shiftpuzzle.tv.ui.home.primaryAction
import com.shiftpuzzle.tv.ui.home.primarySubtitle
import com.shiftpuzzle.tv.ui.home.primaryTitle
import com.shiftpuzzle.tv.ui.levels.levelNodeLabel
import com.shiftpuzzle.tv.ui.levels.levelStatusText
import com.shiftpuzzle.tv.ui.levels.lockedToast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HomeLevelsTextTest {

    private fun solved(vararg levels: Int): PlayerProgress =
        levels.fold(PlayerProgress()) { p, level -> p.complete(level, 14, 65_000, 12).first }

    @Test
    fun `a new player sees Start game for level 1`() {
        val progress = PlayerProgress()
        val action = primaryAction(progress, saved = null)
        assertEquals("Start game", primaryTitle(action))
        assertEquals("Level 1 · Beginner", primarySubtitle(action, progress))
    }

    @Test
    fun `after a clear the primary card offers the next level`() {
        val progress = solved(1, 2)
        val action = primaryAction(progress, saved = null)
        assertEquals("Play next level", primaryTitle(action))
        assertEquals("Level 3 · Beginner", primarySubtitle(action, progress))
    }

    @Test
    fun `an unfinished game takes over the primary card`() {
        val progress = solved(1)
        val action = primaryAction(progress, ContinueInfo(GameMode.Campaign(2), moves = 1, elapsedMillis = 7_000))
        assertTrue(action is PrimaryAction.Continue)
        assertEquals("Continue", primaryTitle(action))
        assertEquals("Level 2 · 1 move · 0:07", primarySubtitle(action, progress))
    }

    @Test
    fun `a finished campaign offers to replay levels`() {
        var progress = PlayerProgress()
        for (level in 1..LevelCatalog.LEVEL_COUNT) progress = progress.complete(level, 14, 1, 12).first
        val action = primaryAction(progress, saved = null)
        assertEquals("Replay levels", primaryTitle(action))
        assertEquals("All 50 solved · 150 stars", primarySubtitle(action, progress))
    }

    @Test
    fun `node labels show stars, Next or Locked`() {
        val progress = PlayerProgress().complete(1, 18, 1, 12).first // 2 stars
        assertEquals("★★☆", levelNodeLabel(1, progress))
        assertEquals("Next", levelNodeLabel(2, progress))
        assertEquals("Locked", levelNodeLabel(3, progress))
    }

    @Test
    fun `the detail line explains locked, unsolved and solved levels`() {
        val progress = PlayerProgress().complete(1, 14, 65_000, 12).first
        assertEquals("Locked · solve Level 2 to open it", levelStatusText(3, progress, 15))
        assertEquals("Not solved yet · three stars at 15 moves or fewer", levelStatusText(2, progress, 15))
        assertEquals(
            "★★★ · best 14 moves · best time 1:05 · three stars at 15 moves",
            levelStatusText(1, progress, 15),
        )
    }

    @Test
    fun `the locked toast names the level to solve first`() {
        assertEquals("Solve Level 6 to unlock Level 7", lockedToast(7))
    }

    @Test
    fun `the Daily date line reads naturally`() {
        assertEquals("Tuesday, 15 December · Normal", dateLine(LocalDate.of(2026, 12, 15)))
    }

    @Test
    fun `a Daily in progress is named in the primary card`() {
        val action = primaryAction(PlayerProgress(), ContinueInfo(GameMode.Daily(LocalDate.of(2026, 12, 14)), 4, 61_000))
        assertEquals("Daily #348 · 4 moves · 1:01", primarySubtitle(action, PlayerProgress()))
    }

    @Test
    fun `the hero button follows today's state`() {
        val done = DailyRecord(3, 12, 45_000)
        assertEquals("Play today's puzzle", dailyCallToAction(available = true, official = null, inProgress = false))
        assertEquals("Continue today's puzzle", dailyCallToAction(true, null, true))
        assertEquals("Solved · ★★★ · replay", dailyCallToAction(true, done, false))
        assertEquals("Not ready", dailyCallToAction(false, null, false))
    }
}
