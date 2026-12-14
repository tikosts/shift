package com.shiftpuzzle.tv.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.ui.theme.MotionSpec

/**
 * Gameplay state holder. M3 scope: a campaign level's board and its interaction; the timer, star pace,
 * persistence and solved sequence arrive in M4–M6.
 */
class GameViewModel(level: Int) : ViewModel() {

    /** Current animation values, set by the screen from the theme so slide timing matches the UI. */
    @Volatile
    var motion: MotionSpec = MotionSpec.Full

    val spec = checkNotNull(LevelCatalog.level(level)) { "Unknown level $level" }

    val board = BoardController(
        initial = GameRules.start(GameMode.Campaign(level), spec.board),
        scope = viewModelScope,
        slideMillis = { motion.tileSlideMs },
    )
}
