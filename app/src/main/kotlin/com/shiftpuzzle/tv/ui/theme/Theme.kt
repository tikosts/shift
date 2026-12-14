package com.shiftpuzzle.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.shiftpuzzle.tv.model.MotionMode

/** Current animation values; provided by [ShiftTheme]. */
val LocalMotionSpec = staticCompositionLocalOf { MotionSpec.Full }

/**
 * Root theme. SHIFT components read [ShiftColors], [ShiftType], [ShiftShapes], [ShiftDimens] and
 * [LocalMotionSpec] directly; the Material scheme is only mapped so that Compose for TV defaults
 * (Text, Surface) never fall back to off-brand colours.
 */
@Composable
fun ShiftTheme(
    motionMode: MotionMode = MotionMode.Full,
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = ShiftColorScheme) {
        CompositionLocalProvider(LocalMotionSpec provides MotionSpec.of(motionMode), content = content)
    }
}

private val ShiftColorScheme = darkColorScheme(
    primary = ShiftColors.Campaign,
    onPrimary = ShiftColors.OnColor,
    secondary = ShiftColors.Daily,
    onSecondary = ShiftColors.OnColor,
    background = ShiftColors.Background,
    onBackground = ShiftColors.OnBackground,
    surface = ShiftColors.Surface,
    onSurface = ShiftColors.OnBackground,
    surfaceVariant = ShiftColors.Raised,
    onSurfaceVariant = ShiftColors.OnBackgroundMuted,
    border = ShiftColors.Focus,
    error = ShiftColors.Danger,
    onError = ShiftColors.OnColor,
)
