package com.shiftpuzzle.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shiftpuzzle.tv.data.FileGameStore
import com.shiftpuzzle.tv.data.FileProgressStore
import com.shiftpuzzle.tv.data.FileSettingsStore
import com.shiftpuzzle.tv.data.SettingsRepository
import com.shiftpuzzle.tv.data.StoreRead
import com.shiftpuzzle.tv.domain.AppSettings
import com.shiftpuzzle.tv.domain.LevelRecord
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.Totals
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.testutil.TestSolver
import com.shiftpuzzle.tv.ui.components.OverlayTags
import com.shiftpuzzle.tv.ui.home.HomeTags
import com.shiftpuzzle.tv.ui.progress.ProgressTags
import com.shiftpuzzle.tv.ui.settings.SettingsItem
import com.shiftpuzzle.tv.ui.settings.SettingsTags
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** Settings and Progress screens with the remote, on isolated files. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val id = System.nanoTime()
    private val ok = Key.DirectionCenter
    private val gameFile get() = File(compose.activity.cacheDir, "set-game-$id.txt")
    private val progressFile get() = File(compose.activity.cacheDir, "set-progress-$id.txt")
    private val settingsFile get() = File(compose.activity.cacheDir, "set-settings-$id.txt")

    private val solvedProgress = PlayerProgress(
        mapOf(1 to LevelRecord(3, 9, 40_000), 2 to LevelRecord(2, 18, 80_000)),
        Totals(27, 120_000, 2, 0),
    )

    private fun show(progress: PlayerProgress = PlayerProgress()) {
        FileProgressStore(progressFile).write(progress)
        val settings = SettingsRepository(FileSettingsStore(settingsFile), AppSettings(welcomeSeen = true))
        compose.setContent {
            ShiftTheme(motionMode = MotionMode.Off) {
                ShiftApp(
                    FileGameStore(gameFile), FileProgressStore(progressFile),
                    settings = settings, today = { LocalDate.of(2026, 12, 14) },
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

    private fun openSettings() {
        press(HomeTags.PRIMARY, Key.DirectionDown)
        press(HomeTags.LEVELS, Key.DirectionDown)
        press(HomeTags.PROGRESS, Key.DirectionDown)
        compose.onNodeWithTag(HomeTags.SETTINGS).assertIsFocused()
        press(HomeTags.SETTINGS, ok)
        compose.onNodeWithTag(SettingsTags.SCREEN).assertIsDisplayed()
    }

    private fun card(item: SettingsItem) = SettingsTags.card(item)

    @Test
    fun cardsToggleAndTheValueIsAlwaysText() {
        show()
        openSettings()
        compose.onNodeWithTag(card(SettingsItem.SoundEffects)).assertIsFocused()
        compose.onNodeWithTag(SettingsTags.value(SettingsItem.SoundEffects), useUnmergedTree = true).assertTextEquals("On")
        press(card(SettingsItem.SoundEffects), ok)
        compose.onNodeWithTag(SettingsTags.value(SettingsItem.SoundEffects), useUnmergedTree = true).assertTextEquals("Off")
        // Right to Music, which starts off.
        press(card(SettingsItem.SoundEffects), Key.DirectionRight)
        compose.onNodeWithTag(card(SettingsItem.Music)).assertIsFocused()
        compose.onNodeWithTag(SettingsTags.value(SettingsItem.Music), useUnmergedTree = true).assertTextEquals("Off")
        press(card(SettingsItem.Music), ok)
        compose.onNodeWithTag(SettingsTags.value(SettingsItem.Music), useUnmergedTree = true).assertTextEquals("On")
        // No wrap at the edges.
        press(card(SettingsItem.Music), Key.DirectionRight)
        compose.onNodeWithTag(card(SettingsItem.Music)).assertIsFocused()
        press(card(SettingsItem.Music), Key.DirectionUp)
        compose.onNodeWithTag(card(SettingsItem.Music)).assertIsFocused()
        press(card(SettingsItem.Music), Key.DirectionDown)
        compose.onNodeWithTag(card(SettingsItem.ReducedMotion)).assertIsFocused()
        // Changes are written to disk.
        compose.waitUntil(5_000) { FileSettingsStore(settingsFile).read()?.music == true }
        val stored = FileSettingsStore(settingsFile).read()!!
        assertFalse(stored.soundEffects)
        assertTrue(stored.music)
    }

    @Test
    fun turningAnimationsOffDimsReducedMotionAndExplainsOnOk() {
        show()
        openSettings()
        press(card(SettingsItem.SoundEffects), Key.DirectionDown)
        compose.onNodeWithTag(card(SettingsItem.Animations)).assertIsFocused()
        press(card(SettingsItem.Animations), ok)
        compose.onNodeWithTag(SettingsTags.value(SettingsItem.Animations), useUnmergedTree = true).assertTextEquals("Off")
        compose.onNodeWithText("Not needed while animations are off").assertIsDisplayed()
        press(card(SettingsItem.Animations), Key.DirectionRight)
        press(card(SettingsItem.ReducedMotion), ok)
        compose.onNodeWithText("Reduced motion isn't needed while animations are off").assertIsDisplayed()
        compose.onNodeWithTag(SettingsTags.value(SettingsItem.ReducedMotion), useUnmergedTree = true).assertTextEquals("Off") // unchanged
    }

    @Test
    fun backReturnsHomeOnTheSettingsCard() {
        show()
        openSettings()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag(HomeTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithTag(HomeTags.SETTINGS).assertIsFocused()
    }

    @Test
    fun resetAsksFirstAndCancelKeepsEverything() {
        show(solvedProgress)
        openSettings()
        press(card(SettingsItem.SoundEffects), listOf(Key.DirectionDown, Key.DirectionDown, Key.DirectionRight))
        compose.onNodeWithTag(card(SettingsItem.Reset)).assertIsFocused()
        press(card(SettingsItem.Reset), ok)
        compose.onNodeWithText("Reset all progress?").assertIsDisplayed()
        compose.onNodeWithText("This clears 2 solved levels, 5 stars", substring = true).assertIsDisplayed()
        compose.onNodeWithTag(OverlayTags.CONFIRM_CANCEL).assertIsFocused() // safe action first
        press(OverlayTags.CONFIRM_CANCEL, ok)
        compose.onNodeWithTag(card(SettingsItem.Reset)).assertIsFocused() // focus came back
        assertEquals(2, FileProgressStore(progressFile).read().solvedCount)
    }

    @Test
    fun resetClearsProgressAndAnUnfinishedGameButKeepsSettings() {
        FileGameStore(gameFile).write(TestSolver.oneMoveFromSolved(level = 1))
        show(solvedProgress)
        openSettings()
        press(card(SettingsItem.SoundEffects), Key.DirectionRight)
        press(card(SettingsItem.Music), ok) // music on, to prove settings survive
        press(card(SettingsItem.Music), listOf(Key.DirectionLeft, Key.DirectionDown, Key.DirectionDown, Key.DirectionRight))
        press(card(SettingsItem.Reset), ok)
        compose.onNodeWithText("discards your unfinished game", substring = true).assertIsDisplayed()
        press(OverlayTags.CONFIRM_CANCEL, Key.DirectionRight)
        press(OverlayTags.CONFIRM_OK, ok)
        compose.onNodeWithText("Progress reset").assertIsDisplayed()
        press(OverlayTags.INFO_OK, ok)
        compose.waitUntil(5_000) { FileProgressStore(progressFile).read().solvedCount == 0 }
        assertEquals(StoreRead.None, FileGameStore(gameFile).read())
        assertTrue(FileSettingsStore(settingsFile).read()!!.music)
    }

    @Test
    fun progressScreenShowsTheTotalsAndBackReturnsHome() {
        show(solvedProgress)
        press(HomeTags.PRIMARY, Key.DirectionDown)
        press(HomeTags.LEVELS, Key.DirectionDown)
        press(HomeTags.PROGRESS, ok)
        compose.onNodeWithTag(ProgressTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithText("Levels solved").assertIsDisplayed()
        compose.onNodeWithText("2m").assertIsDisplayed() // 120 s of play time
        compose.onNodeWithText("27 moves").assertIsDisplayed()
        compose.onNodeWithTag(ProgressTags.BACK).assertIsFocused()
        press(ProgressTags.BACK, ok)
        compose.onNodeWithTag(HomeTags.PROGRESS).assertIsFocused()
    }

    @Test
    fun progressIsEmptyUntilSomethingIsSolved() {
        show()
        press(HomeTags.PRIMARY, Key.DirectionDown)
        press(HomeTags.LEVELS, Key.DirectionDown)
        press(HomeTags.PROGRESS, ok)
        compose.onNodeWithTag(ProgressTags.EMPTY).assertIsDisplayed()
        compose.onNodeWithText("No puzzles solved yet").assertIsDisplayed()
    }
}
