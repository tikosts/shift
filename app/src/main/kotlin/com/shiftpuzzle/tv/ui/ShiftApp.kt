package com.shiftpuzzle.tv.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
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
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.ui.components.ConfirmDialog
import com.shiftpuzzle.tv.ui.components.ToastPill
import com.shiftpuzzle.tv.ui.game.GameScreen
import com.shiftpuzzle.tv.ui.game.ResultsScreen
import com.shiftpuzzle.tv.ui.game.moveCountText
import com.shiftpuzzle.tv.ui.home.ContinueInfo
import com.shiftpuzzle.tv.ui.home.HomeFocus
import com.shiftpuzzle.tv.ui.home.HomeScreen
import com.shiftpuzzle.tv.ui.home.PrimaryAction
import com.shiftpuzzle.tv.ui.levels.LevelsScreen
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneOffset

/** Where the player is. Settings, Progress and Daily screens arrive in later milestones. */
private sealed interface AppScreen {
    data class Home(val focus: HomeFocus = HomeFocus.Primary) : AppScreen

    /** [focusLevel] is the level the path should highlight when it opens. */
    data class Levels(val focusLevel: Int) : AppScreen

    /** [attempt] changes on Replay so the level starts from a fresh game. */
    data class Playing(val level: Int, val attempt: Int = 0) : AppScreen
    data class Results(val result: LevelResult, val attempt: Int) : AppScreen
}

/** A pending "Start Level N?" because another game is unfinished (the design spec §7). */
private data class StartGuard(val level: Int, val unfinished: ContinueInfo)

private const val SOON_TOAST = "Coming in a later update"
private const val TOAST_MS = 2_200L

/**
 * App root: Home → Levels → Playing → Results, with Back moving up one step. The save file is read
 * whenever Home or Levels opens so Continue and the new-game guard always reflect what is on disk.
 */
@Composable
fun ShiftApp(
    gameStore: GameStore = rememberGameStore(),
    progressStore: ProgressStore = rememberProgressStore(),
    today: () -> LocalDate = { LocalDate.now(ZoneOffset.UTC) },
) {
    val repository = remember(progressStore) { ProgressRepository(progressStore) }
    val progress by repository.progress.collectAsState()
    var screen: AppScreen by remember(repository) { mutableStateOf(AppScreen.Home()) }
    var guard by remember { mutableStateOf<StartGuard?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(TOAST_MS)
            toast = null
        }
    }
    val activity = LocalActivity.current
    // Make sure the last result is on disk if the TV goes to sleep or the app is sent away.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { repository.flush() }

    /** The unfinished campaign game on disk, if any (read again each time a screen needs it). */
    fun savedGame(): ContinueInfo? {
        val save = (gameStore.read() as? StoreRead.Found)?.save ?: return null
        val level = (save.session.mode as? GameMode.Campaign)?.level ?: return null
        return ContinueInfo(level, save.session.moves.size, save.elapsedMillis)
    }

    /** Opens a level, asking first if that would discard a different unfinished game. */
    fun start(level: Int) {
        val unfinished = savedGame()
        if (unfinished != null && unfinished.level != level) {
            guard = StartGuard(level, unfinished)
        } else {
            screen = AppScreen.Playing(level)
        }
    }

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
                is AppScreen.Home -> {
                    var focus by remember { mutableStateOf(current.focus) }
                    val saved = remember(current) { savedGame() }
                    HomeScreen(
                        progress = progress,
                        saved = saved,
                        today = today(),
                        initialFocus = current.focus,
                        onFocusChange = { focus = it },
                        onPrimary = { action ->
                            when (action) {
                                is PrimaryAction.Continue -> screen = AppScreen.Playing(action.info.level)
                                is PrimaryAction.PlayNext -> start(action.level)
                                PrimaryAction.ReplayLevels -> screen = AppScreen.Levels(1)
                            }
                        },
                        onLevels = {
                            screen = AppScreen.Levels(progress.nextUnsolved() ?: 1)
                        },
                        onProgress = { toast = SOON_TOAST },
                        onSettings = { toast = SOON_TOAST },
                        onDaily = { toast = SOON_TOAST },
                        onExit = { activity?.finish() },
                        active = guard == null,
                    )
                }
                is AppScreen.Levels -> LevelsScreen(
                    progress = progress,
                    initialLevel = current.focusLevel,
                    onFocusLevel = { },
                    onPlay = { level ->
                        screen = AppScreen.Levels(level) // coming back lands on the level that was played
                        start(level)
                    },
                    onBack = { screen = AppScreen.Home(HomeFocus.Levels) },
                    active = guard == null,
                )
                is AppScreen.Playing -> GameScreen(
                    level = current.level,
                    attempt = current.attempt,
                    store = gameStore,
                    progress = repository,
                    onSolved = { screen = AppScreen.Results(it, current.attempt) },
                    onExit = { screen = AppScreen.Home() },
                )
                is AppScreen.Results -> ResultsScreen(
                    result = current.result,
                    onNextLevel = {
                        val next = (current.result.level + 1).coerceAtMost(LevelCatalog.LEVEL_COUNT)
                        screen = AppScreen.Playing(next)
                    },
                    onReplay = { screen = AppScreen.Playing(current.result.level, current.attempt + 1) },
                    onLevels = { screen = AppScreen.Levels(current.result.level) },
                )
            }
        }
        guard?.let { pending ->
            ConfirmDialog(
                title = "Start Level ${pending.level}?",
                body = "You have an unfinished game on Level ${pending.unfinished.level} " +
                    "(${moveCountText(pending.unfinished.moves)}). Starting now discards that board. " +
                    "Your stars and solved levels are kept.",
                cancelLabel = "Cancel",
                confirmLabel = "Start new",
                onCancel = { guard = null },
                onConfirm = {
                    gameStore.clear()
                    guard = null
                    screen = AppScreen.Playing(pending.level)
                },
            )
        }
        toast?.let { ToastPill(it) }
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
