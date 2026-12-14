package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.SavedSession
import com.shiftpuzzle.tv.model.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GameStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = File(folder.root, "current_game.txt")
    private val store get() = FileGameStore(file)

    private fun save(elapsed: Long) = SaveGame(
        SavedSession(
            mode = GameMode.Campaign(1),
            initialBoard = (1..15).toList() + 0,
            board = (1..15).toList() + 0,
            moves = emptyList(),
            initialDistance = 4,
        ),
        elapsedMillis = elapsed,
        selectedCell = 3,
    )

    @Test
    fun `nothing saved reads as none`() {
        assertEquals(StoreRead.None, store.read())
    }

    @Test
    fun `a written game reads back`() {
        store.write(save(1_000))
        assertEquals(StoreRead.Found(save(1_000)), store.read())
    }

    @Test
    fun `writing again replaces the previous save`() {
        store.write(save(1_000))
        store.write(save(2_000))
        assertEquals(StoreRead.Found(save(2_000)), store.read())
    }

    @Test
    fun `clearing removes the save and its temporary file`() {
        store.write(save(1_000))
        File(folder.root, "current_game.txt.tmp").writeText("half a write")
        store.clear()
        assertEquals(StoreRead.None, store.read())
        assertFalse(File(folder.root, "current_game.txt.tmp").exists())
    }

    @Test
    fun `a damaged file reads as corrupt and is left for the caller to clear`() {
        file.writeText("this is not a save")
        assertTrue(store.read() is StoreRead.Corrupt)
        assertTrue(file.exists())
    }

    @Test
    fun `an interrupted write leaves the previous save intact`() {
        store.write(save(1_000))
        // A crash during the next write leaves only the temporary file behind, never a half-written save.
        File(folder.root, "current_game.txt.tmp").writeText("SHIFT-SAVE 1\nmode camp")
        assertEquals(StoreRead.Found(save(1_000)), store.read())
    }

    @Test
    fun `the folder is created when missing`() {
        val nested = FileGameStore(File(folder.root, "a/b/current_game.txt"))
        nested.write(save(5))
        assertEquals(StoreRead.Found(save(5)), nested.read())
    }
}
