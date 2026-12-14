package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.LevelRecord
import com.shiftpuzzle.tv.domain.LevelResult
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.Totals
import com.shiftpuzzle.tv.domain.complete
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The on-disk text format of the campaign progress:
 *
 * ```
 * SHIFT-PROGRESS 1
 * totals 1234 567890 12      moves, active milliseconds, solves
 * level 1 3 14 65000         level, best stars, best moves, best milliseconds
 * ```
 * Strict, like [SaveCodec]: anything unexpected makes the whole file [ProgressDecoded.Bad].
 */
object ProgressCodec {
    const val VERSION = 1
    private const val HEADER = "SHIFT-PROGRESS"

    fun encode(progress: PlayerProgress): String = buildString {
        appendLine("$HEADER $VERSION")
        val t = progress.totals
        appendLine("totals ${t.moves} ${t.timeMillis} ${t.solves}")
        progress.levels.toSortedMap().forEach { (level, r) ->
            appendLine("level $level ${r.bestStars} ${r.bestMoves} ${r.bestTimeMillis}")
        }
    }

    fun decode(text: String): ProgressDecoded {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.firstOrNull() != "$HEADER $VERSION") return bad("unknown header or version")
        var totals: Totals? = null
        val levels = LinkedHashMap<Int, LevelRecord>()
        for (line in lines.drop(1)) {
            val parts = line.split(' ')
            when (parts[0]) {
                "totals" -> {
                    if (totals != null || parts.size != 4) return bad("bad totals line")
                    val moves = parts[1].toLongOrNull()
                    val time = parts[2].toLongOrNull()
                    val solves = parts[3].toIntOrNull()
                    if (moves == null || time == null || solves == null || moves < 0 || time < 0 || solves < 0) {
                        return bad("bad totals values")
                    }
                    totals = Totals(moves, time, solves)
                }
                "level" -> {
                    if (parts.size != 5) return bad("bad level line")
                    val level = parts[1].toIntOrNull()
                    val stars = parts[2].toIntOrNull()
                    val moves = parts[3].toIntOrNull()
                    val time = parts[4].toLongOrNull()
                    if (level == null || stars == null || moves == null || time == null) return bad("bad level values")
                    if (level !in 1..LevelCatalog.LEVEL_COUNT || level in levels) return bad("bad level number $level")
                    if (stars !in 1..3 || moves <= 0 || time < 0) return bad("bad record for level $level")
                    levels[level] = LevelRecord(stars, moves, time)
                }
                else -> return bad("unexpected line '${parts[0]}'")
            }
        }
        return ProgressDecoded.Ok(PlayerProgress(levels, totals ?: return bad("missing totals")))
    }

    private fun bad(reason: String) = ProgressDecoded.Bad(reason)
}

sealed interface ProgressDecoded {
    data class Ok(val progress: PlayerProgress) : ProgressDecoded
    data class Bad(val reason: String) : ProgressDecoded
}

/** Where the campaign progress lives. */
interface ProgressStore {
    /** The stored progress; empty if there is none. A damaged file is set aside, never deleted or overwritten. */
    fun read(): PlayerProgress
    fun write(progress: PlayerProgress)
}

/**
 * A single file, written atomically. If the file can't be understood it is renamed to `<name>.corrupt`
 * (kept for recovery) and the player starts from empty progress: damaged data is never silently overwritten.
 */
class FileProgressStore(private val file: File) : ProgressStore {

    @Synchronized
    override fun read(): PlayerProgress {
        if (!file.exists()) return PlayerProgress()
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        val decoded = text?.let(ProgressCodec::decode)
        if (decoded is ProgressDecoded.Ok) return decoded.progress
        val backup = File(file.parentFile, file.name + ".corrupt")
        runCatching {
            backup.delete()
            file.renameTo(backup)
        }
        return PlayerProgress()
    }

    @Synchronized
    override fun write(progress: PlayerProgress) = writeAtomically(file, ProgressCodec.encode(progress))
}

/**
 * The player's progress in memory, backed by a [ProgressStore]. Reads once at start; every completed level
 * updates the in-memory value immediately and is written on a background thread, in order.
 */
class ProgressRepository(
    private val store: ProgressStore,
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "shift-progress").apply { isDaemon = true }
    },
) {
    private val _progress = MutableStateFlow(store.read())
    val progress: StateFlow<PlayerProgress> = _progress.asStateFlow()

    /** Records a solved level and returns what to show on the Results screen. */
    @Synchronized
    fun complete(level: Int, moves: Int, timeMillis: Long, initialDistance: Int): LevelResult {
        val (next, result) = _progress.value.complete(level, moves, timeMillis, initialDistance)
        _progress.value = next
        executor.execute { runCatching { store.write(next) } }
        return result
    }

    /** Waits briefly for queued writes; used when the app leaves the screen and in tests. */
    fun flush() {
        runCatching { executor.submit {}.get(750, TimeUnit.MILLISECONDS) }
    }
}
