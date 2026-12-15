package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.SavedSession
import com.shiftpuzzle.tv.model.GameMode
import java.time.LocalDate

sealed interface Decoded {
    data class Ok(val save: SaveGame) : Decoded
    data class Bad(val reason: String) : Decoded
}

/**
 * The on-disk text format of an unfinished game. Plain lines, one `key value` pair each, with a version
 * header, so it needs no library and can be read in tests:
 *
 * ```
 * SHIFT-SAVE 1
 * mode campaign 7        (or: mode daily 2026-12-14)
 * initial 1,2,3,…        16 values
 * board 1,2,3,…          16 values
 * moves 3>7,7>11         from>to cell indices; "-" when there are none
 * d 12
 * elapsed 12345          active play milliseconds
 * selected 5
 * ```
 * Decoding is strict: anything missing, extra, malformed or of another version is [Decoded.Bad].
 * Whether the data is also *consistent* (legal moves, right board) is [com.shiftpuzzle.tv.domain.SessionValidator]'s job.
 */
object SaveCodec {
    const val VERSION = 1
    private const val HEADER = "SHIFT-SAVE"
    private val KEYS = listOf("mode", "initial", "board", "moves", "d", "elapsed", "selected")

    fun encode(save: SaveGame): String {
        val s = save.session
        val mode = when (val m = s.mode) {
            is GameMode.Campaign -> "campaign ${m.level}"
            is GameMode.Daily -> "daily ${m.date}"
            is GameMode.Bonus -> throw IllegalArgumentException("A gold bonus attempt is never saved")
        }
        val moves = if (s.moves.isEmpty()) "-" else s.moves.joinToString(",") { "${it.first}>${it.second}" }
        return buildString {
            appendLine("$HEADER $VERSION")
            appendLine("mode $mode")
            appendLine("initial ${s.initialBoard.joinToString(",")}")
            appendLine("board ${s.board.joinToString(",")}")
            appendLine("moves $moves")
            appendLine("d ${s.initialDistance}")
            appendLine("elapsed ${save.elapsedMillis}")
            appendLine("selected ${save.selectedCell}")
        }
    }

    fun decode(text: String): Decoded {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.firstOrNull() != "$HEADER $VERSION") return bad("unknown header or version")
        val fields = HashMap<String, String>()
        for (line in lines.drop(1)) {
            val key = line.substringBefore(' ')
            val value = line.substringAfter(' ', missingDelimiterValue = "")
            if (key !in KEYS || key in fields) return bad("unexpected or repeated line '$key'")
            fields[key] = value
        }
        if (fields.keys != KEYS.toSet()) return bad("missing lines")

        val mode = parseMode(fields.getValue("mode")) ?: return bad("bad mode")
        val initial = parseCells(fields.getValue("initial")) ?: return bad("bad initial board")
        val board = parseCells(fields.getValue("board")) ?: return bad("bad board")
        val moves = parseMoves(fields.getValue("moves")) ?: return bad("bad moves")
        val d = fields.getValue("d").toIntOrNull() ?: return bad("bad distance")
        val elapsed = fields.getValue("elapsed").toLongOrNull() ?: return bad("bad elapsed time")
        val selected = fields.getValue("selected").toIntOrNull() ?: return bad("bad selected cell")
        return Decoded.Ok(SaveGame(SavedSession(mode, initial, board, moves, d), elapsed, selected))
    }

    private fun bad(reason: String) = Decoded.Bad(reason)

    private fun parseMode(text: String): GameMode? {
        val parts = text.split(' ')
        if (parts.size != 2) return null
        return when (parts[0]) {
            "campaign" -> parts[1].toIntOrNull()?.let { GameMode.Campaign(it) }
            "daily" -> runCatching { LocalDate.parse(parts[1]) }.getOrNull()?.let { GameMode.Daily(it) }
            else -> null
        }
    }

    private fun parseCells(text: String): List<Int>? {
        val values = text.split(',').map { it.toIntOrNull() ?: return null }
        return values.takeIf { it.size == 16 }
    }

    private fun parseMoves(text: String): List<Pair<Int, Int>>? {
        if (text == "-") return emptyList()
        return text.split(',').map { pair ->
            val ends = pair.split('>')
            if (ends.size != 2) return null
            (ends[0].toIntOrNull() ?: return null) to (ends[1].toIntOrNull() ?: return null)
        }
    }
}
