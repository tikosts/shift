package com.shiftpuzzle.tv.ui.game

import com.shiftpuzzle.tv.domain.BoardAction
import com.shiftpuzzle.tv.domain.BoardNavigation
import com.shiftpuzzle.tv.domain.BoardNavigator
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.InputBuffer
import com.shiftpuzzle.tv.domain.SlideOutcome
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.GameSession
import com.shiftpuzzle.tv.model.Move
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** An OK press on a cell that can't slide; [id] is unique per press so the UI replays the feedback. */
data class InvalidPress(val cell: Cell, val id: Long)

data class BoardUiState(
    val session: GameSession,
    val selected: Cell,
    val invalid: InvalidPress? = null,
    /** Bumped when the board jumps (restart) so tiles move there without a slide animation. */
    val layoutVersion: Int = 0,
) {
    val board: Board get() = session.board
    val solved: Boolean get() = session.isSolved
}

sealed interface BoardEvent {
    data class Slid(val move: Move, val solved: Boolean) : BoardEvent
    data class Invalid(val cell: Cell) : BoardEvent
    data object Undone : BoardEvent
    data object NothingToUndo : BoardEvent
}

/**
 * Board interaction for one game: selection, slides, undo, restart and invalid-press feedback.
 * The puzzle state changes immediately on each action; the UI animates the tile afterwards for
 * [slideMillis]. During that time one OK/Undo is buffered and extra presses are dropped
 * ([InputBuffer]); D-pad navigation is never blocked. After the solving move all board input is ignored.
 */
class BoardController(
    initial: GameSession,
    private val scope: CoroutineScope,
    private val slideMillis: () -> Int,
    selected: Cell = GameRules.initialSelection(initial.board),
    private val invalidFeedbackMillis: Long = INVALID_FEEDBACK_MS,
) {
    private val _state = MutableStateFlow(BoardUiState(initial, selected))
    val state: StateFlow<BoardUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BoardEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<BoardEvent> = _events

    private var buffer = InputBuffer()
    private var animationJob: Job? = null
    private var invalidJob: Job? = null
    private var invalidSeq = 0L

    /** D-pad: moves the selection only. Returns what happened so the screen can move focus on exit. */
    fun navigate(direction: Direction): BoardNavigation {
        val current = _state.value
        if (current.solved) return BoardNavigation.Stay
        val result = BoardNavigator.move(current.selected, direction)
        if (result is BoardNavigation.Select) _state.update { it.copy(selected = result.cell) }
        return result
    }

    /** OK: tries to slide the tile on the cell selected right now. */
    fun ok() = press(BoardAction.Ok(_state.value.selected))

    fun undo() = press(BoardAction.Undo)

    /** Forgets a buffered OK/Undo, e.g. when an overlay opens so nothing slides while it is showing. */
    fun dropPendingInput() {
        buffer = buffer.cleared()
    }

    /** Back to the starting board: no moves, no undo history, highlight on a movable tile. */
    fun restart() {
        animationJob?.cancel()
        invalidJob?.cancel()
        buffer = buffer.cleared()
        _state.update {
            val session = GameRules.restart(it.session)
            it.copy(
                session = session,
                selected = GameRules.initialSelection(session.board),
                invalid = null,
                layoutVersion = it.layoutVersion + 1,
            )
        }
    }

    private fun press(action: BoardAction) {
        if (_state.value.solved) return
        val (next, runNow) = buffer.press(action)
        buffer = next
        runNow?.let(::execute)
    }

    private fun execute(action: BoardAction) {
        val session = _state.value.session
        when (action) {
            is BoardAction.Ok -> when (val outcome = GameRules.slide(session, action.cell)) {
                is SlideOutcome.Moved -> {
                    _state.update { it.copy(session = outcome.session, invalid = null) }
                    _events.tryEmit(BoardEvent.Slid(outcome.move, outcome.solved))
                    if (outcome.solved) {
                        buffer = buffer.cleared()
                        animationJob?.cancel()
                    } else {
                        startAnimation()
                    }
                }
                SlideOutcome.Rejected -> showInvalid(action.cell)
            }
            BoardAction.Undo -> {
                val undone = GameRules.undo(session)
                if (undone == null) {
                    _events.tryEmit(BoardEvent.NothingToUndo)
                } else {
                    _state.update { it.copy(session = undone, invalid = null) }
                    _events.tryEmit(BoardEvent.Undone)
                    startAnimation()
                }
            }
        }
    }

    private fun startAnimation() {
        val duration = slideMillis()
        if (duration <= 0) return
        buffer = buffer.started()
        animationJob = scope.launch {
            delay(duration.toLong())
            val (next, held) = buffer.finished()
            buffer = next
            held?.let(::execute)
        }
    }

    private fun showInvalid(cell: Cell) {
        val press = InvalidPress(cell, ++invalidSeq)
        _state.update { it.copy(invalid = press) }
        _events.tryEmit(BoardEvent.Invalid(cell))
        invalidJob?.cancel()
        invalidJob = scope.launch {
            delay(invalidFeedbackMillis)
            _state.update { if (it.invalid == press) it.copy(invalid = null) else it }
        }
    }

    companion object {
        /** How long the invalid-press message stays (the design spec §5). */
        const val INVALID_FEEDBACK_MS = 2000L
    }
}
