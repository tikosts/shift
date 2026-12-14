package com.shiftpuzzle.tv.ui

import androidx.compose.runtime.Composable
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
    ShiftTheme(motionMode = current.motionMode) {
        ShiftApp(settings = settings)
    }
}
