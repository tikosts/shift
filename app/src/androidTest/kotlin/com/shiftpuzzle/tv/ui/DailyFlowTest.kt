package com.shiftpuzzle.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shiftpuzzle.tv.data.FileGameStore
import com.shiftpuzzle.tv.data.FileProgressStore
import com.shiftpuzzle.tv.data.StoreRead
import com.shiftpuzzle.tv.domain.DailyRecord
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.Totals
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.testutil.TestSolver
import com.shiftpuzzle.tv.testutil.testSettings
import com.shiftpuzzle.tv.ui.board.BoardTags
import com.shiftpuzzle.tv.ui.components.OverlayTags
import com.shiftpuzzle.tv.ui.daily.DailyTags
import com.shiftpuzzle.tv.ui.game.GameTags
import com.shiftpuzzle.tv.ui.game.ResultsTags
import com.shiftpuzzle.tv.ui.home.HomeTags
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** The Daily Challenge from Home through to its official result, with a fixed UTC "today". */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DailyFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val id = System.nanoTime()
    private val today = LocalDate.of(2026, 12, 14)
    private val gameFile get() = File(compose.activity.cacheDir, "daily-game-$id.txt")
    private val progressFile get() = File(compose.activity.cacheDir, "daily-progress-$id.txt")
    private val ok = Key.DirectionCenter

    private fun show(progress: PlayerProgress = PlayerProgress(), now: LocalDate = today) {
        FileProgressStore(progressFile).write(progress)
        compose.setContent {
            ShiftTheme(motionMode = MotionMode.Off) {
                ShiftApp(FileGameStore(gameFile), FileProgressStore(progressFile), today = { now }, settings = testSettings(compose.activity.cacheDir, "settings-$id"))
            }
        }
        compose.waitForIdle()
    }

    private fun press(tag: String, key: Key) {
        compose.onNodeWithTag(tag).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun openDailyScreen() {
        press(HomeTags.PRIMARY, Key.DirectionLeft)
        compose.onNodeWithTag(HomeTags.DAILY).assertIsFocused()
        press(HomeTags.DAILY, ok)
        compose.onNodeWithTag(DailyTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun heroOpensTheDailyScreenAndPlayStartsTodaysPuzzle() {
        show()
        compose.onNodeWithText("Play today's puzzle").assertIsDisplayed() // on the hero
        openDailyScreen()
        compose.onNodeWithText("#348").assertIsDisplayed()
        compose.onNodeWithTag(DailyTags.STATUS).assertIsDisplayed()
        compose.onNodeWithTag(DailyTags.PLAY).assertIsFocused()
        press(DailyTags.PLAY, ok)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(GameTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() } // past the chapter card
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Daily #348").assertIsDisplayed()
        compose.onNodeWithText("Normal").assertIsDisplayed()
    }

    @Test
    fun backFromTheDailyScreenReturnsHomeOnTheDailyCard() {
        show()
        openDailyScreen()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag(HomeTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithTag(HomeTags.DAILY).assertIsFocused()
    }

    @Test
    fun solvingTheDailyShowsTheOfficialResultAndSavesIt() {
        FileGameStore(gameFile).write(TestSolver.dailyOneMoveFromSolved(today))
        show()
        compose.onNodeWithText("Continue").assertIsDisplayed()
        press(HomeTags.PRIMARY, ok)
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertIsDisplayed()
        press(OverlayTags.PAUSE_RESUME, ok)
        press(BoardTags.BOARD, ok)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(ResultsTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Daily #348 solved").assertIsDisplayed()
        compose.onNodeWithText("Official result").assertIsDisplayed()
        compose.onNodeWithTag(ResultsTags.HOME).assertIsFocused()

        compose.waitUntil(5_000) { FileProgressStore(progressFile).read().daily(today) != null }
        val saved = FileProgressStore(progressFile).read()
        assertEquals(TestSolver.optimalDailyMoves(today), saved.daily(today)!!.moves)
        assertEquals(1, saved.totals.dailySolves)
        assertEquals(StoreRead.None, FileGameStore(gameFile).read())

        press(ResultsTags.HOME, Key.DirectionRight)
        press(ResultsTags.REPLAY, ok) // practice
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(GameTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() } // past the chapter card
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Daily #348").assertIsDisplayed()
        compose.onNodeWithText("Official ·", substring = true).assertIsDisplayed()
    }

    @Test
    fun aSolvedDailyOffersBackAndPracticeReplay() {
        val record = DailyRecord(3, 20, 70_000)
        show(PlayerProgress(dailies = mapOf(today to record), totals = Totals(20, 70_000, 1, 1)))
        compose.onNodeWithText("Solved · ★★★ · replay").assertIsDisplayed()
        openDailyScreen()
        compose.onNodeWithText("Solved today · ★★★ · 20 moves · 1:10 · official result").assertIsDisplayed()
        compose.onNodeWithTag(DailyTags.PLAY).assertIsFocused() // "Back to home" is the safe first action
        compose.onNodeWithText("Back to home").assertIsDisplayed()
        press(DailyTags.PLAY, Key.DirectionRight)
        compose.onNodeWithTag(DailyTags.REPLAY).assertIsFocused()
        press(DailyTags.REPLAY, ok)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(GameTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() } // past the chapter card
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
        assertEquals(record, FileProgressStore(progressFile).read().daily(today)) // untouched
    }

    @Test
    fun aTvClockBeforeTheFirstDailyExplainsItselfAndCampaignStillWorks() {
        show(now = LocalDate.of(2025, 6, 1))
        compose.onNodeWithText("Not ready").assertIsDisplayed()
        openDailyScreen()
        compose.onNodeWithText("Check Date & time", substring = true).assertIsDisplayed()
        assertNotNull(compose.onNodeWithTag(DailyTags.BACK))
        press(DailyTags.BACK, ok)
        compose.onNodeWithTag(HomeTags.SCREEN).assertIsDisplayed()
        press(HomeTags.DAILY, Key.DirectionRight)
        press(HomeTags.PRIMARY, ok) // Start game still works
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(GameTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() } // past the chapter card
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun startingTheDailyWithAnUnfinishedLevelAsksFirst() {
        FileGameStore(gameFile).write(TestSolver.oneMoveFromSolved(level = 1))
        show()
        openDailyScreen()
        press(DailyTags.PLAY, ok)
        compose.onNodeWithText("Start Daily #348?").assertIsDisplayed()
        compose.onNodeWithText("unfinished game on Level 1", substring = true).assertIsDisplayed()
        press(OverlayTags.CONFIRM_CANCEL, ok)
        assertTrue(FileGameStore(gameFile).read() is StoreRead.Found)
        compose.onNodeWithTag(DailyTags.SCREEN).assertIsDisplayed()
    }
}
