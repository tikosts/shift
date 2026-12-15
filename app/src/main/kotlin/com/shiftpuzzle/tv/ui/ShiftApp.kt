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
import com.shiftpuzzle.tv.data.SettingsRepository
import com.shiftpuzzle.tv.data.StoreRead
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.BonusResult
import com.shiftpuzzle.tv.ui.game.BonusResultsScreen
import com.shiftpuzzle.tv.ui.bonus.BonusFailScreen
import com.shiftpuzzle.tv.ui.bonus.BonusFailInfo
import com.shiftpuzzle.tv.ui.bonus.BonusChapterCard
import com.shiftpuzzle.tv.model.Tier
import com.shiftpuzzle.tv.domain.PathItem
import com.shiftpuzzle.tv.domain.BonusConfig
import com.shiftpuzzle.tv.domain.DailyResult
import com.shiftpuzzle.tv.domain.LevelResult
import com.shiftpuzzle.tv.domain.SolveResult
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.ui.audio.MusicScene
import com.shiftpuzzle.tv.ui.chapter.CampaignCompleteScreen
import com.shiftpuzzle.tv.ui.audio.rememberAudioOutputAvailable
import com.shiftpuzzle.tv.ui.chapter.ChapterCard
import com.shiftpuzzle.tv.ui.components.ConfirmDialog
import com.shiftpuzzle.tv.ui.components.InfoDialog
import com.shiftpuzzle.tv.ui.components.ToastPill
import com.shiftpuzzle.tv.ui.game.GameScreen
import com.shiftpuzzle.tv.ui.daily.DailyScreen
import com.shiftpuzzle.tv.ui.game.DailyResultsScreen
import com.shiftpuzzle.tv.ui.game.ResultsScreen
import com.shiftpuzzle.tv.ui.game.displayName
import com.shiftpuzzle.tv.ui.game.moveCountText
import com.shiftpuzzle.tv.ui.home.ContinueInfo
import com.shiftpuzzle.tv.ui.home.HomeFocus
import com.shiftpuzzle.tv.ui.home.HomeScreen
import com.shiftpuzzle.tv.ui.home.PrimaryAction
import com.shiftpuzzle.tv.ui.levels.LevelsScreen
import com.shiftpuzzle.tv.ui.progress.ProgressScreen
import com.shiftpuzzle.tv.ui.settings.SettingsItem
import com.shiftpuzzle.tv.ui.settings.SettingsScreen
import com.shiftpuzzle.tv.ui.welcome.HowToPlayScreen
import com.shiftpuzzle.tv.ui.welcome.WelcomeScreen
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneOffset

/** Where the player is. */
private sealed interface AppScreen {
    data class Home(val focus: HomeFocus = HomeFocus.Primary) : AppScreen

    /**
     * [focusLevel] is the level the path should highlight when it opens, or [focusBonus] the gold bonus node
     * instead. [toast] is shown as it opens ("Bonus attempt ended").
     */
    data class Levels(val focusLevel: Int, val focusBonus: Int? = null, val toast: String? = null) : AppScreen
    data object Daily : AppScreen
    data class Settings(val item: SettingsItem = SettingsItem.SoundEffects) : AppScreen
    data object Welcome : AppScreen

    /** [first] is true on the way in from Welcome; false when opened from Settings. */
    data class HowTo(val first: Boolean) : AppScreen
    data object Progress : AppScreen

    /** [attempt] changes on Replay so the puzzle starts from a fresh game. */
    data class Playing(val mode: GameMode, val attempt: Int = 0) : AppScreen
    data class Results(val result: SolveResult, val attempt: Int) : AppScreen

    /** The chapter card shown before a fresh campaign level. */
    data class Chapter(val level: Int, val attempt: Int = 0) : AppScreen
    data object CampaignComplete : AppScreen

    /** The gold card before a bonus attempt; [attempt] changes on Try again and Replay. */
    data class BonusChapter(val number: Int, val attempt: Int = 0) : AppScreen

    /** Mission not complete: the countdown ended. */
    data class BonusFail(val info: BonusFailInfo, val attempt: Int) : AppScreen
}

/** A pending "Start …?" because another game is unfinished (the design spec §7). */
private data class StartGuard(val mode: GameMode, val unfinished: ContinueInfo)

private const val BONUS_ENDED_TOAST = "Bonus attempt ended"
private const val SOON_TOAST = "Coming in a later update"
private const val TOAST_MS = 2_200L

/**
 * App root: Home → Levels / Daily → Playing → Results, with Back moving up one step. The save file is read
 * whenever Home, Levels or Daily opens so Continue and the new-game guard always reflect what is on disk.
 */
@Composable
fun ShiftApp(
    gameStore: GameStore = rememberGameStore(),
    progressStore: ProgressStore = rememberProgressStore(),
    settings: SettingsRepository,
    onMusicScene: (MusicScene) -> Unit = {},
    today: () -> LocalDate = { LocalDate.now(ZoneOffset.UTC) },
) {
    val repository = remember(progressStore) { ProgressRepository(progressStore) }
    val progress by repository.progress.collectAsState()
    val currentSettings by settings.settings.collectAsState()
    var screen: AppScreen by remember(repository) {
        mutableStateOf(if (settings.settings.value.welcomeSeen) AppScreen.Home() else AppScreen.Welcome)
    }
    // The board, and the chapter card that opens it, play the game track; its pause sheet and dialogs stay on it.
    val inGame = screen is AppScreen.Playing || screen is AppScreen.Chapter || screen is AppScreen.BonusChapter
    // A gold bonus (its chapter card and its board) has its own, brighter track.
    val inBonus = screen is AppScreen.BonusChapter ||
        (screen as? AppScreen.Playing)?.mode is GameMode.Bonus
    var gamePaused by remember { mutableStateOf(false) }
    LaunchedEffect(inGame, inBonus, gamePaused) {
        onMusicScene(
            when {
                !inGame -> MusicScene.Menu
                inBonus -> if (gamePaused) MusicScene.BonusPaused else MusicScene.Bonus
                gamePaused -> MusicScene.GamePaused
                else -> MusicScene.Game
            },
        )
    }
    var missingLevel by remember { mutableStateOf<Int?>(null) }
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
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        repository.flush()
        settings.flush()
    }

    /** The unfinished game on disk, if any (read again each time a screen needs it). */
    fun savedGame(): ContinueInfo? {
        val save = (gameStore.read() as? StoreRead.Found)?.save ?: return null
        return ContinueInfo(save.session.mode, save.session.moves.size, save.elapsedMillis)
    }

    /** The screen that opens [mode]: a chapter card before a fresh campaign level, the board otherwise. */
    fun begin(mode: GameMode, attempt: Int = 0, resume: Boolean = false): AppScreen =
        if (mode is GameMode.Campaign && !resume) AppScreen.Chapter(mode.level, attempt) else AppScreen.Playing(mode, attempt)

    /** Opens a puzzle, asking first if that would discard a different unfinished game. */
    fun start(mode: GameMode) {
        if (mode is GameMode.Campaign && LevelCatalog.level(mode.level) == null) {
            missingLevel = mode.level
            return
        }
        val unfinished = savedGame()
        if (unfinished != null && unfinished.mode != mode) {
            guard = StartGuard(mode, unfinished)
        } else {
            screen = begin(mode, resume = unfinished?.mode == mode)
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
                                is PrimaryAction.Continue -> screen = AppScreen.Playing(action.info.mode)
                                is PrimaryAction.PlayNext -> start(GameMode.Campaign(action.level))
                                PrimaryAction.ReplayLevels -> screen = AppScreen.Levels(1)
                            }
                        },
                        onLevels = {
                            screen = AppScreen.Levels(progress.nextUnsolved() ?: 1)
                        },
                        onProgress = { screen = AppScreen.Progress },
                        onSettings = { screen = AppScreen.Settings() },
                        onDaily = { screen = AppScreen.Daily },
                        onExit = { activity?.finish() },
                        active = guard == null,
                    )
                }
                is AppScreen.Levels -> LevelsScreen(
                    progress = progress,
                    initialItem = current.focusBonus?.let { PathItem.Bonus(it) } ?: PathItem.Level(current.focusLevel),
                    initialToast = current.toast,
                    onFocusLevel = { },
                    onPlay = { level ->
                        screen = AppScreen.Levels(level) // coming back lands on the level that was played
                        start(GameMode.Campaign(level))
                    },
                    // A bonus never touches the saved game, so it needs no "discard your unfinished game?" guard.
                    onPlayBonus = { number -> screen = AppScreen.BonusChapter(number) },
                    onBack = { screen = AppScreen.Home(HomeFocus.Levels) },
                    active = guard == null,
                )
                AppScreen.Daily -> {
                    val date = today()
                    val saved = remember { savedGame()?.takeIf { it.mode == GameMode.Daily(date) } }
                    DailyScreen(
                        today = date,
                        progress = progress,
                        inProgress = saved,
                        onPlay = { start(GameMode.Daily(date)) },
                        onReplay = { screen = AppScreen.Playing(GameMode.Daily(date), attempt = 1) },
                        onBack = { screen = AppScreen.Home(HomeFocus.Daily) },
                    )
                }
                is AppScreen.Settings -> SettingsScreen(
                    initialItem = current.item,
                    audioAvailable = rememberAudioOutputAvailable(),
                    settings = currentSettings,
                    progress = progress,
                    hasUnfinishedGame = remember { savedGame() != null },
                    onChange = settings::update,
                    onHowToPlay = { screen = AppScreen.HowTo(first = false) },
                    onReset = {
                        repository.reset()
                        gameStore.clear() // an unfinished game belongs to the progress that was just cleared
                    },
                    onBack = { screen = AppScreen.Home(HomeFocus.Settings) },
                )
                AppScreen.Progress -> ProgressScreen(
                    progress = progress,
                    today = today(),
                    onBack = { screen = AppScreen.Home(HomeFocus.Progress) },
                )
                AppScreen.Welcome -> WelcomeScreen(
                    onStart = { screen = AppScreen.HowTo(first = true) },
                    onExit = { activity?.finish() },
                )
                is AppScreen.HowTo -> HowToPlayScreen(
                    onStart = {
                        if (current.first) {
                            settings.update { it.copy(welcomeSeen = true) }
                            screen = AppScreen.Home()
                        } else {
                            screen = AppScreen.Settings(SettingsItem.HowToPlay)
                        }
                    },
                    onBack = {
                        screen = if (current.first) AppScreen.Welcome else AppScreen.Settings(SettingsItem.HowToPlay)
                    },
                )
                is AppScreen.Playing -> GameScreen(
                    mode = current.mode,
                    attempt = current.attempt,
                    store = gameStore,
                    progress = repository,
                    onSolved = { screen = AppScreen.Results(it, current.attempt) },
                    onExit = { screen = AppScreen.Home() },
                    onPausedChange = { gamePaused = it },
                    onBonusLeave = {
                        val number = (current.mode as? GameMode.Bonus)?.number ?: 1
                        screen = AppScreen.Levels(1, focusBonus = number, toast = BONUS_ENDED_TOAST)
                    },
                    onTimeUp = { info -> screen = AppScreen.BonusFail(info, current.attempt) },
                )
                is AppScreen.Chapter -> ChapterCard(
                    level = current.level,
                    onDone = { screen = AppScreen.Playing(GameMode.Campaign(current.level), current.attempt) },
                    onBack = { screen = AppScreen.Levels(current.level) },
                )
                is AppScreen.BonusChapter -> BonusChapterCard(
                    number = current.number,
                    onDone = { screen = AppScreen.Playing(GameMode.Bonus(current.number), current.attempt) },
                    onBack = { screen = AppScreen.Levels(1, focusBonus = current.number) },
                )
                is AppScreen.BonusFail -> BonusFailScreen(
                    info = current.info,
                    onTryAgain = { screen = AppScreen.BonusChapter(current.info.number, current.attempt + 1) },
                    onLevels = { screen = AppScreen.Levels(1, focusBonus = current.info.number) },
                )
                AppScreen.CampaignComplete -> CampaignCompleteScreen(
                    progress = progress,
                    onProgress = { screen = AppScreen.Progress },
                    onLevels = { screen = AppScreen.Levels(1) },
                    onHome = { screen = AppScreen.Home() },
                )
                is AppScreen.Results -> when (val result = current.result) {
                    is LevelResult -> ResultsScreen(
                        result = result,
                        onNextLevel = {
                            val next = (result.level + 1).coerceAtMost(LevelCatalog.LEVEL_COUNT)
                            screen = begin(GameMode.Campaign(next))
                        },
                        onReplay = { screen = begin(GameMode.Campaign(result.level), current.attempt + 1) },
                        onLevels = { screen = AppScreen.Levels(result.level) },
                        onCampaignComplete = { screen = AppScreen.CampaignComplete },
                        onPlayBonus = { number -> screen = AppScreen.BonusChapter(number) },
                    )
                    is DailyResult -> DailyResultsScreen(
                        result = result,
                        onHome = { screen = AppScreen.Home(HomeFocus.Daily) },
                        onReplay = { screen = AppScreen.Playing(GameMode.Daily(result.date), current.attempt + 1) },
                        onBack = { screen = AppScreen.Daily },
                    )
                    is BonusResult -> BonusResultsScreen(
                        result = result,
                        // The first level of the next tier; asks first if another game is unfinished, like any start.
                        onNextChapter = {
                            val next = BonusConfig.of(result.number).after.ordinal + 1
                            Tier.entries.getOrNull(next)?.let { start(GameMode.Campaign(it.levels.first)) }
                        },
                        onReplay = { screen = AppScreen.BonusChapter(result.number, current.attempt + 1) },
                        onLevels = { screen = AppScreen.Levels(1, focusBonus = result.number) },
                    )
                }
            }
        }
        guard?.let { pending ->
            ConfirmDialog(
                title = "Start ${pending.mode.displayName()}?",
                body = "You have an unfinished game on ${pending.unfinished.mode.displayName()} " +
                    "(${moveCountText(pending.unfinished.moves)}). Starting now discards that board. " +
                    "Your stars and solved levels are kept.",
                cancelLabel = "Cancel",
                confirmLabel = "Start new",
                onCancel = { guard = null },
                onConfirm = {
                    gameStore.clear()
                    guard = null
                    screen = begin(pending.mode)
                },
            )
        }
        missingLevel?.let { level ->
            InfoDialog(
                title = "Level $level couldn't be loaded",
                body = "This level's data isn't available in this version of SHIFT. Your progress is safe.",
                buttonLabel = "Back to levels",
                onDismiss = {
                    missingLevel = null
                    screen = AppScreen.Levels(level.coerceIn(1, LevelCatalog.LEVEL_COUNT))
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
    ShiftRoot()
}
