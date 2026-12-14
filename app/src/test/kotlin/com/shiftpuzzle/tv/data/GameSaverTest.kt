package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.SavedSession
import com.shiftpuzzle.tv.model.GameMode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Collections

class GameSaverTest {

    private class RecordingStore(private val failWrites: Boolean = false) : GameStore {
        val log: MutableList<String> = Collections.synchronizedList(mutableListOf())
        override fun read(): StoreRead = StoreRead.None
        override fun write(save: SaveGame) {
            if (failWrites) throw java.io.IOException("disk full")
            log += "write ${save.elapsedMillis}"
        }
        override fun clear() {
            log += "clear"
        }
    }

    private fun save(elapsed: Long) = SaveGame(
        SavedSession(GameMode.Campaign(1), emptyList(), emptyList(), emptyList(), 0),
        elapsedMillis = elapsed,
        selectedCell = 0,
    )

    @Test
    fun `saves are written in order and flush waits for them`() {
        val store = RecordingStore()
        val saver = GameSaver(store)
        saver.save(save(1))
        saver.save(save(2))
        saver.clear()
        saver.save(save(3))
        saver.flush()
        assertEquals(listOf("write 1", "write 2", "clear", "write 3"), store.log.toList())
    }

    @Test
    fun `a failing disk never throws into the game`() {
        val saver = GameSaver(RecordingStore(failWrites = true))
        saver.save(save(1))
        saver.flush() // must not throw
    }
}
