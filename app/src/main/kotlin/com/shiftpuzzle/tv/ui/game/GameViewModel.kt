package com.shiftpuzzle.tv.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiftpuzzle.tv.data.GameSaver
import com.shiftpuzzle.tv.data.GameStore
import com.shiftpuzzle.tv.data.ProgressRepository
import com.shiftpuzzle.tv.data.StoreRead
import com.shiftpuzzle.tv.domain.GameRestorer
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.PlayClock
import com.shiftpuzzle.tv.domain.RestoreResult
import com.shiftpuzzle.tv.domain.StarRules
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.ui.theme.MotionSpec

/**
 * Gameplay state holder for a campaign level. On creation it looks for a saved game:
 * - a valid save for this level is restored, paused, on the "Welcome back" sheet;
 * - a damaged save is dropped and the player is told once;
 * - a valid save for a different game is left untouched (nothing is written until the player acts).
 * Solving a level records the result in [progress] at once.
 */
class GameViewModel(level: Int, store: GameStore, progress: ProgressRepository) : ViewModel() {

    /** Current animation values, set by the screen from the theme so slide timing matches the UI. */
    @Volatile
    var motion: MotionSpec = MotionSpec.Full

    val spec = checkNotNull(LevelCatalog.level(level)) { "Unknown level $level" }

    val starRules: StarRules = StarRules.Default

    val game: GameController

    init {
        val mode = GameMode.Campaign(level)
        val fresh = GameRules.start(mode, spec.board)
        var session = fresh
        var selected = GameRules.initialSelection(fresh.board)
        var state = GameState()

        when (val read = store.read()) {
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
            saver = GameSaver(store),
            onSolved = { solved, elapsed ->
                progress.complete(level, solved.moveCount, elapsed, solved.initialDistance)
            },
        )
    }
}
