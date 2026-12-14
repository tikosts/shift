package com.shiftpuzzle.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shiftpuzzle.tv.data.FileGameStore
import com.shiftpuzzle.tv.data.FileProgressStore
import com.shiftpuzzle.tv.data.FileSettingsStore
import com.shiftpuzzle.tv.data.SettingsRepository
import com.shiftpuzzle.tv.domain.AppSettings
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.ui.home.HomeTags
import com.shiftpuzzle.tv.ui.settings.SettingsItem
import com.shiftpuzzle.tv.ui.settings.SettingsTags
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import com.shiftpuzzle.tv.ui.welcome.HowToTags
import com.shiftpuzzle.tv.ui.welcome.WelcomeTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** First launch: Welcome → How to play → Home, once; and How to play from Settings. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WelcomeFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val id = System.nanoTime()
    private val ok = Key.DirectionCenter
    private val dir get() = compose.activity.cacheDir
    private val settingsFile get() = File(dir, "wel-settings-$id.txt")

    private var exited = false

    private fun show(seen: Boolean) {
        val settings = SettingsRepository(FileSettingsStore(settingsFile), AppSettings(welcomeSeen = seen))
        compose.setContent {
            ShiftTheme(motionMode = MotionMode.Off) {
                ShiftApp(
                    FileGameStore(File(dir, "wel-game-$id.txt")), FileProgressStore(File(dir, "wel-progress-$id.txt")),
                    settings = settings,
                )
            }
        }
        compose.waitForIdle()
    }

    private fun press(tag: String, key: Key) {
        compose.onNodeWithTag(tag).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun firstLaunchShowsWelcomeThenHowToThenHomeAndNeverAgain() {
        show(seen = false)
        compose.onNodeWithTag(WelcomeTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithTag(WelcomeTags.START).assertIsFocused()
        press(WelcomeTags.START, Key.DirectionLeft) // D-pad does nothing harmful
        compose.onNodeWithTag(WelcomeTags.START).assertIsFocused()
        press(WelcomeTags.START, ok)
        compose.onNodeWithTag(HowToTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithTag(HowToTags.START).assertIsFocused()
        press(HowToTags.START, ok)
        compose.onNodeWithTag(HomeTags.SCREEN).assertIsDisplayed()
        compose.waitUntil(5_000) { FileSettingsStore(settingsFile).read()?.welcomeSeen == true }
    }

    @Test
    fun backFromHowToReturnsToWelcomeWithoutMarkingItSeen() {
        show(seen = false)
        press(WelcomeTags.START, ok)
        back()
        compose.onNodeWithTag(WelcomeTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithTag(WelcomeTags.START).assertIsFocused()
        assertTrue(FileSettingsStore(settingsFile).read()?.welcomeSeen != true)
    }

    @Test
    fun welcomeBackNeedsASecondPressToExit() {
        show(seen = false)
        back()
        compose.onNodeWithTag(WelcomeTags.TOAST).assertIsDisplayed()
        compose.onNodeWithTag(WelcomeTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun alreadySeenGoesStraightToHome() {
        show(seen = true)
        compose.onNodeWithTag(HomeTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun howToFromSettingsReturnsToTheHowToCard() {
        show(seen = true)
        press(HomeTags.PRIMARY, Key.DirectionDown)
        press(HomeTags.LEVELS, Key.DirectionDown)
        press(HomeTags.PROGRESS, Key.DirectionDown)
        press(HomeTags.SETTINGS, ok)
        for (k in listOf(Key.DirectionDown, Key.DirectionDown)) press(SettingsTags.card(SettingsItem.SoundEffects).let { if (k == Key.DirectionDown) it else it }, k)
        compose.onNodeWithTag(SettingsTags.card(SettingsItem.HowToPlay)).assertIsFocused()
        press(SettingsTags.card(SettingsItem.HowToPlay), ok)
        compose.onNodeWithTag(HowToTags.SCREEN).assertIsDisplayed()
        back()
        compose.onNodeWithTag(SettingsTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithTag(SettingsTags.card(SettingsItem.HowToPlay)).assertIsFocused()
        press(SettingsTags.card(SettingsItem.HowToPlay), ok)
        press(HowToTags.START, ok)
        compose.onNodeWithTag(SettingsTags.card(SettingsItem.HowToPlay)).assertIsFocused()
    }
}
