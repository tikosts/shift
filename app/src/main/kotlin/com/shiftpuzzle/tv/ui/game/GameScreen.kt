package com.shiftpuzzle.tv.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.shiftpuzzle.tv.data.FileGameStore
import com.shiftpuzzle.tv.data.GameStore
import com.shiftpuzzle.tv.domain.BoardNavigation
import com.shiftpuzzle.tv.domain.StarPace
import com.shiftpuzzle.tv.domain.formatElapsed
import com.shiftpuzzle.tv.domain.pace
import com.shiftpuzzle.tv.model.Direction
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
import kotlinx.coroutines.delay
import java.io.File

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

private const val WELCOME_BACK_MESSAGE =
    "Your game was paused while SHIFT was away. Nothing was lost; the timer did not run."

/** The unfinished-game file in the app's private storage. */
@Composable
private fun rememberGameStore(): GameStore {
    val context = LocalContext.current.applicationContext
    return remember { FileGameStore(File(context.filesDir, "current_game.txt")) }
}

/** Room for "★★★" on one line in the star pace card. */
private val StarLabelWidth = 48.dp

/**
 * The gameplay screen (the design spec §4.6): top bar, star pace and best record on the left, the
 * board, Undo/Restart/Pause on the right, and a status line. Pause sheet and restart confirmation are
 * overlays over it.
 *
 * Focus is explicit (no default traversal): the board is one focus target; Right from its last column
 * enters the action column beside the same row, Left from any action returns to the board.
 */
@Composable
fun GameScreen(
    level: Int = 1,
    modifier: Modifier = Modifier,
    store: GameStore = rememberGameStore(),
) {
    val vm: GameViewModel = viewModel(key = "level-$level") { GameViewModel(level, store) }
    vm.motion = LocalMotionSpec.current
    val game = vm.game
    val boardState by game.board.state.collectAsStateWithLifecycle()
    val gameState by game.state.collectAsStateWithLifecycle()
    val motion = LocalMotionSpec.current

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
        clock.stopped -> "stopped"
        !clock.started -> "starts on 1st move"
        !clock.isRunning -> "paused"
        else -> null
    }

    val session = boardState.session
    val tier = tierColor(vm.spec.tier)
    val pace = vm.starRules.pace(session.moveCount, session.initialDistance)
    val canUndo = boardState.canUndo()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ShiftColors.Background)
            .testTag(GameTags.SCREEN),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TopBar(
                level = level,
                tierLabel = vm.spec.tier.label,
                tierColor = tier,
                moves = session.moveCount,
                time = formatElapsed(elapsedMs),
                timeNote = timeNote,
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
                    StarPaceCard(pace, motion)
                    BestCard()
                }
                GameBoard(
                    state = boardState,
                    tint = tier,
                    onNavigate = { direction ->
                        (game.navigate(direction) as? BoardNavigation.ExitRight)?.let { focusAction(it.row) }
                        true // every D-pad press is consumed here; default traversal is never used
                    },
                    onOk = game::ok,
                    focusRequester = requesters.getValue(GameFocus.Board),
                    onFocusChange = { if (it) focus = GameFocus.Board },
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
                        enabled = canUndo,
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
                        enabled = !boardState.solved,
                        tag = GameTags.PAUSE,
                        onClick = game::pause,
                        requesters = requesters,
                        onFocus = { focus = it },
                        up = GameFocus.Restart,
                        down = null,
                    )
                }
            }
            StatusFooter(statusMessage(focus, boardState))
        }

        gameState.toast?.let { ToastPill(it.kind.text()) }

        val overlayFade = if (motion.overlayMs > 0) tween<Float>(motion.overlayMs) else snap()
        AnimatedVisibility(
            visible = gameState.overlay == GameOverlay.Pause,
            enter = fadeIn(overlayFade),
            exit = fadeOut(overlayFade),
        ) {
            PauseSheet(
                title = if (gameState.welcomeBack) "Welcome back" else "Paused",
                message = if (gameState.welcomeBack) WELCOME_BACK_MESSAGE else null,
                summary = "Level $level · ${moveCountText(session.moveCount)} · ${formatElapsed(elapsedMs)}",
                onResume = game::resume,
                onRestart = game::requestRestart,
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
            visible = gameState.overlay is GameOverlay.RestartConfirm,
            enter = fadeIn(overlayFade),
            exit = fadeOut(overlayFade),
        ) {
            ConfirmDialog(
                title = "Restart Level $level?",
                body = "The board returns to its starting layout. " +
                    "Your ${moveCountText(session.moveCount)} and ${formatElapsed(elapsedMs)} will be cleared.",
                cancelLabel = "Cancel",
                confirmLabel = "Restart",
                onCancel = game::cancelRestart,
                onConfirm = game::confirmRestart,
            )
        }
    }
}

@Composable
private fun TopBar(
    level: Int,
    tierLabel: String,
    tierColor: Color,
    moves: Int,
    time: String,
    timeNote: String?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("Level $level", style = ShiftType.HeadingSmall)
        Text(
            tierLabel,
            style = ShiftType.Caption.copy(color = ShiftColors.OnColor),
            modifier = Modifier
                .background(tierColor, ShiftShapes.Pill)
                .padding(horizontal = 11.dp, vertical = 5.dp),
        )
        Spacer(Modifier.weight(1f))
        StatPill(label = "Moves", value = moves.toString(), tag = GameTags.MOVES)
        StatPill(label = "Time", value = time, note = timeNote, tag = GameTags.TIME)
    }
}

@Composable
private fun StatPill(label: String, value: String, tag: String, note: String? = null) {
    Row(
        modifier = Modifier
            .testTag(tag)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label $value" + (note?.let { ", $it" } ?: "")
            }
            .background(ShiftColors.Surface, ShiftShapes.Pill)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(label, style = ShiftType.Caption.copy(color = ShiftColors.OnBackgroundMuted))
        Text(value, style = ShiftType.PillValue)
        if (note != null) Text(note, style = ShiftType.Caption.copy(color = ShiftColors.OnBackgroundMuted))
    }
}

@Composable
private fun StarPaceCard(pace: StarPace, motion: MotionSpec) {
    Column(
        modifier = Modifier
            .testTag(GameTags.PACE)
            .fillMaxWidth()
            .background(ShiftColors.Surface, ShiftShapes.CardSmall)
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
            .background(ShiftColors.Raised, ShiftShapes.Pill),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(if (onPace) ShiftColors.Star else ShiftColors.Danger, ShiftShapes.Pill),
        )
    }
}

/** Best record for this level. Records are saved from M5/M6 on; until then there is none to show. */
@Composable
private fun BestCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ShiftColors.Surface, ShiftShapes.CardSmall)
            .padding(horizontal = ShiftDimens.GameCardPaddingHorizontal, vertical = ShiftDimens.GameCardPaddingVertical),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Best ·", style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted))
        Text("no record yet", style = ShiftType.BodySmall)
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
) {
    PillButton(
        label = label,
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
