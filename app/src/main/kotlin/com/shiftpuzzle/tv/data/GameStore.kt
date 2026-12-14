package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.SaveGame
import java.io.File
import java.io.IOException

sealed interface StoreRead {
    /** No saved game. */
    data object None : StoreRead
    data class Found(val save: SaveGame) : StoreRead

    /** A file exists but can't be read or understood. */
    data class Corrupt(val reason: String) : StoreRead
}

/** Where the one unfinished game lives. */
interface GameStore {
    fun read(): StoreRead
    fun write(save: SaveGame)
    fun clear()
}

/**
 * A single file in the app's private storage. Writes go to a temporary file first and are then renamed
 * over the real one, so a crash or power cut mid-write leaves the previous save intact.
 */
class FileGameStore(private val file: File) : GameStore {
    private val temp = File(file.parentFile, file.name + ".tmp")

    override fun read(): StoreRead {
        if (!file.exists()) return StoreRead.None
        val text = try {
            file.readText(Charsets.UTF_8)
        } catch (e: IOException) {
            return StoreRead.Corrupt("unreadable: ${e.message}")
        }
        return when (val decoded = SaveCodec.decode(text)) {
            is Decoded.Ok -> StoreRead.Found(decoded.save)
            is Decoded.Bad -> StoreRead.Corrupt(decoded.reason)
        }
    }

    @Synchronized
    override fun write(save: SaveGame) {
        file.parentFile?.mkdirs()
        temp.writeText(SaveCodec.encode(save), Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            // Some file systems refuse to rename over an existing file.
            file.delete()
            if (!temp.renameTo(file)) throw IOException("Couldn't replace ${file.name}")
        }
    }

    @Synchronized
    override fun clear() {
        file.delete()
        temp.delete()
    }
}
