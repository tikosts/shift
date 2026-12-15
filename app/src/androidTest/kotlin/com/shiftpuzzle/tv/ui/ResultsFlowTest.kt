package com.shiftpuzzle.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shiftpuzzle.tv.data.FileGameStore
import com.shiftpuzzle.tv.data.FileProgressStore
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.LevelRecord
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.StarRules
import com.shiftpuzzle.tv.domain.Totals
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.testutil.TestSolver
import com.shiftpuzzle.tv.testutil.testSettings
import com.shiftpuzzle.tv.ui.board.BoardTags
import com.shiftpuzzle.tv.ui.components.OverlayTags
import com.shiftpuzzle.tv.ui.game.GameTags
import com.shiftpuzzle.tv.ui.game.ResultsTags
import com.shiftpuzzle.tv.ui.home.HomeTags
import com.shiftpuzzle.tv.ui.levels.LevelsTags
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The whole solve → results → next level / replay flow through the real app root and real files. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ResultsFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val id = System.nanoTime()
    private val gameFile get() = File(compose.activity.cacheDir, "flow-game-$id.txt")
    private val progressFile get() = File(compose.activity.cacheDir, "flow-progress-$id.txt")

    private fun show() {
        val game = FileGameStore(gameFile)
        val progress = FileProgressStore(progressFile)
        compose.setContent { ShiftTheme(motionMode = MotionMode.Off) { ShiftApp(game, progress, settings = testSettings(compose.activity.cacheDir, "settings-$id")) } }
        compose.waitForIdle()
    }

    private fun press(tag: String, key: Key) {
        compose.onNodeWithTag(tag).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun solveLevelOneFromWelcomeBack() {
        FileGameStore(gameFile).write(TestSolver.oneMoveFromSolved(level = 1))
        show()
        compose.onNodeWithText("Continue").assertIsDisplayed()
        press(HomeTags.PRIMARY, Key.DirectionCenter)
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertIsDisplayed() // restored, paused
        press(OverlayTags.PAUSE_RESUME, Key.DirectionCenter)
        press(BoardTags.BOARD, Key.DirectionCenter) // the highlight is on the finishing tile
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithTagCompat(ResultsTags.SCREEN)
        }
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTagCompat(tag: String): Boolean =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun solvingShowsTheResultAndRecordsProgress() {
        solveLevelOneFromWelcomeBack()

        val spec = LevelCatalog.level(1)!!
        val moves = TestSolver.optimalMoves(1)
        val stars = StarRules.Default.stars(moves, spec.initialDistance)

        compose.onNodeWithTag(ResultsTags.TITLE).assertTextContains("Level 1 solved")
        compose.onNodeWithText("First clear").assertIsDisplayed()
        compose.onNode(hasContentDescription("$stars of 3 stars")).assertIsDisplayed()
        compose.onNodeWithTag(ResultsTags.NEXT).assertIsFocused()

        compose.waitUntil(timeoutMillis = 5_000) { FileProgressStore(progressFile).read().record(1) != null }
        val progress = FileProgressStore(progressFile).read()
        assertEquals(stars, progress.record(1)!!.bestStars)
        assertEquals(moves, progress.record(1)!!.bestMoves)
        assertEquals(1, progress.totals.solves)
        assertNull(progress.record(2))
        // The finished game is no longer an unfinished one.
        assertEquals(com.shiftpuzzle.tv.data.StoreRead.None, FileGameStore(gameFile).read())
    }

    @Test
    fun levelsButtonOpensThePathOnTheSolvedLevel() {
        solveLevelOneFromWelcomeBack()
        press(ResultsTags.NEXT, Key.DirectionRight)
        press(ResultsTags.REPLAY, Key.DirectionRight)
        compose.onNodeWithTag(ResultsTags.LEVELS).assertIsFocused()
        press(ResultsTags.LEVELS, Key.DirectionCenter)
        compose.onNodeWithTag(LevelsTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Level 1 · Beginner").assertIsDisplayed()
    }

    @Test
    fun nextLevelOpensTheNextLevelFresh() {
        solveLevelOneFromWelcomeBack()
        press(ResultsTags.NEXT, Key.DirectionCenter)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(GameTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() } // past the chapter card
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Level 2").assertIsDisplayed()
        compose.onNodeWithTag(GameTags.MOVES).assertTextContains("0", substring = true)
        compose.onNodeWithTag(BoardTags.BOARD).assertIsFocused()
    }

    @Test
    fun replayRestartsTheSameLevelFromItsStart() {
        solveLevelOneFromWelcomeBack()
        press(ResultsTags.NEXT, Key.DirectionRight)
        compose.onNodeWithTag(ResultsTags.REPLAY).assertIsFocused()
        press(ResultsTags.REPLAY, Key.DirectionCenter)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(GameTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() } // past the chapter card
        compose.onNodeWithText("Level 1").assertIsDisplayed()
        compose.onNodeWithTag(GameTags.MOVES).assertTextContains("0", substring = true)
        compose.onNodeWithTag(GameTags.TIME).assertTextContains("0:00", substring = true)
        // The record from the first clear is shown on the Best card.
        compose.onNodeWithTag(BoardTags.BOARD).assertIsFocused()
    }

    @Test
    fun homeOffersTheNextUnsolvedLevelAfterAClear() {
        FileProgressStore(progressFile).write(
            PlayerProgress(mapOf(1 to LevelRecord(3, 9, 40_000)), Totals(9, 40_000, 1)),
        )
        show()
        compose.onNodeWithText("Play next level").assertIsDisplayed()
        compose.onNodeWithText("Level 2 · Beginner").assertIsDisplayed()
        press(HomeTags.PRIMARY, Key.DirectionCenter)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(GameTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() } // past the chapter card
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Level 2").assertIsDisplayed()
        assertNotNull(FileProgressStore(progressFile).read().record(1))
    }
}
