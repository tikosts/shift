package com.shiftpuzzle.tv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shiftpuzzle.tv.data.GameStore
import com.shiftpuzzle.tv.data.ProgressRepository
import com.shiftpuzzle.tv.data.ProgressStore
import com.shiftpuzzle.tv.data.StoreRead
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.LevelResult
import com.shiftpuzzle.tv.domain.StartPoint
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.ui.game.GameScreen
import com.shiftpuzzle.tv.ui.game.ResultsScreen
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftTheme

/** Where the player is. M6: playing a level, or looking at its result. The hub and levels path arrive in M7. */
private sealed interface AppScreen {
    /** [attempt] changes on Replay so the level starts from a fresh game. */
    data class Playing(val level: Int, val attempt: Int = 0) : AppScreen
    data class Results(val result: LevelResult, val attempt: Int) : AppScreen
}

/**
 * App root. Until the hub exists (M7) it opens the saved game's level, or the next unsolved level,
 * and moves between playing and results.
 */
@Composable
fun ShiftApp(
    gameStore: GameStore = rememberGameStore(),
    progressStore: ProgressStore = rememberProgressStore(),
) {
    val repository = remember(progressStore) { ProgressRepository(progressStore) }
    var screen: AppScreen by remember(repository) {
        val savedLevel = ((gameStore.read() as? StoreRead.Found)?.save?.session?.mode as? GameMode.Campaign)?.level
        mutableStateOf(AppScreen.Playing(StartPoint.level(repository.progress.value, savedLevel)))
    }
    // Make sure the last result is on disk if the TV goes to sleep or the app is sent away.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { repository.flush() }

    val motion = LocalMotionSpec.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShiftColors.Background)
            .testTag(TestTags.ROOT),
    ) {
        Crossfade(
            targetState = screen,
            animationSpec = if (motion.screenMs > 0) tween(motion.screenMs) else snap(),
            label = "screen",
        ) { current ->
            when (current) {
                is AppScreen.Playing -> GameScreen(
                    level = current.level,
                    attempt = current.attempt,
                    store = gameStore,
                    progress = repository,
                    onSolved = { screen = AppScreen.Results(it, current.attempt) },
                )
                is AppScreen.Results -> ResultsScreen(
                    result = current.result,
                    onNextLevel = {
                        val next = (current.result.level + 1).coerceAtMost(LevelCatalog.LEVEL_COUNT)
                        screen = AppScreen.Playing(next)
                    },
                    onReplay = { screen = AppScreen.Playing(current.result.level, current.attempt + 1) },
                )
            }
        }
    }
}

object TestTags {
    const val ROOT = "root"
    const val LOGO = "logo"
}

@Preview(device = "id:tv_1080p", showBackground = true, backgroundColor = 0xFF12131C)
@Composable
private fun ShiftAppPreview() {
    ShiftTheme { ShiftApp() }
}
