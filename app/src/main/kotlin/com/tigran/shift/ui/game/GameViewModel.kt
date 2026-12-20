package com.tigran.shift.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tigran.shift.data.GameSaver
import com.tigran.shift.data.GameStore
import com.tigran.shift.data.ProgressRepository
import com.tigran.shift.data.StoreRead
import com.tigran.shift.domain.DailyChallenge
import com.tigran.shift.domain.GameRestorer
import com.tigran.shift.domain.GameRules
import com.tigran.shift.domain.LevelCatalog
import com.tigran.shift.domain.PlayClock
import com.tigran.shift.domain.RestoreResult
import com.tigran.shift.domain.SolveResult
import com.tigran.shift.domain.StarRules
import com.tigran.shift.model.Board
import com.tigran.shift.model.GameMode
import com.tigran.shift.data.GameSaveSink
import com.tigran.shift.domain.BonusSpec
import com.tigran.shift.domain.BonusConfig
import com.tigran.shift.model.Tier
import com.tigran.shift.ui.theme.MotionSpec

/**
 * Gameplay state holder for a campaign level or a Daily. On creation it looks for a saved game:
 * - a valid save for this puzzle is restored, paused, on the "Welcome back" sheet;
 * - a damaged save is dropped and the player is told once;
 * - a valid save for a different game is left untouched (nothing is written until the player acts).
 * Solving records the result in [progress] at once. One instance lives for one visit to the game screen.
 * A gold bonus is different: it never reads or writes the saved game (so the unfinished campaign board is
 * untouched) and always starts fresh with its countdown.
 */
class GameViewModel(val mode: GameMode, store: GameStore, progress: ProgressRepository) : ViewModel() {

    /** Current animation values, set by the screen from the theme so slide timing matches the UI. */
    @Volatile
    var motion: MotionSpec = MotionSpec.Full

    /** The tier of a campaign level; null for a Daily. */
    val tier: Tier? = (mode as? GameMode.Campaign)?.let { Tier.of(it.level) }

    val starRules: StarRules = StarRules.Default

    /** The true minimum moves of this board: the three-star limit. Null for a gold bonus, which has no move stars. */
    val optimalMoves: Int? = when (mode) {
        is GameMode.Campaign -> checkNotNull(LevelCatalog.level(mode.level)) { "Unknown level ${mode.level}" }.optimalMoves
        is GameMode.Daily -> checkNotNull(DailyChallenge.forDate(mode.date)) { "No Daily for ${mode.date}" }.optimalMoves
        is GameMode.Bonus -> null
    }

    /** The gold bonus being played; null for a campaign level or a Daily. */
    val bonus: BonusSpec? = (mode as? GameMode.Bonus)?.let { BonusConfig.of(it.number) }

    val game: GameController

    private val saver = GameSaver(store)

    init {
        val startBoard: Board = when (mode) {
            is GameMode.Campaign -> checkNotNull(LevelCatalog.level(mode.level)) { "Unknown level ${mode.level}" }.board
            is GameMode.Daily -> checkNotNull(DailyChallenge.forDate(mode.date)) { "No Daily for ${mode.date}" }.board
            is GameMode.Bonus -> BonusConfig.of(mode.number).board
        }
        val fresh = GameRules.start(mode, startBoard)
        var session = fresh
        var selected = GameRules.initialSelection(fresh.board)
        var state = GameState()

        when (val read = if (bonus != null) StoreRead.None else store.read()) {
            StoreRead.None -> Unit
            is StoreRead.Corrupt -> {
                store.clear() // dropped for good; the notice is shown once
                state = GameState(overlay = GameOverlay.CorruptSave)
            }
            is StoreRead.Found -> when (val restored = GameRestorer.restore(read.save)) {
                is RestoreResult.Invalid -> {
                    store.clear()
                    state = GameState(overlay = GameOverlay.CorruptSave)
                }
                is RestoreResult.Restored -> if (restored.game.session.mode == mode) {
                    val game = restored.game
                    session = game.session
                    selected = game.selected
                    state = GameState(
                        clock = PlayClock.restored(game.elapsedMillis, started = game.elapsedMillis > 0 || session.moveCount > 0),
                        overlay = GameOverlay.Pause,
                        welcomeBack = true,
                    )
                }
            }
        }

        game = GameController(
            initial = session,
            scope = viewModelScope,
            slideMillis = { motion.tileSlideMs },
            selected = selected,
            initialState = state,
            saver = if (bonus != null) GameSaveSink.None else saver,
            limitMillis = bonus?.limitMillis,
            onSolved = { solved, elapsed -> record(progress, solved.moveCount, elapsed, solved.initialDistance, optimalMoves) },
        )
    }

    private fun record(progress: ProgressRepository, moves: Int, elapsed: Long, distance: Int, optimal: Int?): SolveResult = when (mode) {
        is GameMode.Campaign -> progress.complete(mode.level, moves, elapsed, distance, checkNotNull(optimal))
        is GameMode.Daily -> progress.completeDaily(mode.date, moves, elapsed, distance, checkNotNull(optimal))
        is GameMode.Bonus -> progress.completeBonus(mode.number, moves, elapsed)
    }

    /** The screen is gone: finish pending writes and release the saver's thread. */
    override fun onCleared() {
        saver.close()
    }
}

/** "Level 7" or "Daily #348": how the puzzle is named in titles and dialogs. */
fun GameMode.displayName(): String = when (this) {
    is GameMode.Campaign -> "Level $level"
    is GameMode.Daily -> "Daily #${DailyChallenge.number(date)}"
    is GameMode.Bonus -> "Gold bonus $number"
}
