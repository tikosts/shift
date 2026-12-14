package com.shiftpuzzle.tv.ui.board

import androidx.compose.runtime.getValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shiftpuzzle.tv.domain.BoardNavigation
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.ui.game.BoardController
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import kotlinx.coroutines.MainScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Remote input on the real board composable: D-pad never moves a tile; OK slides only legal tiles. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BoardFocusTest {

    @get:Rule
    val compose = createComposeRule()

    private val spec = LevelCatalog.level(1)!!

    private fun setBoard(): BoardController {
        val controller = BoardController(
            initial = GameRules.start(GameMode.Campaign(1), spec.board),
            scope = MainScope(),
            slideMillis = { 0 },
        )
        compose.setContent {
            ShiftTheme(motionMode = MotionMode.Off) {
                val state by controller.state.collectAsStateWithLifecycle()
                GameBoard(
                    state = state,
                    tint = ShiftColors.TierBeginner,
                    onNavigate = { controller.navigate(it) !is BoardNavigation.ExitRight },
                    onOk = controller::ok,
                )
            }
        }
        compose.onNodeWithTag(BoardTags.BOARD).requestFocus()
        compose.onNodeWithTag(BoardTags.BOARD).assertIsFocused()
        return controller
    }

    @Test
    fun movingFocusNeverMovesATile() {
        val controller = setBoard()
        val startSelection = controller.state.value.selected
        val keys = listOf(
            Key.DirectionUp, Key.DirectionUp, Key.DirectionUp, Key.DirectionLeft, Key.DirectionLeft,
            Key.DirectionLeft, Key.DirectionDown, Key.DirectionDown, Key.DirectionDown, Key.DirectionDown,
            Key.DirectionRight, Key.DirectionRight, Key.DirectionUp,
        )
        compose.onNodeWithTag(BoardTags.BOARD).performKeyInput { keys.forEach { pressKey(it) } }
        compose.waitForIdle()

        val state = controller.state.value
        assertEquals(spec.board, state.board)
        assertEquals(0, state.session.moveCount)
        assertNotEquals(startSelection, state.selected)
        compose.onNodeWithTag(BoardTags.BOARD).assertIsFocused()
    }

    @Test
    fun okSlidesTheSelectedLegalTile() {
        val controller = setBoard()
        val selected = controller.state.value.selected // always a movable tile at the start
        val value = spec.board[selected]
        compose.onNodeWithTag(BoardTags.BOARD).performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()

        val state = controller.state.value
        assertEquals(1, state.session.moveCount)
        assertEquals(selected, state.board.emptyCell)
        assertEquals(selected, state.selected) // the highlight stays; it never follows the tile
        assertEquals(spec.board.emptyCell, state.board.cellOf(value))
    }

    @Test
    fun enterAlsoActsAsOk() {
        val controller = setBoard()
        compose.onNodeWithTag(BoardTags.BOARD).performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        assertEquals(1, controller.state.value.session.moveCount)
    }
}
