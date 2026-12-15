package com.shiftpuzzle.tv.ui.game

import com.shiftpuzzle.tv.data.GameSaveSink
import com.shiftpuzzle.tv.domain.BoardNavigation
import com.shiftpuzzle.tv.domain.Countdown
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.SolveResult
import com.shiftpuzzle.tv.domain.PlayClock
import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.toSaved
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.GameSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What is drawn over the board. While one is showing the board takes no input and the clock is paused. */
sealed interface GameOverlay {
    data object None : GameOverlay
    data object Pause : GameOverlay

    /** One-time notice at start: the saved game was damaged and has been dropped. */
    data object CorruptSave : GameOverlay

    /** "Restart Level N?", asked by the board's Restart button; Cancel returns to the board. */
    data object RestartConfirm : GameOverlay
}

enum class ToastKind { NothingToUndo, AlreadyAtStart }

/** A short message; [id] is unique per toast so the same message can be shown again. */
data class ToastMessage(val kind: ToastKind, val id: Long)

data class GameState(
    val clock: PlayClock = PlayClock(),
    val overlay: GameOverlay = GameOverlay.None,
    val toast: ToastMessage? = null,
    /** The pause sheet reads "Welcome back": the game was restored, or the app was away (the product spec §14.10). */
    val welcomeBack: Boolean = false,
    /** Set the moment the puzzle is solved; the screen shows it after the solved animation. */
    val result: SolveResult? = null,
    /** A gold bonus only: the countdown reached 0, the board is locked and the attempt is over. */
    val timeUp: Boolean = false,
)

/**
 * Everything around the board for one game: the play clock, pause, the restart confirmation and toasts.
 * Pure Kotlin (no Android types) so the flow is unit-testable; the screen only renders [state] and
 * forwards remote input.
 *
 * Rules (the product spec §3, §14; the design spec §5):
 * - The clock starts on the first slide, runs only with no overlay showing, and stops when solved.
 * - Back pauses; Back on the pause sheet resumes; Back on a dialog is its safe action.
 * - After the solving move the board is locked and Back/pause are ignored.
 * - Restart at 0 moves needs no confirmation (a toast instead); on a solved board it does nothing.
 *
 * Gold bonus (v1.2): with a [limitMillis] the same clock is a countdown that starts when the controller is
 * created (the board appears), pauses with every overlay and with the app in the background, and on reaching
 * 0 locks the board for good ([GameState.timeUp]). A solving slide that was accepted always wins over the
 * countdown. Restart resets the board and the countdown, and is never "already at start".
 */
class GameController(
    initial: GameSession,
    private val scope: CoroutineScope,
    slideMillis: () -> Int,
    private val nanoTime: () -> Long = System::nanoTime,
    private val toastMillis: Long = TOAST_MS,
    selected: Cell = GameRules.initialSelection(initial.board),
    initialState: GameState = GameState(),
    private val saver: GameSaveSink = GameSaveSink.None,
    /** Set for a gold bonus: the time allowed, in active milliseconds. Null for a campaign level or a Daily. */
    private val limitMillis: Long? = null,
    /** Called once on the solving slide with the finished game and its play time; records progress. */
    private val onSolved: (GameSession, Long) -> SolveResult? = { _, _ -> null },
) {
    val board = BoardController(initial = initial, scope = scope, slideMillis = slideMillis, selected = selected)

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<GameState> = _state.asStateFlow()

    private var toastJob: Job? = null
    private var toastSeq = 0L
    private var expiryJob: Job? = null

    /**
     * True once the player has acted on this game (first slide) or it was restored from a save. Until then
     * nothing is written, so merely opening a level never replaces a saved game.
     */
    private var touched = initialState.clock.started || initialState.welcomeBack

    init {
        // UNDISPATCHED: subscribe before any input can arrive; a SharedFlow drops events that have no subscriber.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { board.events.collect(::onBoardEvent) }
        if (limitMillis != null && !initialState.clock.started) {
            // The countdown starts when the board appears, not on the first move.
            _state.update { it.copy(clock = it.clock.start(nanoTime())) }
        }
        armExpiry()
    }

    private val solved: Boolean get() = board.state.value.solved
    private val overlayShowing: Boolean get() = _state.value.overlay != GameOverlay.None

    /** Elapsed active play time right now. */
    fun elapsedMillis(): Long = _state.value.clock.elapsedMillis(nanoTime())

    /** Milliseconds left on a gold bonus countdown; null for any other game. */
    fun remainingMillis(): Long? = limitMillis?.let { Countdown.remainingMillis(it, elapsedMillis()) }

    // ---- Board input (ignored while an overlay is showing or the time is up) ----

    fun navigate(direction: Direction): BoardNavigation =
        if (overlayShowing) BoardNavigation.Stay else board.navigate(direction)

    fun ok() {
        if (acceptsInput()) board.ok()
    }

    fun undo() {
        if (acceptsInput()) board.undo()
    }

    /** False while an overlay shows, after time-up, or when the countdown has run out but its timer hasn't fired yet. */
    private fun acceptsInput(): Boolean {
        if (overlayShowing || _state.value.timeUp) return false
        if (limitMillis != null && !solved && elapsedMillis() >= limitMillis) {
            expire() // a late timer must not let one more move in
            return false
        }
        return true
    }

    // ---- Pause ----

    /** Opens the pause sheet (Back during play). No effect once solved. */
    fun pause() {
        if (solved || _state.value.timeUp) return
        if (_state.value.overlay == GameOverlay.None) setOverlay(GameOverlay.Pause)
    }

    /**
     * The app left the screen (Home, TV sleep): pause, say "Welcome back" on return, and save now.
     * A restart confirmation is closed (nothing was lost); a notice stays until dismissed.
     */
    fun pauseAway() {
        if (solved || _state.value.timeUp) return
        if (_state.value.overlay != GameOverlay.CorruptSave) {
            _state.update { it.copy(welcomeBack = true) }
            setOverlay(GameOverlay.Pause) // also saves, with the exact play time
        }
        saver.flush()
    }

    fun resume() {
        if (_state.value.overlay == GameOverlay.Pause) {
            _state.update { it.copy(welcomeBack = false) }
            setOverlay(GameOverlay.None)
        }
    }

    /** OK on the one-time "couldn't restore" notice. */
    fun dismissNotice() {
        if (_state.value.overlay == GameOverlay.CorruptSave) setOverlay(GameOverlay.None)
    }

    // ---- Restart ----

    /**
     * Restart. The board's button confirms first unless nothing would be lost; "Restart level" on the pause
     * sheet is already a deliberate choice and restarts at once.
     */
    fun requestRestart() {
        val fromPause = _state.value.overlay == GameOverlay.Pause
        when {
            solved || _state.value.timeUp -> Unit // input is locked from the solving move until the results screen
            limitMillis != null && fromPause -> restartNow()
            limitMillis != null -> setOverlay(GameOverlay.RestartConfirm) // the countdown resets too, so always ask
            board.state.value.session.moveCount == 0 -> showToast(ToastKind.AlreadyAtStart)
            fromPause -> restartNow()
            else -> setOverlay(GameOverlay.RestartConfirm)
        }
    }

    fun confirmRestart() {
        if (_state.value.overlay is GameOverlay.RestartConfirm) restartNow()
    }

    fun cancelRestart() {
        if (_state.value.overlay == GameOverlay.RestartConfirm) setOverlay(GameOverlay.None)
    }

    // ---- Back ----

    /** The remote's Back key. Always handled here so Back can never leave or discard the game. */
    fun back() {
        if (solved || _state.value.timeUp) return
        when (_state.value.overlay) {
            GameOverlay.None -> pause()
            GameOverlay.Pause -> resume()
            GameOverlay.CorruptSave -> dismissNotice()
            GameOverlay.RestartConfirm -> cancelRestart()
        }
    }

    // ---- Internals ----

    private fun restartNow() {
        board.restart()
        _state.update {
            // A bonus restarts its countdown from the full limit, running as the board reappears.
            val clock = if (limitMillis != null) PlayClock().start(nanoTime()) else PlayClock()
            it.copy(clock = clock, overlay = GameOverlay.None, welcomeBack = false)
        }
        armExpiry()
        if (touched) saveNow() // a restarted game replaces the saved one, so a relaunch doesn't bring old moves back
    }

    private fun setOverlay(overlay: GameOverlay) {
        if (overlay != GameOverlay.None) board.dropPendingInput()
        _state.update { state ->
            val now = nanoTime()
            val clock = if (overlay == GameOverlay.None) state.clock.resume(now) else state.clock.pause(now)
            state.copy(overlay = overlay, clock = clock)
        }
        if (overlay == GameOverlay.Pause) saveNow() // exact play time at the moment of pausing
        armExpiry()
    }

    /** (Re)schedules the moment the countdown reaches 0; nothing is scheduled while the clock is paused. */
    private fun armExpiry() {
        expiryJob?.cancel()
        val limit = limitMillis ?: return
        val state = _state.value
        if (state.timeUp || solved || !state.clock.isRunning) return
        val remaining = Countdown.remainingMillis(limit, elapsedMillis())
        expiryJob = scope.launch {
            delay(remaining)
            expire()
        }
    }

    /** The countdown hit 0: lock the board for good, unless the player already solved it. */
    private fun expire() {
        if (limitMillis == null || solved || _state.value.timeUp) return
        expiryJob?.cancel()
        board.dropPendingInput()
        _state.update { it.copy(timeUp = true, clock = it.clock.stop(nanoTime()), overlay = GameOverlay.None) }
    }

    private fun onBoardEvent(event: BoardEvent) {
        when (event) {
            is BoardEvent.Slid -> {
                _state.update {
                    val now = nanoTime()
                    it.copy(clock = if (event.solved) it.clock.start(now).stop(now) else it.clock.start(now))
                }
                touched = true
                if (event.solved) {
                    expiryJob?.cancel()
                    if (limitMillis == null) saver.clear() // nothing unfinished is left to continue
                    // An accepted solving slide counts even if the timer fired in between, but never past the limit.
                    val elapsed = limitMillis?.let { minOf(elapsedMillis(), it) } ?: elapsedMillis()
                    val result = onSolved(board.state.value.session, elapsed)
                    _state.update { it.copy(result = result) }
                } else {
                    saveNow()
                }
            }
            BoardEvent.Undone -> saveNow()
            BoardEvent.NothingToUndo -> showToast(ToastKind.NothingToUndo)
            is BoardEvent.Invalid -> Unit
        }
    }

    /** Writes the current game (board, undo history, play time, highlight) if the player has acted on it. */
    private fun saveNow() {
        if (!touched || solved || limitMillis != null) return
        val board = board.state.value
        saver.save(
            SaveGame(
                session = board.session.toSaved(),
                elapsedMillis = elapsedMillis(),
                selectedCell = board.selected.index,
            ),
        )
    }

    private fun showToast(kind: ToastKind) {
        val toast = ToastMessage(kind, ++toastSeq)
        _state.update { it.copy(toast = toast) }
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(toastMillis)
            _state.update { if (it.toast == toast) it.copy(toast = null) else it }
        }
    }

    companion object {
        /** Toast duration (the design spec §3). */
        const val TOAST_MS = 2200L
    }
}

/** Convenience for screens and tests. */
val GameState.paused: Boolean get() = overlay != GameOverlay.None

/** Whether the player can undo right now (the Undo button is dimmed otherwise). */
fun BoardUiState.canUndo(): Boolean = GameRules.canUndo(session)
