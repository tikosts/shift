package com.shiftpuzzle.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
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
import com.shiftpuzzle.tv.domain.Totals
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.testutil.TestSolver
import com.shiftpuzzle.tv.testutil.testSettings
import com.shiftpuzzle.tv.ui.chapter.CampaignTags
import com.shiftpuzzle.tv.ui.chapter.ChapterTags
import com.shiftpuzzle.tv.ui.board.BoardTags
import com.shiftpuzzle.tv.ui.components.OverlayTags
import com.shiftpuzzle.tv.ui.game.GameTags
import com.shiftpuzzle.tv.ui.game.ResultsTags
import com.shiftpuzzle.tv.ui.home.HomeTags
import com.shiftpuzzle.tv.ui.levels.LevelsTags
import com.shiftpuzzle.tv.ui.progress.ProgressTags
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The chapter card before a level, and the Campaign complete screen after level 50. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ChapterFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val id = System.nanoTime()
    private val ok = Key.DirectionCenter
    private val dir get() = compose.activity.cacheDir
    private val gameFile get() = File(dir, "ch-game-$id.txt")
    private val progressFile get() = File(dir, "ch-progress-$id.txt")

    private fun show(progress: PlayerProgress) {
        FileProgressStore(progressFile).write(progress)
        compose.setContent {
            ShiftTheme(motionMode = MotionMode.Off) {
                ShiftApp(FileGameStore(gameFile), FileProgressStore(progressFile), settings = testSettings(dir, "ch-settings-$id"))
            }
        }
        compose.waitForIdle()
    }

    /** Holds the test clock so the self-dismissing chapter card stays on screen long enough to inspect. */
    private fun holdClock() {
        compose.mainClock.autoAdvance = false
    }

    private fun has(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun press(tag: String, key: Key) {
        compose.onNodeWithTag(tag).performKeyInput { pressKey(key) }
        compose.waitForIdle()
        if (!compose.mainClock.autoAdvance) compose.mainClock.advanceTimeByFrame()
    }

    @Test
    fun aFreshLevelShowsItsChapterCardThenTheBoard() {
        show(PlayerProgress())
        holdClock()
        press(HomeTags.PRIMARY, ok)
        compose.onNodeWithTag(ChapterTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("New chapter · Beginner").assertIsDisplayed()
        compose.onNode(hasText("Level 1") and hasAnyAncestor(hasTestTag(ChapterTags.SCREEN))).assertIsDisplayed()
        compose.mainClock.autoAdvance = true
        compose.waitUntil(5_000) { has(GameTags.SCREEN) }
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun anyKeySkipsTheCard() {
        show(PlayerProgress())
        holdClock()
        press(HomeTags.PRIMARY, ok)
        press(ChapterTags.SCREEN, Key.DirectionRight)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun backFromTheCardReturnsToTheLevelsPath() {
        show(PlayerProgress())
        holdClock()
        press(HomeTags.PRIMARY, ok)
        compose.onNodeWithTag(ChapterTags.SCREEN).assertIsDisplayed() // its BackHandler is registered
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.advanceTimeBy(100)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag(LevelsTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun continuingAnUnfinishedLevelSkipsTheCard() {
        FileGameStore(gameFile).write(TestSolver.oneMoveFromSolved(level = 1))
        show(PlayerProgress())
        press(HomeTags.PRIMARY, ok)
        compose.onNodeWithTag(GameTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun finishingLevelFiftyOffersTheCampaignCompleteScreen() {
        val solved = (1..49).associateWith { LevelRecord(3, 10, 30_000) }
        FileGameStore(gameFile).write(TestSolver.oneMoveFromSolved(level = 50))
        show(PlayerProgress(solved, Totals(490, 1_470_000, 49, 0)))
        press(HomeTags.PRIMARY, ok) // Continue level 50: restored, paused
        press(OverlayTags.PAUSE_RESUME, ok)
        press(BoardTags.BOARD, ok) // the highlight is on the finishing tile
        compose.waitUntil(5_000) { has(ResultsTags.SCREEN) }
        compose.onNodeWithTag(ResultsTags.TITLE).assertTextContains("Final level solved")
        compose.onNodeWithTag(ResultsTags.NEXT).assertIsFocused()
        compose.onNodeWithText("Continue").assertIsDisplayed()
        press(ResultsTags.NEXT, ok)
        compose.onNodeWithTag(CampaignTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Campaign complete").assertIsDisplayed()
        compose.onNodeWithTag(CampaignTags.PROGRESS).assertIsFocused()
        press(CampaignTags.PROGRESS, ok)
        compose.onNodeWithTag(ProgressTags.SCREEN).assertIsDisplayed()
    }
}
