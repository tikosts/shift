package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.LevelRecord
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.Totals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProgressStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = File(folder.root, "progress.txt")

    private val sample = PlayerProgress(
        levels = mapOf(1 to LevelRecord(3, 14, 65_000), 2 to LevelRecord(2, 20, 90_500), 10 to LevelRecord(1, 55, 300_000)),
        totals = Totals(moves = 321, timeMillis = 1_234_567, solves = 5),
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
        assertBad(good.replace("SHIFT-PROGRESS 1", "SHIFT-PROGRESS 2"))
        assertBad(good.lines().filterNot { it.startsWith("totals") }.joinToString("\n"))
        assertBad(good + "totals 1 2 3\n")
        assertBad(good + "level 1 3 14 65000\n") // the same level twice
        assertBad(good + "level 51 3 14 65000\n") // no such level
        assertBad(good + "level 3 4 14 65000\n") // 4 stars
        assertBad(good + "level 3 3 0 65000\n") // zero moves
        assertBad(good + "level 3 3 14 -1\n") // negative time
        assertBad(good + "level 3 3 fourteen 1\n")
        assertBad(good + "extra 1\n")
        assertBad(good.replace("totals 321 1234567 5", "totals 321 1234567"))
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
        val result = repo.complete(level = 1, moves = 14, timeMillis = 65_000, initialDistance = 12)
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
        val result = repo.complete(level = 1, moves = 12, timeMillis = 70_000, initialDistance = 12)
        assertTrue(result.newBestMoves)
        assertFalse(result.newBestTime)
        repo.flush()
        assertEquals(12, FileProgressStore(file).read().record(1)!!.bestMoves)
        assertEquals(6, FileProgressStore(file).read().totals.solves)
    }
}
