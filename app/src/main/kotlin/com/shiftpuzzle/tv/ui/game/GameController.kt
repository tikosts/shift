package com.shiftpuzzle.tv.ui.game

import com.shiftpuzzle.tv.domain.BoardNavigation
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.PlayClock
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

    /** "Restart Level N?"; [fromPause] says whether Cancel returns to the pause sheet or to the board. */
    data class RestartConfirm(val fromPause: Boolean) : GameOverlay
}

enum class ToastKind { NothingToUndo, AlreadyAtStart }

/** A short message; [id] is unique per toast so the same message can be shown again. */
data class ToastMessage(val kind: ToastKind, val id: Long)

data class GameState(
    val clock: PlayClock = PlayClock(),
    val overlay: GameOverlay = GameOverlay.None,
    val toast: ToastMessage? = null,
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
 * - Restart at 0 moves needs no confirmation (a toast instead).
 */
class GameController(
    initial: GameSession,
    private val scope: CoroutineScope,
    slideMillis: () -> Int,
    private val nanoTime: () -> Long = System::nanoTime,
    private val toastMillis: Long = TOAST_MS,
    selected: Cell = GameRules.initialSelection(initial.board),
) {
    val board = BoardController(initial = initial, scope = scope, slideMillis = slideMillis, selected = selected)

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private var toastJob: Job? = null
    private var toastSeq = 0L

    init {
        // UNDISPATCHED: subscribe before any input can arrive; a SharedFlow drops events that have no subscriber.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { board.events.collect(::onBoardEvent) }
    }

    private val solved: Boolean get() = board.state.value.solved
    private val overlayShowing: Boolean get() = _state.value.overlay != GameOverlay.None

    /** Elapsed active play time right now. */
    fun elapsedMillis(): Long = _state.value.clock.elapsedMillis(nanoTime())

    // ---- Board input (ignored while an overlay is showing) ----

    fun navigate(direction: Direction): BoardNavigation =
        if (overlayShowing) BoardNavigation.Stay else board.navigate(direction)

    fun ok() {
        if (!overlayShowing) board.ok()
    }

    fun undo() {
        if (!overlayShowing) board.undo()
    }

    // ---- Pause ----

    /** Opens the pause sheet (Back during play, backgrounding). No effect once solved. */
    fun pause() {
        if (solved) return
        when (_state.value.overlay) {
            GameOverlay.None -> setOverlay(GameOverlay.Pause)
            GameOverlay.Pause, is GameOverlay.RestartConfirm -> Unit // the clock is already paused
        }
    }

    fun resume() {
        if (_state.value.overlay == GameOverlay.Pause) setOverlay(GameOverlay.None)
    }

    // ---- Restart ----

    /** The Restart button or menu item: confirms first unless nothing would be lost. */
    fun requestRestart() {
        val fromPause = _state.value.overlay == GameOverlay.Pause
        when {
            // Interim until the results screen (M6): a solved board can be replayed without a dialog.
            solved -> restartNow()
            board.state.value.session.moveCount == 0 -> showToast(ToastKind.AlreadyAtStart)
            else -> setOverlay(GameOverlay.RestartConfirm(fromPause))
        }
    }

    fun confirmRestart() {
        if (_state.value.overlay is GameOverlay.RestartConfirm) restartNow()
    }

    fun cancelRestart() {
        val overlay = _state.value.overlay as? GameOverlay.RestartConfirm ?: return
        setOverlay(if (overlay.fromPause) GameOverlay.Pause else GameOverlay.None)
    }

    // ---- Back ----

    /** The remote's Back key. Always handled here so Back can never leave or discard the game. */
    fun back() {
        if (solved) return
        when (_state.value.overlay) {
            GameOverlay.None -> pause()
            GameOverlay.Pause -> resume()
            is GameOverlay.RestartConfirm -> cancelRestart()
        }
    }

    // ---- Internals ----

    private fun restartNow() {
        board.restart()
        _state.update { it.copy(clock = PlayClock(), overlay = GameOverlay.None) }
    }

    private fun setOverlay(overlay: GameOverlay) {
        if (overlay != GameOverlay.None) board.dropPendingInput()
        _state.update { state ->
            val now = nanoTime()
            val clock = if (overlay == GameOverlay.None) state.clock.resume(now) else state.clock.pause(now)
            state.copy(overlay = overlay, clock = clock)
        }
    }

    private fun onBoardEvent(event: BoardEvent) {
        when (event) {
            is BoardEvent.Slid -> _state.update {
                val now = nanoTime()
                it.copy(clock = if (event.solved) it.clock.start(now).stop(now) else it.clock.start(now))
            }
            BoardEvent.NothingToUndo -> showToast(ToastKind.NothingToUndo)
            is BoardEvent.Invalid, BoardEvent.Undone -> Unit
        }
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
