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
import com.shiftpuzzle.tv.data.StoreRead
import com.shiftpuzzle.tv.domain.GameRules
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.PuzzleEngine
import com.shiftpuzzle.tv.domain.SaveGame
import com.shiftpuzzle.tv.domain.SlideOutcome
import com.shiftpuzzle.tv.domain.toSaved
import com.shiftpuzzle.tv.model.GameMode
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.ui.board.BoardTags
import com.shiftpuzzle.tv.ui.components.OverlayTags
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Saving and restoring the unfinished game through the real screen and the real file store. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GameRestoreTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val file get() = File(compose.activity.cacheDir, "restore-${javaClass.simpleName}-${testId}.txt")
    private val testId = System.nanoTime()
    private val store get() = FileGameStore(file)

    private fun threeMoveSave(): SaveGame {
        var s = GameRules.start(GameMode.Campaign(1), LevelCatalog.level(1)!!.board)
        repeat(3) {
            val cell = PuzzleEngine.movableCells(s.board).first { it != s.moves.lastOrNull()?.to }
            s = (GameRules.slide(s, cell) as SlideOutcome.Moved).session
        }
        return SaveGame(s.toSaved(), elapsedMillis = 65_000, selectedCell = 6)
    }

    private fun show() {
        val store = store
        val progress = ProgressRepository(FileProgressStore(File(compose.activity.cacheDir, "progress-$testId.txt")))
        compose.setContent {
            ShiftTheme(motionMode = MotionMode.Off) { GameScreen(mode = GameMode.Campaign(1), store = store, progress = progress, onSolved = {}, onExit = {}) }
        }
        compose.waitForIdle()
    }

    @Test
    fun aSavedGameComesBackPausedOnWelcomeBackWithItsMovesAndTime() {
        store.write(threeMoveSave())
        show()

        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertIsDisplayed()
        compose.onNodeWithTag(OverlayTags.PAUSE_RESUME).assertIsFocused()
        compose.onNodeWithTag(GameTags.MOVES).assertTextContains("3", substring = true)
        compose.onNodeWithTag(GameTags.TIME).assertTextContains("1:05", substring = true)

        compose.onNodeWithTag(OverlayTags.PAUSE_RESUME).performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertDoesNotExist()
        compose.onNodeWithTag(BoardTags.BOARD).assertIsFocused()
        compose.onNodeWithTag(GameTags.MOVES).assertTextContains("3", substring = true)
    }

    @Test
    fun aDamagedSaveShowsTheNoticeOnceAndIsDropped() {
        file.writeText("this is not a save")
        show()

        compose.onNodeWithTag(OverlayTags.INFO_DIALOG).assertIsDisplayed()
        compose.onNodeWithTag(OverlayTags.INFO_OK).assertIsFocused()
        assertEquals(StoreRead.None, store.read()) // already dropped

        compose.onNodeWithTag(OverlayTags.INFO_OK).performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        compose.onNodeWithTag(OverlayTags.INFO_DIALOG).assertDoesNotExist()
        compose.onNodeWithTag(BoardTags.BOARD).assertIsFocused()
        compose.onNodeWithTag(GameTags.MOVES).assertTextContains("0", substring = true)
    }

    @Test
    fun aSlideIsWrittenToDisk() {
        show()
        compose.onNodeWithTag(BoardTags.BOARD).performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitUntil(timeoutMillis = 5_000) { store.read() is StoreRead.Found }

        val saved = (store.read() as StoreRead.Found).save
        assertEquals(1, saved.session.moves.size)
        assertEquals(GameMode.Campaign(1), saved.session.mode)
    }

    @Test
    fun restartingReplacesTheSavedGameSoItDoesNotComeBack() {
        show()
        compose.onNodeWithTag(BoardTags.BOARD).performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitUntil(timeoutMillis = 5_000) { store.read() is StoreRead.Found }

        compose.onNodeWithTag(GameTags.RESTART).requestFocus()
        compose.onNodeWithTag(GameTags.RESTART).performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        compose.onNodeWithTag(OverlayTags.CONFIRM_CANCEL).performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNodeWithTag(OverlayTags.CONFIRM_OK).performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        compose.waitUntil(timeoutMillis = 5_000) { (store.read() as? StoreRead.Found)?.save?.session?.moves?.isEmpty() == true }
        assertTrue((store.read() as StoreRead.Found).save.elapsedMillis == 0L)
    }
}
