package com.shiftpuzzle.tv.ui

import com.shiftpuzzle.tv.domain.BonusConfig
import com.shiftpuzzle.tv.domain.BonusRecord
import com.shiftpuzzle.tv.domain.LevelRecord
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.completeBonus
import com.shiftpuzzle.tv.model.Tier
import com.shiftpuzzle.tv.ui.bonus.bonusAdvice
import com.shiftpuzzle.tv.ui.bonus.bonusBadges
import com.shiftpuzzle.tv.ui.bonus.bonusIntroLine
import com.shiftpuzzle.tv.ui.bonus.bonusLockedToast
import com.shiftpuzzle.tv.ui.bonus.bonusNodeLabel
import com.shiftpuzzle.tv.ui.bonus.bonusStatusText
import com.shiftpuzzle.tv.ui.bonus.goldGlyphs
import com.shiftpuzzle.tv.ui.bonus.goldTotalText
import com.shiftpuzzle.tv.ui.bonus.secondsText
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.ui.bonus.BonusFailInfo
import com.shiftpuzzle.tv.ui.bonus.bonusCardMillis
import com.shiftpuzzle.tv.ui.bonus.bonusFailLine
import com.shiftpuzzle.tv.ui.progress.goldTileCaption
import org.junit.Assert.assertEquals
import org.junit.Test

class BonusTextTest {
    private val spec1 = BonusConfig.of(1)
    private val spec3 = BonusConfig.of(3)
    private val finishedBeginner = PlayerProgress(levels = Tier.Beginner.levels.associateWith { LevelRecord(1, 10, 1000) })

    @Test
    fun `gold glyphs fill from the left`() {
        assertEquals("✦✦✧", goldGlyphs(2))
        assertEquals("✧✧✧", goldGlyphs(0))
        assertEquals("✦✦✦", goldGlyphs(3))
    }

    @Test
    fun `seconds drop trailing zeros`() {
        assertEquals("60", secondsText(60_000))
        assertEquals("37.5", secondsText(37_500))
        assertEquals("56.25", secondsText(56_250))
    }

    @Test
    fun `node label is Locked, Bonus or the best gold stars`() {
        assertEquals("Locked", bonusNodeLabel(1, PlayerProgress()))
        assertEquals("Bonus", bonusNodeLabel(1, finishedBeginner))
        val played = finishedBeginner.copy(bonuses = mapOf(1 to BonusRecord(2, 42_000)))
        assertEquals("✦✦✧", bonusNodeLabel(1, played))
    }

    @Test
    fun `detail lines follow the spec`() {
        assertEquals("Locked · solve all Beginner levels to open it", bonusStatusText(spec1, PlayerProgress()))
        assertEquals("Timed · solve within 60 s · ✦✦✦ under 30 s", bonusStatusText(spec1, finishedBeginner))
        val played = finishedBeginner.copy(bonuses = mapOf(1 to BonusRecord(2, 42_000)))
        assertEquals("✦✦✧ · best 0:42 · solve within 60 s", bonusStatusText(spec1, played))
        assertEquals("Solve all Beginner levels to unlock this gold bonus", bonusLockedToast(spec1))
    }

    @Test
    fun `thresholds read right for a 75 second limit`() {
        assertEquals("Solve within 75 seconds · ✦✦✦ under 37.5 s", bonusIntroLine(spec3))
    }

    @Test
    fun `badges cover first clear, improved, new best time and best stays`() {
        val (_, first) = PlayerProgress().completeBonus(1, 20, 28_000)
        assertEquals(listOf("✦ Bonus complete", "First clear"), bonusBadges(first))

        val twoStar = PlayerProgress(bonuses = mapOf(1 to BonusRecord(2, 42_000)))
        val (_, improved) = twoStar.completeBonus(1, 20, 28_000)
        assertEquals("Improved ✦✦✧ → ✦✦✦", bonusBadges(improved)[1])

        val (_, faster) = twoStar.completeBonus(1, 20, 40_000)
        assertEquals("New best time · was 0:42", bonusBadges(faster)[1])

        val (_, stays) = twoStar.completeBonus(1, 20, 44_000)
        assertEquals("Best stays 0:42", bonusBadges(stays)[1])
    }

    @Test
    fun `advice depends on three stars`() {
        val (_, three) = PlayerProgress().completeBonus(1, 20, 28_000)
        assertEquals("Lightning fast.", bonusAdvice(three))
        val (_, one) = PlayerProgress().completeBonus(1, 20, 55_000)
        assertEquals("Three gold stars: solve within 30 seconds.", bonusAdvice(one))
    }

    @Test
    fun `the gold total reads n of 15`() {
        assertEquals("✦ 0 / 15", goldTotalText(PlayerProgress()))
        val some = PlayerProgress(bonuses = mapOf(1 to BonusRecord(3, 1), 2 to BonusRecord(2, 1)))
        assertEquals("✦ 5 / 15", goldTotalText(some))
    }

    @Test
    fun goldTileCaptionPluralisesBonuses() {
        assertEquals("of 15 · 0 bonuses", goldTileCaption(PlayerProgress()))
        assertEquals("of 15 · 1 bonus", goldTileCaption(PlayerProgress(bonuses = mapOf(1 to BonusRecord(2, 1)))))
        assertEquals("of 15 · 2 bonuses", goldTileCaption(PlayerProgress(bonuses = mapOf(1 to BonusRecord(2, 1), 4 to BonusRecord(1, 1)))))
    }

    @Test
    fun bonusCardIsShortestWithAnimationsOffAndLongestInFullMotion() {
        assertEquals(1200L, bonusCardMillis(MotionMode.Full))
        assertEquals(600L, bonusCardMillis(MotionMode.Reduced))
        assertEquals(500L, bonusCardMillis(MotionMode.Off))
    }

    @Test
    fun failLineNamesTheBonusTilesHomeAndMoves() {
        assertEquals("Gold bonus 1 · 5 of 15 tiles home · 0 moves", bonusFailLine(BonusFailInfo(1, 5, 0)))
    }
}
