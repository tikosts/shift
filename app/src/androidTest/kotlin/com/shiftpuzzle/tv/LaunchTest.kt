package com.shiftpuzzle.tv

import android.content.pm.ActivityInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import com.shiftpuzzle.tv.ui.welcome.WelcomeTags
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.shiftpuzzle.tv.ui.TestTags
import com.shiftpuzzle.tv.ui.home.HomeTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LaunchTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchesIntoWelcomeOrHome() {
        // A fresh install shows Welcome; a device that has already been through it shows Home.
        compose.onNodeWithTag(TestTags.ROOT).assertIsDisplayed()
        val welcome = compose.onAllNodesWithTag(WelcomeTags.SCREEN).fetchSemanticsNodes().isNotEmpty()
        compose.onNodeWithTag(if (welcome) WelcomeTags.SCREEN else HomeTags.SCREEN).assertIsDisplayed()
    }

    @Test
    fun runsInLandscape() {
        val activity = compose.activity
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, activity.requestedOrientation)
        val view = activity.window.decorView
        assertTrue("Expected landscape, got ${view.width}x${view.height}", view.width >= view.height)
    }

    @Test
    fun isListedInTheTvLauncherWithBanner() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(context.packageName)
        assertNotNull("No LEANBACK_LAUNCHER activity", intent)
        assertEquals(MainActivity::class.java.name, intent!!.component!!.className)
        assertNotNull("Missing TV banner", pm.getApplicationBanner(context.packageName))
    }
}
