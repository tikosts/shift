package com.tigran.shift.data

import com.tigran.shift.domain.BonusRecord
import com.tigran.shift.domain.DailyRecord
import com.tigran.shift.domain.LevelRecord
import com.tigran.shift.domain.PlayerProgress
import com.tigran.shift.domain.Totals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class ProgressStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = File(folder.root, "progress.txt")

    private val sample = PlayerProgress(
        levels = mapOf(1 to LevelRecord(3, 14, 65_000), 2 to LevelRecord(2, 20, 90_500), 10 to LevelRecord(1, 55, 300_000)),
        dailies = mapOf(
            LocalDate.of(2026, 12, 14) to DailyRecord(3, 12, 45_000),
            LocalDate.of(2026, 12, 15) to DailyRecord(1, 40, 200_000),
        ),
        totals = Totals(moves = 321, timeMillis = 1_234_567, solves = 5, dailySolves = 2),
    )

    private fun assertBad(text: String) {
        val result = ProgressCodec.decode(text)
        assertTrue("expected Bad for:\n$text", result is ProgressDecoded.Bad)
    }

    @Test
    fun `progress survives an encode and decode round trip`() {
        assertEquals(ProgressDecoded.Ok(sample), ProgressCodec.decode(ProgressCodec.encode(sample)))
    }

    @Test
    fun `empty progress round trips`() {
        assertEquals(ProgressDecoded.Ok(PlayerProgress()), ProgressCodec.decode(ProgressCodec.encode(PlayerProgress())))
    }

    @Test
    fun `malformed progress is rejected`() {
        val good = ProgressCodec.encode(sample)
        assertBad("")
        assertBad("junk")
        assertBad(good.replace("SHIFT-PROGRESS 3", "SHIFT-PROGRESS 4"))
        assertBad(good.lines().filterNot { it.startsWith("totals") }.joinToString("\n"))
        assertBad(good + "totals 1 2 3 4\n")
        assertBad(good + "level 1 3 14 65000\n") // the same level twice
        assertBad(good + "level 51 3 14 65000\n") // no such level
        assertBad(good + "level 3 4 14 65000\n") // 4 stars
        assertBad(good + "level 3 3 0 65000\n") // zero moves
        assertBad(good + "level 3 3 14 -1\n") // negative time
        assertBad(good + "level 3 3 fourteen 1\n")
        assertBad(good + "extra 1\n")
        assertBad(good.replace("totals 321 1234567 5 2", "totals 321 1234567 5"))
    }

    @Test
    fun `nothing stored reads as empty progress`() {
        assertEquals(PlayerProgress(), FileProgressStore(file).read())
    }

    @Test
    fun `written progress reads back`() {
        val store = FileProgressStore(file)
        store.write(sample)
        assertEquals(sample, FileProgressStore(file).read())
    }

    @Test
    fun `a damaged file is set aside for recovery, not deleted or overwritten`() {
        file.writeText("garbage that used to be progress")
        assertEquals(PlayerProgress(), FileProgressStore(file).read())
        assertFalse(file.exists())
        val backup = File(folder.root, "progress.txt.corrupt")
        assertEquals("garbage that used to be progress", backup.readText())
    }

    @Test
    fun `the repository updates at once, writes in the background and returns the result`() {
        val store = FileProgressStore(file)
        val repo = ProgressRepository(store)
        val result = repo.complete(level = 1, moves = 14, timeMillis = 65_000, initialDistance = 12, optimalMoves = 14)
        assertEquals(3, result.stars)
        assertEquals(LevelRecord(3, 14, 65_000), repo.progress.value.record(1)) // visible immediately
        repo.flush()
        assertEquals(repo.progress.value, FileProgressStore(file).read()) // and on disk
    }

    @Test
    fun `the repository starts from what is stored`() {
        FileProgressStore(file).write(sample)
        val repo = ProgressRepository(FileProgressStore(file))
        assertEquals(sample, repo.progress.value)
        val result = repo.complete(level = 1, moves = 12, timeMillis = 70_000, initialDistance = 12, optimalMoves = 14)
        assertTrue(result.newBestMoves)
        assertFalse(result.newBestTime)
        repo.flush()
        assertEquals(12, FileProgressStore(file).read().record(1)!!.bestMoves)
        assertEquals(6, FileProgressStore(file).read().totals.solves)
    }

    @Test
    fun `malformed daily lines are rejected`() {
        val good = ProgressCodec.encode(sample)
        assertBad(good + "daily 2026-12-14 3 12 45000\n") // the same date twice
        assertBad(good + "daily 2026-13-40 3 12 45000\n")
        assertBad(good + "daily 2026-12-16 4 12 45000\n")
        assertBad(good + "daily 2026-12-16 3 0 45000\n")
        assertBad(good + "daily 2026-12-16 3 12\n")
    }

    @Test
    fun `a version 1 file from before Dailies still reads`() {
        val v1 = "SHIFT-PROGRESS 1\ntotals 20 90000 2\nlevel 1 3 9 40000\nlevel 2 2 11 50000\n"
        val decoded = ProgressCodec.decode(v1) as ProgressDecoded.Ok
        assertEquals(Totals(20, 90_000, 2, 0), decoded.progress.totals)
        assertEquals(LevelRecord(2, 11, 50_000), decoded.progress.record(2))
        assertTrue(decoded.progress.dailies.isEmpty())
        assertBad("SHIFT-PROGRESS 1\ntotals 1 2 3\ndaily 2026-12-14 3 12 45000\n") // dailies don't exist in v1
    }

    @Test
    fun `the repository records a Daily once and ignores practice replays`() {
        val repo = ProgressRepository(FileProgressStore(file))
        val date = LocalDate.of(2026, 12, 14)
        val first = repo.completeDaily(date, moves = 20, timeMillis = 60_000, initialDistance = 18, optimalMoves = 20)
        assertEquals(false, first.practice)
        val replay = repo.completeDaily(date, moves = 10, timeMillis = 30_000, initialDistance = 18, optimalMoves = 20)
        assertEquals(true, replay.practice)
        assertEquals(first.official, replay.official) // still the first result
        repo.flush()
        val stored = FileProgressStore(file).read()
        assertEquals(DailyRecord(first.stars, 20, 60_000), stored.daily(date))
        assertEquals(1, stored.totals.dailySolves)
        assertEquals(1, stored.totals.solves)
    }

    // ---- gold bonus records (v1.2) ----

    @Test
    fun `bonus records round trip`() {
        val withBonus = sample.copy(bonuses = mapOf(1 to BonusRecord(2, 42_000), 5 to BonusRecord(3, 61_250)))
        assertEquals(withBonus, (ProgressCodec.decode(ProgressCodec.encode(withBonus)) as ProgressDecoded.Ok).progress)
        assertTrue(ProgressCodec.encode(withBonus).startsWith("SHIFT-PROGRESS 3"))
    }

    @Test
    fun `a version 2 save without bonus data loads with every bonus empty`() {
        val v2 = "SHIFT-PROGRESS 2\ntotals 321 1234567 5 2\nlevel 1 3 14 65000\ndaily 2026-12-14 3 12 45000\n"
        val decoded = (ProgressCodec.decode(v2) as ProgressDecoded.Ok).progress
        assertTrue(decoded.bonuses.isEmpty())
        assertEquals(0, decoded.goldStarTotal)
        assertEquals(3, decoded.record(1)!!.bestStars)
    }

    @Test
    fun `a version 1 save still loads with every bonus empty`() {
        val v1 = "SHIFT-PROGRESS 1\ntotals 10 2000 1\nlevel 1 2 14 65000\n"
        assertTrue((ProgressCodec.decode(v1) as ProgressDecoded.Ok).progress.bonuses.isEmpty())
    }

    @Test
    fun `malformed bonus lines are rejected`() {
        val head = "SHIFT-PROGRESS 3\ntotals 1 1 1 0\n"
        assertBad(head + "bonus 0 2 1000\n")
        assertBad(head + "bonus 6 2 1000\n")
        assertBad(head + "bonus 1 0 1000\n")
        assertBad(head + "bonus 1 4 1000\n")
        assertBad(head + "bonus 1 2 -5\n")
        assertBad(head + "bonus 1 2\n")
        assertBad(head + "bonus 1 2 1000\nbonus 1 3 900\n")
        assertBad("SHIFT-PROGRESS 2\ntotals 1 1 1 0\nbonus 1 2 1000\n") // bonus lines need version 3
    }

    @Test
    fun `the repository records a bonus, writes it and reads it back, and reset clears it`() {
        val store = FileProgressStore(file)
        val repository = ProgressRepository(store, java.util.concurrent.Executors.newSingleThreadExecutor())
        val result = repository.completeBonus(1, moves = 20, timeMillis = 28_000)
        assertEquals(3, result.goldStars)
        assertEquals(3, repository.progress.value.goldStarTotal)
        repository.flush()
        assertEquals(BonusRecord(3, 28_000), FileProgressStore(file).read().bonus(1))
        repository.reset()
        repository.flush()
        assertTrue(FileProgressStore(file).read().bonuses.isEmpty())
    }
}
