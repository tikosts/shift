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
import com.shiftpuzzle.tv.domain.LevelRecord
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.testutil.TestSolver
import com.shiftpuzzle.tv.testutil.testSettings
import com.shiftpuzzle.tv.ui.board.BoardTags
import com.shiftpuzzle.tv.ui.bonus.BonusTags
import com.shiftpuzzle.tv.ui.components.OverlayTags
import com.shiftpuzzle.tv.ui.game.GameTags
import com.shiftpuzzle.tv.ui.game.ResultsTags
import com.shiftpuzzle.tv.ui.home.HomeTags
import com.shiftpuzzle.tv.ui.levels.LevelsTags
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/**
 * The gold bonus flows through the real app root and real files: path order, locked feedback, the unlock moment,
 * the leave dialog and Back from the Mission-not-complete screen. These were compiled but not run in this
 * environment (no emulator); they need a device or emulator run.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class BonusFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val id = System.nanoTime()
    private val gameFile get() = File(compose.activity.cacheDir, "bonus-game-$id.txt")
    private val progressFile get() = File(compose.activity.cacheDir, "bonus-progress-$id.txt")
    private val ok = Key.DirectionCenter

    private fun solved(vararg levels: Int) =
        PlayerProgress(levels = levels.associateWith { LevelRecord(2, 20, 40_000) })

    private fun show(progress: PlayerProgress) {
        FileProgressStore(progressFile).write(progress)
        compose.setContent {
            ShiftTheme(motionMode = MotionMode.Off) {
                ShiftApp(
                    FileGameStore(gameFile), FileProgressStore(progressFile),
                    today = { LocalDate.of(2026, 12, 14) },
                    settings = testSettings(compose.activity.cacheDir, "settings-$id"),
                )
            }
        }
        compose.waitForIdle()
    }

    private fun press(tag: String, keys: List<Key>) {
        compose.onNodeWithTag(tag).performKeyInput { keys.forEach { pressKey(it) } }
        compose.waitForIdle()
    }

    private fun press(tag: String, key: Key) = press(tag, listOf(key))

    private fun present(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun openLevels() {
        press(HomeTags.PRIMARY, Key.DirectionDown)
        press(HomeTags.LEVELS, ok)
        compose.onNodeWithTag(LevelsTags.SCREEN).assertIsDisplayed()
    }

    private fun startBonusOne() {
        show(solved(1, 2, 3, 4, 5))
        openLevels()
        press(LevelsTags.PATH, Key.DirectionLeft) // the opening level is 6; the bonus sits just before it
        compose.onNodeWithText("Gold bonus 1 · after Beginner").assertIsDisplayed()
        press(LevelsTags.PATH, ok)
        compose.waitUntil(5_000) { present(GameTags.SCREEN) }
    }

    @Test
    fun rightArrowWalksFromLevelFiveToTheBonusThenOnToLevelSix() {
        show(solved(1, 2, 3, 4, 5))
        openLevels()
        press(LevelsTags.PATH, Key.DirectionLeft)
        compose.onNodeWithText("Gold bonus 1 · after Beginner").assertIsDisplayed()
        press(LevelsTags.PATH, Key.DirectionLeft)
        compose.onNodeWithText("Level 5 · Beginner").assertIsDisplayed()
        press(LevelsTags.PATH, listOf(Key.DirectionRight, Key.DirectionRight))
        compose.onNodeWithText("Level 6 · Easy").assertIsDisplayed()
    }

    @Test
    fun aLockedBonusWobblesToastsAndStartsNothing() {
        show(solved(1, 2, 3, 4)) // level 5 is open but not solved, so bonus 1 is locked
        openLevels()
        press(LevelsTags.PATH, Key.DirectionRight)
        compose.onNodeWithText("Locked · solve all Beginner levels to open it", substring = true).assertIsDisplayed()
        press(LevelsTags.PATH, ok)
        compose.onNodeWithText("Solve all Beginner levels to unlock this gold bonus").assertIsDisplayed()
        compose.onNodeWithTag(LevelsTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun solvingTheLastBeginnerLevelOffersThePlayGoldBonusButtonFirstAndFocused() {
        FileGameStore(gameFile).write(TestSolver.oneMoveFromSolved(level = 5))
        show(solved(1, 2, 3, 4))
        press(HomeTags.PRIMARY, ok) // Continue, restored paused
        press(OverlayTags.PAUSE_RESUME, ok)
        press(BoardTags.BOARD, ok)
        compose.waitUntil(5_000) { present(ResultsTags.SCREEN) }
        compose.onNodeWithText("✦ Gold bonus 1 unlocked").assertIsDisplayed()
        compose.onNodeWithTag(ResultsTags.BONUS).assertIsFocused()
        press(ResultsTags.BONUS, Key.DirectionRight)
        compose.onNodeWithTag(ResultsTags.NEXT).assertIsFocused() // Play gold bonus comes before Next level
    }

    @Test
    fun theLeaveDialogKeepsPlayingByDefaultAndLeaveReturnsToTheBonusNode() {
        startBonusOne()
        press(BoardTags.BOARD, Key.Back) // pause
        compose.onNodeWithTag(OverlayTags.PAUSE_SHEET).assertIsDisplayed()
        press(OverlayTags.PAUSE_RESUME, listOf(Key.DirectionDown, Key.DirectionDown))
        press(OverlayTags.PAUSE_MENU, ok)
        compose.onNodeWithText("Leave the bonus?").assertIsDisplayed()
        compose.onNodeWithTag(OverlayTags.CONFIRM_CANCEL).assertIsFocused() // Keep playing
        press(OverlayTags.CONFIRM_CANCEL, Key.DirectionRight)
        press(OverlayTags.CONFIRM_OK, ok) // Leave
        compose.waitUntil(5_000) { present(LevelsTags.SCREEN) }
        compose.onNodeWithText("Bonus attempt ended").assertIsDisplayed()
        compose.onNodeWithText("Gold bonus 1 · after Beginner").assertIsDisplayed()
        compose.onNodeWithTag(BonusTags.FAIL).assertDoesNotExist()
    }

    @Test
    fun timeUpShowsMissionNotCompleteAndBackReturnsToTheBonusNode() {
        startBonusOne()
        compose.waitUntil(timeoutMillis = 75_000) { present(BonusTags.FAIL) } // the 60 s limit runs out
        compose.onNodeWithText("Mission not complete").assertIsDisplayed()
        compose.onNodeWithTag(BonusTags.TRY_AGAIN).assertIsFocused()
        press(BonusTags.TRY_AGAIN, Key.Back)
        compose.waitUntil(5_000) { present(LevelsTags.SCREEN) }
        compose.onNodeWithText("Gold bonus 1 · after Beginner").assertIsDisplayed()
    }
}
