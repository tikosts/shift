package com.shiftpuzzle.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import com.shiftpuzzle.tv.ui.game.GameScreen
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftTheme

/**
 * App root. M4: the gameplay screen on Level 1; navigation, the hub and the other screens arrive in
 * later milestones (the logo returns with the Welcome and Home screens).
 */
@Composable
fun ShiftApp() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShiftColors.Background)
            .testTag(TestTags.ROOT),
    ) {
        GameScreen(level = 1)
    }
}

object TestTags {
    const val ROOT = "root"
    const val LOGO = "logo"
}

@Preview(device = "id:tv_1080p", showBackground = true, backgroundColor = 0xFF12131C)
@Composable
private fun ShiftAppPreview() {
    ShiftTheme { ShiftApp() }
}
