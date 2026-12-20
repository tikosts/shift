package com.tigran.shift.domain

import com.tigran.shift.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {

    // D = 12, minimum 14 → three stars up to 14 moves (the minimum), two stars up to 21 (1.75 × 12).
    private val d = 12
    private val optimal = 14

    private fun PlayerProgress.solve(level: Int, moves: Int, time: Long) = complete(level, moves, time, d, optimal)

    @Test
    fun `a first clear creates the record, the totals and a result with no previous`() {
        val (progress, result) = PlayerProgress().solve(1, moves = 14, time = 65_000)
        assertEquals(LevelRecord(3, 14, 65_000), progress.record(1))
        assertEquals(Totals(14, 65_000, 1), progress.totals)
        assertNull(result.previous)
        assertTrue(result.firstClear)
        assertFalse(result.anyNewRecord)
        assertEquals(3, result.stars)
        assertEquals(14, result.threeStarLimit)
        assertEquals(21, result.twoStarLimit)
        assertEquals(Tier.Beginner, result.tier)
    }

    @Test
    fun `stars follow the rules at the thresholds`() {
        assertEquals(3, PlayerProgress().solve(1, 14, 1).second.stars)
        assertEquals(2, PlayerProgress().solve(1, 15, 1).second.stars)
        assertEquals(2, PlayerProgress().solve(1, 21, 1).second.stars)
        assertEquals(1, PlayerProgress().solve(1, 22, 1).second.stars)
    }

    @Test
    fun `a replay keeps the best of each value independently`() {
        val first = PlayerProgress().solve(1, moves = 18, time = 50_000).first // 2 stars, slow-ish
        val (second, result) = first.solve(1, moves = 25, time = 40_000) // 1 star, but faster
        val record = second.record(1)!!
        assertEquals(2, record.bestStars) // never lowered
        assertEquals(18, record.bestMoves) // not replaced by the worse 25
        assertEquals(40_000L, record.bestTimeMillis) // time improved on its own
        assertEquals(1, result.stars)
        assertFalse(result.newBestMoves)
        assertTrue(result.newBestTime)
        assertFalse(result.improvedStars)
        assertTrue(result.anyNewRecord)
        assertEquals(record, result.current)
    }

    @Test
    fun `improving the rating and the moves is flagged and best moves and stars can both rise`() {
        val first = PlayerProgress().solve(1, moves = 18, time = 50_000).first
        val (second, result) = first.solve(1, moves = 14, time = 90_000)
        assertTrue(result.improvedStars)
        assertTrue(result.newBestMoves)
        assertFalse(result.newBestTime)
        assertEquals(LevelRecord(3, 14, 50_000), second.record(1))
    }

    @Test
    fun `a tie is not a new record`() {
        val first = PlayerProgress().solve(1, 14, 50_000).first
        val result = first.solve(1, 14, 50_000).second
        assertFalse(result.anyNewRecord)
    }

    @Test
    fun `totals add up every solve including replays`() {
        var p = PlayerProgress()
        p = p.solve(1, 14, 1_000).first
        p = p.solve(1, 20, 2_000).first
        p = p.solve(2, 10, 3_000).first
        assertEquals(Totals(44, 6_000, 3), p.totals)
        assertEquals(2, p.solvedCount)
    }

    @Test
    fun `total stars sum the best rating per level`() {
        var p = PlayerProgress()
        p = p.solve(1, 14, 1).first // 3
        p = p.solve(2, 18, 1).first // 2
        p = p.solve(3, 40, 1).first // 1
        assertEquals(6, p.totalStars)
    }

    @Test
    fun `levels unlock one after another`() {
        var p = PlayerProgress()
        assertTrue(p.isUnlocked(1))
        assertFalse(p.isUnlocked(2))
        p = p.solve(1, 40, 1).first // any rating unlocks the next
        assertTrue(p.isUnlocked(2))
        assertFalse(p.isUnlocked(3))
        assertFalse(p.isUnlocked(0))
        assertFalse(p.isUnlocked(LevelCatalog.LEVEL_COUNT + 1))
    }

    @Test
    fun `solving a level out of order doesn't unlock past the gap`() {
        val p = PlayerProgress().solve(5, 14, 1).first
        assertFalse(p.isUnlocked(4))
        assertTrue(p.isUnlocked(6))
        assertEquals(1, p.nextUnsolved())
    }

    @Test
    fun `next unsolved finds the first gap and is null when everything is solved`() {
        var p = PlayerProgress()
        assertEquals(1, p.nextUnsolved())
        p = p.solve(1, 14, 1).first.solve(2, 14, 1).first
        assertEquals(3, p.nextUnsolved())
        for (level in 1..LevelCatalog.LEVEL_COUNT) p = p.solve(level, 14, 1).first
        assertNull(p.nextUnsolved())
        assertTrue(p.campaignComplete)
    }

    @Test
    fun `finishing the whole campaign is flagged once, on the clearing solve`() {
        var p = PlayerProgress()
        for (level in 1 until LevelCatalog.LEVEL_COUNT) {
            val (next, result) = p.solve(level, 14, 1)
            assertFalse(result.campaignCompleted)
            p = next
        }
        val (done, last) = p.solve(LevelCatalog.LEVEL_COUNT, 14, 1)
        assertTrue(last.campaignCompleted)
        assertTrue(last.isFinalLevel)
        assertFalse(done.solve(LevelCatalog.LEVEL_COUNT, 14, 1).second.campaignCompleted) // a replay isn't a first clear
    }

    @Test
    fun `completing an unknown level is rejected`() {
        val failed = runCatching { PlayerProgress().solve(0, 14, 1) }
        assertTrue(failed.isFailure)
    }

    @Test
    fun `the start level is the saved game's, else the next unsolved, else the first`() {
        val progress = PlayerProgress().solve(1, 14, 1).first.solve(2, 14, 1).first
        assertEquals(7, StartPoint.level(progress, savedGameLevel = 7))
        assertEquals(3, StartPoint.level(progress, savedGameLevel = null))
        assertEquals(3, StartPoint.level(progress, savedGameLevel = 99)) // nonsense is ignored
        var all = PlayerProgress()
        for (level in 1..LevelCatalog.LEVEL_COUNT) all = all.solve(level, 14, 1).first
        assertEquals(1, StartPoint.level(all, savedGameLevel = null))
    }

    @Test
    fun `the star rule used is the shared one`() {
        val rules = StarRules(threeStarNumerator = 3, threeStarDenominator = 2)
        val (_, result) = PlayerProgress().complete(1, moves = 18, timeMillis = 1, initialDistance = 12, optimalMoves = 12, rules = rules)
        assertEquals(3, result.stars) // 1.5 × minimum 12 = 18
        assertEquals(18, result.threeStarLimit)
    }

    // ---- Daily ----

    private val day = java.time.LocalDate.of(2026, 12, 14)

    @Test
    fun `the first solve of a Daily is the official result and counts in the totals`() {
        val (progress, result) = PlayerProgress().completeDaily(day, moves = 14, timeMillis = 50_000, initialDistance = 12, optimalMoves = 14)
        assertEquals(DailyRecord(3, 14, 50_000), progress.daily(day))
        assertEquals(Totals(14, 50_000, 1, 1), progress.totals)
        assertFalse(result.practice)
        assertEquals(348, result.number)
        assertEquals(14, result.threeStarLimit)
        assertEquals(21, result.twoStarLimit)
    }

    @Test
    fun `a replay of the same Daily is practice and changes nothing`() {
        val (once, _) = PlayerProgress().completeDaily(day, 18, 50_000, 12, 14) // 2 stars
        val (again, result) = once.completeDaily(day, 12, 20_000, 12, 14) // better, but practice
        assertTrue(result.practice)
        assertEquals(DailyRecord(2, 18, 50_000), result.official)
        assertEquals(3, result.stars) // the practice run itself is still rated
        assertEquals(once, again)
    }

    @Test
    fun `different dates are separate official results and campaign progress is untouched`() {
        var p = PlayerProgress().solve(1, 14, 1).first
        p = p.completeDaily(day, 14, 1, 12, 14).first
        p = p.completeDaily(day.plusDays(1), 30, 1, 12, 14).first
        assertEquals(2, p.totals.dailySolves)
        assertEquals(3, p.totals.solves)
        assertEquals(1, p.solvedCount)
        assertEquals(2, p.dailiesSolvedInMonth(day))
        assertEquals(0, p.dailiesSolvedInMonth(day.plusMonths(1)))
    }

    @Test
    fun `a campaign solve keeps the Daily results`() {
        val withDaily = PlayerProgress().completeDaily(day, 14, 1, 12, 14).first
        val after = withDaily.solve(1, 14, 1).first
        assertEquals(withDaily.dailies, after.dailies)
        assertEquals(1, after.totals.dailySolves)
    }
}
