package com.shiftpuzzle.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shiftpuzzle.tv.ui.audio.AndroidSoundPlayer
import com.shiftpuzzle.tv.ui.audio.FocusSoundGate
import com.shiftpuzzle.tv.ui.audio.LocalFocusSoundGate
import com.shiftpuzzle.tv.ui.audio.LocalSoundPlayer
import com.shiftpuzzle.tv.ui.audio.SettingsGatedSoundPlayer
import com.shiftpuzzle.tv.ui.audio.MusicScene
import com.shiftpuzzle.tv.ui.audio.musicTrackFor
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
    var scene by remember { mutableStateOf(MusicScene.Menu) }
    LaunchedEffect(current.music, visible, scene) { player.setMusic(musicTrackFor(current, visible, scene)) }
    ShiftTheme(motionMode = current.motionMode) {
        val gate = remember { FocusSoundGate() }
        CompositionLocalProvider(LocalSoundPlayer provides sound, LocalFocusSoundGate provides gate) {
            Box(
                Modifier.onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key in DirectionKeys) gate.noteDirectionKey()
                    false // observe only
                },
            ) {
                ShiftApp(settings = settings, onMusicScene = { scene = it })
            }
        }
    }
}

private val DirectionKeys = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
