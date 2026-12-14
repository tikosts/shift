package com.shiftpuzzle.tv.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** How long a first Back press waits for a second one. */
const val EXIT_WINDOW_MS = 2_200L

/**
 * The exit guard for the top-level screens (Welcome, Home): the first Back arms it and returns true
 * (the screen shows a "Press BACK again to exit SHIFT" toast); a second Back within [EXIT_WINDOW_MS]
 * calls [onExit]. While [enabled] is false (a dialog is open) Back is left to the dialog.
 */
@Composable
fun rememberExitGuard(enabled: Boolean, onExit: () -> Unit): Boolean {
    var armed by remember { mutableStateOf(false) }
    BackHandler(enabled = enabled) {
        if (armed) onExit() else armed = true
    }
    LaunchedEffect(armed) {
        if (armed) {
            delay(EXIT_WINDOW_MS)
            armed = false
        }
    }
    return armed
}
