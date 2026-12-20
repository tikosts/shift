package com.tigran.shift.domain

import com.tigran.shift.model.Board
import com.tigran.shift.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BonusTest {

    // ---- configuration and boards ----

    @Test
    fun `five bonuses follow the five tiers with the agreed depths and limits`() {
        assertEquals(listOf(14, 18, 22, 26, 30), BonusConfig.all.map { it.shuffleDepth })
        assertEquals(listOf(60, 60, 75, 90, 90), BonusConfig.all.map { it.limitSeconds })
        assertEquals(Tier.entries, BonusConfig.all.map { it.after })
        assertEquals(15, BonusConfig.MAX_GOLD_STARS)
    }

    @Test
    fun `bonus boards are solvable, unsolved and reproducible`() {
        BonusConfig.all.forEach { spec ->
            assertTrue("bonus ${spec.number} solvable", PuzzleEngine.isSolvable(spec.board))
            assertFalse("bonus ${spec.number} unsolved", spec.board.isSolved)
            assertEquals(spec.board, PuzzleGenerator.generate(ShiftRandom.hash(spec.seedKey), spec.shuffleDepth))
        }
    }

    @Test
    fun `the five bonus boards differ from each other and from every campaign board`() {
        val boards = BonusConfig.all.map { it.board }
        assertEquals(5, boards.toSet().size)
        val campaign = LevelCatalog.levels.map { it.board }.toSet()
        boards.forEach { assertFalse(it in campaign) }
    }

    // ---- gold stars ----

    @Test
    fun `gold stars are exact at the boundaries for a 60 second limit`() {
        val limit = 60_000L
        assertEquals(3, GoldRules.stars(0, limit))
        assertEquals(3, GoldRules.stars(30_000, limit))
        assertEquals(2, GoldRules.stars(30_001, limit))
        assertEquals(2, GoldRules.stars(45_000, limit))
        assertEquals(1, GoldRules.stars(45_001, limit))
        assertEquals(1, GoldRules.stars(60_000, limit))
        assertNull(GoldRules.stars(60_001, limit))
    }

    @Test
    fun `gold stars use integer math for limits that do not halve evenly`() {
        val limit = 75_000L // 50% = 37.5 s, 75% = 56.25 s
        assertEquals(3, GoldRules.stars(37_500, limit))
        assertEquals(2, GoldRules.stars(37_501, limit))
        assertEquals(2, GoldRules.stars(56_250, limit))
        assertEquals(1, GoldRules.stars(56_251, limit))
        assertEquals(37_500L, GoldRules.maxMillisFor(3, limit))
        assertEquals(56_250L, GoldRules.maxMillisFor(2, limit))
        assertEquals(75_000L, GoldRules.maxMillisFor(1, limit))
    }

    // ---- countdown arithmetic ----

    @Test
    fun `the display rounds seconds up so 0 01 stays until the end`() {
        assertEquals(60, Countdown.displaySeconds(60_000))
        assertEquals(60, Countdown.displaySeconds(59_001))
        assertEquals(59, Countdown.displaySeconds(59_000))
        assertEquals(1, Countdown.displaySeconds(1))
        assertEquals(1, Countdown.displaySeconds(1_000))
        assertEquals(0, Countdown.displaySeconds(0))
        assertEquals(0, Countdown.remainingMillis(60_000, 70_000))
    }

    @Test
    fun `the last ten seconds are urgent`() {
        assertFalse(Countdown.isUrgent(10_001))
        assertTrue(Countdown.isUrgent(10_000))
        assertTrue(Countdown.isUrgent(1))
        assertFalse(Countdown.isUrgent(0))
    }

    @Test
    fun `tiles home counts numbered tiles in their solved cell`() {
        assertEquals(15, Board.Solved.tilesHome())
        val nearly = Board.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 0, 15)
        assertEquals(14, nearly.tilesHome())
    }

    // ---- unlock, records and results ----

    private fun solved(tier: Tier, except: Int? = null): Map<Int, LevelRecord> =
        tier.levels.filter { it != except }.associateWith { LevelRecord(1, 10, 1_000) }

    @Test
    fun `a bonus unlocks exactly when every level of its tier is solved`() {
        val almost = PlayerProgress(levels = solved(Tier.Beginner, except = 3))
        assertFalse(almost.isBonusUnlocked(1))
        assertTrue(PlayerProgress(levels = solved(Tier.Beginner)).isBonusUnlocked(1))
        assertFalse(PlayerProgress(levels = solved(Tier.Beginner)).isBonusUnlocked(2))
        assertFalse(PlayerProgress().isBonusUnlocked(1))
        assertFalse(PlayerProgress().isBonusUnlocked(9))
    }

    @Test
    fun `players who already finished a tier see its bonus unlocked`() {
        val all = Tier.entries.fold(emptyMap<Int, LevelRecord>()) { acc, t -> acc + solved(t) }
        val progress = PlayerProgress(levels = all)
        (1..5).forEach { assertTrue(progress.isBonusUnlocked(it)) }
    }

    @Test
    fun `solving a bonus records stars and time and totals the gold stars`() {
        val (progress, result) = PlayerProgress().completeBonus(1, moves = 22, timeMillis = 28_000)
        assertEquals(3, result.goldStars)
        assertTrue(result.firstClear)
        assertEquals(BonusRecord(3, 28_000), progress.bonus(1))
        assertEquals(3, progress.goldStarTotal)
        assertEquals(1, progress.bonusesPlayed)
        assertEquals(3, result.goldStarTotal)
    }

    @Test
    fun `best gold stars and best time are independent`() {
        val (first, _) = PlayerProgress().completeBonus(2, 30, timeMillis = 25_000) // 3 stars at 25 s
        val (second, slower) = first.completeBonus(2, 30, timeMillis = 50_000) // 1 star, slower
        assertEquals(BonusRecord(3, 25_000), second.bonus(2))
        assertFalse(slower.improvedStars)
        assertFalse(slower.newBestTime)
        // A lower-star run can't beat the time either, so build the opposite: more stars never come with a worse time.
        val (a, _) = PlayerProgress(bonuses = mapOf(3 to BonusRecord(2, 50_000))).completeBonus(3, 30, 30_000)
        assertEquals(BonusRecord(3, 30_000), a.bonus(3))
    }

    @Test
    fun `a faster time with the same stars improves only the time`() {
        val start = PlayerProgress(bonuses = mapOf(1 to BonusRecord(2, 50_000)))
        val (next, result) = start.completeBonus(1, 25, timeMillis = 40_000)
        assertEquals(2, result.goldStars)
        assertFalse(result.improvedStars)
        assertTrue(result.newBestTime)
        assertEquals(BonusRecord(2, 40_000), next.bonus(1))
    }

    @Test
    fun `fewer stars never lower the record and a slower time never replaces it`() {
        val start = PlayerProgress(bonuses = mapOf(1 to BonusRecord(3, 20_000)))
        val (next, result) = start.completeBonus(1, 25, timeMillis = 58_000)
        assertEquals(BonusRecord(3, 20_000), next.bonus(1))
        assertEquals(1, result.goldStars)
    }

    @Test
    fun `a bonus solve does not touch campaign levels or totals`() {
        val base = PlayerProgress(levels = solved(Tier.Beginner), totals = Totals(100, 5_000, 5, 0))
        val (next, _) = base.completeBonus(1, 20, 30_000)
        assertEquals(base.levels, next.levels)
        assertEquals(base.totals, next.totals)
        assertEquals(base.dailies, next.dailies)
    }

    @Test
    fun `a solve past the limit is not a solve`() {
        assertThrows(IllegalArgumentException::class.java) { PlayerProgress().completeBonus(1, 20, 60_001) }
    }

    @Test
    fun `the unlock moment is flagged only on the first solve that completes the tier`() {
        val before = PlayerProgress(levels = solved(Tier.Beginner, except = 5))
        val (after, last) = before.complete(5, moves = 12, timeMillis = 9_000, initialDistance = 10, optimalMoves = 12)
        assertEquals(1, last.unlockedBonus)
        // Replaying the same level is not a first solve.
        val (_, replay) = after.complete(5, moves = 12, timeMillis = 9_000, initialDistance = 10, optimalMoves = 12)
        assertNull(replay.unlockedBonus)
        // An earlier level finished first doesn't flag; the one that completes the tier does.
        val (_, early) = PlayerProgress(levels = solved(Tier.Beginner, except = 2).minus(5)).complete(2, 12, 9_000, 10, 12)
        assertNull(early.unlockedBonus)
        // A level in another tier never flags this tier's bonus.
        val (_, other) = PlayerProgress(levels = solved(Tier.Beginner)).complete(6, 12, 9_000, 10, 12)
        assertNull(other.unlockedBonus)
        assertNotEquals(null, last.unlockedBonus)
    }

    @Test
    fun `a player who finished the tier before the update gets no unlock badge`() {
        val finished = PlayerProgress(levels = solved(Tier.Beginner))
        val (_, replay) = finished.complete(3, 12, 9_000, 10, 12)
        assertNull(replay.unlockedBonus)
    }
}
