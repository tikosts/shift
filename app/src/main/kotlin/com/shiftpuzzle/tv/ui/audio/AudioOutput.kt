package com.shiftpuzzle.tv.ui.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Shown on Settings when no audio output is found (the design spec §7, "No audio"). */
const val NO_AUDIO_NOTE =
    "No audio output detected. Sound settings are kept and apply when audio is available. " +
        "Every sound has a visual equivalent."

/**
 * Whether the TV currently has any audio output (built-in speaker, HDMI, Bluetooth, ...), kept up to date
 * while the screen is shown. If the system can't tell, it says true: a missing note is better than a
 * wrong one.
 */
@Composable
fun rememberAudioOutputAvailable(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var available by remember(manager) { mutableStateOf(manager?.hasAudioOutput() ?: true) }
    DisposableEffect(manager) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                available = manager?.hasAudioOutput() ?: true
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                available = manager?.hasAudioOutput() ?: true
            }
        }
        runCatching { manager?.registerAudioDeviceCallback(callback, null) }
        onDispose { runCatching { manager?.unregisterAudioDeviceCallback(callback) } }
    }
    return available
}

private fun AudioManager.hasAudioOutput(): Boolean =
    runCatching { getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.isSink } }.getOrDefault(true)
