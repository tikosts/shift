package com.tigran.shift.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.tigran.shift.data.FileGameStore
import com.tigran.shift.data.FileProgressStore
import com.tigran.shift.data.FileSettingsStore
import com.tigran.shift.data.GameStore
import com.tigran.shift.data.SettingsStore
import com.tigran.shift.data.ProgressStore
import java.io.File

/** The unfinished-game file in the app's private storage. */
@Composable
fun rememberGameStore(): GameStore {
    val context = LocalContext.current.applicationContext
    return remember { FileGameStore(File(context.filesDir, "current_game.txt")) }
}

/** The campaign-progress file in the app's private storage. */
@Composable
fun rememberProgressStore(): ProgressStore {
    val context = LocalContext.current.applicationContext
    return remember { FileProgressStore(File(context.filesDir, "progress.txt")) }
}

/** The settings file in the app's private storage. */
@Composable
fun rememberSettingsStore(): SettingsStore {
    val context = LocalContext.current.applicationContext
    return remember { FileSettingsStore(File(context.filesDir, "settings.txt")) }
}

/** True if the TV's accessibility "remove animations" option is on (animator scale 0). */
fun systemAnimationsRemoved(context: android.content.Context): Boolean =
    android.provider.Settings.Global.getFloat(
        context.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
