package com.shiftpuzzle.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shiftpuzzle.tv.ui.audio.AndroidSoundPlayer
import com.shiftpuzzle.tv.ui.audio.LocalSoundPlayer
import com.shiftpuzzle.tv.ui.audio.SettingsGatedSoundPlayer
import com.shiftpuzzle.tv.ui.audio.shouldPlayMusic
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.shiftpuzzle.tv.data.SettingsRepository
import com.shiftpuzzle.tv.domain.AppSettings
import com.shiftpuzzle.tv.ui.theme.ShiftTheme

/** The real app entry: loads the settings, applies the motion preference to the theme, shows [ShiftApp]. */
@Composable
fun ShiftRoot() {
    val context = LocalContext.current.applicationContext
    val store = rememberSettingsStore()
    val settings = remember(store) {
        SettingsRepository(store, AppSettings.defaults(systemAnimationsRemoved(context)))
    }
    val current by settings.settings.collectAsState()
    val player = remember { AndroidSoundPlayer(context) }
    DisposableEffect(player) { onDispose { player.release() } }
    val sound = remember(player) { SettingsGatedSoundPlayer(player) { settings.settings.value } }
    var visible by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { visible = true }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { visible = false }
    LaunchedEffect(current.music, visible) { player.setMusic(shouldPlayMusic(current, visible)) }
    ShiftTheme(motionMode = current.motionMode) {
        CompositionLocalProvider(LocalSoundPlayer provides sound) {
            ShiftApp(settings = settings)
        }
    }
}
