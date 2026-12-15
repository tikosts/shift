package com.shiftpuzzle.tv.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import com.shiftpuzzle.tv.ui.theme.ThemedScreen
import com.shiftpuzzle.tv.ui.theme.ScreenTheme
import com.shiftpuzzle.tv.ui.bonus.thresholdText
import com.shiftpuzzle.tv.ui.bonus.thresholdMillis
import com.shiftpuzzle.tv.ui.bonus.goldGlyphs
import com.shiftpuzzle.tv.ui.bonus.GOLD_FILLED
import com.shiftpuzzle.tv.ui.bonus.BonusFailInfo
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.domain.tilesHome
import com.shiftpuzzle.tv.domain.Countdown
import com.shiftpuzzle.tv.domain.BonusSpec
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.compose.runtime.LaunchedEffect
import com.shiftpuzzle.tv.ui.audio.LocalSoundPlayer
import com.shiftpuzzle.tv.ui.audio.toCue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import com.shiftpuzzle.tv.ui.audio.SoundCue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.data.GameStore
import com.shiftpuzzle.tv.data.ProgressRepository
import com.shiftpuzzle.tv.domain.BoardNavigation
import com.shiftpuzzle.tv.domain.SolveResult
import com.shiftpuzzle.tv.domain.StarPace
import com.shiftpuzzle.tv.domain.formatElapsed
import com.shiftpuzzle.tv.domain.pace
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.ui.board.GameBoard
import com.shiftpuzzle.tv.ui.components.ConfirmDialog
import com.shiftpuzzle.tv.ui.components.InfoDialog
import com.shiftpuzzle.tv.ui.components.PauseSheet
import com.shiftpuzzle.tv.ui.components.PillButton
import com.shiftpuzzle.tv.ui.components.ShiftIcon
import com.shiftpuzzle.tv.ui.components.ToastPill
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.MotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import com.shiftpuzzle.tv.ui.theme.tierColor
import com.shiftpuzzle.tv.ui.theme.TierScreen
import com.shiftpuzzle.tv.ui.theme.LocalScreenColors
import com.shiftpuzzle.tv.ui.components.PipStyle
import com.shiftpuzzle.tv.ui.components.DifficultyPips
import com.shiftpuzzle.tv.model.Tier
import androidx.compose.foundation.layout.BoxScope
import kotlinx.coroutines.delay

object GameTags {
    const val SCREEN = "game-screen"
    const val MOVES = "game-moves"
    const val TIME = "game-time"
    const val PACE = "game-pace"
    const val UNDO = "game-undo"
    const val RESTART = "game-restart"
    const val PAUSE = "game-pause"
    const val STATUS = "game-status"
}

private const val TIMER_TICK_MS = 200L

private const val BONUS_WELCOME_BACK_MESSAGE =
    "Your attempt was paused while SHIFT was away. Nothing was lost; the countdown did not run."

private const val WELCOME_BACK_MESSAGE =
    "Your game was paused while SHIFT was away. Nothing was lost; the timer did not run."

/** Room for "★★★" on one line in the star pace card. */
private val StarLabelWidth = 48.dp

/**
 * The gameplay screen (the design spec §4.6): top bar, star pace and best record on the left, the
 * board, Undo/Restart/Pause on the right, and a status line. Pause sheet and the board button's restart confirmation are
 * overlays over it.
 *
 * Focus is explicit (no default traversal): the board is one focus target; Right from its last column
 * enters the action column beside the same row, Left from any action returns to the board.
 */
@Composable
fun GameScreen(
    mode: GameMode,
    store: GameStore,
    progress: ProgressRepository,
    onSolved: (SolveResult) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    /** Tells the caller whether a sheet or dialog is over the board (the music is turned down then). */
    onPausedChange: (Boolean) -> Unit = {},
    /** Changes on Replay so the same puzzle starts again from a fresh state holder. */
    attempt: Int = 0,
    /** A gold bonus only: the player confirmed leaving the attempt. */
    onBonusLeave: () -> Unit = {},
    /** A gold bonus only: the countdown ended 0.9 s ago with the puzzle unsolved. */
    onTimeUp: (BonusFailInfo) -> Unit = {},
) {
    // One state holder per visit: it is cleared when the screen leaves, so coming back (Continue, Replay,
    // another try at the same level) never meets the state of an earlier visit.
    val owner = remember(mode, attempt) {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    val vm: GameViewModel = viewModel(viewModelStoreOwner = owner) { GameViewModel(mode, store, progress) }
    val name = mode.displayName()
    vm.motion = LocalMotionSpec.current
    val game = vm.game
    val boardState by game.board.state.collectAsStateWithLifecycle()
    val gameState by game.state.collectAsStateWithLifecycle()
    val motion = LocalMotionSpec.current
    val sound = LocalSoundPlayer.current
    LaunchedEffect(gameState.paused) { onPausedChange(gameState.paused) }
    DisposableEffect(Unit) { onDispose { onPausedChange(false) } }
    LaunchedEffect(game) { game.board.events.collect { event -> event.toCue()?.let(sound::play) } }

    // Focus: one requester per focus target; `focus` is the one the player was last on, for the status
    // line and to give focus back after an overlay closes.
    val requesters = remember { GameFocus.entries.associateWith { FocusRequester() } }
    var focus by remember { mutableStateOf(GameFocus.Board) }
    val overlayClosed = gameState.overlay == GameOverlay.None
    LaunchedEffect(overlayClosed) {
        if (overlayClosed) requesters.getValue(focus).requestFocus()
    }
    fun focusAction(row: Int) {
        val target = when {
            row <= 1 -> GameFocus.Undo
            row == 2 -> GameFocus.Restart
            else -> GameFocus.Pause
        }
        requesters.getValue(target).requestFocus()
    }

    // Back pauses; it is always consumed here so it can never leave or discard the game.
    BackHandler { game.back() }
    // Backgrounding or TV sleep pauses the game and stops the clock.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { game.pauseAway() }

    // Solved: the result is already recorded; after the hop animation the Results screen takes over.
    val result = gameState.result
    LaunchedEffect(result) {
        if (result != null) {
            delay(motion.solvedToResultsMs.toLong())
            onSolved(result)
        }
    }

    // Time's up: the board is already locked and the status line says so; the fail screen follows after 0.9 s.
    val bonus = vm.bonus
    LaunchedEffect(gameState.timeUp) {
        if (gameState.timeUp && bonus != null) {
            sound.play(SoundCue.TimeUp) // the "oops"
            delay(TIME_UP_TO_FAIL_MS)
            val session = game.board.state.value.session
            onTimeUp(BonusFailInfo(bonus.number, session.board.tilesHome(), session.moveCount))
        }
    }
    // The pause sheet's Main menu asks first during a bonus: leaving ends the attempt.
    var askLeave by remember { mutableStateOf(false) }

    val clock = gameState.clock
    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(clock) {
        elapsedMs = game.elapsedMillis()
        while (clock.isRunning) {
            delay(TIMER_TICK_MS)
            elapsedMs = game.elapsedMillis()
        }
    }
    val timeNote = when {
        bonus != null -> if (!clock.isRunning && !clock.stopped) "paused" else null
        clock.stopped -> "stopped"
        !clock.started -> "starts on 1st move"
        !clock.isRunning -> "paused"
        else -> null
    }
    val remainingMs = bonus?.let { Countdown.remainingMillis(it.limitMillis, elapsedMs) }

    val session = boardState.session
    val accent = if (bonus != null) ShiftColors.Gold else vm.tier?.let { tierColor(it) } ?: ShiftColors.Daily
    val pace = vm.starRules.pace(session.moveCount, session.initialDistance)
    val canUndo = boardState.canUndo()
    val progressState by progress.progress.collectAsStateWithLifecycle()
    val bestText = when (mode) {
        is GameMode.Campaign -> progressState.record(mode.level)?.let {
            "${starGlyphs(it.bestStars)} ${moveCountText(it.bestMoves)} · ${formatElapsed(it.bestTimeMillis)}"
        }
        is GameMode.Daily -> progressState.daily(mode.date)?.let {
            "${starGlyphs(it.stars)} ${moveCountText(it.moves)} · ${formatElapsed(it.timeMillis)}"
        }
        is GameMode.Bonus -> progressState.bonus(mode.number)?.let {
            "${goldGlyphs(it.bestGoldStars)} best ${formatElapsed(it.bestTimeMillis)}"
        }
    }

    // A campaign level wears its tier's theme; the Daily keeps the neutral look.
    val campaignLevel = (mode as? GameMode.Campaign)?.level
    val screenModifier = modifier.fillMaxSize().testTag(GameTags.SCREEN)
    val body: @Composable BoxScope.() -> Unit = {
        if (remainingMs != null) {
            UrgentFrame(
                on = gameState.timeUp || (Countdown.isUrgent(remainingMs) && clock.isRunning),
                pulse = motion.mode == MotionMode.Full,
                fadeIn = motion.mode != MotionMode.Off,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TopBar(
                title = name,
                chipLabel = if (bonus != null) "$GOLD_FILLED Bonus · ${bonus.limitSeconds} s" else vm.tier?.label ?: "Normal",
                chipColor = accent,
                tier = vm.tier,
                moves = session.moveCount,
                timeLabel = if (bonus != null) "Left" else "Time",
                time = if (remainingMs != null) {
                    formatElapsed(Countdown.displaySeconds(remainingMs) * 1000L)
                } else {
                    formatElapsed(elapsedMs)
                },
                timeNote = timeNote,
                urgent = remainingMs != null && !gameState.timeUp && Countdown.isUrgent(remainingMs) && clock.isRunning,
                pulse = motion.mode == MotionMode.Full,
            )
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ShiftDimens.GameColumnGap),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(ShiftDimens.GameSideGap),
                ) {
                    if (bonus != null) {
                        GoldStarsCard(bonus, elapsedMs)
                    } else {
                        StarPaceCard(pace, motion)
                    }
                    BestCard(bestText, official = mode is GameMode.Daily, label = bonus == null)
                }
                GameBoard(
                    state = boardState,
                    tint = accent,
                    onNavigate = { direction ->
                        (game.navigate(direction) as? BoardNavigation.ExitRight)?.let { focusAction(it.row) }
                        true // every D-pad press is consumed here; default traversal is never used
                    },
                    onOk = game::ok,
                    focusRequester = requesters.getValue(GameFocus.Board),
                    onFocusChange = { if (it) focus = GameFocus.Board },
                    outline = if (vm.tier == Tier.Expert) tierColor(Tier.Expert) else null,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(ShiftDimens.GameSideGap),
                ) {
                    ActionButton(
                        area = GameFocus.Undo,
                        label = "Undo",
                        icon = ShiftIcon.Undo,
                        hint = if (!boardState.solved && !canUndo) "None" else null,
                        enabled = canUndo && !gameState.timeUp,
                        selectSound = false, // Undo has its own cue
                        tag = GameTags.UNDO,
                        onClick = game::undo,
                        requesters = requesters,
                        onFocus = { focus = it },
                        up = null,
                        down = GameFocus.Restart,
                    )
                    ActionButton(
                        area = GameFocus.Restart,
                        label = "Restart",
                        icon = ShiftIcon.Restart,
                        enabled = !boardState.solved && !gameState.timeUp,
                        tag = GameTags.RESTART,
                        onClick = game::requestRestart,
                        requesters = requesters,
                        onFocus = { focus = it },
                        up = GameFocus.Undo,
                        down = GameFocus.Pause,
                    )
                    ActionButton(
                        area = GameFocus.Pause,
                        label = "Pause",
                        icon = ShiftIcon.Pause,
                        enabled = !boardState.solved && !gameState.timeUp,
                        tag = GameTags.PAUSE,
                        onClick = game::pause,
                        requesters = requesters,
                        onFocus = { focus = it },
                        up = GameFocus.Restart,
                        down = null,
                    )
                }
            }
            StatusFooter(if (gameState.timeUp) StatusMessage("Time's up", StatusTone.Warning) else statusMessage(focus, boardState))
        }

        gameState.toast?.let { ToastPill(it.kind.text()) }

        val overlayFade = if (motion.overlayMs > 0) tween<Float>(motion.overlayMs) else snap()
        AnimatedVisibility(
            visible = gameState.overlay == GameOverlay.Pause && !askLeave,
            enter = fadeIn(overlayFade),
            exit = fadeOut(overlayFade),
        ) {
            PauseSheet(
                title = if (gameState.welcomeBack) "Welcome back" else "Paused",
                message = if (gameState.welcomeBack) {
                    if (bonus != null) BONUS_WELCOME_BACK_MESSAGE else WELCOME_BACK_MESSAGE
                } else {
                    null
                },
                summary = if (remainingMs != null) {
                    "$name · ${moveCountText(session.moveCount)} · ${formatElapsed(Countdown.displaySeconds(remainingMs) * 1000L)} left"
                } else {
                    "$name · ${moveCountText(session.moveCount)} · ${formatElapsed(elapsedMs)}"
                },
                onResume = game::resume,
                onRestart = game::requestRestart,
                onMainMenu = if (bonus != null) ({ askLeave = true }) else onExit,
            )
        }
        if (askLeave && gameState.overlay == GameOverlay.Pause) {
            ConfirmDialog(
                title = "Leave the bonus?",
                body = "This attempt ends and the countdown stops. You can try again any time from the levels path.",
                cancelLabel = "Keep playing",
                confirmLabel = "Leave",
                onCancel = { askLeave = false },
                onConfirm = onBonusLeave,
            )
        }
        AnimatedVisibility(
            visible = gameState.overlay == GameOverlay.CorruptSave,
            enter = fadeIn(overlayFade),
            exit = fadeOut(overlayFade),
        ) {
            InfoDialog(
                title = "We couldn't restore your last game",
                body = "The saved board was damaged, so it was cleared to keep things safe. " +
                    "Your solved levels, stars and settings are fine.",
                buttonLabel = "OK",
                onDismiss = game::dismissNotice,
            )
        }
        AnimatedVisibility(
            visible = gameState.overlay == GameOverlay.RestartConfirm,
            enter = fadeIn(overlayFade),
            exit = fadeOut(overlayFade),
        ) {
            ConfirmDialog(
                title = "Restart $name?",
                body = if (bonus != null) {
                    "The board returns to its starting layout and the countdown starts again."
                } else {
                    "The board returns to its starting layout. " +
                        "Your ${moveCountText(session.moveCount)} and ${formatElapsed(elapsedMs)} will be cleared."
                },
                cancelLabel = "Cancel",
                confirmLabel = "Restart",
                onCancel = game::cancelRestart,
                onConfirm = game::confirmRestart,
            )
        }
    }
    if (bonus != null) {
        ThemedScreen(ScreenTheme.Bonus, screenModifier, body)
    } else if (campaignLevel != null) {
        TierScreen(campaignLevel, screenModifier, body)
    } else {
        Box(screenModifier.background(ShiftColors.Background), content = body)
    }
}

@Composable
private fun TopBar(
    title: String,
    chipLabel: String,
    chipColor: Color,
    tier: Tier?,
    moves: Int,
    timeLabel: String,
    time: String,
    timeNote: String?,
    urgent: Boolean,
    pulse: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(title, style = ShiftType.HeadingSmall)
        Text(
            chipLabel,
            style = ShiftType.Caption.copy(color = ShiftColors.OnColor),
            modifier = Modifier
                .background(chipColor, ShiftShapes.Pill)
                .padding(horizontal = 11.dp, vertical = 5.dp),
        )
        if (tier != null) DifficultyPips(tier, PipStyle.TopBar)
        Spacer(Modifier.weight(1f))
        StatPill(label = "Moves", value = moves.toString(), tag = GameTags.MOVES)
        StatPill(label = timeLabel, value = time, note = timeNote, tag = GameTags.TIME, urgent = urgent, pulse = pulse)
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    tag: String,
    note: String? = null,
    /** The last ten seconds of a gold bonus: coral fill with dark text, pulsing unless motion is reduced. */
    urgent: Boolean = false,
    pulse: Boolean = false,
) {
    val scale = if (urgent && pulse) {
        val transition = rememberInfiniteTransition(label = "urgent-pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = URGENT_PULSE_SCALE,
            animationSpec = infiniteRepeatable(tween(URGENT_PULSE_HALF_MS), RepeatMode.Reverse),
            label = "urgent-scale",
        ).value
    } else {
        1f
    }
    val labelColor = if (urgent) ShiftColors.OnColor else ShiftColors.OnBackgroundMuted
    Row(
        modifier = Modifier
            .testTag(tag)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics(mergeDescendants = true) {
                contentDescription = "$label $value" + (note?.let { ", $it" } ?: "")
            }
            .background(if (urgent) ShiftColors.Danger else LocalScreenColors.current.surface, ShiftShapes.Pill)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(label, style = ShiftType.Caption.copy(color = labelColor))
        Text(value, style = if (urgent) ShiftType.PillValue.copy(color = ShiftColors.OnColor) else ShiftType.PillValue)
        if (note != null) Text(note, style = ShiftType.Caption.copy(color = labelColor))
    }
}

/**
 * The last 10 seconds of a gold bonus: a soft red glow along all four screen edges, over the background and under
 * the content. It breathes with the pill in Full motion, stays steady with reduced motion, and appears at once
 * with animations off. It never takes focus or input.
 */
@Composable
private fun BoxScope.UrgentFrame(on: Boolean, pulse: Boolean, fadeIn: Boolean) {
    val visible by animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = if (fadeIn) tween(300) else snap(),
        label = "urgent-frame-visible",
    )
    if (visible <= 0f) return
    val breathe = if (pulse) {
        rememberInfiniteTransition(label = "urgent-frame").animateFloat(
            initialValue = URGENT_FRAME_LOW,
            targetValue = URGENT_FRAME_HIGH,
            animationSpec = infiniteRepeatable(tween(URGENT_PULSE_HALF_MS), RepeatMode.Reverse),
            label = "urgent-frame-alpha",
        ).value
    } else {
        URGENT_FRAME_STEADY
    }
    val red = ShiftColors.Danger
    Box(
        Modifier
            .matchParentSize()
            .drawBehind {
                val depth = size.minDimension * URGENT_FRAME_DEPTH
                val edge = red.copy(alpha = breathe * visible)
                val clear = red.copy(alpha = 0f)
                drawRect(Brush.verticalGradient(listOf(edge, clear), startY = 0f, endY = depth), size = Size(size.width, depth))
                drawRect(
                    Brush.verticalGradient(listOf(clear, edge), startY = size.height - depth, endY = size.height),
                    topLeft = Offset(0f, size.height - depth), size = Size(size.width, depth),
                )
                drawRect(Brush.horizontalGradient(listOf(edge, clear), startX = 0f, endX = depth), size = Size(depth, size.height))
                drawRect(
                    Brush.horizontalGradient(listOf(clear, edge), startX = size.width - depth, endX = size.width),
                    topLeft = Offset(size.width - depth, 0f), size = Size(depth, size.height),
                )
            },
    )
}

private const val URGENT_FRAME_DEPTH = 0.065f
private const val URGENT_FRAME_LOW = 0.22f
private const val URGENT_FRAME_HIGH = 0.5f
private const val URGENT_FRAME_STEADY = 0.36f

/** The urgent pulse: 1 s per cycle, up to 1.06 x (the v1.2 spec §3.4). */
private const val URGENT_PULSE_SCALE = 1.06f
private const val URGENT_PULSE_HALF_MS = 500
private const val TIME_UP_TO_FAIL_MS = 900L

@Composable
private fun StarPaceCard(pace: StarPace, motion: MotionSpec) {
    Column(
        modifier = Modifier
            .testTag(GameTags.PACE)
            .fillMaxWidth()
            .background(LocalScreenColors.current.surface, ShiftShapes.CardSmall)
            .padding(horizontal = ShiftDimens.GameCardPaddingHorizontal, vertical = ShiftDimens.GameCardPaddingVertical),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text("Star pace", style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnBackgroundMuted))
        PaceRow(
            stars = "★★★",
            limit = pace.threeStarLimit,
            onPace = pace.onPaceForThree,
            chip = if (pace.onPaceForThree) "On pace" else "Missed",
        )
        PaceBar(used = pace.threeStarUsed, onPace = pace.onPaceForThree, motion = motion)
        PaceRow(
            stars = "★★",
            limit = pace.twoStarLimit,
            onPace = pace.onPaceForTwo,
            chip = when {
                !pace.onPaceForTwo -> "Missed"
                pace.onPaceForThree -> null
                else -> "On pace"
            },
        )
    }
}

@Composable
private fun PaceRow(stars: String, limit: Int, onPace: Boolean, chip: String?) {
    val textColor = if (onPace) ShiftColors.OnBackground else ShiftColors.Muted
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            stars,
            style = ShiftType.Body.copy(color = if (onPace) ShiftColors.Star else ShiftColors.Muted),
            softWrap = false,
            maxLines = 1,
            modifier = Modifier.width(StarLabelWidth),
        )
        Text(
            moveCountText(limit),
            style = ShiftType.Body.copy(
                color = textColor,
                textDecoration = if (onPace) null else TextDecoration.LineThrough,
            ),
        )
        Spacer(Modifier.weight(1f))
        if (chip != null) {
            Text(
                chip,
                style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnColor),
                modifier = Modifier
                    .background(if (onPace) ShiftColors.Success else ShiftColors.Danger, ShiftShapes.Pill)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

/** Progress toward the three-star move limit: sun while on pace, coral once missed. */
@Composable
private fun PaceBar(used: Float, onPace: Boolean, motion: MotionSpec) {
    val fraction by animateFloatAsState(
        used,
        if (motion.tileSlideMs > 0) tween(motion.tileSlideMs, easing = MotionSpec.EaseOut) else snap(),
        label = "pace",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(ShiftDimens.PaceBarHeight)
            .background(LocalScreenColors.current.raised, ShiftShapes.Pill),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(if (onPace) ShiftColors.Star else ShiftColors.Danger, ShiftShapes.Pill),
        )
    }
}

/**
 * The left card of a gold bonus (the v1.2 spec §3.4): the three gold-star thresholds, each Open (mint) until its
 * time has passed, then Gone (coral), dimmed and struck through. The words say it too, never colour alone.
 */
@Composable
private fun GoldStarsCard(spec: BonusSpec, elapsedMs: Long) {
    Column(
        modifier = Modifier
            .testTag(GameTags.PACE)
            .fillMaxWidth()
            .background(LocalScreenColors.current.surface, ShiftShapes.CardSmall)
            .padding(horizontal = ShiftDimens.GameCardPaddingHorizontal, vertical = ShiftDimens.GameCardPaddingVertical),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text("Gold stars", style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnBackgroundMuted))
        for (stars in 3 downTo 1) {
            val open = elapsedMs <= spec.thresholdMillis(stars)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${spec.thresholdText(stars).replace(GOLD_FILLED.repeat(stars), "$stars gold stars")}, " +
                        if (open) "open" else "gone"
                },
            ) {
                Text(
                    spec.thresholdText(stars),
                    style = ShiftType.Body.copy(
                        color = if (open) ShiftColors.Gold else ShiftColors.Muted,
                        textDecoration = if (open) null else TextDecoration.LineThrough,
                    ),
                    softWrap = false,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (open) "Open" else "Gone",
                    style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnColor),
                    modifier = Modifier
                        .background(if (open) ShiftColors.Success else ShiftColors.Danger, ShiftShapes.Pill)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/** Best record for a level (stars, moves, time, each the best ever) or the official result of a Daily. */
@Composable
private fun BestCard(bestText: String?, official: Boolean, label: Boolean = true) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LocalScreenColors.current.surface, ShiftShapes.CardSmall)
            .padding(horizontal = ShiftDimens.GameCardPaddingHorizontal, vertical = ShiftDimens.GameCardPaddingVertical),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (label) {
            Text(
                if (official) "Official ·" else "Best ·",
                style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted),
            )
        }
        Text(bestText ?: "no record yet", style = ShiftType.BodySmall)
    }
}

/** An action-column button. [up]/[down] are the neighbours; null means the edge (the press is swallowed). */
@Composable
private fun ActionButton(
    area: GameFocus,
    label: String,
    icon: ShiftIcon,
    tag: String,
    onClick: () -> Unit,
    requesters: Map<GameFocus, FocusRequester>,
    onFocus: (GameFocus) -> Unit,
    up: GameFocus?,
    down: GameFocus?,
    hint: String? = null,
    enabled: Boolean = true,
    selectSound: Boolean = true,
) {
    PillButton(
        label = label,
        selectSound = selectSound,
        icon = icon,
        hint = hint,
        enabled = enabled,
        onClick = onClick,
        focusRequester = requesters.getValue(area),
        onFocusChange = { if (it) onFocus(area) },
        onDirection = { direction ->
            when (direction) {
                Direction.Up -> up?.let { requesters.getValue(it).requestFocus() }
                Direction.Down -> down?.let { requesters.getValue(it).requestFocus() }
                Direction.Left -> requesters.getValue(GameFocus.Board).requestFocus()
                Direction.Right -> Unit
            }
            true
        },
        modifier = Modifier.width(ShiftDimens.ActionColumnWidth).testTag(tag),
    )
}

@Composable
private fun StatusFooter(message: StatusMessage) {
    Row(
        modifier = Modifier.fillMaxWidth().height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = when (message.tone) {
            StatusTone.Normal -> ShiftColors.OnBackground
            StatusTone.Warning -> ShiftColors.Danger
            StatusTone.Success -> ShiftColors.Success
        }
        Text(
            message.text,
            style = ShiftType.BodySmall.copy(color = color),
            modifier = Modifier
                .testTag(GameTags.STATUS)
                // Warnings and "Solved" are announced; ordinary selection changes are not (the board already is).
                .semantics { if (message.tone != StatusTone.Normal) liveRegion = LiveRegionMode.Polite },
        )
        Text("◀ ▲ ▼ ▶ Select", style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted))
        Text("BACK Pause", style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted))
    }
}
