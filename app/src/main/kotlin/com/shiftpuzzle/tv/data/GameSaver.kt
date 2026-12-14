package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.SaveGame
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** What the game calls to persist itself. */
interface GameSaveSink {
    fun save(game: SaveGame)
    fun clear()

    /** Make sure everything queued so far is on disk (called when the app is leaving the screen). */
    fun flush()

    /** Finish queued writes and release the background thread; the sink isn't used afterwards. */
    fun close()

    object None : GameSaveSink {
        override fun save(game: SaveGame) = Unit
        override fun clear() = Unit
        override fun flush() = Unit
        override fun close() = Unit
    }
}

/**
 * Saves on a single background thread, in order, so a slide never waits for the disk. [flush] waits a
 * short time for the queue to finish, for the moment the app goes to the background.
 * Failures are swallowed on purpose: not being able to save must never crash or interrupt play.
 */
class GameSaver(
    private val store: GameStore,
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "shift-save").apply { isDaemon = true }
    },
    private val flushTimeoutMillis: Long = 750,
) : GameSaveSink {

    override fun save(game: SaveGame) {
        executor.execute { runCatching { store.write(game) } }
    }

    override fun clear() {
        executor.execute { runCatching { store.clear() } }
    }

    override fun flush() {
        runCatching { executor.submit {}.get(flushTimeoutMillis, TimeUnit.MILLISECONDS) }
    }

    override fun close() {
        flush()
        executor.shutdown()
    }
}
