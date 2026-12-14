package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.SavedSession
import com.shiftpuzzle.tv.model.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SaveCodecTest {

    private val cells = (1..15).toList() + 0
    private val shuffled = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 0, 11, 13, 14, 15, 12)

    private fun save(mode: GameMode = GameMode.Campaign(7), moves: List<Pair<Int, Int>> = listOf(11 to 10, 15 to 11)) =
        SaveGame(SavedSession(mode, cells, shuffled, moves, initialDistance = 9), elapsedMillis = 83_250, selectedCell = 10)

    private fun assertBad(text: String) {
        val result = SaveCodec.decode(text)
        assertTrue("expected Bad, got $result for:\n$text", result is Decoded.Bad)
    }

    @Test
    fun `a campaign save survives a round trip`() {
        val original = save()
        assertEquals(Decoded.Ok(original), SaveCodec.decode(SaveCodec.encode(original)))
    }

    @Test
    fun `a daily save survives a round trip`() {
        val original = save(mode = GameMode.Daily(LocalDate.of(2026, 12, 14)))
        assertEquals(Decoded.Ok(original), SaveCodec.decode(SaveCodec.encode(original)))
    }

    @Test
    fun `a save with no moves survives a round trip`() {
        val original = save(moves = emptyList())
        assertEquals(Decoded.Ok(original), SaveCodec.decode(SaveCodec.encode(original)))
    }

    @Test
    fun `the format is readable text with a version header`() {
        val text = SaveCodec.encode(save())
        assertEquals("SHIFT-SAVE 1", text.lines().first())
        assertTrue(text.contains("moves 11>10,15>11"))
        assertTrue(text.contains("elapsed 83250"))
    }

    @Test
    fun `garbage and empty input are rejected`() {
        assertBad("")
        assertBad("hello")
        assertBad("\u0000\u0001\u0002")
    }

    @Test
    fun `another version is rejected`() {
        assertBad(SaveCodec.encode(save()).replace("SHIFT-SAVE 1", "SHIFT-SAVE 2"))
    }

    @Test
    fun `missing, repeated and unknown lines are rejected`() {
        val text = SaveCodec.encode(save())
        assertBad(text.lines().filterNot { it.startsWith("elapsed") }.joinToString("\n"))
        assertBad(text + "elapsed 5\n")
        assertBad(text + "extra 1\n")
    }

    @Test
    fun `malformed values are rejected`() {
        val text = SaveCodec.encode(save())
        assertBad(text.replace("elapsed 83250", "elapsed soon"))
        assertBad(text.replace("selected 10", "selected x"))
        assertBad(text.replace("d 9", "d 9.5"))
        assertBad(text.replace("mode campaign 7", "mode campaign seven"))
        assertBad(text.replace("mode campaign 7", "mode weekly 7"))
        assertBad(text.replace("mode campaign 7", "mode daily 2026-13-45"))
        assertBad(text.replace("moves 11>10,15>11", "moves 11>10,15"))
        assertBad(text.replace("moves 11>10,15>11", "moves 11>x"))
    }

    @Test
    fun `a board with the wrong number of cells is rejected`() {
        val text = SaveCodec.encode(save())
        assertBad(text.replace("board ${shuffled.joinToString(",")}", "board ${shuffled.dropLast(1).joinToString(",")}"))
    }

    @Test
    fun `a truncated file is rejected`() {
        val text = SaveCodec.encode(save())
        assertBad(text.substring(0, text.length / 2))
    }
}
