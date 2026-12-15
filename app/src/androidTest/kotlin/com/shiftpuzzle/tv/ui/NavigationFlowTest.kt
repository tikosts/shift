package com.shiftpuzzle.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shiftpuzzle.tv.data.FileGameStore
import com.shiftpuzzle.tv.data.FileProgressStore
import com.shiftpuzzle.tv.data.StoreRead
import com.shiftpuzzle.tv.domain.LevelRecord
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.Totals
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.testutil.TestSolver
import com.shiftpuzzle.tv.testutil.testSettings
import com.shiftpuzzle.tv.ui.components.OverlayTags
import com.shiftpuzzle.tv.ui.game.GameTags
import com.shiftpuzzle.tv.ui.home.HomeTags
import com.shiftpuzzle.tv.ui.levels.LevelsTags
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Home ↔ Levels ↔ Game navigation with the remote, using real files in an isolated folder. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NavigationFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val id = System.nanoTime()
    private val gameFile get() = File(compose.activity.cacheDir, "nav-game-$id.txt")
    private val progressFile get() = File(compose.activity.cacheDir, "nav-progress-$id.txt")

    private fun show(progress: PlayerProgress = PlayerProgress()) {
        FileProgressStore(progressFile).write(progress)
        compose.setContent {
            ShiftTheme(motionMode = MotionMode.Off) {
                ShiftApp(FileGameStore(gameFile), FileProgressStore(progressFile), today = { day }, settings = testSettings(compose.activity.cacheDir, "settings-$id"))
            }
        }
        compose.waitForIdle()
    }

    private fun press(tag: String, keys: List<Key>) {
        compose.onNodeWithTag(tag).performKeyInput { keys.forEach { pressKey(it) } }
        compose.waitForIdle()
    }

    private fun press(tag: String, key: Key) = press(tag, listOf(key))

    private val day = java.time.LocalDate.of(2026, 12, 14)
    private val ok = Key.DirectionCenter
    private val three = LevelRecord(3, 9, 40_000)
    private fun solved(vararg levels: Int) =
        PlayerProgress(levels.associateWith { three }, Totals(9L * levels.size, 40_000L * levels.size, levels.size))

    @Test
    fun homeOpensOnThePrimaryCardAndDirectionsMoveBetweenCards() {
        show()
        compose.onNodeWithText("Start game").assertIsDisplayed()
        compose.onNodeWithTag(HomeTags.PRIMARY).assertIsFocused()
        press(HomeTags.PRIMARY, Key.DirectionDown)
        compose.onNodeWithTag(HomeTags.LEVELS).assertIsFocused()
        press(HomeTags.LEVELS, listOf(Key.DirectionDown, Key.DirectionDown))
        compose.onNodeWithTag(HomeTags.SETTINGS).assertIsFocused()
        press(HomeTags.SETTINGS, Key.DirectionDown) // no wrap
        compose.onNodeWithTag(HomeTags.SETTINGS).assertIsFocused()
        press(HomeTags.SETTINGS, Key.DirectionLeft)
        compose.onNodeWithTag(HomeTags.DAILY).assertIsFocused()
        press(HomeTags.DAILY, Key.DirectionRight) // back to the card we left
        compose.onNodeWithTag(HomeTags.SETTINGS).assertIsFocused()
    }

    @Test
    fun levelsPathWalksAcrossPagesAndLocksAreExplained() {
        show(solved(1, 2))
        press(HomeTags.PRIMARY, Key.DirectionDown)
        press(HomeTags.LEVELS, ok)
        compose.onNodeWithTag(LevelsTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Level 3 · Beginner").assertIsDisplayed() // opens on the next level
        press(LevelsTags.PATH, Key.DirectionRight) // 4: locked
        compose.onNodeWithText("Locked · solve Level 3 to open it", substring = true).assertIsDisplayed()
        press(LevelsTags.PATH, ok)
        compose.onNodeWithText("Solve Level 3 to unlock Level 4").assertIsDisplayed()
        compose.onNodeWithTag(LevelsTags.SCREEN).assertIsDisplayed() // still here, nothing started
        repeat(7) { press(LevelsTags.PATH, Key.DirectionRight) } // 11: second page
        compose.onNodeWithText("Level 11 · Normal").assertIsDisplayed()
        press(LevelsTags.PATH, Key.DirectionUp) // first level of the previous tier
        compose.onNodeWithText("Level 6 · Easy").assertIsDisplayed()
    }

    @Test
    fun mainMenuAsksFirstThenGoesHomeKeepingTheGame() {
        FileGameStore(gameFile).write(TestSolver.oneMoveFromSolved(level = 1))
        show()
        press(HomeTags.PRIMARY, ok) // Continue → restored, paused
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertIsDisplayed()
        press(OverlayTags.PAUSE_RESUME, listOf(Key.DirectionDown, Key.DirectionDown))
        compose.onNodeWithTag(OverlayTags.PAUSE_MENU).assertIsFocused()
        press(OverlayTags.PAUSE_MENU, ok)
        compose.onNodeWithText("Leave this game?").assertIsDisplayed()
        compose.onNodeWithTag(OverlayTags.CONFIRM_CANCEL).assertIsFocused() // safe action first
        press(OverlayTags.CONFIRM_CANCEL, ok) // Keep playing → back to the pause sheet
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertIsDisplayed()
        press(OverlayTags.PAUSE_RESUME, listOf(Key.DirectionDown, Key.DirectionDown, ok))
        press(OverlayTags.CONFIRM_CANCEL, Key.DirectionRight)
        press(OverlayTags.CONFIRM_OK, ok)
        compose.onNodeWithTag(HomeTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsDisplayed()
        assertTrue(FileGameStore(gameFile).read() is StoreRead.Found) // the game is still saved

        // Coming back with Continue must be a fresh visit: the restored pause sheet, not the old dialog.
        press(HomeTags.PRIMARY, ok)
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertIsDisplayed()
        compose.onNodeWithTag(OverlayTags.CONFIRM_DIALOG).assertDoesNotExist()
        compose.onNodeWithTag(OverlayTags.PAUSE_RESUME).assertIsFocused()
    }

    @Test
    fun playingTheNextLevelFromHomeOpensIt() {
        show(solved(1))
        press(HomeTags.PRIMARY, ok)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(GameTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() } // past the chapter card
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Level 2").assertIsDisplayed()
    }

    @Test
    fun startingAnotherLevelWithAnUnfinishedGameAsksFirstAndCancelKeepsTheGame() {
        FileGameStore(gameFile).write(TestSolver.oneMoveFromSolved(level = 1))
        show(solved(1, 2))
        press(HomeTags.PRIMARY, Key.DirectionDown)
        press(HomeTags.LEVELS, ok)
        compose.onNodeWithText("Level 3 · Beginner").assertIsDisplayed()
        press(LevelsTags.PATH, ok)
        compose.onNodeWithText("Start Level 3?").assertIsDisplayed()
        compose.onNodeWithTag(OverlayTags.CONFIRM_CANCEL).assertIsFocused()
        press(OverlayTags.CONFIRM_CANCEL, ok)
        compose.onNodeWithTag(LevelsTags.SCREEN).assertIsDisplayed()
        assertTrue(FileGameStore(gameFile).read() is StoreRead.Found) // untouched

        compose.onNodeWithTag(LevelsTags.PATH).assertIsFocused() // focus came back after the dialog closed
        press(LevelsTags.PATH, ok)
        press(OverlayTags.CONFIRM_CANCEL, Key.DirectionRight)
        press(OverlayTags.CONFIRM_OK, ok)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(GameTags.SCREEN)).fetchSemanticsNodes().isNotEmpty() } // past the chapter card
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Level 3").assertIsDisplayed()
        assertEquals(StoreRead.None, FileGameStore(gameFile).read())
    }

    @Test
    fun backFromLevelsReturnsHomeOnTheLevelsCard() {
        show()
        press(HomeTags.PRIMARY, Key.DirectionDown)
        press(HomeTags.LEVELS, ok)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag(HomeTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithTag(HomeTags.LEVELS).assertIsFocused()
    }

    @Test
    fun backOnHomeWarnsFirstAndDoesNotLeaveYet() {
        show()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText("Press BACK again to exit SHIFT").assertIsDisplayed()
        assertTrue(!compose.activity.isFinishing)
    }
}
