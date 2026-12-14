package com.shiftpuzzle.tv.ui.game

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shiftpuzzle.tv.data.FileGameStore
import com.shiftpuzzle.tv.data.FileProgressStore
import com.shiftpuzzle.tv.data.ProgressRepository
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.ui.board.BoardTags
import com.shiftpuzzle.tv.ui.components.OverlayTags
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Remote-only flows on the real gameplay screen (animations off so timing is deterministic). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GameScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        // A private, empty store per test: the screen must not read or write the app's real saved game.
        val store = FileGameStore(File(compose.activity.cacheDir, "test-${System.nanoTime()}.txt"))
        val progress = ProgressRepository(FileProgressStore(File(compose.activity.cacheDir, "progress-${System.nanoTime()}.txt")))
        compose.setContent {
            ShiftTheme(motionMode = MotionMode.Off) { GameScreen(mode = GameMode.Campaign(1), store = store, progress = progress, onSolved = {}, onExit = {}) }
        }
        compose.waitForIdle()
    }

    private fun press(tag: String, keys: List<Key>) {
        compose.onNodeWithTag(tag).performKeyInput { keys.forEach { pressKey(it) } }
        compose.waitForIdle()
    }

    private fun press(tag: String, key: Key) = press(tag, listOf(key))

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun assertMoves(count: Int) =
        compose.onNodeWithTag(GameTags.MOVES).assertTextContains("$count", substring = true)

    @Test
    fun startsFocusedOnTheBoardWithZeroMoves() {
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithTag(BoardTags.BOARD).assertIsFocused()
        assertMoves(0)
    }

    @Test
    fun rightFromTheLastColumnEntersTheActionColumnAndLeftReturns() {
        val up = Key.DirectionUp
        val right = Key.DirectionRight
        // Top row, then past the last column: lands on Undo. No tile moves.
        press(BoardTags.BOARD, listOf(up, up, up, up, right, right, right, right))
        compose.onNodeWithTag(GameTags.UNDO).assertIsFocused()
        assertMoves(0)

        press(GameTags.UNDO, Key.DirectionDown)
        compose.onNodeWithTag(GameTags.RESTART).assertIsFocused()
        press(GameTags.RESTART, Key.DirectionDown)
        compose.onNodeWithTag(GameTags.PAUSE).assertIsFocused()
        press(GameTags.PAUSE, listOf(Key.DirectionDown, Key.DirectionRight)) // edges: nothing moves focus away
        compose.onNodeWithTag(GameTags.PAUSE).assertIsFocused()

        press(GameTags.PAUSE, Key.DirectionLeft)
        compose.onNodeWithTag(BoardTags.BOARD).assertIsFocused()
    }

    @Test
    fun okOnTheBoardSlidesAndCountsAMove() {
        press(BoardTags.BOARD, Key.DirectionCenter) // the highlight starts on a movable tile
        assertMoves(1)
    }

    @Test
    fun backPausesAndBackResumesWithFocusOnTheBoard() {
        back()
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertIsDisplayed()
        compose.onNodeWithTag(OverlayTags.PAUSE_RESUME).assertIsFocused()

        back()
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertDoesNotExist()
        compose.onNodeWithTag(BoardTags.BOARD).assertIsFocused()
    }

    @Test
    fun okOnThePauseSheetResumesAndNeverSlidesATile() {
        press(BoardTags.BOARD, Key.DirectionCenter)
        assertMoves(1)
        back()
        press(OverlayTags.PAUSE_RESUME, Key.DirectionCenter)
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertDoesNotExist()
        assertMoves(1)
    }

    @Test
    fun undoWithNothingToUndoShowsAToastAndChangesNothing() {
        compose.onNodeWithTag(GameTags.UNDO).requestFocus()
        press(GameTags.UNDO, Key.DirectionCenter)
        compose.onNodeWithTag(OverlayTags.TOAST).assertTextContains("Nothing to undo yet")
        assertMoves(0)
    }

    @Test
    fun restartAsksFirstAndCancelIsTheDefault() {
        press(BoardTags.BOARD, Key.DirectionCenter)
        assertMoves(1)

        compose.onNodeWithTag(GameTags.RESTART).requestFocus()
        press(GameTags.RESTART, Key.DirectionCenter)
        compose.onNodeWithTag(OverlayTags.CONFIRM_DIALOG).assertIsDisplayed()
        compose.onNodeWithTag(OverlayTags.CONFIRM_CANCEL).assertIsFocused()

        // Back is the safe action: nothing is lost and focus returns to Restart.
        back()
        compose.onNodeWithTag(OverlayTags.CONFIRM_DIALOG).assertDoesNotExist()
        assertMoves(1)
        compose.onNodeWithTag(GameTags.RESTART).assertIsFocused()

        press(GameTags.RESTART, Key.DirectionCenter)
        press(OverlayTags.CONFIRM_CANCEL, Key.DirectionRight)
        compose.onNodeWithTag(OverlayTags.CONFIRM_OK).assertIsFocused()
        press(OverlayTags.CONFIRM_OK, Key.DirectionCenter)
        compose.onNodeWithTag(OverlayTags.CONFIRM_DIALOG).assertDoesNotExist()
        assertMoves(0)
    }
}
