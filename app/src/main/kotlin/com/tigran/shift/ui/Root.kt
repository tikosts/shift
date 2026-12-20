package com.tigran.shift.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.tigran.shift.ui.audio.AndroidSoundPlayer
import com.tigran.shift.ui.audio.FocusSoundGate
import com.tigran.shift.ui.audio.LocalFocusSoundGate
import com.tigran.shift.ui.audio.LocalSoundPlayer
import com.tigran.shift.ui.audio.SettingsGatedSoundPlayer
import com.tigran.shift.ui.audio.MusicScene
import com.tigran.shift.ui.audio.musicFor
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
import com.tigran.shift.data.SettingsRepository
import com.tigran.shift.domain.AppSettings
import com.tigran.shift.ui.theme.ShiftTheme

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
    LaunchedEffect(current.music, visible, scene) { player.setMusic(musicFor(current, visible, scene)) }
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
