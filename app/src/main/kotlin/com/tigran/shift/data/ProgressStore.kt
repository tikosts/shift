package com.tigran.shift.data

import com.tigran.shift.domain.BonusConfig
import com.tigran.shift.domain.BonusRecord
import com.tigran.shift.domain.BonusResult
import com.tigran.shift.domain.LevelCatalog
import com.tigran.shift.domain.DailyRecord
import com.tigran.shift.domain.DailyResult
import com.tigran.shift.domain.LevelRecord
import com.tigran.shift.domain.LevelResult
import com.tigran.shift.domain.PlayerProgress
import com.tigran.shift.domain.Totals
import com.tigran.shift.domain.complete
import com.tigran.shift.domain.completeBonus
import com.tigran.shift.domain.completeDaily
import java.time.LocalDate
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
 * SHIFT-PROGRESS 3
 * totals 1234 567890 12 3    moves, active milliseconds, solves, Daily solves
 * level 1 3 14 65000         level, best stars, best moves, best milliseconds
 * daily 2026-12-14 3 12 45000   UTC date, stars, moves, milliseconds (the official result)
 * bonus 1 2 42000          gold bonus number, best gold stars, best milliseconds
 * ```
 * Version 1 files (3-value totals, no daily lines) and version 2 files (no bonus lines) are still read;
 * bonuses then start empty. Strict, like [SaveCodec]: anything
 * unexpected makes the whole file [ProgressDecoded.Bad].
 */
object ProgressCodec {
    const val VERSION = 3
    private const val HEADER = "SHIFT-PROGRESS"

    fun encode(progress: PlayerProgress): String = buildString {
        appendLine("$HEADER $VERSION")
        val t = progress.totals
        appendLine("totals ${t.moves} ${t.timeMillis} ${t.solves} ${t.dailySolves}")
        progress.levels.toSortedMap().forEach { (level, r) ->
            appendLine("level $level ${r.bestStars} ${r.bestMoves} ${r.bestTimeMillis}")
        }
        progress.dailies.toSortedMap().forEach { (date, r) ->
            appendLine("daily $date ${r.stars} ${r.moves} ${r.timeMillis}")
        }
        progress.bonuses.toSortedMap().forEach { (number, r) ->
            appendLine("bonus $number ${r.bestGoldStars} ${r.bestTimeMillis}")
        }
    }

    fun decode(text: String): ProgressDecoded {
        val lines = text.lines().filter { it.isNotBlank() }
        val version = when (lines.firstOrNull()) {
            "$HEADER 1" -> 1
            "$HEADER 2" -> 2
            "$HEADER 3" -> 3
            else -> return bad("unknown header or version")
        }
        var totals: Totals? = null
        val levels = LinkedHashMap<Int, LevelRecord>()
        val dailies = LinkedHashMap<LocalDate, DailyRecord>()
        val bonuses = LinkedHashMap<Int, BonusRecord>()
        for (line in lines.drop(1)) {
            val parts = line.split(' ')
            when (parts[0]) {
                "totals" -> {
                    if (totals != null || parts.size != if (version == 1) 4 else 5) return bad("bad totals line")
                    val moves = parts[1].toLongOrNull()
                    val time = parts[2].toLongOrNull()
                    val solves = parts[3].toIntOrNull()
                    val dailySolves = if (version == 1) 0 else parts[4].toIntOrNull()
                    if (moves == null || time == null || solves == null || dailySolves == null ||
                        moves < 0 || time < 0 || solves < 0 || dailySolves < 0
                    ) {
                        return bad("bad totals values")
                    }
                    totals = Totals(moves, time, solves, dailySolves)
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
                "daily" -> {
                    if (version == 1 || parts.size != 5) return bad("bad daily line")
                    val date = runCatching { LocalDate.parse(parts[1]) }.getOrNull()
                    val stars = parts[2].toIntOrNull()
                    val moves = parts[3].toIntOrNull()
                    val time = parts[4].toLongOrNull()
                    if (date == null || stars == null || moves == null || time == null) return bad("bad daily values")
                    if (date in dailies || stars !in 1..3 || moves <= 0 || time < 0) return bad("bad daily record $date")
                    dailies[date] = DailyRecord(stars, moves, time)
                }
                "bonus" -> {
                    if (version < 3 || parts.size != 4) return bad("bad bonus line")
                    val number = parts[1].toIntOrNull()
                    val stars = parts[2].toIntOrNull()
                    val time = parts[3].toLongOrNull()
                    if (number == null || stars == null || time == null) return bad("bad bonus values")
                    if (number !in 1..BonusConfig.COUNT || number in bonuses) return bad("bad bonus number $number")
                    if (stars !in 1..BonusConfig.MAX_GOLD_STARS_PER_BONUS || time < 0) return bad("bad record for bonus $number")
                    bonuses[number] = BonusRecord(stars, time)
                }
                else -> return bad("unexpected line '${parts[0]}'")
            }
        }
        return ProgressDecoded.Ok(PlayerProgress(levels, totals ?: return bad("missing totals"), dailies, bonuses))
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
    fun complete(level: Int, moves: Int, timeMillis: Long, initialDistance: Int, optimalMoves: Int): LevelResult {
        val (next, result) = _progress.value.complete(level, moves, timeMillis, initialDistance, optimalMoves)
        _progress.value = next
        executor.execute { runCatching { store.write(next) } }
        return result
    }

    /** Clears every level, Daily and total (Settings → Reset progress, after the player confirmed). */
    @Synchronized
    fun reset() {
        _progress.value = PlayerProgress()
        executor.execute { runCatching { store.write(PlayerProgress()) } }
    }

    /** Records a solved Daily and returns what to show. A repeat of an already-solved date is practice only. */
    @Synchronized
    fun completeDaily(date: LocalDate, moves: Int, timeMillis: Long, initialDistance: Int, optimalMoves: Int): DailyResult {
        val (next, result) = _progress.value.completeDaily(date, moves, timeMillis, initialDistance, optimalMoves)
        if (next !== _progress.value) {
            _progress.value = next
            executor.execute { runCatching { store.write(next) } }
        }
        return result
    }

    /** Records a solved bonus and returns what to show. Gold stars and best time update independently. */
    @Synchronized
    fun completeBonus(number: Int, moves: Int, timeMillis: Long): BonusResult {
        val (next, result) = _progress.value.completeBonus(number, moves, timeMillis)
        _progress.value = next
        executor.execute { runCatching { store.write(next) } }
        return result
    }

    /** Waits briefly for queued writes; used when the app leaves the screen and in tests. */
    fun flush() {
        runCatching { executor.submit {}.get(750, TimeUnit.MILLISECONDS) }
    }
}
